// ECO-01 with a test double of the Vault service (clients/vault), not with the real Vault plugin.
const { sleep, check, cmd, join, show, slotOf, note, finish, make } = require('./lib')
;(async () => {
  const a = await join('Vesna'); check('ECO-01', 'island', await make(a, /Dvorac/))
  const coins = async () => +(await cmd('osb inspect Vesna', 500)).match(/Novčići: ([\d.]+)/)[1].replace(/\./g, ''), eco = async m => (await cmd('testeco ' + m, 400)).match(/charged ([\d.]+)/)?.[1]
  const pay = async n => { await a.shut(); let w = await a.win('/is bank'); const s = slotOf(w, /Uplata novca/); if (s < 0) return 'no button'; await a.press(s, 0, 0, 500); const k = a.chatLog.length; await a.say(String(n), 700); w = a.currentWindow; if (!w) return a.chatLog.slice(k).join(' / '); await a.press(slotOf(w, /^Potvrdi/), 0, 0, 0); a.press(slotOf(w, /^Potvrdi/), 0, 0, 0); await sleep(1200); return a.chatLog.slice(k).join(' / ') }
  let t = await pay(250); check('ECO-01', 'paid once, also on a double click', await coins() === 250 && await eco('ok') === '250.0', t)
  await eco('refuse'); t = await pay(100); check('ECO-01', 'refused payment changes nothing', await coins() === 250 && /odbijena/.test(t), t)
  await eco('crash'); t = await pay(70); const jobs = await cmd('osb jobs'); const id = (jobs.match(/vault:[0-9a-f-]+/) || [])[0]; check('ECO-01', 'unclear result is kept for a check and not repeated', await coins() === 250 && await eco('ok') === '320.0' && /UNCLEAR/.test(jobs), t + ' :: ' + jobs)
  note(await cmd(`osb retry ${id} paid`, 900)); check('ECO-01', 'administrator settles it once', await coins() === 320, await coins()); note(await cmd(`osb retry ${id} paid`, 900)); check('ECO-01', 'second settlement has no effect', await coins() === 320, await coins())
  await eco('gone'); const w = await (await a.shut(), a.win('/is bank')); check('ECO-01', 'button disappears with the provider, bank still works', w && slotOf(w, /Uplata novca/) < 0, show(w).split('\n')[0]); await eco('back'); t = await pay(5); check('ECO-01', 'works again after the provider returns', await coins() === 325, t)
  a.quit(); finish('stage-e-vault')
})().catch(e => { note('CRASH ' + e.stack); finish('stage-e-vault') })
