// Stage C: the documented path from the first harvest to the first built farm, without any admin resources.
const { sleep, check, cmd, until, join, show, slotOf, label, pos, block, note, finish, make } = require('./lib')
const { Vec3 } = require('vec3')
const G = 'omness_garden', T0 = Date.now(), sec = () => ((Date.now() - T0) / 1000).toFixed(1) + ' s'
const money = s => { const m = s.match(/Novčići: ([\d.]+)\s+\| Rezervirano: ([\d.]+)\s+\| Ukupno XP: ([\d.]+)\s+\| Dostupno XP: ([\d.]+)/); return m ? m.slice(1).map(x => +x.replace(/\./g, '')).join('/') : s }
const state = async () => money(await cmd('osb inspect Vesna'))
;(async () => {
  const [a, b, c] = await Promise.all(['Vesna', 'Branko', 'Stranac'].map(join))
  check('PLAY-03', 'island', await make(a, /Dvorac/)); const o = a.entity.position.floored(), ox = Math.round(o.x / 512) * 512, oz = Math.round(o.z / 512) * 512
  const chest = await until(() => a.findBlock({ matching: q => q.name === 'chest', maxDistance: 32 }))
  await cmd(`execute in minecraft:omness_islands run tp Vesna ${chest.position.x + 0.5} ${chest.position.y + 1} ${chest.position.z + 0.5}`); await sleep(300)
  let w = await a.openContainer(chest); await w.withdraw(a.registry.itemsByName.oak_log.id, null, 4); w.close(); await sleep(300)
  for (let q = 0; q < 4; q++) { await a.craft(a.recipesFor(a.registry.itemsByName.oak_planks.id)[0], 1); await sleep(250) }
  check('PLAY-03', 'planks crafted from the starter chest', a.inventory.items().some(i => i.name === 'oak_planks' && i.count === 16), a.inventory.items().map(i => i.name + i.count).join(' '))
  await a.say('/is invite Branko'); if (a.currentWindow) await a.press(slotOf(a.currentWindow, /^Potvrdi/)); await b.say('/is accept Vesna')
  const t = Date.now(); a.chat('/garden'); b.chat('/garden')
  check('PLAY-02', 'garden opens', await until(async () => a.game.dimension && Math.abs(a.entity.position.y - 101) < 0.6 && a.blockAt(a.entity.position.offset(0, -1, 0)), 60000), `${Date.now() - t} ms ${a.entity.position}`)
  await sleep(1500); const pb = await pos('Branko'), pa = await pos('Vesna'); check('PLAY-02', 'both arrive on B2', pa && pb && Math.abs(pa[0] - ox) < 50 && Math.abs(pb[2] - oz) < 50, `${pa} / ${pb}`)
  check('PLAY-02', 'nothing charged', await state() === '0/0/0/0', await state())
  const cnt = async () => (await cmd(`execute in minecraft:${G} if entity @e[type=villager,x=${ox - 40},y=90,z=${oz - 40},dx=80,dy=40,dz=80]`)).match(/count: (\d+)/i)?.[1]
  check('NPC-01', 'exactly four gardeners', await cnt() === '4', await cnt())
  // walk from the square to B1 with the keys only
  a.setControlState('sprint', true); const go = async (x, z, ms = 15000) => { const e = Date.now() + ms; while (Date.now() < e) { const p = a.entity.position; if (Math.hypot(p.x - x, p.z - z) < 0.6) break; await a.lookAt(new Vec3(x, p.y + 1.6, z), true); a.setControlState('forward', true); a.setControlState('jump', a.entity.onGround && a.blockAt(p.offset(Math.sign(x - p.x) * 0.8, 0.1, Math.sign(z - p.z) * 0.8))?.boundingBox === 'block'); await sleep(50) } a.clearControlStates(); await sleep(150) }
  await go(ox + 12.5, oz + 14.5); await go(ox + 13.5, oz - 14); await go(ox + 0.5, oz - 14); await go(ox + 0.5, oz - 34); await go(ox + 0.5, oz - 55.5, 20000)
  check('PLAY-02', 'B1 can be reached on foot', a.entity.position.z < oz - 50, a.entity.position)
  // hand harvest
  const wheat = (n, d = 40) => a.findBlocks({ matching: q => q.name === 'wheat' && q._properties?.age === 7 || q.name === 'wheat' && q.metadata === 7, maxDistance: d, count: n })
  const near = async p => { await cmd(`execute in minecraft:${G} run tp Vesna ${p.x + 0.5} 101 ${p.z + 1.5}`, 250) }
  let list = wheat(400, 60).filter(p => p.y === 101).sort((p, q) => q.z - p.z || p.x - q.x); check('GARDEN-01', 'ripe starter wheat', list.length > 100, list.length)
  await near(list[0]); await sleep(300); a._client.write('block_dig', { status: 0, location: list[0], face: 1, sequence: 900 }); await sleep(1300)
  check('PLAY-02', 'one hand harvest replants the cell', await block(G, list[0].x, 101, list[0].z, 'wheat[age=0]'), a.bar.slice(-1))
  // stranger cannot enter or harvest
  c.chat('/garden'); check('PLAY-02', 'stranger has no way in', await c.heard(/Još nemaš otok/, 3000))
  // OmniTool
  w = await a.win('/omnitool'); note(show(w)); await a.press(4); await sleep(500); const hoe = a.inventory.items().find(i => i.name === 'diamond_hoe'); check('TOOL-04', 'tool issued', hoe, hoe && label(hoe).join(' | ')); await a.equip(hoe, 'hand')
  let k = 0; 
  const swing = async p => { a._client.write('block_dig', { status: 0, location: p, face: 1, sequence: ++k }); await sleep(110) }
  for (const p of list.slice(1, 32)) { if (a.entity.position.distanceTo(p) > 3.5) { await near(p); await sleep(60) } await swing(p) }
  await sleep(1600); const stock = async () => { await a.shut(); const v = await a.win('/is stock'); const l = v.slots.slice(0, 54).filter(Boolean).map(x => label(x).join(' ')).filter(x => /Dostupno/.test(x)).join(' ; '); await a.shut(); return l }
  let s = await stock(); check('XP-01', '32 harvests are in the stock', /Pšenica.*Dostupno: 32\//.test(s), s)
  const v = (await cmd(`execute in minecraft:${G} run data get entity @e[type=villager,limit=1,x=${ox - 14},y=101,z=${oz + 8},distance=..3] CustomName`)); note(v)
  // Mara
  await cmd(`execute in minecraft:${G} run tp Vesna ${ox - 12.5} 101 ${oz + 8.5}`); await sleep(500)
  const mara = a.nearestEntity(e => e.name === 'villager'); const old = a.currentWindow; a.activateEntity(mara); await until(() => a.currentWindow !== old && a.currentWindow, 4000); await sleep(500); w = a.currentWindow; note(show(w)); check('NPC-01', 'Mara opens the orders', w && slotOf(w, /Kruh za dvor/) >= 0)
  w = await a.press(slotOf(w, /Kruh za dvor/)); note(show(w)); let n = a.chatLog.length; await a.press(slotOf(w, /^Potvrdi/), 0, 0, 1000); note(a.chatLog.slice(n).join('\n'))
  check('XP-01', '32 wheat -> 500 coins, 100 total and 100 free XP', await state() === '500/0/100/100', await state())
  // deposit planks
  w = await a.win('/is stock'); w = await a.press(slotOf(w, /Predaj predmete/)); note(show(w)); w = await a.press(slotOf(w, /daska|daske|dasaka/i)); note(show(w)); if (w) { const q = slotOf(w, /Predaj sve/); if (q >= 0) await a.press(q, 0, 0, 900) }
  s = await stock(); check('PLAY-03', '16 planks stored', /hrastova daska.*Dostupno: 16\//i.test(s), s)
  // unlock B3, licence and build
  w = await a.win('/garden menu'); note(show(w)); const hub = w.slots[22]; const before = a.currentWindow; w = await a.press(slotOf(w, /Parcela B3/)); note(show(w)); w = await a.press(slotOf(w, /Otključaj/)); note(show(w)); await a.press(slotOf(w, /^Potvrdi/), 0, 0, 1000)
  check('XP-01', 'B3 costs 60 XP', await state() === '500/0/100/40', await state())
  w = a.currentWindow; note(show(w)); w = await a.press(slotOf(w, /Izgradi/)); note(show(w).split('\n').slice(0, 5).join('\n')); w = await a.press(slotOf(w, /Krumpir/)); note(show(w)); w = await a.press(slotOf(w, /^Potvrdi/), 0, 0, 1000); note(show(w)); check('XP-01', 'licence costs 40 XP', await state() === '500/0/100/0', await state())
  n = a.chatLog.length; const bt = Date.now(), y = slotOf(w, /^Potvrdi/); a.press(y, 0, 0, 0); a.press(y, 0, 0, 0)
  check('PLAY-03', 'farm finished', await a.heard(/Farma izgrađena/, 60000, n), `${Date.now() - bt} ms :: ` + a.chatLog.slice(n).join(' / ')); await sleep(500)
  check('XP-01', '150 coins, 100 total, 0 free', await state() === '150/0/100/0', await state()); const ins = await cmd('osb inspect Vesna'); check('GUI-02', 'double click built one farm', (ins.match(/ACTIVE/g) || []).length === 2, ins)
  const x0 = ox - 50, z0 = oz + 54; await cmd(`execute in minecraft:${G} run forceload add ${x0} ${z0} ${x0 + 99} ${z0 + 99}`); await sleep(1500)
  check('PLAY-03', 'potato and water in the plot', await block(G, x0, 101, z0, 'potatoes[age=0]') && await block(G, x0 + 4, 100, z0, 'water') && await block(G, x0 + 99, 101, z0 + 99, 'potatoes'))
  // 64th tool harvest
  await cmd(`execute in minecraft:${G} run tp Vesna ${ox + 0.5} 101 ${oz - 55.5}`); await sleep(1200); list = wheat(400, 60).filter(p => p.y === 101).sort((p, q) => q.z - p.z || p.x - q.x)
  for (const p of list.slice(0, 32)) { if (a.entity.position.distanceTo(p) > 3.5) { await near(p); await sleep(60) } await swing(p) } await sleep(1700)
  check('XP-01', '64th harvest adds 4 XP', await state() === '150/0/104/4', await state() + ' ' + a.bar.slice(-3).join(' / '))
  // protection
  await a.equip(a.inventory.items().find(i => i.name === 'diamond_hoe'), 'hand'); await swing(new Vec3(list[40].x, 100, list[40].z)); await a.unequip('hand'); await sleep(200)
  await near(list[40]); await Promise.race([a.dig(a.blockAt(new Vec3(list[40].x, 100, list[40].z)), true).catch(() => {}), sleep(2500)]); check('GARDEN-03', 'soil cannot be broken', await block(G, list[40].x, 100, list[40].z, 'farmland'))
  check('PLAY-02', 'whole garden finished', await until(async () => /Vrt: READY/.test(await cmd('osb inspect Vesna')), 40000, 1000), sec())
  note('--- chat\n' + a.chatLog.join('\n') + '\n--- action bar\n' + a.bar.join('\n'))
  for (const q of [a, b, c]) q.quit(); finish('stage-c')
})().catch(e => { note('CRASH ' + e.stack); finish('stage-c') })
