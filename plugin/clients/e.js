// TER-02, TER-03, TER-05, NPC-01 after a restart, MSG-02. Needs a fresh server, e.js writes its own probe template first.
const { execSync } = require('child_process'), fs = require('fs'), zlib = require('zlib'), nbt = require('prismarine-nbt'), { Vec3 } = require('vec3')
const { sleep, check, cmd, until, join, show, slotOf, note, finish, make, RUN } = require('./lib'); const { read, compare } = require('./schem')
const srv = a => execSync(`python3 ${__dirname}/server.py ${a}`, { env: process.env }).toString().trim()
const CFG = RUN + '/plugins/OmnessSkyBlock/', edit = f => fs.writeFileSync(CFG + 'config.yml', f(fs.readFileSync(CFG + 'config.yml', 'utf8'))), G = 'omness_garden', I = 'omness_islands'
const PROBE = CFG + 'schematics/islands/ice.schem'
function probe () { // the ice island with six marks: different corners and stairs that look north
  const p = nbt.parseUncompressed(zlib.gunzipSync(fs.readFileSync(__dirname + '/../build/resources/main/schematics/islands/ice.schem')))
  const r = p.value.Schematic ? p.value.Schematic.value : p.value, [W, H, L] = ['Width', 'Height', 'Length'].map(k => r[k].value), pal = r.Blocks.value.Palette.value, d = r.Blocks.value.Data.value
  if (Object.keys(pal).length > 120) throw new Error('palette too large'); const y = H - 1, at = (x, z) => (y * L + z) * W + x
  const marks = [[0, 0, 'minecraft:gold_block'], [W - 1, 0, 'minecraft:diamond_block'], [0, L - 1, 'minecraft:emerald_block'], [W - 1, L - 1, 'minecraft:lapis_block'], [3, 1, 'minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]'], [5, 2, 'minecraft:oak_stairs[facing=west,half=top,shape=straight,waterlogged=false]']]
  for (const [x, z, s] of marks) { pal[s] = { type: 'int', value: Object.keys(pal).length }; d[at(x, z)] = pal[s].value }
  if (r.Blocks.value.Palette.value !== pal) throw new Error('copy'); fs.mkdirSync(CFG + 'schematics/islands', { recursive: true }); fs.writeFileSync(PROBE, zlib.gzipSync(nbt.writeUncompressed(p))); return `${W} x ${H} x ${L}, offset ${r.Offset.value}`
}
// distance limits a selector to one world, without it every world is searched
const entities = async w => { const o = []; for (const t of ['falling_block', 'item']) o.push(t + ' ' + ((await cmd(`execute in minecraft:${w} if entity @e[type=${t},x=0,y=0,z=0,distance=0..]`)).match(/Count: (\d+)/i) || [0, 0])[1]); return o.join(', ') }
;(async () => {
  note('probe ' + probe()); edit(t => t.replace(/global-max-blocks-per-tick: \d+/, 'global-max-blocks-per-tick: 40')); note(await cmd('osb reload', 1500)); for (const w of [I, G]) await cmd(`execute in minecraft:${w} run gamerule random_tick_speed 0`) // no growth and no grass dying under solid blocks, so blocks can be compared
  const kinds = [[/Dvorac/, 'default'], [/Pješčana/, 'sand'], [/Ledeni/, 'ice'], [/^Bedrock/, 'bedrock'], [/^Nether/, 'nether'], [/Ledeni/, 'ice'], [/Pješčana/, 'sand']], b = []
  for (let i = 0; i < kinds.length; i++) { b.push(await join('T' + i)); if (!await make(b[i], kinds[i][0])) check('TER-02', 'island ' + i, false) }
  const files = kinds.map(k => read('islands/' + k[1], k[1] === 'ice' ? PROBE : undefined)), look = async when => {
    for (let i = 0; i < b.length; i++) {
      await until(() => [-24, 24].every(x => [-24, 24].every(z => b[i].blockAt(b[i].entity.position.offset(x, 0, z), false))), 15000)
      const p = b[i].entity.position, ox = Math.round(p.x / 512) * 512, oz = Math.round(p.z / 512) * 512, t = files[i], c = compare(b[i], t, ox, 19, oz, [-24, t.off[1], -24, 24, t.off[1] + t.H - 1, 24])
      check(kinds[i][1] === 'ice' ? 'TER-02' : kinds[i][1] === 'sand' ? 'TER-03' : 'SCHEM-02', `${kinds[i][1]} at ${ox},${oz} equals the file ${when}`, c.bad === 0, `${c.bad} of ${c.n} ${c.first.join(' ; ')}`)
    }
    const e = await entities(I); check('TER-03', 'no falling blocks or dropped items ' + when, e === 'falling_block 0, item 0', e)
  }
  await look('built 40 blocks per tick'); for (const x of b) x.quit(); await sleep(500); srv('stop'); edit(t => t.replace(/global-max-blocks-per-tick: \d+/, 'global-max-blocks-per-tick: 1000')); srv('start')
  for (let i = 0; i < b.length; i++) b[i] = await join('T' + i); await sleep(2500); await look('after a restart'); for (const x of b.slice(1)) x.quit()
  // TER-05
  let a = b[0]; await cmd(`execute in minecraft:${G} run gamerule random_tick_speed 0`); a.chat('/garden'); await until(() => Math.abs(a.entity.position.y - 101) < 0.6, 60000); await sleep(1500)
  const building = !/Vrt: READY/.test(await cmd('osb inspect T0')); const cells = a.findBlocks({ matching: x => x.name === 'wheat' && x.metadata === 7, maxDistance: 110, count: 400 }).slice(0, 12); let k = 0
  for (const c of cells) { await cmd(`execute in minecraft:${G} run tp T0 ${c.x + 0.5} 101 ${c.z + 1.5}`, 60); await sleep(150); a._client.write('block_dig', { status: 0, location: c, face: 1, sequence: ++k }); await sleep(150) }
  const young = () => cells.filter(c => { const q = a.blockAt(c, false); return q && q.name === 'wheat' && q.metadata < 7 }).length; await sleep(500)
  check('TER-05', 'wheat picked while the rest of the garden was building', building && cells.length === 12 && young() === 12, `building ${building}, young ${young()} of ${cells.length}`)
  check('TER-05', 'garden finished', await until(async () => /Vrt: READY/.test(await cmd('osb inspect T0')), 120000, 1000)); check('TER-05', 'later parts did not restore the ripe start', young() === 12, young())
  a.quit(); srv('stop'); srv('start'); a = await join('T0'); a.chat('/garden'); await sleep(2500); await cmd(`execute in minecraft:${G} run tp T0 ${cells[0].x + 0.5} 101 ${cells[0].z + 1.5}`); await sleep(1500); check('TER-05', 'same after a restart', young() === 12, young())
  // TER-03, the kelp pool a few blocks at a time
  await cmd('osb coins T0 100000 test'); await cmd('osb farming-xp T0 90000 test'); for (const m of new Set(fs.readFileSync(CFG + 'farme.yml', 'utf8').match(/materials: \{[^}]*\}/g).join(' ').match(/[A-Z_]{3,}/g))) await cmd(`osb stock T0 ${m} 5000 test`, 60)
  edit(t => t.replace(/global-max-blocks-per-tick: \d+/, 'global-max-blocks-per-tick: 200')); await cmd('osb reload', 1500)
  { let w = await a.win('/garden menu'); w = await a.press(slotOf(w, /Parcela B3/)); w = await a.press(slotOf(w, /Otključaj/)); w = await a.press(slotOf(w, /^Potvrdi/), 0, 0, 900); w = await a.press(slotOf(w, /Izgradi/))
    const s = fs.readFileSync(CFG + 'farme.yml', 'utf8').split('\ncrops:')[1].match(/^ {2}([a-z_]+):$/gm).map(x => x.trim().slice(0, -1)).indexOf('kelp'); w = await a.press(s); if (/Licenca usjeva/.test(show(w))) w = await a.press(slotOf(w, /^Potvrdi/), 0, 0, 900); const n = a.chatLog.length, t = Date.now(); await a.press(slotOf(w, /^Potvrdi/), 0, 0, 0); check('TER-03', 'kelp built 200 blocks per tick', await a.heard(/Farma izgrađena/, 120000, n), Date.now() - t + ' ms'); await a.shut() }
  const gx = Math.round(a.entity.position.x / 512) * 512, gz = Math.round(a.entity.position.z / 512) * 512, pool = async when => {
    await cmd('effect give T0 minecraft:levitation infinite 0 true'); await cmd(`execute in minecraft:${G} run tp T0 ${gx + 4} 114 ${gz + 104}`); await until(() => [0, 99].every(x => [0, 99].every(z => a.blockAt(new Vec3(gx - 50 + x, 100, gz + 54 + z), false))), 15000); await sleep(1000)
    const c = compare(a, read('farms/kelp'), gx - 50, 100, gz + 54, [-1, 0, -1, 100, 12, 100], (x, y, z, w, q) => (x < 0 || z < 0 || x > 99 || z > 99) ? q && q.name !== 'water' : /kelp|water/.test(w) && q && /kelp/.test(q.name)); /* kelp may grow into the water above it */ const e = await entities(G)
    check('TER-03', 'kelp pool, glass and water equal the file ' + when, c.bad === 0, `${c.bad} of ${c.n} ${c.first.join(' ; ')}`); check('TER-03', 'nothing fell or was dropped in the garden ' + when, e === 'falling_block 0, item 0', e) }
  await pool('after building'); a.quit(); srv('stop'); srv('start'); a = await join('T0'); a.chat('/garden'); await sleep(2500); await pool('after a restart'); await cmd('effect clear T0')
  // NPC-01
  const npc = async () => (await cmd(`execute in minecraft:${G} if entity @e[type=villager,x=0,y=0,z=0,distance=0..]`)).match(/Count: (\d+)/i)?.[1]; const x0 = Math.round(a.entity.position.x / 512) * 512, z0 = Math.round(a.entity.position.z / 512) * 512
  await cmd(`execute in minecraft:${G} run tp T0 ${x0 + 0.5} 101 ${z0 + 24.5}`); await sleep(1500); check('NPC-01', 'four gardeners after a restart', await npc() === '4', await npc())
  a.chat('/is home'); await sleep(12000); a.chat('/garden'); await sleep(2500); check('NPC-01', 'four gardeners after the chunks were left and loaded again', await npc() === '4', await npc())
  // MSG-02
  const money = async () => +(await cmd('osb inspect T0', 500)).match(/Novčići: ([\d.]+)/)[1].replace(/\./g, ''), num = s => +s.replace(/\./g, ''), last = async (n, f) => { await until(() => a.chatLog.length > n, 4000); await f; return a.chatLog.slice(n).join('\n') }
  await cmd('osb stock T0 WHEAT 100 test'); let was = await money(), n = a.chatLog.length, w = await a.win('/is stock'); w = await a.press(slotOf(w, /^Pšenica/)); w = await a.press(slotOf(w, /^Prodaj 64/)); note(show(w)); await a.press(slotOf(w, /^Potvrdi/), 0, 0, 900)
  let t = await last(n), got = num((t.match(/\+([\d.]+) novčić/) || [0, '-1'])[1]), now = await money(); check('MSG-02', 'sale message equals the change of the balance', got > 0 && now - was === got && /−64 pšenic/.test(t), `${was} -> ${now} :: ${t}`)
  await cmd(`osb coins T0 -${now - 200} test`); now = await money(); check('MSG-02', 'account prepared for a refusal', now === 200, now)
  n = a.chatLog.length; w = await a.win('/is upgrades'); w = await a.press(slotOf(w, /^Površina/)); await a.press(slotOf(w, /^Potvrdi/), 0, 0, 900); t = await last(n); const miss = num((t.match(/Nedostaje ([\d.]+)/) || [0, '-1'])[1]); check('MSG-02', 'refused purchase names the missing amount and takes nothing', miss === 1000 - now && await money() === now, t)
  await cmd('osb coins T0 2000 test'); was = await money(); n = a.chatLog.length; w = await a.win('/is upgrades'); w = await a.press(slotOf(w, /^Površina/)); await a.press(slotOf(w, /^Potvrdi/), 0, 0, 900); t = await last(n); now = await money(); check('MSG-02', 'upgrade message equals the change of the balance', was - now === num((t.match(/−([\d.]+) novčić/) || [0, '-1'])[1]), `${was} -> ${now} :: ${t}`)
  await a.shut(); w = await a.win('/is bank'); w = await a.press(slotOf(w, /^Povijest/)); const h = show(w); note(h); check('MSG-02', 'the ledger shows the same amounts', h.includes('+' + got + ' novčić') && /−1\.000 novčić/.test(h))
  a.quit(); finish('stage-e-terrain')
})().catch(e => { note('CRASH ' + e.stack); finish('stage-e-terrain') })
