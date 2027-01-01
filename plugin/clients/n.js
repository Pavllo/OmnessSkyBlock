// PERF-01 with more players, in steps, and a longer run. n.js steps | n.js soak <minutes>. Players harvest, walk, open menus and change worlds.
const { execSync } = require('child_process'), fs = require('fs'), os = require('os'), { Vec3 } = require('vec3'); const { sleep, check, cmd, until, join, show, slotOf, note, finish, make, logText, RUN } = require('./lib')
const G = 'omness_garden', PID = fs.readFileSync(RUN + '/server.pid', 'utf8'), mem = () => Math.round(+execSync('ps -o rss= -p ' + PID).toString() / 1024)
const load = () => os.loadavg().map(v => v.toFixed(1)).join(' '), jcmd = a => execSync(`"${process.env.JAVA_HOME}/bin/jcmd" ${PID} ${a}`).toString(), heap = () => { jcmd('GC.run'); return Math.round(+jcmd('GC.heap_info').match(/used (\d+)K/)[1] / 1024) }
const chunks = async () => { const o = await cmd('spark tps', 1300); return o }
const spark = async () => { const o = (await cmd('spark tps', 1500)).split('\n').map(l => l.replace(/^\[⚡\] ?/, '').trim()); const t = o.find(l => /^\*?[\d.]+, /.test(l)), m = o.find(l => /\d+\/\d.*;/.test(l)); return { tps: t && t.replace(/\*/g, '').split(',').map(Number), ms: m && m.split(';').map(q => q.trim().split('/').map(Number)), raw: `${t} | ${m}` } }
const work = async () => (await cmd('osb', 500)).replace(/\n/g, ' ').match(/Aktivni poslovi.*?chunkova: [\d.]+/)?.[0]
const team = [], stats = { swings: 0, menus: 0, moves: 0, errors: 0 }; let running = true
async function live (p, i) { // one player's day until the run ends
  const x = Math.round(p.entity.position.x / 512) * 512, z = Math.round(p.entity.position.z / 512) * 512; let k = i * 7, seq = 1
  while (running && !p.gone) {
    try {
      await p.shut(); p.chat('/garden'); await sleep(2500 + i * 37); const wheat = () => p.findBlocks({ matching: b => b.name === 'wheat' && b.metadata === 7, maxDistance: 60, count: 12 })
      p.setControlState('forward', true); p.setControlState('sprint', true); for (let q = 0; q < 6 && running; q++) { await p.look(q * 1.3 + i, 0, true); await sleep(500); stats.moves++ } p.clearControlStates()
      p.chat('/is top'); await sleep(900); await p.shut(); await cmd(`execute in minecraft:${G} run tp ${p.username} ${x + 0.5 + (k++ * 7 % 80) - 40} 101 ${z - 104 + (k * 11 % 80) - 40}`, 60); await sleep(1200)
      for (const v of wheat()) { if (!running) break; await p.lookAt(v.offset(0.5, 0.5, 0.5), true); p._client.write('block_dig', { status: 0, location: v, face: 1, sequence: ++seq }); stats.swings++; await sleep(140) }
      for (const c of ['/is', '/garden menu', '/is missions', '/is stock']) { if (!running) break; const w = await p.win(c, 3000); if (w) stats.menus++; await sleep(500 + i * 13); await p.shut() }
      p.chat('/is home'); await sleep(2500); p.setControlState('jump', true); await sleep(1200); p.clearControlStates()
    } catch (e) { stats.errors++; await sleep(1000) }
  }
}
const problems = () => logText().split('\n').filter(l => /ERROR|Exception|Can't keep up|OutOfMemory/.test(l))
const add = async n => { const kinds = [/Dvorac/, /Pješč/, /Leden/, /^Bedrock/, /^Nether/]; while (team.length < n) { const l = []; for (let i = 0; i < Math.min(4, n - team.length); i++) l.push(await join('N' + (team.length + i))); const t = Date.now(); const r = await Promise.all(l.map((p, i) => make(p, kinds[(team.length + i) % 5]).then(ok => ok ? Date.now() - t : -1))); l.forEach(p => { p.on('end', () => { p.gone = true }); p.chat('/garden') }); const g = await Promise.all(l.map(p => until(() => Math.abs(p.entity.position.y - 101) < 0.6, 90000, 100).then(ok => ok ? Date.now() - t : -1))); check('PERF-01', `players ${team.length + 1} to ${team.length + l.length}: island and garden while the others play`, [...r, ...g].every(v => v > 0), `islands ${r.join(', ')} ms, inside the garden after ${g.join(', ')} ms`); for (const p of l) live(p, team.length + l.indexOf(p)); team.push(...l) } }
;(async () => {
  const soak = process.argv[2] === 'soak', minutes = +(process.argv[3] || 40); note([os.cpus()[0].model + ' x ' + os.cpus().length, Math.round(os.totalmem() / 2 ** 30) + ' GB', os.type() + ' ' + os.release()].join(' · ') + ` · server heap ${Math.round(+jcmd('VM.flags').match(/MaxHeapSize=(\d+)/)[1] / 2 ** 30)} GB · view 6, simulation 5 · clients on the same computer`); note(`start: heap ${heap()} MB, rss ${mem()} MB, load ${load()}`)
  if (!soak) for (const n of [4, 8, 12, 16, 20]) {
    await add(n); await until(async () => /Aktivni poslovi: 0/.test(await cmd('osb', 400)), 240000, 1000); await sleep(62000); const s = await spark(), ld = load(); note(`${n} players: tps ${s.raw} | rss ${mem()} MB | ${await work()} | computer load ${ld}`)
    check('PERF-01', `${n} players, last minute`, team.every(p => !p.gone) && s.tps[2] >= 19.5, `TPS ${s.tps[2]}, tick median ${s.ms[1][1]} ms, 95 % ${s.ms[1][2]} ms, max ${s.ms[1][3]} ms`)
  } else {
    await add(8); await sleep(60000); const h = [], tps = []; const end = Date.now() + minutes * 60000; while (Date.now() < end) { await sleep(Math.min(300000, end - Date.now())); const s = await spark(), u = heap(); h.push(u); tps.push(s.tps[3]); note(`${Math.round(minutes - (end - Date.now()) / 60000)} min: tps ${s.raw} | heap after GC ${u} MB, rss ${mem()} MB | ${await work()} | ${JSON.stringify(stats)}`) }
    check('PERF-01', `${minutes} minutes with 8 players: TPS`, tps.every(t => t >= 19.5), tps); check('PERF-01', 'memory after GC does not keep growing', h[h.length - 1] <= Math.max(...h.slice(0, Math.ceil(h.length / 2))) * 1.15, h.join(', ') + ' MB'); check('PERF-01', 'nobody was disconnected', team.every(p => !p.gone), team.filter(p => p.gone).map(p => p.username))
  }
  running = false; await sleep(6000); const bad = problems(); check('PERF-01', 'no errors in the server log', bad.length === 0, bad.slice(0, 6).join('\n')); check('PERF-01', 'queue empty, nothing reserved', !/RESERVED/.test(await cmd('osb jobs', 800))); note(JSON.stringify(stats)); for (const p of team) p.quit(); finish(soak ? 'perf-soak' : 'perf-players')
})().catch(e => { note('CRASH ' + e.stack); finish('perf-players-crash') })
