// Independent reader of Sponge v3 files and comparison with the blocks a client really received.
const fs = require('fs'), path = require('path'), zlib = require('zlib'), nbt = require('prismarine-nbt'), { Vec3 } = require('vec3')
function read (id, file) {
  const s = nbt.simplify(nbt.parseUncompressed(zlib.gunzipSync(fs.readFileSync(file || path.join(__dirname, '..', 'build/resources/main/schematics', id + '.schem'))))), r = s.Schematic || s
  const names = []; for (const [k, v] of Object.entries(r.Blocks.Palette)) names[v] = k
  const d = Buffer.from(r.Blocks.Data), o = []; let i = 0
  while (i < d.length) { let v = 0, sh = 0, c; do { c = d[i++]; v |= (c & 127) << sh; sh += 7 } while (c & 128); o.push(v) }
  const [W, H, L] = [r.Width, r.Height, r.Length], f = [...r.Offset]
  return { W, H, L, off: f, at: (x, y, z) => { x -= f[0]; y -= f[1]; z -= f[2]; return x < 0 || y < 0 || z < 0 || x >= W || y >= H || z >= L ? 'minecraft:air' : names[o[(y * L + z) * W + x]] } }
}
const split = s => { const m = s.match(/^minecraft:([a-z_0-9]+)(?:\[(.*)\])?$/); return [m[1], Object.fromEntries((m[2] || '').split(',').filter(Boolean).map(x => x.split('=')))] }
const cache = new Map()
function same (b, want) { // block of the client against a state string
  if (!b) return false
  const k = b.stateId + want; if (cache.has(k)) return cache.get(k)
  const [n, p] = split(want), q = b.getProperties(); const r = b.name === n && Object.entries(p).every(([a, v]) => String(q[a]) === v); cache.set(k, r); return r
}
// skip(x,y,z,want,block) marks cells that may differ
function compare (bot, t, ox, oy, oz, [x0, y0, z0, x1, y1, z1], skip = () => false) {
  let n = 0, bad = 0; const first = []
  for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) for (let x = x0; x <= x1; x++) {
    const w = t.at(x, y, z), b = bot.blockAt(new Vec3(ox + x, oy + y, oz + z), false); n++
    if (!same(b, w) && !skip(x, y, z, w, b)) { bad++; if (first.length < 4) first.push(`${x},${y},${z} ${b ? b.name + JSON.stringify(b.getProperties()) : 'not loaded'} != ${w}`) }
  }
  return { n, bad, first }
}
module.exports = { read, compare, same }
