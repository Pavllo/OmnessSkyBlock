package net.omnessempire.skyblock.world;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.game.Game;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

/** Block value and spawner count: small changes live, and a slow chunk by chunk recount against drift. */
public final class Ranking {
    private static final class Live { long worth, spawners; boolean dirty, drift = true; }
    private final class Scan { UUID id; Deque<long[]> todo = new ArrayDeque<>(); Set<Long> done = new HashSet<>(); long worth, spawners; boolean busy; }
    private final OmnessSkyBlock pl;
    private final Map<UUID, Live> live = new HashMap<>();
    private final Deque<UUID> queue = new ArrayDeque<>();
    private Scan scan;
    private int ticks;

    public Ranking(OmnessSkyBlock pl) { this.pl = pl; }

    private Live live(IslandState s) { return live.computeIfAbsent(s.id, k -> { Live l = new Live(); l.worth = s.worth; l.spawners = s.spawnerCount; return l; }); }

    /** Called for one changed block in an island zone. */
    public void changed(IslandState s, Block b, Material from, Material to) {
        long d = pl.cfg.worth.getOrDefault(to.name(), 0L) - pl.cfg.worth.getOrDefault(from.name(), 0L);
        int sp = (to == Material.SPAWNER ? 1 : 0) - (from == Material.SPAWNER ? 1 : 0);
        Live l = live(s);
        l.drift = true;
        if (d == 0 && sp == 0) return;
        l.worth += d; l.spawners = Math.max(0, l.spawners + sp); l.dirty = true;
        if (scan != null && scan.id.equals(s.id) && scan.done.contains(key(b.getX() >> 4, b.getZ() >> 4))) { scan.worth += d; scan.spawners += sp; }
    }

    public long worth(IslandState s) { return Math.max(0, live(s).worth - s.counters.getOrDefault("worth.base", 0L)); }
    public long spawners(IslandState s) { return live(s).spawners; }

    public List<IslandState> top() { return pl.store.all().stream().filter(s -> s.status.equals("READY")).sorted(java.util.Comparator.comparingLong(this::worth).reversed().thenComparing(s -> s.created)).toList(); }
    public int place(IslandState s) { int i = 1; for (IslandState o : top()) { if (o.id.equals(s.id)) return i; i++; } return i; }

    public void recount(UUID id) { if (!queue.contains(id) && (scan == null || !scan.id.equals(id))) queue.add(id); }
    public boolean counting(UUID id) { return queue.contains(id) || scan != null && scan.id.equals(id); }

    private static long key(int x, int z) { return (long) x << 32 | z & 0xffffffffL; }

    public void second() {
        if (!pl.cfg.on("ranking") && !pl.cfg.on("spawner-limit")) return;
        if (++ticks % 60 == 0) save();
        if (ticks % 1800 == 5) for (IslandState s : pl.store.all()) if (s.status.equals("READY") && live(s).drift) recount(s.id);
        for (int i = 0; i < 8; i++) step();
    }

    private void step() {
        if (scan == null) {
            IslandState s = pl.store.island(queue.poll());
            if (s == null || !s.status.equals("READY")) return;
            scan = new Scan();
            scan.id = s.id;
            int r = Game.radius(s, pl.cfg);
            for (World w : new World[]{pl.worlds.islands, pl.worlds.nether, pl.worlds.end}) {
                if (w == null) continue;
                int x = pl.worlds.centerX(w, s.grid), z = pl.worlds.centerZ(w, s.grid), k = w.equals(pl.worlds.islands) ? 0 : w.equals(pl.worlds.nether) ? 1 : 2;
                for (int cx = x - r >> 4; cx <= x + r >> 4; cx++) for (int cz = z - r >> 4; cz <= z + r >> 4; cz++) scan.todo.add(new long[]{k, cx, cz, x, z, r});
            }
            return;
        }
        if (scan.busy) return;
        Scan c = scan;
        long[] t = c.todo.poll();
        if (t == null) {
            IslandState s = pl.store.island(c.id);
            scan = null;
            if (s == null) return;
            Live l = live(s);
            if (l.worth != c.worth || l.spawners != c.spawners) l.dirty = true;
            l.worth = c.worth; l.spawners = c.spawners; l.drift = false;
            return;
        }
        World w = t[0] == 0 ? pl.worlds.islands : t[0] == 1 ? pl.worlds.nether : pl.worlds.end;
        int cx = (int) t[1], cz = (int) t[2];
        if (!w.isChunkGenerated(cx, cz)) return;
        c.busy = true;
        w.getChunkAtAsync(cx, cz, false).whenComplete((ch, e) -> pl.sync(() -> {
            if (ch == null) { c.busy = false; return; }
            ChunkSnapshot snap = ch.getChunkSnapshot(false, false, false);
            c.done.add(key(cx, cz));
            // Blocks of a mining cube come back for free, so they are never part of the island value.
            IslandState is = pl.store.island(c.id);
            List<int[]> cubes = is == null || t[0] != 0 ? List.of() : is.cubes.values().stream().filter(IslandState.Cube::placed).map(q -> { int[] a = net.omnessempire.skyblock.game.PlayRules.corner(q.spot()); return new int[]{a[0], a[1], a[2], q.side()}; }).toList();
            CompletableFuture.supplyAsync(() -> count(snap, w, t, cubes)).whenComplete((v, x) -> pl.sync(() -> { if (v != null) { c.worth += v[0]; c.spawners += v[1]; } c.busy = false; }));
        }));
    }

    private long[] count(ChunkSnapshot s, World w, long[] t, List<int[]> cubes) {
        long worth = 0, sp = 0;
        for (int y = w.getMinHeight(); y < w.getMaxHeight(); y++) {
            int sec = y - w.getMinHeight() >> 4;
            if (s.isSectionEmpty(sec)) { y = (sec + 1 << 4) + w.getMinHeight() - 1; continue; }
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                if (Math.abs(s.getX() * 16 + x - t[3]) > t[5] || Math.abs(s.getZ() * 16 + z - t[4]) > t[5]) continue;
                Material m = s.getBlockType(x, y, z);
                if (m.isAir()) continue;
                int bx = s.getX() * 16 + x, by = y, bz = s.getZ() * 16 + z;
                if (!cubes.isEmpty() && cubes.stream().anyMatch(q -> bx >= q[0] && bx < q[0] + q[3] && by >= q[1] && by < q[1] + q[3] && bz >= q[2] && bz < q[2] + q[3])) continue;
                if (m == Material.SPAWNER) sp++;
                worth += pl.cfg.worth.getOrDefault(m.name(), 0L);
            }
        }
        return new long[]{worth, sp};
    }

    public void save() {
        for (var e : live.entrySet()) {
            Live l = e.getValue();
            if (!l.dirty || pl.store.island(e.getKey()) == null) continue;
            l.dirty = false;
            long w = l.worth, n = l.spawners;
            pl.store.change(e.getKey(), "worth:" + UUID.randomUUID(), "worth", null, t -> { t.s.worth = w; t.s.spawnerCount = n; return null; });
        }
    }
}
