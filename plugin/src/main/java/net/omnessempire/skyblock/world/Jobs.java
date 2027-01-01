package net.omnessempire.skyblock.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import net.omnessempire.skyblock.config.Settings;
import net.omnessempire.skyblock.schem.Schematic;
import net.omnessempire.skyblock.world.Templates.Template;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Banner;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Sign;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.data.BlockData;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * All large world changes. Chunks are loaded asynchronously, blocks are placed in small slices inside one
 * global budget, and islands take turns. Repeating a finished step changes nothing, so an interrupted job is
 * simply run again.
 */
public final class Jobs {
    /** Decides what an existing world cell does with a template block. */
    public interface Filter { boolean place(int x, int y, int z, int phase); }

    /** One chunk of a template. Coordinates are template local, origin is added once. */
    private final class Part {
        final World w; final int cx, cz; final Template t; final int ox, oy, oz; final boolean clear, compare; final Filter f; final int clearTo;
        CompletableFuture<Chunk> chunk; CompletableFuture<Integer> check; volatile int[] cells; Chunk loaded; int at; int tries;
        Part(World w, int cx, int cz, Template t, int ox, int oy, int oz, boolean clear, int clearTo, boolean compare, Filter f) {
            this.w = w; this.cx = cx; this.cz = cz; this.t = t; this.ox = ox; this.oy = oy; this.oz = oz; this.clear = clear; this.clearTo = clearTo; this.compare = compare; this.f = f;
        }

        void request() {
            inFlight++;
            chunk = w.getChunkAtAsync(cx, cz, true).thenCompose(c -> {
                CompletableFuture<Chunk> r = new CompletableFuture<>();
                Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> { try { cells = prepare(); r.complete(c); } catch (Throwable e) { r.completeExceptionally(e); } });
                return r;
            });
            chunk.whenComplete((c, e) -> sync(() -> { inFlight--; if (c != null && !closed) { hold(c, 1); loaded = c; peakChunks = Math.max(peakChunks, ++held); } }));
        }

        /** Bottom up, supports before water before plants. */
        private int[] prepare() {
            Schematic s = t.s();
            int x0 = Math.max(s.offX, cx * 16 - ox), x1 = Math.min(s.maxX(), cx * 16 + 15 - ox), z0 = Math.max(s.offZ, cz * 16 - oz), z1 = Math.min(s.maxZ(), cz * 16 + 15 - oz);
            int top = clear ? Math.max(clearTo, s.maxY()) : s.maxY();
            int[] a = new int[(x1 - x0 + 1) * (z1 - z0 + 1) * (top - s.offY + 1) * 2];
            int n = 0;
            for (int phase = clear ? -1 : 0; phase < 3; phase++)
                for (int k = 0; k <= top - s.offY; k++) {
                    int y = phase == -1 ? top - k : s.offY + k;          // old plants are removed from the top
                    for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
                        int id = y > s.maxY() ? 0 : s.blocks[s.at(x, y, z)];
                        boolean air = y > s.maxY() || t.data()[id].getMaterial().isAir();
                        if (phase == -1 ? !air : air || t.phase()[id] != phase) continue;
                        if (f != null && !f.place(x, y, z, Math.max(0, phase))) continue;
                        a[n++] = (x + ox & 15) | (z + oz & 15) << 4 | (y + oy - w.getMinHeight()) << 8;
                        a[n++] = air ? -1 : id;
                    }
                }
            return Arrays.copyOf(a, n);
        }

        /** Places up to max blocks and returns how many cells were handled. */
        int run(int max, long until) {
            int n = 0;
            while (n < max && at < cells.length) {
                int p = cells[at], id = cells[at + 1];
                at += 2; n++;
                Block b = loaded.getBlock(p & 15, (p >>> 8) + w.getMinHeight(), p >>> 4 & 15);
                BlockData d = id < 0 ? AIR : t.data()[id];
                if (id < 0) { if (b.getType().isAir()) continue; }
                else if (compare && b.getBlockData().equals(d)) continue;
                b.setBlockData(d, false);
                changed++;
                if ((n & 15) == 0 && System.nanoTime() > until) break;
            }
            return n;
        }

        boolean finished() { return at >= cells.length; }

        void entities() {
            for (Schematic.BlockEntity e : t.s().blockEntities) {
                int x = e.x() + ox, z = e.z() + oz;
                if (x >> 4 != cx || z >> 4 != cz || f != null && !f.place(e.x(), e.y(), e.z(), 2)) continue;
                blockEntity(w.getBlockAt(x, e.y() + oy, z).getState(), e);
            }
        }

        /** Compares solid and liquid blocks with the plan away from the main thread. */
        CompletableFuture<Integer> verify() {
            ChunkSnapshot snap = loaded.getChunkSnapshot(false, false, false);
            int[] c = cells;
            int min = w.getMinHeight();
            CompletableFuture<Integer> r = new CompletableFuture<>();
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                int bad = 0;
                for (int i = 0; i < c.length; i += 2) {
                    int id = c[i + 1];
                    Material m = snap.getBlockType(c[i] & 15, (c[i] >>> 8) + min, c[i] >>> 4 & 15);
                    if (id >= 0 && t.phase()[id] < 2 && m != t.data()[id].getMaterial() && !natural(t.data()[id].getMaterial(), m)) bad++;
                }
                r.complete(bad);
            });
            return r;
        }

        void release() { if (loaded != null) { hold(loaded, -1); loaded = null; held--; } cells = null; }
    }

    private static boolean natural(Material want, Material is) {
        Set<Material> soil = Set.of(Material.GRASS_BLOCK, Material.DIRT, Material.PODZOL, Material.MYCELIUM);
        return soil.contains(want) && soil.contains(is);
    }

    public final class Task {
        public final String id; public final UUID island; public final String label;
        private final Deque<Object> steps = new ArrayDeque<>();
        private final CompletableFuture<Void> done = new CompletableFuture<>();
        private final Deque<Part> open = new ArrayDeque<>();
        /** Finished chunks whose comparison with the plan is still running. */
        private final Deque<Part> checking = new ArrayDeque<>();
        private int gate;
        private CompletableFuture<?> waiting;
        private long progressAt = System.currentTimeMillis();
        public final long created = System.currentTimeMillis();
        public long started;
        private int total, finished;
        /** Blocks that really had to be changed. */
        public long changes;
        Task(String id, UUID island, String label) { this.id = id; this.island = island; this.label = label; }

        public Task paste(World w, Template t, int ox, int oy, int oz, boolean clear, int clearTo, boolean compare, Filter f, Comparable2 order) {
            Schematic s = t.s();
            List<int[]> l = new ArrayList<>();
            for (int cx = s.offX + ox >> 4; cx <= s.maxX() + ox >> 4; cx++) for (int cz = s.offZ + oz >> 4; cz <= s.maxZ() + oz >> 4; cz++) if (order == null || order.rank(cx, cz) >= 0) l.add(new int[]{cx, cz});
            if (order != null) l.sort(java.util.Comparator.comparingDouble(c -> order.rank(c[0], c[1])));
            for (int[] c : l) { steps.add(new Part(w, c[0], c[1], t, ox, oy, oz, clear, clearTo, compare, f)); total++; }
            return this;
        }
        /** Runs on the main thread after all earlier blocks. The job waits for the returned future. */
        public Task then(Supplier<CompletableFuture<?>> r) { steps.add(r); return this; }
        /** Like then, for a result that has to be stored: it waits as long as the storage is down. */
        public Task store(Supplier<CompletableFuture<?>> r) { return then(() -> { patient = true; return r.get(); }); }
        private boolean patient;
        public CompletableFuture<Void> done() { return done; }
        public int percent() { return total == 0 ? 0 : finished * 100 / total; }
        /** Everything added so far belongs to the first stage, used for its own progress. */
        public Task stage() { gate = total; return this; }
        private boolean low, yield;
        /** Nobody waits for this job, for example a check after a crash. */
        public Task later() { low = true; return this; }
        /** The rest of a garden, once its owner is inside, lets new islands and farms go first. */
        private boolean background() { return low || gate > 0 && finished >= gate; }
        public int stagePercent() { return gate == 0 ? percent() : Math.min(100, finished * 100 / gate); }
    }

    /** Order of chunks, negative values are skipped. */
    public interface Comparable2 { double rank(int cx, int cz); }

    private record Place(UUID world, int x, int z) {}
    /** Two steps can hold the same chunk, the ticket stays until the last one is done. */
    private final java.util.Map<Place, Integer> tickets = new java.util.HashMap<>();
    private void hold(Chunk c, int by) {
        Place k = new Place(c.getWorld().getUID(), c.getX(), c.getZ());
        int n = tickets.merge(k, by, Integer::sum);
        if (n <= 0) { tickets.remove(k); c.removePluginChunkTicket(plugin); } else if (by > 0 && n == 1) c.addPluginChunkTicket(plugin);
    }

    private static final BlockData AIR = Material.AIR.createBlockData();
    private final Plugin plugin;
    private final Supplier<Settings> cfg;
    private final List<Task> active = new ArrayList<>();
    private final Deque<Task> pending = new ArrayDeque<>();
    private final BukkitTask ticker;
    private int inFlight, held, turn;
    private boolean closed;
    // metrics
    public int peakChunks, peakBlocks; public long changed, busyNanos, worstNanos;

    public Jobs(Plugin plugin, Supplier<Settings> cfg) {
        this.plugin = plugin; this.cfg = cfg;
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    private void sync(Runnable r) { if (Bukkit.isPrimaryThread()) r.run(); else if (plugin.isEnabled()) Bukkit.getScheduler().runTask(plugin, r); }

    public Task create(String id, UUID island, String label) { return new Task(id, island, label); }
    public boolean hasRoom() { return pending.size() < cfg.get().jobsPending; }
    public void submit(Task t) { pending.add(t); }
    public List<Task> tasks() { List<Task> l = new ArrayList<>(active); l.addAll(pending); return l; }
    public Task task(String id) { return tasks().stream().filter(t -> t.id.equals(id)).findFirst().orElse(null); }
    public boolean busy(UUID island) { return tasks().stream().anyMatch(t -> t.island.equals(island)); }

    private void tick() {
        Settings c = cfg.get();
        // One job per island at a time and in order. Jobs a player waits for go before the background ones.
        start(c, false);
        start(c, true);
        if (active.size() >= c.jobsActive && active.stream().noneMatch(t -> t.yield) && next(false) != null)
            active.stream().filter(Task::background).findFirst().ifPresent(t -> t.yield = true);
        if (active.isEmpty()) return;
        long start = System.nanoTime(), until = start + c.jobsMs * 1_000_000L;
        int left = c.jobsBlocks, idle = 0, used = 0;
        while (left > 0 && idle < active.size() && !active.isEmpty() && System.nanoTime() < until) {
            Task t = active.get(turn++ % active.size());
            int n;
            try { n = step(t, Math.min(left, 128), until); }
            catch (Throwable e) { finish(t, e); continue; }
            if (n == 0) idle++; else { idle = 0; left -= n; used += n; t.progressAt = System.currentTimeMillis(); }
            if (!t.patient && System.currentTimeMillis() - t.progressAt > c.jobsTimeout * 1000L) finish(t, new IllegalStateException("Job " + t.id + " made no progress for " + c.jobsTimeout + " s"));
        }
        long spent = System.nanoTime() - start;
        busyNanos += spent; worstNanos = Math.max(worstNanos, spent); peakBlocks = Math.max(peakBlocks, used);
    }

    private Task next(boolean background) {
        java.util.Set<UUID> taken = new java.util.HashSet<>();
        for (Task a : active) taken.add(a.island);
        for (Task t : pending) if (taken.add(t.island) && t.background() == background) return t;
        return null;
    }

    private void start(Settings c, boolean background) {
        for (Task t; active.size() < c.jobsActive && (t = next(background)) != null; ) { pending.remove(t); active.add(t); t.started = t.progressAt = System.currentTimeMillis(); }
    }

    @SuppressWarnings("unchecked")
    private int step(Task t, int max, long until) {
        if (t.waiting != null) {
            if (!t.waiting.isDone()) return 0;
            CompletableFuture<?> w = t.waiting;
            t.waiting = null;
            t.patient = false;
            w.join();
            t.progressAt = System.currentTimeMillis();
        }
        // Comparisons run beside the next chunks. A chunk with a difference is placed again, at most twice.
        for (Part c; (c = t.checking.peek()) != null && c.check.isDone(); ) {
            t.checking.poll();
            t.progressAt = System.currentTimeMillis();
            int bad;
            try { bad = c.check.join(); } catch (RuntimeException e) { c.release(); throw e; }
            if (bad == 0) { c.release(); t.finished++; continue; }
            if (c.tries >= 2) { c.release(); throw new IllegalStateException(bad + " blocks differ from the plan in chunk " + c.cx + "," + c.cz); }
            c.tries++; c.at = 0;
            t.open.addFirst(c);
        }
        // A background job that has to make room finishes its open chunks and goes back to the front of the queue.
        if (t.yield && t.open.isEmpty() && t.checking.isEmpty()) { t.yield = false; active.remove(t); pending.addFirst(t); return 0; }
        // Keep a few chunks ahead, never past a barrier step.
        Iterator<Object> it = t.steps.iterator();
        while (!t.yield && it.hasNext() && t.open.size() < 3 && t.open.size() + t.checking.size() < cfg.get().jobsChunks && inFlight < cfg.get().jobsChunks) {
            if (!(it.next() instanceof Part p)) break;
            it.remove(); p.request(); t.open.add(p);
        }
        Part p = t.open.peek();
        if (p == null) {
            if (t.yield || !t.checking.isEmpty()) return 0;
            Object s = t.steps.poll();
            if (s == null) { finish(t, null); return 0; }
            if (s instanceof Part q) { ((ArrayDeque<Object>) t.steps).addFirst(q); return 0; }
            t.waiting = ((Supplier<CompletableFuture<?>>) s).get();
            return 0;
        }
        if (p.chunk.isCompletedExceptionally()) p.chunk.join();
        if (p.loaded == null) return 0;
        long before = changed;
        int n = p.run(max, until);
        t.changes += changed - before;
        if (p.finished()) {
            p.entities();
            t.open.poll();
            p.check = p.verify();
            t.checking.add(p);
        }
        return n;
    }

    private void finish(Task t, Throwable e) {
        active.remove(t);
        t.open.addAll(t.checking);
        t.checking.clear();
        for (Part p : t.open) p.chunk.whenComplete((c, x) -> sync(() -> sync(p::release)));
        t.open.clear();
        if (e == null) t.done.complete(null); else t.done.completeExceptionally(e);
    }

    @SuppressWarnings("unchecked")
    private static void blockEntity(BlockState st, Schematic.BlockEntity e) {
        if (st instanceof Banner b && e.data().get("patterns") instanceof List<?> l) {
            List<Pattern> p = new ArrayList<>();
            for (Object o : l) {
                var m = (java.util.Map<String, Object>) o;
                var type = org.bukkit.Registry.BANNER_PATTERN.get(org.bukkit.NamespacedKey.fromString((String) m.get("pattern")));
                if (type != null) p.add(new Pattern(DyeColor.valueOf(((String) m.get("color")).toUpperCase(java.util.Locale.ROOT)), type));
            }
            b.setPatterns(p);
            b.update(true, false);
        } else if (st instanceof Sign s && e.data().get("front_text") instanceof java.util.Map<?, ?> f && f.get("messages") instanceof List<?> l) {
            var side = s.getSide(org.bukkit.block.sign.Side.FRONT);
            for (int i = 0; i < Math.min(4, l.size()); i++) side.line(i, net.kyori.adventure.text.Component.text(String.valueOf(l.get(i)), net.kyori.adventure.text.format.NamedTextColor.BLACK).decoration(net.kyori.adventure.text.format.TextDecoration.BOLD, i == 1));
            s.setWaxed(true);
            s.update(true, false);
        }
    }

    /** Reads a region without blocking: chunk by chunk snapshots, assembled away from the main thread. */
    public CompletableFuture<Schematic> capture(World w, int x0, int y0, int z0, int x1, int y1, int z1) {
        List<CompletableFuture<ChunkSnapshot>> l = new ArrayList<>();
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) for (int cz = z0 >> 4; cz <= z1 >> 4; cz++)
            l.add(w.getChunkAtAsync(cx, cz, true).thenApply(c -> c.getChunkSnapshot(false, false, false)));
        return CompletableFuture.allOf(l.toArray(CompletableFuture[]::new)).thenApplyAsync(v -> {
            Schematic s = new Schematic(0, 0, 0, x1 - x0, y1 - y0, z1 - z0);
            java.util.IdentityHashMap<BlockData, Short> seen = new java.util.IdentityHashMap<>();
            java.util.HashMap<BlockData, Short> ids = new java.util.HashMap<>();
            for (var f : l) {
                ChunkSnapshot c = f.join();
                int bx = c.getX() * 16, bz = c.getZ() * 16;
                for (int y = y0; y <= y1; y++) for (int z = Math.max(z0, bz); z <= Math.min(z1, bz + 15); z++) for (int x = Math.max(x0, bx); x <= Math.min(x1, bx + 15); x++) {
                    BlockData d = c.getBlockData(x - bx, y, z - bz);
                    s.blocks[s.at(x - x0, y - y0, z - z0)] = ids.computeIfAbsent(d, k -> (short) s.paletteId(k.getAsString()));
                }
            }
            return s;
        });
    }

    /** Sets everything in a square to air, section by section. */
    public Task clear(String id, UUID island, World w, int cx, int cz, int radius, Consumer<Chunk> before) {
        Task t = new Task(id, island, "CLEAR");
        for (int x = cx - radius >> 4; x <= cx + radius >> 4; x++) for (int z = cz - radius >> 4; z <= cz + radius >> 4; z++) {
            int fx = x, fz = z;
            t.total++;
            t.then(() -> {
                if (!w.isChunkGenerated(fx, fz)) { t.finished++; return CompletableFuture.completedFuture(null); }
                CompletableFuture<Void> r = new CompletableFuture<>();
                w.getChunkAtAsync(fx, fz, true).thenAccept(c -> sync(() -> {
                    c.addPluginChunkTicket(plugin);
                    before.accept(c);
                    clearChunk(w, c, w.getMaxHeight() - 1, () -> { c.removePluginChunkTicket(plugin); t.finished++; r.complete(null); });
                }));
                return r;
            });
        }
        return t;
    }

    private void clearChunk(World w, Chunk c, int fromY, Runnable done) {
        ChunkSnapshot s = c.getChunkSnapshot(false, false, false);
        int budget = cfg.get().jobsBlocks / 2;
        long until = System.nanoTime() + cfg.get().jobsMs * 1_000_000L;
        for (int y = fromY; y >= w.getMinHeight(); y--) {
            int sec = y - w.getMinHeight() >> 4;
            if (s.isSectionEmpty(sec)) { y = (sec << 4) + w.getMinHeight(); continue; }
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) if (!s.getBlockType(x, y, z).isAir()) {
                Block b = c.getBlock(x, y, z);
                if (b.getState(false) instanceof org.bukkit.inventory.InventoryHolder h) h.getInventory().clear();
                b.setBlockData(AIR, false);
                budget--;
            }
            if (budget <= 0 || System.nanoTime() > until) { int next = y - 1; Bukkit.getScheduler().runTaskLater(plugin, () -> clearChunk(w, c, next, done), 1); return; }
        }
        done.run();
    }

    public void close() {
        closed = true;
        ticker.cancel();
        for (Task t : tasks()) { for (Part p : t.open) p.release(); for (Part p : t.checking) p.release(); }
        active.clear(); pending.clear();
    }
}
