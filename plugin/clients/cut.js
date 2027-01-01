// Stands between the plugin and MySQL: cut.js <port> <MySQL port>. A number n on the input lets the n-th COMMIT from now reach MySQL
// and breaks the connection before the answer comes back. The change is stored then, but the plugin cannot know it.
// The offer of an encrypted connection is taken out of the greeting, otherwise a COMMIT could not be recognised here.
const net = require('net'); let left = 0
const plain = d => { d = Buffer.from(d); d[d.indexOf(0, 5) + 15] &= ~0x08; return d } // version text, 0, thread 4, salt 8, 0, then the flags: CLIENT_SSL is 0x0800
process.stdin.on('data', d => { left = +d }).on('end', () => process.exit()) // ends together with the test
net.createServer(a => {
  const b = net.connect(+process.argv[3], '127.0.0.1'); let cut = false, first = true
  a.on('data', d => { if (left > 0 && d.length < 24 && /COMMIT$/i.test(d.toString('latin1')) && --left === 0) cut = true; b.write(d) })
  b.on('data', d => { if (first) { first = false; d = plain(d) } if (!cut) return a.write(d); a.destroy(); b.destroy(); console.log('cut') })
  for (const [x, y] of [[a, b], [b, a]]) x.on('error', () => {}).on('close', () => y.destroy())
}).listen(+process.argv[2], '127.0.0.1', () => console.log('ready'))
