// PERF-01/02 on the local machine. Three rounds of the same scenario, spark (bundled with Paper) measures the ticks.
const { sleep, check, cmd, until, join, slotOf, note, finish, make } = require('./lib'); const { Vec3 } = require('vec3')
const { execSync } = require('child_process'), fs = require('fs'); const PID = fs.readFileSync(require('./lib').RUN + '/server.pid', 'utf8')
const G = 'omness_garden', mem = () => Math.round(+execSync('ps -o rss= -p ' + PID).toString() / 1024) + ' MB'
const ticks = async what => { const o = (await cmd('spark tps', 1500)).split('\n').map(l => l.replace(/^\[⚡\] ?/, '').trim()).filter(l => /[\d.]+/.test(l) && !/from last/.test(l)); note(`${what} :: tps 5s,10s,1m,5m,15m: ${o[0]} | mspt min/med/95%/max 10s; 1m: ${o[1]} | rss ${mem()}`); return o }
const open = async (p, plot) => { let w = await p.win('/garden menu'); w = await p.press(slotOf(w, new RegExp('Parcela ' + plot)), 0, 0, 400); const u = slotOf(w, /Otključaj/); if (u >= 0) { w = await p.press(u, 0, 0, 400); w = await p.press(slotOf(w, /^Potvrdi/), 0, 0, 700) } w = await p.press(slotOf(w, /Izgradi|Zamijeni/), 0, 0, 400); w = await p.press(2, 0, 0, 500); if (/Licenca usjeva/.test(require('./lib').show(w))) w = await p.press(slotOf(w, /^Potvrdi/), 0, 0, 700); return w }
const PLOTS = ['A1', 'C1', 'A2', 'C2', 'B3', 'A3', 'C3']
;(async () => {
  const os = require('os'); note([os.cpus()[0].model + ' x ' + os.cpus().length, Math.round(os.totalmem() / 2 ** 30) + ' GB', os.type() + ' ' + os.release()].join(' · ') + ' · server heap 2 GB · view 6, simulation 5'); await sleep(10000); await ticks('idle, nobody online')
  const owners = []
  const ROUNDS = process.argv[2] === 'farms' ? 1 : 3 // farms: only one garden, then the farm part
  for (let r = 0; r < ROUNDS; r++) {
    const p = []; for (let i = 0; i < 4; i++) p.push(await join('R' + r + 'P' + i))
    const one = Date.now(); check('PERF-01', `round ${r + 1}: single island, new chunks`, await make(p[0], /Dvorac/), Date.now() - one + ' ms with menus')
    const t = Date.now(), times = await Promise.all(p.slice(1).map(async (b, i) => { const ok = await make(b, [/Pješč/, /Leden/, /Bedrock/][i]); return ok ? Date.now() - t : -1 })); check('PERF-01', `round ${r + 1}: three islands at once`, times.every(x => x > 0), times.join(', ') + ' ms'); await ticks('after islands')
    const g = Date.now(); p[0].chat('/garden'); check('PERF-01', `round ${r + 1}: arrival in a new garden`, await until(() => Math.abs(p[0].entity.position.y - 101) < 0.6, 60000), Date.now() - g + ' ms'); check('PERF-01', `round ${r + 1}: whole garden`, await until(async () => /Vrt: READY/.test(await cmd('osb inspect R' + r + 'P0')), 90000, 500), Date.now() - g + ' ms'); await ticks('garden built')
    owners.push(p[0]); for (const b of p.slice(1)) b.quit()
  }
  const a = owners[0], who = a.username; await cmd(`osb coins ${who} 1000000 test`); await cmd(`osb farming-xp ${who} 90000 test`); await cmd(`osb stock ${who} OAK_PLANKS 16000 test`); await cmd(`osb stock ${who} COBBLESTONE 16000 test`)
  for (let r = 0; r < 3; r++) { const w = await open(a, 'A1'), n = a.chatLog.length, t = Date.now(); await a.press(slotOf(w, /^Potvrdi/), 0, 0, 0); check('PERF-02', `single farm 100 x 100, run ${r + 1}`, await a.heard(/Farma izgrađena[\s\S]*Parcela: A1/, 60000, n), Date.now() - t + ' ms'); await a.shut() }
  await ticks('single farms')
  // seven orders while the owner harvests wheat; growth off so every result is comparable
  for (let r = 0; r < 3; r++) {
    const from = {}; const n = a.chatLog.length, t0 = Date.now(); for (const q of PLOTS) { const w = await open(a, q); from[q] = Date.now(); await a.press(slotOf(w, /^Potvrdi/), 0, 0, 150) /* closing in the same tick cancels the order on purpose */; await a.shut() }
    const sent = Date.now() - t0, ends = {}; let swings = 0; const wheat = a.findBlocks({ matching: b => b.name === 'wheat' && b.metadata === 7, maxDistance: 100, count: 300 }), bar = a.bar.length
    await Promise.all([...PLOTS.map(async q => { const ok = await a.heard(new RegExp('Farma izgrađena[\\s\\S]*Parcela: ' + q), 120000, n); ends[q] = ok ? ((Date.now() - from[q]) / 1000).toFixed(1) + ' s' : 'missing' }), (async () => { for (const c of wheat.slice(r * 25, r * 25 + 25)) { await cmd(`execute in minecraft:${G} run tp ${who} ${c.x + 0.5} 101 ${c.z + 1.5}`, 60); await sleep(120); a._client.write('block_dig', { status: 0, location: c, face: 1, sequence: ++swings }); await sleep(150) } const m = Date.now(); const w = await a.win('/garden menu'); note(`menu during the build opened in ${Date.now() - m} ms: ${!!w}`); await a.shut() })()])
    check('PERF-02', `seven farms in one queue, run ${r + 1}`, Object.values(ends).every(x => x !== 'missing'), `orders sent in ${sent} ms, from own order to finish ${JSON.stringify(ends)}, harvest answers ${a.bar.slice(bar).filter(x => /Ubrano/.test(x)).length}`); await ticks('seven farms')
  }
  const s = await cmd('osb inspect ' + who); check('PERF-02', 'eight active farms, nothing reserved', (s.match(/ACTIVE/g) || []).length === 8 && /Rezervirano: 0/.test(s), s); note(await cmd('osb')); check('PERF-01', 'queue empty', !/RESERVED/.test(await cmd('osb jobs')))
  await sleep(10000); await ticks('idle after work'); for (const o of owners) o.quit(); finish(process.argv[2] === 'farms' ? 'perf-farms' : 'perf')
})().catch(e => { note('CRASH ' + e.stack); finish(process.argv[2] === 'farms' ? 'perf-farms' : 'perf') })
