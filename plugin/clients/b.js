const { sleep, check, cmd, until, join, show, slotOf, label, pos, block, note, finish, make } = require('./lib')
const { Vec3 } = require('vec3')
;(async () => {
  const [a, b, c, i, d, e] = await Promise.all(['Ana', 'Bruno', 'Cvita', 'Iva', 'Dino', 'Ema'].map(join))
  const made = await Promise.all([make(a, /Dvorac/), make(c, /Pješčana/), make(i, /Ledeni/), make(d, /^Bedrock/), make(e, /^Nether/)])
  await sleep(1500)
  for (const [k, n] of [[c, 'Cvita'], [i, 'Iva'], [d, 'Dino'], [e, 'Ema']]) {
    const p = await pos(n), o = k.entity.position.floored()
    let bed = 0, solid = 0, water = 0
    for (let x = -34; x <= 34; x++) for (let z = -34; z <= 34; z++) for (let y = 0; y < 70; y++) { const q = k.blockAt(new Vec3(o.x + x, y, o.z + z)); if (q && q.type) { solid++; if (q.name === 'bedrock') bed++; if (q.name === 'water') water++ } }
    check('SCHEM-02', n + ' arrives at Y=20 on a separate place without bedrock', p && p[1] === 20 && !bed && solid > 1000, `${p} ${solid} blocks ${water} water`)
  }
  check('SCHEM-02', 'all five islands were created', made.every(Boolean), made)
  // chest
  const chest = c.findBlock({ matching: q => q.name === 'chest', maxDistance: 32 })
  if (chest) { await cmd(`execute in minecraft:omness_islands run tp Cvita ${chest.position.x + 0.5} ${chest.position.y + 1} ${chest.position.z + 0.5}`); const w = await c.openContainer(chest).catch(x => note('chest ' + x)); if (w) { const l = w.containerItems().map(x => x.name + ' ' + x.count); check('SCHEM-02', 'starter chest', l.join() === 'lava_bucket 1,water_bucket 1,water_bucket 1,oak_sapling 2,dirt 8,oak_log 4,bread 8,torch 8,wooden_pickaxe 1', l.join(', ')); w.close() } }
  // team
  let n = b.chatLog.length
  await a.say('/is invite Bruno')
  let w = a.currentWindow; if (w) { note(show(w)); await a.press(slotOf(w, /^Potvrdi/)) }
  check('PLAY-01', 'invitation arrives', await b.heard(/Pozivnica u tim/, 4000, n), b.chatLog.slice(n).join(' / '))
  b.chat('/is accept Ana'); check('PLAY-01', 'member joined', await a.heard(/Bruno je sada u timu/, 5000))
  await b.say('/is home'); await sleep(800)
  check('PLAY-01', 'member is on the team island', Math.abs((await pos('Bruno'))[1] - 20) < 1, await pos('Bruno'))
  const nb = b.chatLog.length, nc = c.chatLog.length
  await a.say('/tc Tajna 123'); await sleep(500)
  check('PLAY-01', 'member reads team chat', b.chatLog.slice(nb).some(l => l.includes('Tajna 123')), b.chatLog.slice(nb).join(' / '))
  check('PLAY-01', 'stranger does not', !c.chatLog.slice(nc).some(l => l.includes('Tajna')))
  // visitor
  n = c.chatLog.length; await c.say('/is visit Ana'); check('PLAY-01', 'locked island refuses a visitor', c.chatLog.slice(n).some(l => /zatvoren/.test(l)), c.chatLog.slice(n).join(' / '))
  await a.say('/is unlock'); await c.say('/is visit Ana'); await sleep(1200)
  const cp = await pos('Cvita'); check('PLAY-01', 'open island can be visited', cp && Math.abs(cp[0]) < 40, cp)
    // Ana builds, Cvita may not
  await cmd('give Ana cobblestone 64'); await cmd('give Cvita cobblestone 64'); await cmd('execute in minecraft:omness_islands run tp Ana 5.5 20 4.5'); await cmd('execute in minecraft:omness_islands run tp Cvita 3.5 20 3.5'); await sleep(800)
  const place = async (k, at, face) => { try { await k.equip(k.registry.itemsByName.cobblestone.id, 'hand'); await k.placeBlock(k.blockAt(at), face) } catch (x) {} await sleep(400) }
  const dig = async (k, at) => { try { const q = k.blockAt(at); await Promise.race([k.dig(q, true), sleep(5000)]) } catch (x) {} await sleep(400) }
  await place(a, new Vec3(6, 19, 4), new Vec3(0, 1, 0)); check('PLAY-01', 'owner builds', await block('omness_islands', 6, 20, 4, 'cobblestone'))
  await place(c, new Vec3(4, 19, 5), new Vec3(0, 1, 0)); check('PLAY-01', 'visitor cannot build', await block('omness_islands', 4, 20, 5, 'air'), c.bar.slice(-1))
  await dig(c, new Vec3(6, 20, 4)); check('PLAY-01', 'visitor cannot break', await block('omness_islands', 6, 20, 4, 'cobblestone'))
  // border: radius 32 => x up to 32 belongs, 33 does not
  await cmd('execute in minecraft:omness_islands run fill 30 19 0 33 19 0 minecraft:stone'); await cmd('execute in minecraft:omness_islands run tp Ana 31.5 20 0.5'); await sleep(900)
  await place(a, new Vec3(32, 19, 0), new Vec3(0, 1, 0)); check('PLAY-04', 'last block inside the border is allowed', await block('omness_islands', 32, 20, 0, 'cobblestone'))
  await place(a, new Vec3(33, 19, 0), new Vec3(0, 1, 0)); check('PLAY-04', 'one block outside is refused', await block('omness_islands', 33, 20, 0, 'air'))
  // piston, water and TNT across the border
  await cmd('execute in minecraft:omness_islands run setblock 32 21 5 minecraft:piston[facing=east]'); await cmd('execute in minecraft:omness_islands run setblock 32 21 6 minecraft:redstone_block'); await sleep(500)
  check('PLAY-05', 'piston does not reach over the border', await block('omness_islands', 32, 21, 5, 'piston[extended=false]') && await block('omness_islands', 33, 21, 5, 'air'))
  await cmd('execute in minecraft:omness_islands run setblock 32 25 10 minecraft:water'); await cmd('execute in minecraft:omness_islands run setblock 32 24 10 minecraft:glass'); await sleep(2500)
  check('PLAY-05', 'water stays inside', await block('omness_islands', 33, 25, 10, 'air') && await block('omness_islands', 31, 25, 10, 'water'))
  await cmd('execute in minecraft:omness_islands run setblock 31 30 -8 minecraft:stone'); await cmd('execute in minecraft:omness_islands run setblock 34 30 -8 minecraft:stone'); await cmd('execute in minecraft:omness_islands run summon tnt 32.5 30 -7.5 {fuse:5,NoGravity:1b}'); await sleep(1200)
  check('PLAY-05', 'explosion only touches its own island', await block('omness_islands', 34, 30, -8, 'stone') && await block('omness_islands', 31, 30, -8, 'air'))
  await cmd('execute in minecraft:omness_islands run setblock 32 30 15 minecraft:hopper[facing=east]{Items:[{Slot:0b,id:"minecraft:stone",count:5}]}'); await cmd('execute in minecraft:omness_islands run setblock 33 30 15 minecraft:chest'); await sleep(2000)
  const h = await cmd('execute in minecraft:omness_islands run data get block 33 30 15 Items'); check('PLAY-05', 'hopper does not feed over the border', !/stone/.test(h), h)
  // generator through real flowing water and lava
  await cmd('execute in minecraft:omness_islands run fill 3 19 4 6 19 4 minecraft:air'); await cmd('execute in minecraft:omness_islands run fill 3 18 3 6 18 5 minecraft:stone'); await cmd('execute in minecraft:omness_islands run setblock 6 20 4 air')
  await cmd('execute in minecraft:omness_islands run setblock 4 18 4 air'); await cmd('execute in minecraft:omness_islands run setblock 4 17 4 stone')
  await cmd('execute in minecraft:omness_islands run setblock 3 19 4 water'); await sleep(1500); await cmd('execute in minecraft:omness_islands run setblock 6 19 4 lava'); await sleep(2500)
  check('PLAY-04', 'cobblestone forms on the third block', await block('omness_islands', 5, 19, 4, 'cobblestone'))
  await cmd('give Ana diamond_pickaxe'); await cmd('execute in minecraft:omness_islands run tp Ana 5.5 20 5.5'); await sleep(600)
  await a.equip(a.registry.itemsByName.diamond_pickaxe.id, 'hand')
  for (let k = 0; k < 4; k++) { await dig(a, new Vec3(5, 19, 4)); await sleep(1500) }
  w = await a.win('/is missions'); note(show(w)); w = await a.press(slotOf(w, /Otok/)); note(show(w))
  const f = w && w.slots.filter(Boolean).map(x => (label(x) || []).join(' ')).find(t => /Temelji/.test(t)); check('PLAY-04', 'generated stone counts for the mission', /[1-9]\/64/.test(f || ''), f)
  // spawner limit
  await a.shut()
  await cmd('give Ana spawner 3', 700); await cmd('execute in minecraft:omness_islands run tp Ana 10.5 40 10.5'); await cmd('execute in minecraft:omness_islands run fill 8 39 8 14 39 14 glass'); await cmd('execute in minecraft:omness_islands run tp Ana 10.5 40 10.5'); await sleep(700)
  await a.equip(a.registry.itemsByName.spawner.id, 'hand')
  for (const x of [8, 9, 12]) { try { await a.placeBlock(a.blockAt(new Vec3(x, 39, 12)), new Vec3(0, 1, 0)) } catch (q) {} await sleep(500) }
  check('PLAY-04', 'third spawner is refused at the limit of 2', await block('omness_islands', 9, 40, 12, 'spawner') && await block('omness_islands', 12, 40, 12, 'air'), a.chatLog.slice(-1))
  // upgrade through the menu, double click pays once
  note(await cmd('osb coins Ana 5000 proba')); w = await a.win('/is upgrades'); note(show(w))
  w = await a.press(slotOf(w, /Površina/)); note(show(w)); const s = slotOf(w, /^Potvrdi/); n = a.chatLog.length
  a.press(s, 0, 0, 0); a.press(s, 0, 0, 0); await sleep(1500); note(a.chatLog.slice(n).join('\n'))
  const ins = await cmd('osb inspect Ana'); check('GUI-02', 'fast double click buys one level', /Novčići: 4\.000/.test(ins) && /97 × 97/.test(ins), ins)
  await cmd('execute in minecraft:omness_islands run setblock 33 20 0 air'); await cmd('execute in minecraft:omness_islands run tp Ana 32.5 21 0.5'); await sleep(900)
  await place(a, new Vec3(33, 19, 0), new Vec3(0, 1, 0)); check('PLAY-04', 'the border moved after the upgrade', await block('omness_islands', 33, 20, 0, 'cobblestone'))
  // kick closes everything
  w = await b.win('/is bank'); n = b.chatLog.length; await a.say('/is kick Bruno'); w = a.currentWindow; if (w) await a.press(slotOf(w, /^Potvrdi/)); await sleep(900)
  check('PLAY-01', 'kicked member loses the open menu', !b.currentWindow, b.chatLog.slice(n).join(' / '))
  const na = a.chatLog.length; await b.say('/tc jesam li tu'); check('PLAY-01', 'and team chat', !a.chatLog.slice(na).some(l => l.includes('jesam li tu')), b.chatLog.slice(-1))
  note(await cmd('osb inspect Ana'))
  for (const k of [a, b, c, i, d, e]) k.quit()
  finish('stage-b')
})().catch(e => { note('CRASH ' + e.stack); finish('stage-b') })
