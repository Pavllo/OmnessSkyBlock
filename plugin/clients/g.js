// Stage E: SQLite -> MySQL -> new SQLite on a live server, loss of the database, backup restored into another folder.
// Needs clients/mysql.sh start. OSB_RUN is the first server, <OSB_RUN>-restored is created from the backup.
const fs = require('fs'), path = require('path'), { execSync } = require('child_process'); const { sleep, check, cmd, until, join, slotOf, show, note, finish, make, RUN, logText } = require('./lib')
const SQL = __dirname + '/../../.tools/mysql/mysql-8.4.7-macos15-arm64/bin/mysql --no-defaults -uroot -S /tmp/osb-mysql.sock'
process.env.OSB_RUN = process.env.OSB_RUN || 'run'; process.env.OMNESS_DB_USER = 'root'; process.env.OMNESS_DB_PASSWORD = ''
const sh = c => execSync(c, { env: process.env, stdio: ['ignore', 'pipe', 'pipe'] }).toString().trim(), srv = (a, run) => sh(`OSB_RUN=${run || process.env.OSB_RUN} python3 ${__dirname}/server.py ${a}`)
const CFG = RUN + '/plugins/OmnessSkyBlock/', edit = x => fs.writeFileSync(CFG + 'config.yml', x(fs.readFileSync(CFG + 'config.yml', 'utf8')))
const newest = () => { const l = fs.readdirSync(CFG + 'backups').filter(d => /^\d/.test(d)).sort(); return CFG + 'backups/' + l[l.length - 1] }
async function restore (last, money, kind, change) { // data.db of a backup is always SQLite, whatever storage was in use
  const R2 = process.env.OSB_RUN + '-restored', D = path.join(__dirname, '..', R2); fs.rmSync(D, { recursive: true, force: true }); fs.mkdirSync(D + '/plugins/OmnessSkyBlock/data', { recursive: true })
  for (const f of ['server.properties', 'eula.txt', 'bukkit.yml', 'spigot.yml', 'config', 'cache', 'libraries', 'versions']) if (fs.existsSync(RUN + '/' + f)) sh(`cp -Rc ${RUN}/${f} ${D}/`)
  sh(`cp ${RUN}/plugins/OmnessSkyBlock-*.jar ${D}/plugins/`); const layout = fs.existsSync(RUN + '/omness_islands') ? '' : fs.readdirSync(RUN).filter(x => fs.existsSync(RUN + '/' + x + '/dimensions')).map(x => x + '/dimensions/minecraft')[0]; fs.mkdirSync(D + '/' + layout, { recursive: true }); sh(`cp -R ${last}/worlds/* ${D}/${layout}/`)
  for (const f of fs.readdirSync(last)) if (!['worlds', 'data.db'].includes(f)) sh(`cp -R ${last}/${f} ${D}/plugins/OmnessSkyBlock/`); fs.copyFileSync(last + '/data.db', D + '/plugins/OmnessSkyBlock/data/omness.db')
  if (change) fs.writeFileSync(D + '/plugins/OmnessSkyBlock/config.yml', change(fs.readFileSync(D + '/plugins/OmnessSkyBlock/config.yml', 'utf8')))
  srv('start', R2); await sleep(1500); const read = async c => { const f = D + '/console.log', q = fs.readFileSync(f, 'utf8').length; fs.appendFileSync(D + '/in.fifo', c + '\n'); await sleep(900); return fs.readFileSync(f, 'utf8').slice(q).split('\n').map(l => l.replace(/^\[[^\]]*\]: /, '')).filter(Boolean).join('\n').replace(/OmnessSkyBlock \| /g, '') }
  const rest = await read('osb inspect Vesna'); check('REC-02', kind + ' backup: restored server shows the state of the backup', rest === money, rest); const a = await join('Vesna'); a.chat('/is home'); await sleep(2500); check('REC-02', kind + ' backup: player returns to the island', Math.abs(a.entity.position.y - 20) < 0.6 && a.blockAt(a.entity.position.offset(0, -0.5, 0)).name !== 'air', `${a.entity.position}`)
  a.chat('/garden'); await sleep(3000); const { read: rs, compare } = require('./schem'); const ox = Math.round(a.entity.position.x / 512) * 512, oz = Math.round(a.entity.position.z / 512) * 512; await read(`execute in minecraft:omness_garden run tp Vesna ${ox} 103 ${oz + 104}`); await sleep(2500); const c = compare(a, rs('farms/potato'), ox - 50, 100, oz + 54, [0, 0, 0, 99, 12, 99], (x, y, z, wnt, q) => q && (q.name === 'potatoes' && /potatoes/.test(wnt) || q.name === 'farmland' && /farmland/.test(wnt))); check('REC-02', kind + ' backup: plot B3 matches its crop in the world', c.bad === 0, `${c.bad} of ${c.n} ${c.first.join(' ; ')}`)
  a.quit(); srv('stop', R2);
}
;(async () => {
  let a = await join('Vesna'), b = await join('Branko'); check('MIG-01', 'island', await make(a, /Dvorac/)); await a.say('/is invite Branko'); if (a.currentWindow) await a.press(slotOf(a.currentWindow, /^Potvrdi/)); await b.say('/is accept Vesna')
  a.chat('/garden'); await until(async () => /Vrt: READY/.test(await cmd('osb inspect Vesna')), 60000, 1000)
  await cmd('osb coins Vesna 12345 test'); await cmd('osb farming-xp Vesna 777 test'); await cmd('osb stock Vesna OAK_PLANKS 321 test'); await a.say('/is setwarp trg')
  let w = await a.win('/garden menu'); w = await a.press(slotOf(w, /Parcela B3/)); w = await a.press(slotOf(w, /Otključaj/)); w = await a.press(slotOf(w, /^Potvrdi/), 0, 0, 900); w = await a.press(slotOf(w, /Izgradi/)); w = await a.press(1); w = await a.press(slotOf(w, /^Potvrdi/), 0, 0, 900); const n = a.chatLog.length; await a.press(slotOf(w, /^Potvrdi/), 0, 0, 0); await a.heard(/Farma izgrađena/, 30000, n); await a.shut()
  const see = async () => (await cmd('osb inspect Vesna', 700)).replace(/OmnessSkyBlock \| /g, ''); const first = await see(); note(first)
  // --- to MySQL
  sh(`${SQL} -e "DROP DATABASE IF EXISTS osb_live; CREATE DATABASE osb_live"`)
  a.quit(); b.quit(); srv('stop'); edit(t => t.replace(/host: localhost/, 'host: 127.0.0.1').replace(/port: 3306/, 'port: 33099').replace(/database: omness\b/, 'database: osb_live').replace(/tls: true/, 'tls: false')); srv('start'); await sleep(1000)
  const c1 = await cmd('osb migrate mysql check', 3000); check('MIG-01', 'empty target accepted', !/ne mo|nije|gre[sš]/i.test(c1), c1); const r1 = await cmd('osb migrate mysql run', 9000); check('MIG-01', 'copied and compared', /storage.type: mysql/.test(r1), r1)
  const frozen = await cmd('osb coins Vesna 1 test'); check('MIG-01', 'changes stay closed until the restart', !/\+1/.test(frozen) && (await see()) === first, frozen)
  srv('stop'); edit(t => t.replace(/type: sqlite/, 'type: mysql')); srv('start'); await sleep(800); check('MIG-01', 'same island on MySQL', (await see()) === first, await see())
  const from = logText().length; await cmd('osb migrate sqlite check', 500); const again = await until(() => (logText().slice(from).match(/.*not empty.*/i) || [])[0], 20000, 300); check('MIG-01', 'non-empty target refused', again, again)
  note(await cmd('osb backup', 8000)); const onMysql = newest(); check('REC-02', 'backup made while MySQL is in use', fs.existsSync(onMysql + '/data.db') && fs.existsSync(onMysql + '/worlds'), fs.readdirSync(onMysql).join(' '))
  // --- outage
  a = await join('Vesna'); fs.renameSync(CFG + 'data/omness.db', CFG + 'data/before.db'); sh(`zsh ${__dirname}/mysql.sh stop`); await sleep(1500); const refused = []
  for (let i = 0; i < 5; i++) { const k = a.chatLog.length; w = await a.win('/is upgrades'); let step = 'no menu'; if (w) { w = await a.press(slotOf(w, /Cijena/)); step = 'no confirmation'; if (w && slotOf(w, /^Potvrdi/) >= 0) { step = 'confirmed'; await a.press(slotOf(w, /^Potvrdi/), 0, 0, 0); await a.heard(/Baza nije dostupna/, 10000, k) } } refused.push([step, a.chatLog.slice(k).join(' / ')]); await a.shut() }
  check('DB-03', 'five purchases without MySQL are each refused with a message', refused.every(([s, t]) => s === 'confirmed' && /Baza nije dostupna/.test(t) && !/kupljena|Razina/.test(t)), JSON.stringify(refused)); check('DB-03', 'no parallel SQLite', !fs.existsSync(CFG + 'data/omness.db'))
  sh(`zsh ${__dirname}/mysql.sh start`); const back = await until(async () => { const o = await cmd('osb coins Vesna 5 test', 1500); return /\+5/.test(o) && o }, 60000, 1000); check('DB-03', 'works again after MySQL returns', back, back); await cmd('osb coins Vesna -5 test', 1200); const money = await see(); check('DB-03', 'one outcome for the interrupted purchase', money === first || /Novčići: 1/.test(money), money)
  // --- back to a new SQLite
  a.quit(); const r2 = await cmd('osb migrate sqlite run', 9000); check('MIG-01', 'back to a new SQLite file', /storage.type: sqlite/.test(r2), r2); srv('stop'); edit(t => t.replace(/type: mysql/, 'type: sqlite')); srv('start'); await sleep(800); check('MIG-01', 'same island on the new SQLite', (await see()) === money, await see())
  // --- both backups restored into another folder: the one made while MySQL was in use and one made on SQLite
  const r3 = await cmd('osb backup', 8000); note(r3); const last = newest(); check('REC-02', 'backup folder has data, worlds and configuration', fs.existsSync(last + '/data.db') && fs.existsSync(last + '/worlds') && fs.existsSync(last + '/config.yml'), fs.readdirSync(last).join(' '))
  await cmd('osb coins Vesna 999 after-backup'); srv('stop'); note(sh(`ls ${last}/worlds`)); await restore(last, money, 'SQLite'); await restore(onMysql, first, 'MySQL', t => t.replace(/type: mysql/, 'type: sqlite')); finish('stage-e-data')
})().catch(e => { note('CRASH ' + e.stack + (e.stderr || '')); finish('stage-e-data') })
