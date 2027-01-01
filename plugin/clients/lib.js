// Headless protocol clients (mineflayer) against the local Paper server. They are not the official game client.
const fs = require('fs'), path = require('path'), mineflayer = require('mineflayer')
const RUN = path.join(__dirname, '..', process.env.OSB_RUN || 'run'), LOG = RUN + '/console.log'
const sleep = ms => new Promise(r => setTimeout(r, ms))
const results = []
let evidence = ''
const note = s => { evidence += s + '\n'; console.log(s) }
function check (id, what, ok, seen) { results.push({ id, what, ok: !!ok, seen: seen === undefined ? '' : String(seen) }); note(`${ok ? 'OK ' : 'FAIL'} ${id} ${what}${seen === undefined ? '' : ' :: ' + seen}`) }
const logText = () => fs.readFileSync(LOG, 'utf8').replace(/\x1b\[[0-9;]*m/g, '')
async function cmd (c, ms = 350) { const n = logText().length; fs.appendFileSync(RUN + '/in.fifo', c + '\n'); await sleep(ms); if (logText().length === n && await until(() => logText().length > n, 3000, 50)) await sleep(100); return logText().slice(n).split('\n').map(l => l.replace(/^\[[^\]]*\]: /, '')).filter(Boolean).join('\n') }
async function until (f, ms = 20000, step = 100) { const e = Date.now() + ms; while (Date.now() < e) { const v = await f(); if (v) return v; await sleep(step) } return null }

function flat (j) { // text of a chat component in any of the shapes the protocol uses
  if (j == null) return ''
  if (typeof j === 'string') { try { const o = JSON.parse(j); if (typeof o === 'object') return flat(o) } catch (e) {} return j }
  if (Array.isArray(j)) return j.map(flat).join('')
  if (j.type && 'value' in j) return flat(j.value)
  if (typeof j !== 'object') return String(j)
  return flat(j.text ?? j[''] ?? '') + flat(j.extra ?? '')
}
async function join (name) {
  const b = mineflayer.createBot({ host: '127.0.0.1', port: +(process.env.OSB_PORT || 25599), username: name, version: '1.21.11', auth: 'offline', hideErrors: true, checkTimeoutInterval: 90000 })
  b.chatLog = []; b.bar = []
  b.on('messagestr', (m, pos) => (pos === 'game_info' ? b.bar : b.chatLog).push(m))
  b._client.on('action_bar', q => b.bar.push(flat(q.text)))
  b.on('kicked', r => note(name + ' kicked ' + JSON.stringify(r)))
  b.on('error', e => note(name + ' error ' + e.message))
  await new Promise((resolve, reject) => { b.once('spawn', resolve); b.once('end', () => reject(new Error(name + ' ended'))); setTimeout(() => reject(new Error(name + ' did not spawn')), 25000) })
  await sleep(600)
  let heat = 0, last = Date.now() // the server kicks for more than about ten quick commands
  const calm = async () => { heat = Math.max(0, heat - (Date.now() - last) / 1000); last = Date.now(); if (heat > 6) { await sleep(1100); heat -= 1.1; last = Date.now() } heat++ }
  b.say = async (c, ms = 600) => { await calm(); const n = b.chatLog.length; b.chat(c); await sleep(ms); return b.chatLog.slice(n).join('\n') }
  b.heard = async (re, ms = 15000, from = 0) => until(() => b.chatLog.slice(from).find(l => re.test(l)), ms)
  b.on('windowOpen', w => { b.openedAt = Date.now(); b.filled = w }) // comes with the items, currentWindow is set earlier. The plugin ignores clicks in the first two ticks of a window
  b.win = async (c, ms = 4000) => { await calm(); const old = b.currentWindow; b.chat(c); return until(() => b.currentWindow && b.currentWindow !== old && b.filled === b.currentWindow && b.currentWindow, ms) }
  b.shut = async () => { if (b.currentWindow) { b.closeWindow(b.currentWindow); await sleep(250) } }
  b.press = async (slot, button = 0, mode = 0, ms = 600) => { const age = Date.now() - (b.openedAt || 0); if (age < 250) await sleep(250 - age); try { await Promise.race([b.clickWindow(slot, button, mode), sleep(800)]) } catch (e) {} await sleep(ms); await until(() => !b.currentWindow || b.filled === b.currentWindow, 3000, 30); if (b.currentWindow) seenStyle(b.currentWindow); return b.currentWindow }
  return b
}
function label (it) { // name and description of a menu item
  if (!it) return null
  const c = Object.fromEntries((it.components || []).map(x => [x.type, x.data]))
  return [flat(c.custom_name ?? c.item_name), ...(c.lore ? (Array.isArray(c.lore) ? c.lore : c.lore.value?.value ?? [c.lore]).map(flat) : [])].filter(x => x !== '')
}
function show (w) { if (!w) return 'no window'; const n = w.inventoryStart ?? w.slots.length - 36; const l = [`# ${flat(w.title)} (${n})`]; for (let i = 0; i < n; i++) if (w.slots[i] && label(w.slots[i]).join('').trim()) l.push(`${i} ${w.slots[i].name}: ${label(w.slots[i]).join(' | ')}`); return l.join('\n') }
const simple = j => { // plain object from the typed form of a chat component
  if (Array.isArray(j)) return j.map(simple)
  if (!j || typeof j !== 'object') return j
  if ('type' in j && 'value' in j) return j.type === 'list' ? (j.value.value || []).map(v => simple(j.value.type === 'compound' ? { type: 'compound', value: v } : v)) : j.type === 'compound' ? Object.fromEntries(Object.entries(j.value).map(([k, v]) => [k, simple(v)])) : simple(j.value)
  return Object.fromEntries(Object.entries(j).map(([k, v]) => [k, simple(v)]))
}
function paint (j, above = {}, out = []) { // every visible piece with its real colour
  if (Array.isArray(j)) { j.forEach(x => paint(x, above, out)); return out }
  if (typeof j === 'string') { if (j.trim()) out.push({ text: j, ...above }); return out }
  if (!j) return out
  const s = { color: j.color ?? above.color, italic: j.italic ?? above.italic, bold: j.bold ?? above.bold }; const t = j.text ?? j['']; if (t && String(t).trim()) out.push({ text: String(t), ...s }); if (j.extra) paint(j.extra, s, out); return out
}
function styleErrors (w) { // the owner's text rules on a really opened window
  const bad = [], n = w.inventoryStart ?? w.slots.length - 36, t = paint(simple(w.title))
  if (flat(w.title).trim().split(/ +/).length > 3 || t.some(x => x.color !== 'dark_gray')) bad.push('title ' + JSON.stringify(t))
  for (let i = 0; i < n; i++) {
    if (!w.slots[i]) continue; const c = Object.fromEntries((w.slots[i].components || []).map(x => [x.type, x.data])); const lore = c.lore ? (Array.isArray(c.lore) ? c.lore : c.lore.value?.value ?? [c.lore]) : []
    const all = [paint(simple(c.custom_name)), ...lore.map(l => paint(simple(l)))], used = new Set(all.flat().map(x => x.color)), name = flat(c.custom_name)
    if (used.size > 4 || [...used].some(x => !['gold', 'white', 'gray', 'green', 'red'].includes(x))) bad.push(name + ' colours ' + [...used])
    if (used.has('green') && used.has('red')) bad.push(name + ' green and red')
    if (all.flat().some(x => x.italic !== false && x.italic !== 0)) bad.push(name + ' italic'); if (all[0].some(x => !x.bold)) bad.push(name + ' name is not bold')
    for (const l of lore.map(flat)) if (l.length > 35) bad.push(`${name}: ${l.length} ${l}`)
  }
  return bad
}
let opened = 0; const wrong = new Set()
function seenStyle (w) { try { opened++; styleErrors(w).forEach(x => wrong.add(x)) } catch (e) { wrong.add(e.message) } }
const slotOf = (w, re) => { const n = w.inventoryStart ?? w.slots.length - 36; for (let i = 0; i < n; i++) if (w.slots[i] && re.test(label(w.slots[i]).join('\n'))) return i; return -1 }
async function pos (name) { const r = await cmd(`data get entity ${name} Pos`, 400); const m = r.match(/\[(-?[\d.]+)d, (-?[\d.]+)d, (-?[\d.]+)d\]/); return m ? m.slice(1).map(Number) : null }
async function block (world, x, y, z, state) { return /passed|Count/i.test(await cmd(`execute in minecraft:${world} if block ${x} ${y} ${z} ${state}`, 250)) }
function finish (file) {
  if (/^CRASH /m.test(evidence)) check('RUN', 'the script runs to its end', false)
  if (opened) check('MSG-01', 'text style in every opened window', !wrong.size, `${opened} windows ${[...wrong].join(' ; ')}`)
  const bad = results.filter(r => !r.ok)
  note(`\n${results.length - bad.length}/${results.length} passed`)
  const dir = path.join(__dirname, '..', '..', 'evidence', process.env.OSB_DB ? 'mysql' : ''); fs.mkdirSync(dir, { recursive: true })
  fs.writeFileSync(`${dir}/${file}.txt`, evidence); process.exit(bad.length ? 1 : 0)
}
// The plugin ignores a click in the first two ticks of a window. A bot can be that fast, a person cannot.
async function make (b, re, last = async () => {}) { let w = await b.win('/is create', 15000); if (!w) return false; let tries = 0; const first = w; while (tries++ < 6 && b.currentWindow === first) { await sleep(250); await b.press(slotOf(first, re)) } w = b.currentWindow; if (!w || slotOf(w, /^Potvrdi/) < 0) { note(b.username + ' has no confirmation after ' + tries + ' clicks'); return false } if (tries > 2) note(b.username + ' needed ' + (tries - 1) + ' clicks'); await sleep(250); const n = b.chatLog.length; await last(); await b.press(slotOf(w, /^Potvrdi/), 0, 0, 0); const ok = await b.heard(/Otok je spreman/, 30000, n); await sleep(900); return !!ok }
module.exports = { styleErrors, make, sleep, check, cmd, until, join, show, slotOf, label, flat, pos, block, note, finish, logText, results, RUN }
