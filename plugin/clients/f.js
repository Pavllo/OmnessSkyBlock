// Stage D, second part: menus in both languages, tool modes, cottage styles, configuration, switches and admin commands.
const fs = require('fs'); const { styleErrors, sleep, check, cmd, until, join, show, slotOf, label, note, finish, make, flat, RUN, block } = require('./lib')
const { read, compare } = require('./schem'); const { Vec3 } = require('vec3')
const G = 'omness_garden', CFG = RUN + '/plugins/OmnessSkyBlock/', edit = (f, x) => fs.writeFileSync(CFG + f, x(fs.readFileSync(CFG + f, 'utf8')))
const reload = () => cmd('osb reload', 900)
const parts = (process.argv[2] || 'gui,tool,skin,admin,switch').split(',')
;(async () => {
  const a = await join('Vesna'), b = await join('Branko'), c = await join('Stranac')
  check('GUI-01', 'island', await make(a, /Dvorac/)); const ox = Math.round(a.entity.position.x / 512) * 512, oz = Math.round(a.entity.position.z / 512) * 512
  await a.say('/is invite Branko'); if (a.currentWindow) await a.press(slotOf(a.currentWindow, /^Potvrdi/)); await b.say('/is accept Vesna')
  a.chat('/garden'); b.chat('/garden'); check('PLAY-02', 'garden', await until(async () => /Vrt: READY/.test(await cmd('osb inspect Vesna')), 70000, 1000))
  const menu = async (p, k) => { await p.shut(); return p.win(k) }
  const inspect = async () => { const s = await cmd('osb inspect Vesna', 400), m = s.match(/Novčići: ([\d.]+)\s+\| Rezervirano: ([\d.]+)\s+\| Ukupno XP: ([\d.]+)\s+\| Dostupno XP: ([\d.]+)/); return m.slice(1).map(x => +x.replace(/\./g, '')) }
  if (parts.includes('gui')) {
    const all = ['/is', '/is help', '/is team', '/is permissions', '/is visit', '/is top', '/is bank', '/is stock', '/is missions', '/is upgrades', '/is settings', '/garden menu', '/garden orders', '/garden xp', '/garden upgrades', '/garden tool', '/garden skins']
    for (const l of ['hr', 'en']) {
      await a.shut(); await a.say('/is lang ' + l); const bad = []; let n = 0; const texts = []
      const look = async (w, name, deep) => {
        if (!w) { bad.push(name + ': no window'); return } const t = show(w); n++; for (const x of styleErrors(w)) if (!bad.includes(x)) bad.push(x); texts.push('=== ' + name + '\n' + t)
        for (const x of t.split('\n')) if (/&[0-9a-fk-or]|\{[a-z]+[:}]|menu\.|null|undefined|names\./.test(x)) bad.push(name + ': ' + x)
        if (l === 'en' && /[čćžšđ]/i.test(t)) bad.push(name + ' has Croatian letters: ' + t.split('\n').find(x => /[čćžšđ]/i.test(x)))
      }
      for (const m of all) await look(await menu(a, m), m)
      // every button of the island menu, the map and the plot opens a view with a way back
      for (const [m, re] of [['/garden menu', /B1/], ['/garden menu', /A1/], ['/is upgrades', /32|65|×|Size|Površina|size/], ['/is missions', /./], ['/garden orders', /./]]) { const w = await menu(a, m); const q = slotOf(w, re); if (q >= 0) await look(await a.press(q), `${m} > ${q}`) }
      check('GUI-01', `${l}: ${n} views without raw codes or missing names`, bad.length === 0, bad.slice(0, 6).join(' || ')); note(texts.join('\n'))
    }
    await a.say('/is lang hr')
    // odd clicks never move an icon
    let w = await menu(a, '/is'); for (const [m, bt] of [[1, 0], [1, 1], [2, 0], [2, 40], [4, 0], [6, 0], [3, 2]]) { await a.press(slotOf(w, /Tim|Zalih|Banka/), bt, m, 150); w = a.currentWindow || await menu(a, '/is') }
    await a.shut(); await sleep(400); const inv = await cmd('data get entity Vesna Inventory'); check('GUI-02', 'no icon in the inventory after Shift, number, offhand, drop and drag clicks', /\[\]/.test(inv), inv.slice(0, 200))
    // right removed between the question and the answer
    await cmd('osb coins Vesna 50000 test'); await a.say('/is promote Branko'); if (a.currentWindow) await a.press(slotOf(a.currentWindow, /^Potvrdi/))
    w = await menu(b, '/is upgrades'); w = await b.press(slotOf(w, /Cijena/)); const q = slotOf(w, /^Potvrdi/), before = await inspect(); note(show(w))
    await a.say('/is demote Branko'); if (a.currentWindow) await a.press(slotOf(a.currentWindow, /^Potvrdi/)); const n0 = b.chatLog.length; if (b.currentWindow && q >= 0) await b.press(q, 0, 0, 900)
    const now = await inspect(); check('GUI-02', 'right removed before the confirmation, nothing charged', q >= 0 && before[0] === now[0], `${before} -> ${now} ${b.chatLog.slice(n0).join(' / ')}`)
  }
  if (parts.includes('tool')) {
    edit('omnitool.yml', t => t.replace(/personal-harvests: \d+/g, 'personal-harvests: 3')); note(await reload())
    await cmd('osb coins Vesna 50000 test'); await cmd('osb farming-xp Vesna 5000 test')
    await a.shut(); let w = await a.win('/omnitool'); await a.press(4); await sleep(400); const hoe = () => a.inventory.items().find(i => i.name === 'diamond_hoe'); await a.equip(hoe(), 'hand')
    await cmd(`execute in minecraft:${G} run gamerule random_tick_speed 0`)
    let k = 100; const X = ox - 50, Z = oz - 154, cell = (x, z) => new Vec3(X + x, 101, Z + z)
    const swing = async (x, z, h = 0) => { await cmd(`execute in minecraft:${G} run tp Vesna ${X + x + 0.5} 101 ${Z + z + 1.5}`, 60); await sleep(250); const n = a.bar.length; a._client.write('block_dig', { status: 0, location: cell(x, z), face: 1, sequence: ++k }); await sleep(1300); return +((a.bar.slice(n).join(' ').match(/\+(\d+) pšenic/) || [0, 0])[1]) }
    await cmd(`execute in minecraft:${G} run tp Vesna ${X + 50} 101 ${Z + 50}`); await sleep(2000)
    const r = []; for (let i = 0; i < 4; i++) r.push(await swing(41 + i, 50)); check('TOOL-03', 'precise mode takes one plant', r.join() === '1,1,1,1', r)
    for (let i = 0; i < 2; i++) { w = await menu(a, '/omnitool'); w = await a.press(slotOf(w, /Širina/)); note(show(w)); await a.press(slotOf(w, /^Potvrdi/), 0, 0, 900) } await a.shut()
    note(label(hoe()).join(' | ')); const mode = async () => { const n = a.bar.length; await cmd(`execute in minecraft:${G} run tp Vesna ${ox + 0.5} 106 ${oz + 14.5}`, 60); a._client.write('look', { yaw: 0, pitch: -90, flags: { onGround: false, hasHorizontalCollision: false } }); a.activateItem(); await sleep(900); a.deactivateItem(); return a.bar.slice(n).join(' ') }
    const m1 = await mode(), three = await swing(56, 60), m2 = await mode(), nine = await swing(56, 70), edge = await swing(0, 0), again = await swing(56, 70)
    check('TOOL-03', 'row mode takes three plants', three === 3, `${m1} ${three}`); check('TOOL-03', 'square mode takes nine', nine === 9, `${m2} ${nine}`); check('TOOL-03', 'corner of the plot takes four', edge === 4, edge); check('TOOL-03', 'young plants give nothing', again === 0, again)
    check('TOOL-03', 'channel and bridge untouched', await until(() => a.blockAt(new Vec3(X + 4, 100, Z + 0))) && a.blockAt(new Vec3(X + 4, 100, Z)).name === 'water')
    // two players, same plant, same moment
    await b.shut(); w = await b.win('/omnitool'); await b.press(4); await sleep(400); await b.equip(b.inventory.items().find(i => i.name === 'diamond_hoe'), 'hand')
    const stock = async () => { const v = await menu(a, '/is stock'); const t = show(v); await a.shut(); return +((t.match(/Pšenica[^\n]*?Dostupno: ([\d.]+)/) || [0, '0'])[1].replace('.', '')) }
    for (let i = 0; i < 3 && !/Precizno/.test(label(hoe()).join(' ')); i++) await mode()
    const s0 = await stock(); await cmd(`execute in minecraft:${G} run tp Vesna ${X + 60.5} 101 ${Z + 41.5}`, 60); await cmd(`execute in minecraft:${G} run tp Branko ${X + 61.5} 101 ${Z + 41.5}`, 60); await sleep(500); const t = cell(60, 40)
    for (const p of [a, b]) { p._client.write('block_dig', { status: 0, location: t, face: 1, sequence: 900 }); p._client.write('arm_animation', { hand: 0 }); p._client.write('block_dig', { status: 0, location: t, face: 1, sequence: 901 }) } await sleep(1600)
    const s1 = await stock(); check('TOOL-02', 'two players and repeated clicks on one plant give one yield', s1 - s0 === 1, `${s0} -> ${s1}`)
    // a copy, a borrowed tool, death
    await cmd('gamemode survival Vesna'); await cmd('execute in minecraft:omness_garden run item replace entity Branko hotbar.5 from entity Vesna weapon.mainhand'); await sleep(300); b.setQuickBarSlot(5); await sleep(200)
    const s2 = await stock(); await cmd(`execute in minecraft:${G} run tp Branko ${X + 62.5} 101 ${Z + 44.5}`, 60); await sleep(300); b._client.write('block_dig', { status: 0, location: cell(62, 43), face: 1, sequence: 950 }); await sleep(1500); const s3 = await stock(); const lent = await cmd('data get entity Branko Inventory'); check('TOOL-04', 'a borrowed tool gives nothing', s2 === s3, `${s2} -> ${s3}`)
    await cmd('kill Vesna'); await sleep(600); a.respawn && a.respawn(); await sleep(1500); const dead = await cmd('data get entity Vesna Inventory'); check('TOOL-04', 'one tool after death', (dead.match(/diamond_hoe/g) || []).length === 1, dead.slice(0, 160)); const drops = await cmd('execute as @e[type=item] run data get entity @s Item.id'); check('TOOL-04', 'no tool on the ground', !/diamond_hoe/.test(drops), drops.slice(0, 200))
    edit('omnitool.yml', () => fs.readFileSync(__dirname + '/../src/main/resources/omnitool.yml', 'utf8')); note(await reload())
  }
  if (parts.includes('skin')) {
    await cmd(`execute in minecraft:${G} run gamerule random_tick_speed 0`); a.chat('/garden'); await sleep(2500)
    const have = async () => (await inspect())[2], base = await have(); const target = 300
    if (base < 299) {
      await cmd(`osb farming-xp Vesna ${299 - base} test`); let w = await menu(a, '/garden skins'); note(show(w)); let s = slotOf(w, /300/); const n = a.chatLog.length; if (s >= 0) { w = await a.press(s); const y = slotOf(w, /^Potvrdi/); if (y >= 0 && w !== a.currentWindow) await a.press(y) } await sleep(400); check('SKIN-01', '299 XP does not open the 300 XP style', !/izgled kućice/.test(a.chatLog.slice(n).join()), a.chatLog.slice(n).join(' / '))
      await cmd('osb farming-xp Vesna 1 test'); await cmd('osb farming-xp Vesna -300 test')
    } else await cmd('osb farming-xp Vesna -' + (await inspect())[3] + ' test')
    const near = new Set(); let w = await menu(a, '/garden skins'); note(show(w)); let q = -1; for (let i = 0; i < 45; i++) if (w.slots[i] && /žetv|Žetv|harvest|Kućica žet/i.test(label(w.slots[i]).join(' ')) && label(w.slots[i]).length > 1) { q = i; break }
    const n = a.chatLog.length; w = await a.press(q); note(show(w)); await a.press(slotOf(w, /^Potvrdi/), 0, 0, 500); const ok = await a.heard(/zgled/, 20000, n); check('SKIN-01', 'exactly 300 XP opens it, also with 0 free XP', ok, ok); await sleep(800); await a.shut()
    const T = read('garden/cottages/harvest'); const cc = compare(a, T, ox, 100, oz, [-10, 1, -8, 10, 17, 8]); check('SKIN-01', 'cottage equals the file', cc.bad === 0, `${cc.n} blocks ${cc.bad} different ${cc.first.join(' ; ')}`)
    const V = `if entity @e[type=villager,x=${ox - 40},y=90,z=${oz - 40},dx=80,dy=40,dz=80]`; const four = await cmd(`execute in minecraft:${G} ${V}`); check('SKIN-01', 'four gardeners stay', /count: 4/i.test(four), four)
  }
  if (parts.includes('admin')) {
    const has = async (id, what, c, re, ms) => { const o = await cmd(c, ms || 900); check(id, what, re.test(o), o.split('\n').slice(0, 5).join(' / ')) }
    await has('RUN-01', 'validate', 'osb validate', /ispravna/); await has('SCHEM-01', 'every shipped file loads on the server', 'osb schematic check', /30/, 2500)
    fs.writeFileSync(CFG + 'misije/90-test.yml', 'id: test_new\nenabled: true\ncategory: garden\nname: {hr: "Nova", en: "New"}\ndescription: {hr: "Uberite.", en: "Pick."}\nicon: WHEAT\nscope: ISLAND\nrepeat: ONCE\nobjectives:\n  - {type: HARVEST, crop: wheat, amount: 2}\nrewards:\n  coins: 7\n'); await has('UNIT-04', 'new mission without compiling', 'osb reload', /test_new/); let w = await menu(a, '/is missions'); note(show(w))
    fs.writeFileSync(CFG + 'misije/91-bad.yml', 'id: test_new\nenabled: true\nobjectives:\n  - {type: FLY, amount: 2}\n'); await has('UNIT-04', 'broken mission names file and field and keeps the old set', 'osb reload', /91-bad\.yml/); fs.unlinkSync(CFG + 'misije/91-bad.yml'); fs.unlinkSync(CFG + 'misije/90-test.yml'); await reload()
    fs.mkdirSync(CFG + 'schematics/farms', { recursive: true }); fs.writeFileSync(CFG + 'schematics/farms/carrot.schem', 'broken'); await reload(); await cmd('osb coins Vesna 5000 test'); await cmd('osb farming-xp Vesna 500 test'); await cmd('osb stock Vesna OAK_PLANKS 100 test'); const before = await inspect()
    w = await menu(a, '/garden menu'); w = await a.press(slotOf(w, /Parcela B3/)); w = await a.press(slotOf(w, /Otključaj/)); await a.press(slotOf(w, /^Potvrdi/), 0, 0, 900); const paid = await inspect(); w = await a.press(slotOf(a.currentWindow, /Izgradi/)); w = await a.press(2); if (/Licenca usjeva/.test(show(w))) w = await a.press(slotOf(w, /^Potvrdi/), 0, 0, 900); const n = a.chatLog.length; if (w && slotOf(w, /^Potvrdi/) >= 0) await a.press(slotOf(w, /^Potvrdi/), 0, 0, 1000); await a.heard(/[Vv]ra[ćt]|Povrat/, 25000, n); await sleep(600); const after = await inspect()
    check('SCHEM-01', 'broken template costs no coins and frees the plot', after[0] === before[0] && after[1] === 0, `${before} -> ${paid} -> ${after} :: ${a.chatLog.slice(n).join(' / ')}`); fs.unlinkSync(CFG + 'schematics/farms/carrot.schem'); fs.rmdirSync(CFG + 'schematics/farms'); await reload()
    await has('RUN-01', 'audit list', 'osb audit', /reload/); await has('RUN-01', 'jobs', 'osb jobs', /./)
    const o = a.chatLog.length; a.chat('/osb coins Vesna 999 x'); await sleep(500); check('RUN-01', 'player cannot use admin commands', !(await inspect())[0].toString().endsWith('999'), a.chatLog.slice(o).join())
  }
  if (parts.includes('switch')) {
    const F = { 'team-chat': '/tc bok', visits: '/is visit', ranking: '/is top', 'mission-system': '/is missions', 'island-upgrades': '/is upgrades', omnitool: '/omnitool', 'cottage-skins': '/garden skins', 'garden-orders': '/garden orders', 'garden-upgrades': '/garden upgrades', garden: '/garden menu', teams: '/is invite Stranac', warps: '/is setwarp jedan' }
    const before = await inspect()
    for (const [k, c0] of Object.entries(F)) {
      const run = async () => { await a.shut(); const n = a.chatLog.length; a.chat(c0); await sleep(500); const w = a.currentWindow ? flat(a.currentWindow.title) : ''; const t = a.chatLog.slice(n).join(' / '); await a.shut(); return [w, t] }
      const on = await run(); edit('config.yml', t => t.replace(new RegExp(`^  ${k}: true`, 'm'), `  ${k}: false`)); const r1 = await reload(); const off = await run(); edit('config.yml', t => t.replace(new RegExp(`^  ${k}: false`, 'm'), `  ${k}: true`)); await reload(); const back = await run()
      check('RUN-02', `${k}: on, off, on`, on[0] === back[0] && (off[0] !== on[0] || off[1] !== on[1]) && /iskl|nije|uklj/i.test(off[1]), `off: ${off.join(' ')} | on: ${back.join(' ')}`)
    }
    for (const k of ['garden-npcs', 'garden-farming-xp', 'coins', 'resource-costs', 'garden-selling', 'garden-auto-replant', 'border-display', 'ore-generator', 'spawner-limit', 'sounds', 'particles', 'void-rescue', 'garden-harvest-xp']) {
      edit('config.yml', t => t.replace(new RegExp(`^  ${k}: true`, 'm'), `  ${k}: false`)); const r = await reload(); const w = await menu(a, '/garden menu'); const t = w ? show(w) : ''; let extra = ''
      if (k === 'garden-npcs') { a.chat('/garden'); await sleep(1500); extra = await cmd(`execute in minecraft:${G} if entity @e[type=villager]`) }
      edit('config.yml', t => t.replace(new RegExp(`^  ${k}: false`, 'm'), `  ${k}: true`)); const r2 = await reload(); if (k === 'garden-npcs') { await sleep(1200); extra += ' then ' + await cmd(`execute in minecraft:${G} if entity @e[type=villager]`) }
      check('RUN-02', `${k}: reload off and on`, !/pogre/i.test(r + r2) && w && (k !== 'garden-npcs' || /failed.*then.*4/i.test(extra.replace(/\n/g, ' '))) && (k !== 'garden-farming-xp' || !/Farming XP/.test(t)), extra + (k === 'garden-farming-xp' ? t.match(/.*XP.*/g) || 'no XP in the menu' : ''))
    }
    check('RUN-02', 'balances unchanged by the switches', (await inspect()).join() === before.join(), `${before} -> ${await inspect()}`)
  }
  note('--- chat\n' + a.chatLog.join('\n')); for (const p of [a, b, c]) p.quit(); finish('stage-d-' + parts.join('-'))
})().catch(e => { note('CRASH ' + e.stack); finish('stage-d-' + parts.join('-')) })
