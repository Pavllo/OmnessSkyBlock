const { sleep, check, cmd, join, pos, note, finish } = require('./lib')
;(async () => {
  const a = await join('Ana'); await sleep(1500)
  const p = await pos('Ana'); check('RUN-01', 'player is back on the island after a restart', p && p[1] === 20, p)
  const i = await cmd('osb inspect Ana'); note(i); check('RUN-01', 'island survived the restart', /Vlasnik: Ana[\s\S]*Članovi: 1[\s\S]*Stanje: READY/.test(i))
  const n = a.chatLog.length; a.chat('/is create'); check('RUN-01', 'a second island is refused', await a.heard(/Već imaš otok/, 4000, n))
  a.chat('/is home'); check('RUN-01', 'home still works', await require('./lib').until(() => a.bar.some(l => /Dobro došli kući/.test(l)), 5000))
  a.quit(); finish('stage-a-restart')
})().catch(e => { note('CRASH ' + e.stack); finish('stage-a-restart') })
