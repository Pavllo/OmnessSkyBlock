// OSB-03: islands made by an older JAR after the update and the new Default island on foot. RUN-02: Nether and End.
// OSB_OLD_JAR is the older plugin; without it the update part is skipped and says so. Needs a fresh server with the current JAR.
const { execSync } = require('child_process'), fs = require('fs'), path = require('path'), zlib = require('zlib'), { Vec3 } = require('vec3')
const { sleep, check, cmd, until, join, show, slotOf, label, note, finish, make, RUN, logText } = require('./lib'); const { read, compare } = require('./schem')
const srv = a => execSync(`python3 ${__dirname}/server.py ${a}`, { env: process.env }).toString().trim(), I = 'omness_islands', CFG = RUN + '/plugins/OmnessSkyBlock/'
const edit = f => fs.writeFileSync(CFG + 'config.yml', f(fs.readFileSync(CFG + 'config.yml', 'utf8'))), grid = v => Math.round(v / 512) * 512
const at = b => { const p = b.entity.position; return `${p.x.toFixed(1)} ${p.y.toFixed(1)} ${p.z.toFixed(1)}` }, inWorld = async n => (await cmd(`data get entity ${n} Dimension`)).match(/minecraft:(\w+)/)?.[1]
const whole = (b, t, x, z) => compare(b, t, x, 19, z, [-24, t.off[1], -24, 24, t.off[1] + t.H - 1, 24])
const loaded = b => until(() => [-26, 26].every(x => [-26, 26].every(z => b.blockAt(b.entity.position.offset(x, 0, z), false))), 15000)
async function walk (b, ...points) { // on foot: looks at each point and walks, jumps when a block stops it. A point is x, feet Y, z. With a fourth value it ends in the middle of the block, which a doorway needs.
  for (const [x, y, z, middle] of points) {
    const end = Date.now() + 7000; let ok = false, last = b.entity.position.clone(), still = 0
    while (Date.now() < end) {
      const p = b.entity.position, d = Math.hypot(p.x - x, p.z - z); if (d < 0.3 && Math.abs(p.y - y) < 0.6) { ok = true; break }
      await b.look(Math.atan2(-(x - p.x), -(z - p.z)), 0, true); b.setControlState('forward', d >= 0.15); await sleep(50)
      still = b.entity.position.distanceTo(last) < 0.03 ? still + 1 : 0; last = b.entity.position.clone(); b.setControlState('jump', still > 3)
    }
    b.clearControlStates(); await sleep(120)
    for (let i = 0; i < 20 && ok && middle; i++) { const p = b.entity.position; if (Math.hypot(p.x - x, p.z - z) < 0.12) break; await b.look(Math.atan2(-(x - p.x), -(z - p.z)), 0, true); b.setControlState('sneak', true); b.setControlState('forward', true); await sleep(50); b.clearControlStates(); await sleep(200) }
    if (!ok) return `failed before ${x} ${y} ${z}, at ${at(b)}`
  }
  return at(b)
}
;(async () => {
  const jars = RUN + '/plugins/', mine = fs.readdirSync(jars).find(f => /^OmnessSkyBlock.*\.jar$/.test(f)), old = process.env.OSB_OLD_JAR
  if (old && fs.existsSync(old)) {
    const keep = fs.readFileSync(jars + mine); srv('stop'); for (const d of fs.readdirSync(RUN)) if (/^(omness_|main)/.test(d)) fs.rmSync(path.join(RUN, d), { recursive: true }); fs.rmSync(CFG, { recursive: true, force: true })
    fs.copyFileSync(old, jars + mine); srv('start'); let a = await join('Stari'); await cmd(`execute in minecraft:${I} run gamerule random_tick_speed 0`); check('OSB-03', 'Default island on the older JAR', await make(a, /Dvorac/)); await sleep(1500); await loaded(a); const x = grid(a.entity.position.x), z = grid(a.entity.position.z)
    const T = '/tmp/osb-old-' + process.pid + '.schem'; fs.writeFileSync(T, execSync(`unzip -p "${old}" schematics/islands/default.schem`)); const was = read('', T); fs.unlinkSync(T)
    let c = whole(a, was, x, z); check('OSB-03', 'it equals the older file', c.bad === 0, `${c.bad} of ${c.n} ${c.first}`); await cmd(`execute in minecraft:${I} run setblock ${x + 6} 20 ${z + 5} diamond_block`); await cmd('osb coins Stari 777 test'); a.quit(); srv('stop')
    fs.writeFileSync(jars + mine, keep); srv('start'); a = await join('Stari'); const s = await cmd('osb inspect Stari', 700); check('OSB-03', 'state survives the update', /777/.test(s), s); a.chat('/is home'); await sleep(2000); await loaded(a)
    c = whole(a, was, x, z); check('OSB-03', 'old terrain stays, with the player\'s own block', c.bad === 1 && a.blockAt(new Vec3(x + 6, 20, z + 5)).name === 'diamond_block' && Math.abs(a.entity.position.y - 20) < 0.6, `${c.bad} different, ${c.first} at ${at(a)}`)
    const w = await a.win('/is top'); await sleep(2500); const r = show(await a.press(slotOf(w, /svjež|Izračunaj|Vrijednost/) < 0 ? 4 : slotOf(w, /svjež|Izračunaj|Vrijednost/))); check('OSB-03', 'ranking knows the old island', /Stari/.test(r + show(w)), show(w).slice(0, 300)); await a.shut()
    edit(t => t.replace(/^ {2}reset: false/m, '  reset: true').replace(/delete-delay-seconds: \d+/, 'delete-delay-seconds: 5')); note(await cmd('osb reload', 1200)); let n
    const ask = async () => { let v = await a.win('/is reset'); await sleep(300); v = await a.press(slotOf(v, /Dvorac/)); n = a.chatLog.length; await a.press(slotOf(v, /^Potvrdi/), 0, 0, 900); return a.chatLog.slice(n).join(' / ') }
    await cmd(`execute in minecraft:${I} run gamerule random_tick_speed 0`) // grass under a solid block turns into dirt with time
    const early = await ask(); check('OSB-03', 'reset before the waiting time is refused and deletes nothing', /min/.test(early) && !/Kod/.test(early) && /READY/.test(await cmd('osb inspect Stari')), early); edit(t => t.replace(/recreate-cooldown-hours: \d+/, 'recreate-cooldown-hours: 0')); await cmd('osb reload', 1200); await ask()
    const code = (a.chatLog.slice(n).join('\n').match(/\/is confirm (\d+)/) || a.chatLog.slice(n).join('\n').match(/Kod: ([\d.]+)/) || [])[1]?.replace(/\./g, ''); note(a.chatLog.slice(n).join(' / ')); n = a.chatLog.length; await a.say('/is confirm ' + code); const ok = await a.heard(/Otok je spreman/, 90000, n); await sleep(2500); await loaded(a)
    const x2 = grid(a.entity.position.x), z2 = grid(a.entity.position.z); c = whole(a, read('islands/default'), x2, z2); check('OSB-03', 'reset gives the new Default island', ok && c.bad === 0, `${ok} ${c.bad} of ${c.n} ${c.first} at ${at(a)}`); a.quit()
  } else note('SKIPPED update part, OSB_OLD_JAR is not set')

  const a = await join('Vesna'); check('OSB-03', 'new Default island', await make(a, /Dvorac/)); await sleep(1200); await loaded(a); const x = grid(a.entity.position.x), z = grid(a.entity.position.z), D = read('islands/default')
  await cmd(`execute in minecraft:${I} run gamerule random_tick_speed 0`); const yaw = Math.round(a.entity.yaw * 180 / Math.PI); check('OSB-03', 'arrival in the yard at Y=20, facing the door', Math.abs(a.entity.position.y - 20) < 0.1 && Math.abs(a.entity.position.x - x - 0.5) < 1 && Math.abs(a.entity.position.z - z - 2.5) < 1, `${at(a)} yaw ${yaw}`)
  const c = whole(a, D, x, z); check('OSB-03', 'equals the file block by block', c.bad === 0, `${c.bad} of ${c.n} ${c.first}`)
  let bed = 0, low = 99, far = 0, names = {}; for (let i = -40; i <= 40; i++) for (let k = -40; k <= 40; k++) for (let y = -10; y < 60; y++) { const q = a.blockAt(new Vec3(x + i, y, z + k), false); if (!q || !q.type) continue; if (q.name === 'bedrock') bed++; low = Math.min(low, y); far = Math.max(far, Math.abs(i), Math.abs(k)); names[q.name] = (names[q.name] || 0) + 1 }
  check('OSB-03', 'no bedrock, everything inside the first border of 32 blocks', bed === 0 && far <= 32, `bedrock ${bed}, lowest Y=${low}, farthest block ${far}`); check('OSB-03', 'banners stand', names.purple_banner === 1 && names.purple_wall_banner === 4, `standing ${names.purple_banner}, on walls ${names.purple_wall_banner}`)
  const box = a.blockAt(new Vec3(x + 5, 20, z)); await walk(a, [x + 2.5, 20, z + 1.5], [x + 4.5, 20, z + 0.5]); const w = box && box.name === 'chest' && await a.openContainer(box).catch(() => null); check('OSB-03', 'starting chest on foot', w && w.containerItems().length > 5, w && w.containerItems().map(i => i.name + ' ' + i.count).join(', ')); if (w) await a.shut()
  let free = 0; for (let i = 3; i <= 7; i++) for (let k = 3; k <= 5; k++) if (a.blockAt(new Vec3(x + i, 20, z + k)).type === 0 && a.blockAt(new Vec3(x + i, 21, z + k)).type === 0 && a.blockAt(new Vec3(x + i, 19, z + k)).boundingBox === 'block') free++; check('OSB-03', 'generator place is flat and free', free === 15, free + ' of 15')
  const P = l => l.map(([i, y, k, m]) => [x + i + 0.5, 20 + y, z + k + 0.5, m]); let s = await walk(a, ...P([[2, 0, 2], [0, 0, 1], [0, 0, 0]])); for (const i of [-1, 0]) { const d = a.blockAt(new Vec3(x + i, 20, z - 2)); if (!d.getProperties().open) { await a.activateBlock(d); await sleep(500) } } const open = [-1, 0].every(i => a.blockAt(new Vec3(x + i, 20, z - 2)).getProperties().open)
  s = await walk(a, ...P([[0, 0, -1], [0, 0, -2], [0, 0, -4]])); check('OSB-03', 'through the door into the hall', open && !/failed/.test(s), `${s}, door open ${open}`)
  s = await walk(a, ...P([[-2, 0, -6], [-4, 0, -6], [-6, 0, -6]])); check('OSB-03', 'from the hall into the tower', !/failed/.test(s), s)
  const up = [[-6, 0.5, -5], [-7, 1.5, -5], [-8, 2.5, -5], [-8, 3.5, -6], [-8, 4.5, -7], [-7, 5.5, -7], [-6, 6.5, -7], [-6, 7.5, -6], [-6, 8, -5], [-8, 8, -5]]
  s = await walk(a, ...P(up)); check('OSB-03', 'up the tower stairs to the platform', !/failed/.test(s), s); s = await walk(a, ...P([...up.slice(0, -1).reverse(), [-6, 0, -6, 1]])); check('OSB-03', 'and down again', !/failed/.test(s), s)
  s = await walk(a, ...P([[-4, 0, -6], [-2, 0, -6], [-1, 0, -4], [1, 0.5, -4], [1, 1.5, -5], [1, 2.5, -6], [1, 3.5, -7], [0, 4, -7], [-2, 4, -7]])); check('OSB-03', 'up to the wall walk', !/failed/.test(s), s)
  await cmd(`execute in minecraft:${I} run tp Vesna ${x + 3.5} 20 ${z + 0.5}`); await sleep(500); s = await walk(a, ...P([[3, 0, -1], [4, 0, -2], [4, 0, -5], [4, 0, -9], [4, 0, -10], [0, 0, -10], [-6, 0, -10], [-11, 0, -10], [-11, 0, -5], [-11, 0, 0], [-9, 0, 0]])); check('OSB-03', 'around the castle to the pond', !/failed/.test(s), s)

  // Nether and End
  const b = await join('Branko'), g = await join('Gost'); check('RUN-02', 'second island', await make(b, /Pješč/)); const bx = grid(b.entity.position.x), bz = grid(b.entity.position.z)
  let n = a.chatLog.length; a.chat('/is nether'); await sleep(900); let m = await a.win('/is'); check('RUN-02', 'dimensions off: refused, no button, no world', /isključen/.test(a.chatLog.slice(n).join() + a.bar.slice(-3).join()) && slotOf(m, /^(Nether|End)\n/) < 0 && await inWorld('Vesna') === I && !/omness_(nether|end)/.test(logText().slice(-200000).match(/Preparing.*/g)?.join() || ''), a.chatLog.slice(n).join(' / ')); await a.shut()
  const balance = (await cmd('osb inspect Vesna', 600)); for (const p of [a, b, g]) p.quit(); srv('stop'); edit(t => t.replace('nether: {enabled: false', 'nether: {enabled: true').replace('end: {enabled: false', 'end: {enabled: true')); srv('start'); const p = await join('Vesna'), q = await join('Branko'), o = await join('Gost')
  const go = async (k, name, c) => { k.chat(c); await until(async () => await inWorld(name) !== I, 10000, 300); await sleep(1200); return { world: await inWorld(name), at: at(k), y: k.entity.position.y, floor: k.blockAt(k.entity.position.offset(0, -0.5, 0))?.name } }
  for (const [c, world, floor] of [['nether', 'omness_nether', 'polished_blackstone'], ['end', 'omness_end', 'end_stone_bricks']]) {
    m = await p.win('/is'); const k = slotOf(m, new RegExp('^' + (c === 'end' ? 'End' : 'Nether') + '\n')); let r = null; if (k >= 0) { await p.press(k, 0, 0, 0); r = await go(p, 'Vesna', '/is ' + c) } check('RUN-02', `${c}: menu button and command lead to an own safe platform`, k >= 0 && r.world === world && Math.abs(r.y - 101) < 0.6 && r.floor === floor, JSON.stringify(r))
    const r2 = await go(q, 'Branko', '/is ' + c); check('RUN-02', `${c}: other island has another place`, r2.world === world && Math.hypot(q.entity.position.x - p.entity.position.x, q.entity.position.z - p.entity.position.z) >= 500, `${r.at} and ${r2.at}`)
    n = o.chatLog.length; o.chat('/is ' + c); await sleep(900); check('RUN-02', `${c}: player without an island is refused`, await inWorld('Gost') !== world, o.chatLog.slice(n).join(' / '))
    const e = p.entity.position.floored(); await cmd('gamemode survival Vesna'); await cmd('give Vesna cobblestone 16'); await cmd('give Branko cobblestone 16'); await sleep(400)
    const put = async (k, v) => { try { await k.equip(k.registry.itemsByName.cobblestone.id, 'hand'); await Promise.race([k.placeBlock(k.blockAt(v), new Vec3(0, 1, 0)), sleep(2500)]) } catch (x) {} await sleep(500) }
    await put(p, e.offset(1, -1, 1)); const own = p.blockAt(e.offset(1, 0, 1)).name; await cmd(`execute in minecraft:${world} run tp Branko ${e.x + 0.5} 101 ${e.z + 0.5}`); await sleep(900); await put(q, e.offset(-1, -1, -1)); const other = p.blockAt(e.offset(-1, 0, -1)).name; check('RUN-02', `${c}: owner builds, another player cannot`, own === 'cobblestone' && other === 'air', `${own}, ${other}`)
    q.chat('/is home'); await sleep(1500); check('RUN-02', `${c}: /is home returns to the island at Y=20`, await inWorld('Branko') === I && Math.abs(q.entity.position.y - 20) < 0.6, at(q))
    await cmd(`execute in minecraft:${world} run tp Vesna ${e.x + 20.5} ${c === 'end' ? 3 : 4} ${e.z + 20.5}`); const back = await until(async () => await inWorld('Vesna') === I, 25000, 400); await sleep(900); check('RUN-02', `${c}: falling into the void returns home alive`, back && p.health > 0 && Math.abs(p.entity.position.y - 20) < 0.6, `${at(p)} health ${p.health}`)
    // a second visit keeps the platform and the placed block
    const again = await go(p, 'Vesna', '/is ' + c); check('RUN-02', `${c}: second visit finds the same place`, again.at === r.at && p.blockAt(e.offset(1, 0, 1)).name === 'cobblestone', again.at)
    if (c === 'nether') { p.chat('/is home'); await sleep(1500) }
  }
  // restart while a player is in the End, then portals
  p.quit(); srv('stop'); srv('start'); const r = await join('Vesna'); await sleep(1200); check('RUN-02', 'still in the End after a restart', await inWorld('Vesna') === 'omness_end' && Math.abs(r.entity.position.y - 101) < 0.6, at(r)); r.chat('/is home'); await sleep(1500)
  await cmd('gamemode survival Vesna'); const t0 = async (block, k) => { const from = await until(() => inWorld('Vesna'), 5000, 300); await cmd(`execute in minecraft:${k ? 'omness_' + k : I} run setblock ${Math.floor(r.entity.position.x)} ${Math.floor(r.entity.position.y)} ${Math.floor(r.entity.position.z)} ${block}`); const to = await until(async () => { const v = await inWorld('Vesna'); return v !== from && v }, 12000, 300); await sleep(1500); return `${from} -> ${to} ${at(r)}` }
  let u = await t0('nether_portal'); check('RUN-02', 'portal on the island leads to the own Nether platform', /-> omness_nether .* 101\.0/.test(u), u); u = await t0('nether_portal', 'nether'); check('RUN-02', 'portal in the Nether leads home', /-> omness_islands .* 20\.0/.test(u), u); await cmd(`execute in minecraft:${I} run fill ${x - 3} 20 ${z} ${x + 3} 22 ${z + 4} air replace nether_portal`)
  await cmd(`execute in minecraft:${I} run tp Vesna ${x + 5.5} 20 ${z + 4.5}`); await sleep(600); u = await t0('end_portal'); check('RUN-02', 'End portal leads to the own End platform', /-> omness_end .* 101\.0/.test(u), u)
  const dragons = await cmd('execute in minecraft:omness_end if entity @e[type=ender_dragon]'); check('RUN-02', 'no dragon', /failed/i.test(dragons), dragons)
  // switched off while the player is inside
  r.quit(); srv('stop'); edit(t => t.replace('nether: {enabled: true', 'nether: {enabled: false').replace('end: {enabled: true', 'end: {enabled: false')); srv('start'); const v = await join('Vesna'); await sleep(1500); const where = await inWorld('Vesna'); v.chat('/is home'); await sleep(2000); const now = await cmd('osb inspect Vesna', 600)
  check('RUN-02', 'dimensions off again: player is not stuck, balances are the same', await inWorld('Vesna') === I && Math.abs(v.entity.position.y - 20) < 0.6 && now === balance, `joined in ${where}, now ${at(v)}`)
  note('server problems:\n' + logText().split('\n').filter(l => /OmnessSkyBlock.*(ERROR|Exception)|ERROR/.test(l)).slice(0, 8).join('\n')); for (const k of [v, q, o]) k.quit(); finish('osb-03-nether-end')
})().catch(e => { note('CRASH ' + e.stack); finish('osb-03-nether-end') })
