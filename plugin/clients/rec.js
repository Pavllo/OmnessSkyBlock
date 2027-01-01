// REC-01: the server process is killed at chosen moments of a paid build and started twice.
const { execSync } = require('child_process'); const { sleep, check, cmd, until, join, slotOf, note, finish, make, logText } = require('./lib')
const { read, compare } = require('./schem'); const G = 'omness_garden', srv = a => execSync(`python3 ${__dirname}/server.py ${a}`, { env: process.env }).toString().trim()
const P = { A: -154, B: -50, C: 54, 1: -154, 2: -50, 3: 54 }
const money = async () => { const s = await cmd('osb inspect Vesna', 700); const m = s.match(/Novčići: ([\d.]+)\s+\| Rezervirano: ([\d.]+)/); return { s, coins: m && +m[1].replace(/\./g, ''), held: m && +m[2].replace(/\./g, '') } }
;(async () => {
  let a = await join('Vesna'); check('REC-01', 'island', await make(a, /Dvorac/)); const ox = Math.round(a.entity.position.x / 512) * 512, oz = Math.round(a.entity.position.z / 512) * 512
  a.chat('/garden'); check('REC-01', 'garden', await until(async () => /Vrt: READY/.test(await cmd('osb inspect Vesna')), 60000, 1000))
  await cmd('osb coins Vesna 100000 test'); await cmd('osb farming-xp Vesna 5000 test'); await cmd('osb stock Vesna OAK_PLANKS 1000 test')
  srv('stop'); a.end(); srv('start'); await sleep(500); a = await join('Vesna') // a clean stop settles the garden job
  let k = 0; const potato = 1, plots = ['A1', 'C1', 'A2', 'C2']
  for (const wait of [0, 150, 700, 2500]) {
    const plot = plots[k++]; await a.shut(); let w = await a.win('/garden menu'); w = await a.press(slotOf(w, new RegExp('Parcela ' + plot))); w = await a.press(slotOf(w, /Otključaj/)); w = await a.press(slotOf(w, /^Potvrdi/), 0, 0, 900)
    w = await a.press(slotOf(w, /Izgradi/)); w = await a.press(potato, 0, 0, 700); if (k === 1) w = await a.press(slotOf(w, /^Potvrdi/), 0, 0, 900)
    const before = await money(); a.press(slotOf(w, /^Potvrdi/), 0, 0, 0); await sleep(wait); const said = /Farma izgrađena/.test(a.chatLog.slice(-1)[0] || ''); srv('kill'); a.end(); await sleep(400)
    for (const round of [1, 2]) {
      srv('start'); await sleep(600); a = await join('Vesna')
      // PLACED is paid and built. It is compared at every start and closed once a check changes nothing, so a second kill keeps it open
      const idle = await until(async () => { const l = await cmd('osb jobs', 500); return /Nema zapisa|PLACED/.test(l) && !/RESERVED/.test(l) }, 60000, 500), m = await money(), active = new RegExp(`Parcela ${plot}: ACTIVE, potato`).test(m.s), empty = !active && m.coins === before.coins
      check('REC-01', `killed ${wait} ms after the payment, start ${round}`, idle && m.held === 0 && (active && m.coins === before.coins - 350 || empty), `finished before kill: ${said}, plot ${active ? 'active' : 'empty'}, coins ${before.coins} -> ${m.coins}, reserved ${m.held}`)
      if (round === 2 && active) { const t = Date.now(), calm = await until(async () => /Aktivni poslovi: 0/.test(await cmd('osb', 500)), 60000, 500); note(`comparison after the crash finished: ${calm}, ${Date.now() - t} ms`); const [px, pz] = [P[plot[0]], P[plot[1]]]; await cmd(`execute in minecraft:${G} run tp Vesna ${ox + px + 50} 103 ${oz + pz + 50}`); await sleep(3000); const c = compare(a, read('farms/potato'), ox + px, 100, oz + pz, [0, 0, 0, 99, 12, 99], (x, y, z, w, b) => b && (b.name === 'potatoes' && /potatoes/.test(w) || b.name === 'farmland' && /farmland/.test(w))); check('REC-01', plot + ' equals the file', c.bad === 0, `${c.bad} of ${c.n} ${c.first.join(' ; ')}`) }
      if (round === 1) { srv('kill'); a.end(); await sleep(400) }
    }
  }
  srv('stop'); a.end(); srv('start'); await sleep(500); a = await join('Vesna'); const end = await until(async () => /Nema zapisa/.test(await cmd('osb jobs', 500)), 90000, 1000), m = await money()
  check('REC-01', 'after a clean stop and start the queue is empty and nothing was paid twice', end && m.held === 0 && m.coins === 100000 - 350 * (m.s.match(/ACTIVE, potato/g) || []).length, `${(m.s.match(/ACTIVE, potato/g) || []).length} farms, coins ${m.coins}`)
  note('server warnings:\n' + logText().split('\n').filter(l => /ERROR|Exception|WARN/.test(l)).slice(0, 10).join('\n')); a.quit(); finish('rec-01')
})().catch(e => { note('CRASH ' + e.stack); finish('rec-01') })
