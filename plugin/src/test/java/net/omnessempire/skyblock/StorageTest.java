package net.omnessempire.skyblock;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.omnessempire.skyblock.data.*;
import net.omnessempire.skyblock.data.IslandState.*;
import net.omnessempire.skyblock.game.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** DB-01, DB-02, DB-03 and MIG-01 on a real SQLite file. MySqlTest repeats all of it on MySQL 8. */
class StorageTest {
    @TempDir Path dir;
    protected Database open(String name) throws Exception { return Database.sqlite(dir.resolve(name + ".db")); }
    /** Makes the next statements fail the way a lost storage does. */
    protected void breakStorage(Fixture f) throws Exception { Fixture.get(f.store.withDatabase(d -> { d.run("ALTER TABLE osb_ledger RENAME TO osb_gone", List.of()); d.commit(); return 0; })); }
    protected void repairStorage(Fixture f) throws Exception { Fixture.get(f.store.withDatabase(d -> { d.run("ALTER TABLE osb_gone RENAME TO osb_ledger", List.of()); d.commit(); return 0; })); }

    static void fill(Fixture f) throws Exception {
        f.run(null, t -> { Game.join(t, f.c, f.a, f.b, "Žarko đČ"); return 0; });
        f.run(f.a, t -> {
            Game.setRole(t, f.b, Role.MANAGER); Game.setPerm(t, Role.MEMBER, Perm.SELL, true); Game.ban(t, UUID.randomUUID(), "Zlo");
            t.s.name = "Šumski dvor"; t.s.homeX = 1.5; t.s.homeY = 20; t.s.homeZ = -3.25; t.s.homeYaw = 90; t.s.homeSet = true; t.s.locked = false; t.s.type = "ice"; t.s.status = "READY";
            t.s.warps.put("farma", new Warp(1, 20, 2, 3, 4, true)); t.s.upgrades.put("radius", 2); t.s.worth = 77; t.s.spawnerCount = 1; t.s.skinAt = 5;
            Game.addCoins(t, 900, "test"); Game.addXp(t, f.c, 1200, "test"); Game.pay(t, f.c, 0, 300, "test");
            t.s.mail.put("m", new Mail(f.b.toString(), "BREAD", 3));
            return 0;
        });
        f.run(f.b, t -> Game.issueTool(t, f.c));
        f.run(f.b, t -> Game.harvest(t, f.c, new Game.Batch("h", f.b, Map.of("wheat", 70L), Map.of("WHEAT", 70L), 70)));
        f.run(f.a, t -> Game.order(t, f.c, "first_wheat"));
        Fixture.get(f.store.savePlayer(new Store.PlayerRow(f.b, "Žarko đČ", "en", true, "stone_mason")));
        Fixture.get(f.store.audit(null, "test"));
        f.run(null, t -> { t.s.plots.put("B3", new Plot(PlotState.EMPTY, null, null, 1, null)); t.s.licenses.add("potato"); Game.addStock(t, "OAK_PLANKS", 16); return 0; });
        f.run(f.a, t -> Game.reserveBuild(t, f.c, "B3", "potato", "job-1", 1, 350));
    }

    @Test void db01_reloadKeepsEveryField() throws Exception {
        Fixture f = new Fixture(open("a")).start();
        fill(f);
        UUID other = f.create(UUID.randomUUID(), "Drugi").id;
        Fixture.get(f.store.withDatabase(d -> { d.migrate(); d.migrate(); return 0; }));
        var one = f.s().rows(); var two = f.store.island(other).rows();
        f.close();
        Fixture g = new Fixture(open("a"));
        assertEquals(one, g.store.island(f.island).rows());
        assertEquals(two, g.store.island(other).rows());
        assertNotEquals(g.store.island(other).grid, g.store.island(f.island).grid);
        assertEquals("en", g.store.player(f.b).lang()); assertTrue(g.store.player(f.b).teamChat());
        assertEquals("job-1", Fixture.get(g.store.jobs("RESERVED")).getFirst().id());
        long sum = 0;
        for (Object[] r : Fixture.get(g.store.ledger(f.island, "COINS", 1000))) sum += ((Number) r[5]).longValue();
        assertEquals(g.store.island(f.island).coins, sum, "ledger adds up to the balance");
        g.close();
    }

    private static int[] race(List<CompletableFuture<?>> l) throws Exception {
        int ok = 0, no = 0;
        for (var x : l) try { Fixture.get(x); ok++; } catch (Reject r) { no++; }
        return new int[]{ok, no};
    }

    @Test void db02_simultaneousRequestsHaveOneEffect() throws Exception {
        Fixture f = new Fixture(open("b")).start();
        f.run(null, t -> { Game.join(t, f.c, f.a, f.b, "B"); return 0; });
        f.run(f.a, t -> { Game.setRole(t, f.b, Role.MANAGER); return 0; });
        f.give(5000, 1000);
        assertArrayEquals(new int[]{1, 1}, race(List.of(f.later(f.a, t -> Game.unlockPlot(t, f.c, "A1", 60)), f.later(f.b, t -> Game.unlockPlot(t, f.c, "A1", 60)))));
        assertEquals(940, f.s().xpSaldo);
        f.run(f.a, t -> Game.license(t, f.c, "potato"));
        f.run(null, t -> { Game.addStock(t, "OAK_PLANKS", 100); return 0; });
        assertArrayEquals(new int[]{1, 1}, race(List.of(f.later(f.a, t -> Game.reserveBuild(t, f.c, "A1", "potato", "j1", 1, 350)), f.later(f.b, t -> Game.reserveBuild(t, f.c, "A1", "potato", "j2", 1, 350)))));
        assertEquals(350, f.s().coinsReserved); assertEquals(16, f.s().reserved.get("OAK_PLANKS"));
        f.run(null, t -> { Game.event(t, f.c, f.a, "MINE_GENERATED", "COBBLESTONE", 64); return 0; });
        long before = f.s().coins;
        assertArrayEquals(new int[]{1, 1}, race(List.of(f.later(f.a, t -> Game.claim(t, f.c, "stone_mason")), f.later(f.b, t -> Game.claim(t, f.c, "stone_mason")))));
        assertEquals(before + 250, f.s().coins);
        // Many islands at once get different places, one owner gets one island.
        List<CompletableFuture<?>> l = new ArrayList<>();
        UUID same = UUID.randomUUID();
        for (int i = 0; i < 40; i++) {
            IslandState s = new IslandState(); s.id = UUID.randomUUID(); s.owner = i < 10 ? same : UUID.randomUUID();
            l.add(f.store.create("c" + i, s, t -> Game.setup(t, f.c, "x")));
        }
        assertArrayEquals(new int[]{31, 9}, race(l));
        assertEquals(32, f.store.all().stream().map(s -> s.grid).distinct().count());
        f.close();
    }

    @Test void deletedPlaceIsReusedOnlyAfterCleaning() throws Exception {
        Fixture f = new Fixture(open("c")).start();
        int grid = f.s().grid;
        f.run(f.a, t -> { t.deleteIsland(); return 0; });
        assertNull(f.store.ofPlayer(f.a));
        assertNotEquals(grid, f.create(f.b, "B").grid);
        Fixture.get(f.store.freeLocation(grid));
        assertEquals(grid, f.create(f.a, "A").grid);
        // A failure while creating keeps the place free.
        IslandState s = new IslandState(); s.id = UUID.randomUUID(); s.owner = UUID.randomUUID();
        assertThrows(IllegalStateException.class, () -> Fixture.get(f.store.create("x", s, t -> { throw new IllegalStateException("boom"); })));
        assertEquals(2, f.create(UUID.randomUUID(), "C").grid);
        f.close();
    }

    @Test void db03_lostStorageConfirmsNothing() throws Exception {
        Fixture f = new Fixture(open("d")).start();
        f.give(100, 0);
        breakStorage(f);
        var before = f.s().rows();
        assertThrows(Store.Unavailable.class, () -> f.give(50, 0));
        assertFalse(f.store.available());
        assertEquals(before, f.s().rows());
        repairStorage(f);
        f.give(50, 0);
        assertTrue(f.store.available()); assertEquals(150, f.s().coins);
        f.close();
        Fixture g = new Fixture(open("d"));
        assertEquals(150, g.store.island(f.island).coins);
        g.close();
    }

    @Test void db03_afterAnErrorTheStateIsReadAgain() throws Exception {
        Fixture f = new Fixture(open("g")).start();
        f.give(100, 0);
        List<String> told = Collections.synchronizedList(new ArrayList<>());
        f.store.onFailure = e -> told.add("down"); f.store.onRecovery = () -> told.add("up");
        // The change is stored but its confirmation never arrives.
        assertThrows(Store.Unavailable.class, () -> Fixture.get(f.store.withDatabase(d -> {
            d.run("UPDATE osb_islands SET coins=107, revision=revision+1 WHERE id=?", List.of(f.island.toString())); d.commit();
            throw new java.sql.SQLException("lost");
        })));
        assertFalse(f.store.available()); assertEquals(100, f.s().coins);
        List<Long> seen = Collections.synchronizedList(new ArrayList<>());
        f.store.observer = (before, after, actor) -> seen.add(after.coins - before.coins);
        f.store.probe(); f.store.probe(); f.store.flush();
        assertTrue(f.store.available()); assertEquals(107, f.s().coins); assertSame(f.s(), f.store.ofPlayer(f.a));
        f.give(3, 0);
        assertEquals(110, f.s().coins); assertEquals(List.of(7L, 3L), seen); assertEquals(List.of("down", "up"), told);
        f.close();
    }

    @Test void aRefusedValueIsNoOutage() throws Exception {
        Fixture f = new Fixture(open("i")).start();
        f.give(100, 0);
        assertThrows(java.sql.SQLException.class, () -> Fixture.get(f.store.withDatabase(d -> d.run(Table.LOCATIONS.insert(), List.of(f.s().grid, "USED", "taken")))));
        assertTrue(f.store.available());
        f.give(5, 0);
        assertEquals(105, f.s().coins);
        f.close();
    }

    @Test void aRepeatedRemovalIsRecognised() throws Exception {
        Fixture f = new Fixture(open("h")).start();
        for (int i = 0; i < 2; i++) {
            var r = f.store.change(f.island, "delete", "delete", null, t -> { t.deleteIsland(); return 0; });
            if (i == 0) Fixture.get(r); else assertEquals("duplicate", assertThrows(Reject.class, () -> Fixture.get(r)).key);
        }
        f.close();
    }

    @Test void mig01_thereAndBack() throws Exception {
        Fixture f = new Fixture(open("e")).start();
        fill(f);
        var rows = f.s().rows();
        Database mid = other("mid"), back = Database.sqlite(dir.resolve("back.db"));
        assertThrows(IllegalStateException.class, () -> Fixture.get(f.store.withDatabase(d -> Migration.copy(d, mid, () -> { throw new IllegalStateException("cut"); }))));
        f.give(1, 0); f.run(null, t -> { t.s.coins--; return 0; });
        rows = f.s().rows();
        Map<String, Integer> n = Fixture.get(f.store.withDatabase(d -> Migration.copy(d, mid, () -> { })));
        assertTrue(n.get("osb_ledger") > 5);
        assertEquals(n, Migration.copy(mid, back, () -> { }));
        assertThrows(java.sql.SQLException.class, () -> Migration.copy(mid, back, () -> { }), "a filled target is refused");
        mid.close(); back.close(); f.close();
        Fixture g = new Fixture(Database.sqlite(dir.resolve("back.db")));
        assertEquals(rows, g.store.island(f.island).rows());
        assertEquals("Žarko đČ", g.store.player(f.b).name());
        g.close();
    }
    /** Older versions stored the check after a crash under an id that MySQL refuses. */
    @Test void mig01_tooLongIdsStayBehind() throws Exception {
        Fixture f = new Fixture(Database.sqlite(dir.resolve("long.db"))).start();
        String id = "garden:" + f.island + ":ready:" + UUID.randomUUID();
        Fixture.get(f.store.change(f.island, id, "garden-ready", null, t -> 0));
        int all = Fixture.get(f.store.withDatabase(d -> d.select(Table.OPERATIONS, "").size()));
        try (Database to = other("short")) { assertEquals(all - 1, Fixture.get(f.store.withDatabase(d -> Migration.copy(d, to, () -> { }))).get("osb_operations")); }
        assertTrue(Fixture.get(f.store.known(id)), "the source stays as it was");
        f.close();
    }
    /** The opposite backend for the round trip, SQLite when no MySQL is offered. */
    protected Database other(String name) throws Exception { return MySqlTest.offered() ? MySqlTest.fresh(name) : open(name); }

    @Test void journalSurvivesACutLine() throws Exception {
        Path p = dir.resolve("j.log");
        try (HarvestJournal j = new HarvestJournal(p)) { j.append("one"); j.append("two"); }
        Files.writeString(p, "thr", StandardOpenOption.APPEND);
        assertEquals(List.of("one", "two"), HarvestJournal.leftovers(p));
    }
}
