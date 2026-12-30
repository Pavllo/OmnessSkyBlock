// Stage D: every crop built through the menus, compared block by block, grown and harvested with one click.
// Resources come from admin commands on purpose, the unpaid path is c.js.
const { sleep, check, cmd, until, join, show, slotOf, label, note, finish, make } = require('./lib')
const { read, compare } = require('./schem'); const { Vec3 } = require('vec3')
const G = 'omness_garden', P = { A: -154, B: -50, C: 54, 1: -154, 2: -50, 3: 54 }
const at = p => [P[p[0]], P[p[1]]]
const age = (n, a) => b => b.name === n && +b.getProperties().age === a
const CROPS = { // croatian name, mature root, height of the clicked block, product
  wheat: [/^Pšenica/, age('wheat', 7), 1], potato: [/^Krumpir/, age('potatoes', 7), 1], carrot: [/^Mrkva/, age('carrots', 7), 1], beetroot: [/^Cikla/, age('beetroots', 3), 1],
  melon: [/^Lubenica/, b => b.name === 'melon', 1], pumpkin: [/^Bundeva/, b => b.name === 'pumpkin', 1], sugar_cane: [null, b => b.name === 'sugar_cane', 2], cactus: [null, b => b.name === 'cactus', 2],
  bamboo: [null, b => b.name === 'bamboo', 4], cocoa: [null, age('cocoa', 2), 0], nether_wart: [null, age('nether_wart', 3), 1], red_mushroom: [null, b => b.name === 'red_mushroom', 1], brown_mushroom: [null, b => b.name === 'brown_mushroom', 1],
  sweet_berries: [null, age('sweet_berry_bush', 3), 1], kelp: [null, b => b.name === 'kelp' || b.name === 'kelp_plant', 0], glow_berries: [null, b => /^cave_vines/.test(b.name) && String(b.getProperties().berries) === 'true', 0],
  chorus: [null, b => b.name === 'chorus_flower', 0], sea_pickle: [null, b => b.name === 'sea_pickle' && +b.getProperties().pickles === 4, 0], torchflower: [null, b => b.name === 'torchflower', 1], pitcher_plant: [null, b => b.name === 'pitcher_crop' && +b.getProperties().age === 4, 1]
}
const PLANT = /wheat|potatoes|carrots|beetroots|torchflower|pitcher|melon|pumpkin|sugar_cane|cactus|bamboo|cocoa|wart|mushroom|berry|kelp|cave_vines|chorus|pickle|^air$/
const ROUNDS = [
  { A1: 'potato', C1: 'pumpkin', A2: 'bamboo', C2: 'sugar_cane', B3: 'melon', A3: 'kelp', C3: 'cocoa' },
  { A1: 'beetroot', C1: 'red_mushroom', A2: 'carrot', C2: 'sweet_berries', B3: 'nether_wart', A3: 'cactus', C3: 'torchflower' },
  { A1: 'brown_mushroom', C1: 'pitcher_plant', A2: 'glow_berries', C2: 'chorus', B3: 'sea_pickle' }]
const CARDS = require('fs').readFileSync(__dirname + '/../src/main/resources/farme.yml', 'utf8').split('\ncrops:')[1].match(/^ {2}([a-z_]+):$/gm).map(x => x.trim().slice(0, -1))
const only = process.argv[2] ? process.argv[2].split(',').map(Number) : [0, 1, 2]
;(async () => {
  const names = ['Vesna', 'Branko', 'Ivana', 'Goran'], bots = []
  for (const n of names) bots.push(await join(n))
  const a = bots[0]; check('SCHEM-03', 'island', await make(a, /Dvorac/)); const ox = Math.round(a.entity.position.x / 512) * 512, oz = Math.round(a.entity.position.z / 512) * 512
  for (const b of bots.slice(1)) { await a.say('/is invite ' + b.username); if (a.currentWindow) await a.press(slotOf(a.currentWindow, /^Potvrdi/)); await b.say('/is accept Vesna') }
  for (const b of bots) { b.chat('/garden'); await cmd(`effect give ${b.username} minecraft:resistance infinite 4 true`, 60); await cmd(`effect give ${b.username} minecraft:water_breathing infinite 1 true`, 60) }
  for (const b of bots) { let w = await b.win('/omnitool'); await b.press(4); await b.shut(); await sleep(300); const h = b.inventory.items().find(i => i.name === 'diamond_hoe'); if (h) await b.equip(h, 'hand'); check('TOOL-04', b.username + ' holds an OmniTool', !!h) }
  check('PLAY-02', 'garden complete', await until(async () => /Vrt: READY/.test(await cmd('osb inspect Vesna')), 60000, 1000))
  const mats = [...new Set(require('fs').readFileSync(__dirname + '/../src/main/resources/farme.yml', 'utf8').match(/materials: \{[^}]*\}/g).join(' ').match(/[A-Z_]{3,}/g))]
  await cmd('osb coins Vesna 9000000 test', 100); await cmd('osb farming-xp Vesna 90000 test', 100); for (const m of mats) note(await cmd(`osb stock Vesna ${m} 12000 test`, 100))
  await cmd(`execute in minecraft:${G} run gamerule random_tick_speed 0`)
  const confirm = async w => a.press(slotOf(w, /^Potvrdi/), 0, 0, 700)
  for (const r of only) {
    const plan = Object.entries(ROUNDS[r]); await cmd(`execute in minecraft:${G} run gamerule random_tick_speed 0`); const t0 = Date.now(), asked = {}
    for (const [plot, crop] of plan) {
      await a.shut(); let w = await a.win('/garden menu'); w = await a.press(slotOf(w, new RegExp('Parcela ' + plot)), 0, 0, 400)
      let u = slotOf(w, /Otključaj/); if (u >= 0) { w = await a.press(u, 0, 0, 400); w = await confirm(w) }
      w = await a.press(slotOf(w, /Izgradi|Zamijeni/), 0, 0, 400)
      const s = CARDS.indexOf(crop)
      if (s < 0) { check('SCHEM-03', crop + ' in the menu', false, show(w)); continue }
      w = await a.press(s, 0, 0, 500); if (/Licenca usjeva/.test(show(w))) w = await confirm(w)
      asked[plot] = [crop, a.chatLog.length, Date.now()]; await confirm(w)
    }
    await a.shut()
    for (const [plot, crop] of plan) if (asked[plot]) check('SCHEM-03', `${crop} built on ${plot}`, await a.heard(new RegExp(`Farma izgrađena[\\s\\S]*Parcela: ${plot}`), 90000, asked[plot][1]), `${((Date.now() - t0) / 1000).toFixed(1)} s after the first of ${plan.length} orders`)
    note('mspt: ' + await cmd('mspt'))
    let left = plan.length; const grow = async () => { if (--left === 0) await cmd(`execute in minecraft:${G} run gamerule random_tick_speed 400`) }
    const first = plan.slice(), second = plan.slice()
    const run = async (b, work, phase) => {
      for (;;) {
        const job = work.shift(); if (!job) return; const [plot, crop] = job, [px, pz] = at(plot), T = read('farms/' + crop), Y = 100
        await cmd(`execute in minecraft:${G} run tp ${b.username} ${ox + px + 50} 114 ${oz + pz + 50}`, 80); await cmd(`effect give ${b.username} minecraft:levitation 1 0 true`, 50); await b.waitForChunksToLoad().catch(() => {}); await sleep(1800)
        const box = [0, 0, 0, 99, 12, 99]; let c; if (phase === 1) { const managed = ['red_mushroom', 'brown_mushroom', 'glow_berries', 'chorus', 'sea_pickle'].includes(crop) // these ripen by the plugin's own timer already now
          c = compare(b, T, ox + px, Y, oz + pz, box, (x, y, z, w, q) => managed && q && y > 0 && PLANT.test(q.name) && PLANT.test(w.replace('minecraft:', '').replace(/\[.*/, '')))
        check('SCHEM-03', `${crop}: world equals the file`, c.bad === 0, `${c.n} blocks, ${c.bad} different ${c.first.join(' ; ')}`)
        await grow(); continue }
        const [, ripe, cy] = CROPS[crop], find = () => { const l = []; for (let y = cy || 0; y <= (cy || 12); y++) for (let z = 0; z < 100; z++) for (let x = 0; x < 100; x++) { const q = b.blockAt(new Vec3(ox + px + x, Y + y, oz + pz + z), false); if (q && ripe(q)) l.push(new Vec3(x, y, z)) } return l }
        await until(() => find().length > 60, 75000, 1000)
        const l = find(); if (!l.length) { check('SCHEM-03', crop + ': grows', false, 'nothing ripe'); continue }
        check('SCHEM-03', `${crop}: grows`, true, l.length + ' ripe'); let ok = false, seen = '', p
        for (let k = 0; k < 4 && !ok; k++) {
          p = l[Math.floor(l.length * (0.3 + k * 0.13))]; const W = new Vec3(ox + px + p.x, Y + p.y, oz + pz + p.z)
          await cmd(`execute in minecraft:${G} run tp ${b.username} ${W.x + 0.5} ${W.y + 1} ${W.z + 0.5}`, 60); await sleep(250); const n = b.bar.length
          b._client.write('block_dig', { status: 0, location: W, face: 1, sequence: 5000 + k }); await sleep(1500)
          seen = b.bar.slice(n).join(' / '); ok = /Ubrano \+\d+/.test(seen) && !(b.blockAt(W, false) && ripe(b.blockAt(W, false)) && !['chorus', 'kelp'].includes(crop))
        }
        check('TOOL-01', `${crop}: one left click with the OmniTool harvests and replants`, ok, `${p} ${seen}`)
        await cmd(`execute in minecraft:${G} run tp ${b.username} ${ox + px + 50} 114 ${oz + pz + 50}`, 80); await sleep(700)
        c = compare(b, T, ox + px, Y, oz + pz, box, (x, y, z, w, q) => q && PLANT.test(q.name) && y > 0 && PLANT.test(w.replace('minecraft:', '').replace(/\[.*/, '')) || (q && crop === 'kelp' && /kelp|water/.test(q.name) && /kelp|water/.test(w)) || (q && crop === 'sea_pickle' && /pickle/.test(q.name) && /pickle|water/.test(w)))
        check('SCHEM-03', `${crop}: soil, water and supports unchanged after growth`, c.bad === 0, `${c.bad} different ${c.first.join(' ; ')}`)
      }
    }
    // the comparison runs without growth, afterwards the world grows fast
    await Promise.all(bots.map(b => run(b, first, 1))); await Promise.all(bots.map(b => run(b, second, 2)))
  }
  const items = await cmd(`execute in minecraft:${G} if entity @e[type=item]`); check('TOOL-01', 'no dropped items in the garden', /failed/i.test(items), items)
  note('--- chat\n' + a.chatLog.join('\n')); for (const b of bots) b.quit(); finish('stage-d' + (process.argv[2] ? '-' + process.argv[2] : ''))
})().catch(e => { note('CRASH ' + e.stack); finish('stage-d') })
