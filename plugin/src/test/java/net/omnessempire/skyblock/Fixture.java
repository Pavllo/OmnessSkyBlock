package net.omnessempire.skyblock;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.omnessempire.skyblock.config.ConfigFiles;
import net.omnessempire.skyblock.config.Settings;
import net.omnessempire.skyblock.data.Database;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.data.Store;
import net.omnessempire.skyblock.game.Game;

/** Shared helpers: shipped configuration, one storage and a clock that tests move by hand. */
public final class Fixture implements AutoCloseable {
    public static final Path RES = Path.of("src/main/resources");
    public static final long START = java.time.ZonedDateTime.of(2026, 3, 10, 12, 0, 0, 0, java.time.ZoneId.of("Europe/Zagreb")).toInstant().toEpochMilli();

    public static Map<String, String> files() throws Exception {
        Map<String, String> m = new LinkedHashMap<>();
        for (String f : ConfigFiles.FILES) m.put(f, Files.readString(RES.resolve(f)));
        try (var s = Files.list(RES.resolve("misije"))) { for (Path p : s.sorted().toList()) m.put("misije/" + p.getFileName(), Files.readString(p)); }
        return m;
    }
    public static Settings settings() { try { return new Settings(files()); } catch (Exception e) { throw new IllegalStateException(e); } }
    /** Shipped configuration with one text replaced. */
    public static Settings with(String file, String from, String to) throws Exception {
        Map<String, String> m = files();
        if (!m.get(file).contains(from)) throw new IllegalStateException("text not found: " + from);
        m.put(file, m.get(file).replace(from, to));
        return new Settings(m);
    }

    public final AtomicLong clock = new AtomicLong(START);
    public Settings c = settings();
    public final Store store;
    public final UUID a = UUID.randomUUID(), b = UUID.randomUUID();
    public UUID island;

    public Fixture(Database db) throws Exception { store = new Store(db, clock::get); store.open(); }

    public IslandState create(UUID owner, String name) throws Exception {
        IslandState s = new IslandState();
        s.id = UUID.randomUUID(); s.owner = owner;
        return get(store.create(UUID.randomUUID().toString(), s, t -> { Game.setup(t, c, name); t.s.plots.put("B1", new IslandState.Plot(IslandState.PlotState.ACTIVE, "wheat", null, 1, null)); t.s.garden = "READY"; }));
    }
    public Fixture start() throws Exception { island = create(a, "Ana").id; return this; }
    public IslandState s() { return store.island(island); }

    public <T> CompletableFuture<T> later(UUID who, Function<Store.Tx, T> f) { return store.change(island, UUID.randomUUID().toString(), "test", who, f); }
    public <T> T run(UUID who, Function<Store.Tx, T> f) throws Exception { return get(later(who, f)); }
    public void give(long coins, long xp) throws Exception { run(null, t -> { Game.addCoins(t, coins, "test"); Game.addXp(t, c, xp, "test"); return 0; }); }

    /** Reject key of a refused change, and proof that nothing moved. */
    public Reject refused(UUID who, Function<Store.Tx, ?> f) throws Exception {
        var before = s().rows();
        try { run(who, f); } catch (Reject r) {
            if (!before.equals(s().rows())) throw new AssertionError("a refused change altered the island");
            return r;
        }
        throw new AssertionError("change was accepted");
    }

    public static <T> T get(CompletableFuture<T> f) throws Exception {
        try { return f.get(60, java.util.concurrent.TimeUnit.SECONDS); }
        catch (ExecutionException e) { Throwable x = e.getCause() instanceof CompletionException c ? c.getCause() : e.getCause(); if (x instanceof Exception y) throw y; throw e; }
    }
    @Override public void close() { store.close(); }
}
