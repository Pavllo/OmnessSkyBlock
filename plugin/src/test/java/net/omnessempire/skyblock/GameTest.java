package net.omnessempire.skyblock;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.omnessempire.skyblock.config.Settings;
import net.omnessempire.skyblock.data.*;
import net.omnessempire.skyblock.data.IslandState.*;
import net.omnessempire.skyblock.game.*;
import net.omnessempire.skyblock.game.Game.Status;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** UNIT-02, UNIT-03, rule part of XP-01, SKIN-01 and TOOL-05. */
class GameTest {
    @TempDir Path dir;
    Fixture f;
    @BeforeEach void open() throws Exception { f = new Fixture(Database.sqlite(dir.resolve("t.db"))).start(); }
    @AfterEach void close() { f.close(); }

    private static Game.Batch wheat(UUID who, long n, long tool) { return new Game.Batch(UUID.randomUUID().toString(), who, Map.of("wheat", n), Map.of("WHEAT", n), tool); }
    private void harvest(UUID who, long n) throws Exception { f.run(who, t -> Game.harvest(t, f.c, wheat(who, n, n))); }
    private void stock(String i, long n) throws Exception { f.run(null, t -> { Game.addStock(t, i, n); return 0; }); }
    private void set(long coins, long xp) throws Exception { f.run(null, t -> { t.s.coins = coins; t.s.xpSaldo = xp; t.s.xpTotal = Math.max(xp, t.s.xpTotal); return 0; }); }

    // ---------------------------------------------------------------- UNIT-02

    private void coinPurchase(long price, Function<Store.Tx, ?> buy) throws Exception {
        set(price - 1, 0);
        Reject r = f.refused(f.a, buy);
        assertEquals("missing", r.key); assertEquals(1L, r.args.get("quantity")); assertEquals("money", r.args.get("unit"));
        set(price, 0);
        f.run(f.a, buy);
        assertEquals(0, f.s().coins);
        set(1_000_000, 1_000_000);
        assertThrows(Reject.class, () -> f.run(f.a, buy), "the same confirmation has one effect");
        set(0, 0);
    }
    private void xpPurchase(long price, Function<Store.Tx, ?> buy) throws Exception {
        set(0, price - 1);
        Reject r = f.refused(f.a, buy);
        assertEquals("missing", r.key); assertEquals(1L, r.args.get("quantity")); assertEquals("xp", r.args.get("unit"));
        set(0, price);
        long total = f.s().xpTotal;
        f.run(f.a, buy);
        assertEquals(0, f.s().xpSaldo); assertEquals(total, f.s().xpTotal, "spending never lowers the total");
        set(1_000_000, 1_000_000);
        assertThrows(Reject.class, () -> f.run(f.a, buy));
        f.run(null, t -> { t.s.xpTotal = 0; t.s.xpSaldo = 0; t.s.coins = 0; return 0; });
    }

    @Test void everyUpgradeExactAndOneShort() throws Exception {
        for (String k : Game.ISLAND_UPGRADES) for (int l = 0; l < Game.maxLevel(f.c, k); l++) { int lv = l; coinPurchase(Game.upgradePrice(f.c, k, l).coins(), t -> Game.upgrade(t, f.c, k, lv)); }
        for (String k : Game.GARDEN_UPGRADES) for (int l = 0; l < Game.maxLevel(f.c, k); l++) { int lv = l; xpPurchase(Game.upgradePrice(f.c, k, l).xp(), t -> Game.upgrade(t, f.c, k, lv)); }
        set(1_000_000, 1_000_000);
        assertEquals("max-level", f.refused(f.a, t -> Game.upgrade(t, f.c, "radius", 4)).key);
    }

    @Test void everyPlotAndLicense() throws Exception {
        int i = 0;
        for (String p : List.of("A1", "C1", "A2", "C2", "A3", "B3", "C3")) { long price = f.c.plotXp[i++]; xpPurchase(price, t -> Game.unlockPlot(t, f.c, p, price)); }
        for (Settings.Crop k : f.c.crops.values()) if (k.license() > 0) xpPurchase(k.license(), t -> Game.license(t, f.c, k.id()));
        assertEquals("plot-hub", f.refused(f.a, t -> Game.unlockPlot(t, f.c, "B2", 0)).key);
        assertEquals(20, f.s().licenses.size());
    }

    @Test void everyFarmReservesPaysAndRefunds() throws Exception {
        for (Settings.Crop k : f.c.crops.values()) {
            f.run(null, t -> { t.s.licenses.add(k.id()); t.s.plots.put("B3", new Plot(PlotState.EMPTY, null, null, 5, null)); t.s.stock.clear(); t.s.coins = k.coins(); k.materials().forEach(t.s.stock::put); return 0; });
            Function<Store.Tx, Store.Job> buy = t -> Game.reserveBuild(t, f.c, "B3", k.id(), "job-" + UUID.randomUUID(), 5, k.coins());
            f.run(null, t -> { t.s.coins--; return 0; });
            assertEquals(1L, f.refused(f.a, buy).args.get("quantity"));
            f.run(null, t -> { t.s.coins++; return 0; });
            for (String m : k.materials().keySet()) {
                f.run(null, t -> { t.s.stock.merge(m, -1L, Long::sum); return 0; });
                Reject r = f.refused(f.a, buy);
                assertEquals(1L, r.args.get("quantity")); assertEquals(m, r.args.get("unit"));
                f.run(null, t -> { t.s.stock.merge(m, 1L, Long::sum); return 0; });
            }
            Store.Job j = f.run(f.a, buy);
            assertEquals(k.coins(), f.s().coins); assertEquals(0, f.s().coinsFree(), k.id());
            assertEquals("plot-busy", f.refused(f.a, buy).key);
            if (k.id().equals("carrot")) {
                f.run(null, t -> { Game.cancelBuild(t, j); return 0; });
                assertEquals(k.coins(), f.s().coinsFree()); assertEquals(PlotState.EMPTY, f.s().plot("B3").state());
                assertEquals(k.materials(), f.s().stock);
            } else {
                f.run(null, t -> { Game.finishBuild(t, j); return 0; });
                assertEquals(0, f.s().coins); assertTrue(f.s().stock.isEmpty()); assertEquals(k.id(), f.s().plot("B3").crop());
                assertEquals("duplicate", f.refused(null, t -> { Game.finishBuild(t, j); return 0; }).key);
            }
        }
    }

    @Test void overflowAndNegativeAmounts() throws Exception {
        set(Long.MAX_VALUE, 0);
        assertThrows(ArithmeticException.class, () -> f.run(null, t -> { Game.addCoins(t, 1, "x"); return 0; }));
        assertThrows(IllegalArgumentException.class, () -> f.run(null, t -> { Game.addCoins(t, -1, "x"); return 0; }));
        assertThrows(IllegalArgumentException.class, () -> f.run(f.a, t -> { Game.pay(t, f.c, -5, 0, "x"); return 0; }));
        assertEquals(Long.MAX_VALUE, f.s().coins);
        for (long n : new long[]{0, -1}) { f.refused(f.a, t -> { Game.withdraw(t, "WHEAT", n); return 0; }); f.refused(f.a, t -> { Game.deposit(t, f.c, "WHEAT", n); return 0; }); }
        stock("WHEAT", 10);
        assertEquals(1L, f.refused(f.a, t -> { Game.withdraw(t, "WHEAT", 11); return 0; }).args.get("quantity"));
        set(0, 0);
        assertArrayEquals(new long[]{10, 30}, f.run(f.a, t -> Game.sell(t, f.c, "WHEAT", -1)));
        assertEquals(30, f.s().coins);
    }

    @Test void sameOperationIdCountsOnce() throws Exception {
        for (int i = 0; i < 2; i++) try { Fixture.get(f.store.change(f.island, "same", "t", null, t -> { Game.addCoins(t, 7, "x"); return 0; })); } catch (Reject r) { assertEquals("duplicate", r.key); }
        assertEquals(7, f.s().coins);
    }

    // ---------------------------------------------------------------- UNIT-03

    private Game.View mission(String id, UUID who) { return Game.view(f.s(), f.c, f.c.missions.get(id), who, f.clock.get()); }

    @Test void missionLastStepAndSingleReward() throws Exception {
        f.run(null, t -> { Game.join(t, f.c, f.a, f.b, "Bruno"); return 0; });
        List<CompletableFuture<?>> l = new ArrayList<>();
        for (int i = 0; i < 63; i++) { UUID who = i % 2 == 0 ? f.a : f.b; l.add(f.later(who, t -> { Game.event(t, f.c, who, "MINE_GENERATED", "COBBLESTONE", 1); return 0; })); }
        for (var x : l) Fixture.get(x);
        assertEquals(63, mission("stone_mason", f.a).progress()[0]);
        assertEquals("mission-not-open", f.refused(f.a, t -> Game.claim(t, f.c, "stone_mason")).key);
        assertEquals(Status.LOCKED, mission("castle_expansion", f.a).status());
        for (int i = 0; i < 2; i++) try { Fixture.get(f.store.change(f.island, "swing-64", "t", f.b, t -> { Game.event(t, f.c, f.b, "MINE_GENERATED", "COBBLESTONE", 1); return 0; })); } catch (Reject r) { assertEquals("duplicate", r.key); }
        assertEquals(Status.READY, mission("stone_mason", f.b).status());
        assertEquals("no-permission", f.refused(f.b, t -> Game.claim(t, f.c, "stone_mason")).key);
        f.run(f.a, t -> Game.claim(t, f.c, "stone_mason"));
        assertEquals(250, f.s().coins); assertEquals(8, f.s().stock("OAK_PLANKS"));
        assertEquals("already-claimed", f.refused(f.a, t -> Game.claim(t, f.c, "stone_mason")).key);
        assertEquals(Status.ACTIVE, mission("castle_expansion", f.a).status());
        // Both materials or nothing.
        stock("COBBLESTONE", 32);
        assertEquals("OAK_PLANKS", f.refused(f.a, t -> Game.deliver(t, f.c, "castle_expansion")).args.get("unit"));
        stock("OAK_PLANKS", 8);
        f.run(f.a, t -> Game.deliver(t, f.c, "castle_expansion"));
        assertEquals(0, f.s().stock("COBBLESTONE"));
        f.run(f.a, t -> Game.claim(t, f.c, "castle_expansion"));
        assertEquals(750, f.s().coins);
    }

    @Test void repeatingMissionsFollowTheCalendar() throws Exception {
        harvest(f.a, 300);
        assertEquals(Status.READY, mission("daily_harvest", f.a).status());
        f.run(f.a, t -> Game.claim(t, f.c, "daily_harvest"));
        assertEquals(Status.WAITING, mission("daily_harvest", f.a).status());
        assertEquals(Duration.ofHours(12).toMillis(), mission("daily_harvest", f.a).waitMillis());
        f.clock.addAndGet(Duration.ofHours(12).toMillis() - 1);
        assertEquals("already-claimed", f.refused(f.a, t -> Game.claim(t, f.c, "daily_harvest")).key);
        f.clock.addAndGet(1);
        assertEquals(Status.ACTIVE, mission("daily_harvest", f.a).status());
        assertEquals(0, mission("daily_harvest", f.a).progress()[0]);
        harvest(f.a, 256);
        f.run(f.a, t -> Game.claim(t, f.c, "daily_harvest"));
        f.clock.addAndGet(-Duration.ofDays(1).toMillis());
        assertEquals("already-claimed", f.refused(f.a, t -> Game.claim(t, f.c, "daily_harvest")).key, "turning the clock back opens nothing");
    }

    // ---------------------------------------------------------------- XP-01

    @Test void firstPathNumbers() throws Exception {
        harvest(f.a, 32);
        assertEquals(0, f.s().xpTotal);
        f.run(f.a, t -> Game.order(t, f.c, "first_wheat"));
        assertEquals(List.of(100L, 100L, 500L, 0L), List.of(f.s().xpTotal, f.s().xpFree(), f.s().coins, f.s().stock("WHEAT")));
        assertEquals("order-gone", f.refused(f.a, t -> Game.order(t, f.c, "first_wheat")).key);
        assertEquals("not-adjacent", f.refused(f.a, t -> Game.unlockPlot(t, f.c, "C3", 60)).key);
        f.run(f.a, t -> Game.unlockPlot(t, f.c, "B3", 60));
        f.run(f.a, t -> Game.license(t, f.c, "potato"));
        stock("OAK_PLANKS", 16);
        Store.Job j = f.run(f.a, t -> Game.reserveBuild(t, f.c, "B3", "potato", "p", 1, 350));
        f.run(null, t -> { Game.finishBuild(t, j); return 0; });
        assertEquals(List.of(100L, 0L, 150L, 0L), List.of(f.s().xpTotal, f.s().xpFree(), f.s().coins, f.s().stock("OAK_PLANKS")));
        assertEquals(2, f.c.level(f.s().xpTotal));
    }

    @Test void harvestXpRestartAndDailyCap() throws Exception {
        harvest(f.a, 63); assertEquals(0, f.s().xpTotal);
        harvest(f.a, 1); assertEquals(4, f.s().xpTotal);
        harvest(f.a, 40);
        f.store.close();
        UUID a = f.a, id = f.island; var clock = f.clock.get();
        f = new Fixture(Database.sqlite(dir.resolve("t.db"))); f.island = id; f.clock.set(clock);
        harvest(a, 23); assertEquals(4, f.s().xpTotal); harvest(a, 1); assertEquals(8, f.s().xpTotal);
        harvest(a, 64 * 60); assertEquals(200, f.s().xpTotal);
        harvest(a, 640); assertEquals(200, f.s().xpTotal);
        f.clock.addAndGet(Duration.ofDays(1).toMillis());
        harvest(a, 63); assertEquals(200, f.s().xpTotal); harvest(a, 1); assertEquals(204, f.s().xpTotal);
    }

    // ---------------------------------------------------------------- SKIN-01, TOOL-05

    @Test void skinThresholds() throws Exception {
        for (Settings.Style st : f.c.styles.values()) if (st.minXp() > 0) {
            f.run(null, t -> { t.s.skins.remove(st.id()); t.s.xpTotal = st.minXp() - 1; t.s.xpSaldo = 0; return 0; });
            assertEquals(1L, f.refused(f.a, t -> Game.skin(t, f.c, st.id(), "j")).args.get("quantity"));
            f.run(null, t -> { Game.addXp(t, f.c, 1, "x"); return 0; });
            assertTrue(f.s().skins.contains(st.id()));
            f.run(f.a, t -> { Game.pay(t, f.c, 0, 1, "spend"); return 0; });
            f.clock.addAndGet(61_000);
            f.run(f.a, t -> Game.skin(t, f.c, st.id(), UUID.randomUUID().toString()));
            assertEquals("cooldown", f.refused(f.a, t -> Game.skin(t, f.c, "classic", "k")).key);
        }
        f.run(null, t -> { Game.join(t, f.c, f.a, f.b, "B"); return 0; });
        f.clock.addAndGet(61_000);
        assertEquals("no-permission", f.refused(f.b, t -> Game.skin(t, f.c, "classic", "k")).key);
    }

    @Test void toolThresholdsForEveryLevel() throws Exception {
        f.run(null, t -> { Game.join(t, f.c, f.a, f.b, "B"); return 0; });
        f.run(f.b, t -> Game.issueTool(t, f.c));
        for (String k : Game.TOOL_BRANCHES) {
            int lv = 0;
            for (Settings.ToolStep st : Game.branch(f.c, k).steps()) {
                int level = lv++;
                f.run(null, t -> { Tool o = t.s.tool(f.b); t.s.tools.put(f.b, new Tool(o.serial(), true, 0, st.harvests() - 1, o.coverage(), o.bounty(), o.insight(), 0)); t.s.coins = st.coins(); t.s.xpSaldo = st.xp(); t.s.xpTotal = 100_000; return 0; });
                Reject r = f.refused(f.a, t -> Game.upgradeTool(t, f.c, f.b, k, level));
                assertEquals(1L, r.args.get("quantity")); assertEquals("harvests", r.args.get("unit"));
                f.run(null, t -> { Tool o = t.s.tool(f.b); t.s.tools.put(f.b, new Tool(o.serial(), true, 0, st.harvests(), o.coverage(), o.bounty(), o.insight(), 0)); return 0; });
                assertEquals("no-permission", f.refused(f.b, t -> Game.upgradeTool(t, f.c, f.b, k, level)).key);
                f.run(f.a, t -> Game.upgradeTool(t, f.c, f.b, k, level));
                assertEquals(List.of(0L, 0L), List.of(f.s().coins, f.s().xpSaldo));
                assertEquals("changed", f.refused(f.a, t -> Game.upgradeTool(t, f.c, f.b, k, level)).key);
            }
        }
    }

    @Test void insightBonusAndCapRemainder() throws Exception {
        f.run(null, t -> { t.s.tools.put(f.a, new Tool(1, true, 0, 0, 0, 0, 2, 0)); return 0; });
        harvest(f.a, 64);
        assertEquals(6, f.s().xpTotal);
        f.run(null, t -> { t.s.counters.put("harvest.earned", 199L); return 0; });
        harvest(f.a, 64);
        assertEquals(7, f.s().xpTotal);
    }

    @Test void toolSerialsAndLeaving() throws Exception {
        f.run(null, t -> { Game.join(t, f.c, f.a, f.b, "B"); return 0; });
        int one = f.run(f.b, t -> Game.issueTool(t, f.c)).serial(), two = f.run(f.b, t -> Game.issueTool(t, f.c)).serial();
        assertTrue(two > one);
        f.run(f.b, t -> { Game.leave(t); return 0; });
        assertFalse(f.s().tool(f.b).issued()); assertTrue(f.s().tool(f.b).serial() > two);
        assertEquals("no-permission", f.refused(f.b, t -> Game.issueTool(t, f.c)).key);
        assertEquals("owner-cannot-leave", f.refused(f.a, t -> { Game.leave(t); return 0; }).key);
    }

    @Test void teamLimitAndRoles() throws Exception {
        for (int i = 0; i < 3; i++) f.run(null, t -> { Game.join(t, f.c, f.a, UUID.randomUUID(), "x"); return 0; });
        assertEquals("team-full", f.refused(null, t -> { Game.join(t, f.c, f.a, f.b, "B"); return 0; }).key);
        UUID m = f.s().members.keySet().stream().filter(u -> !u.equals(f.a)).findFirst().orElseThrow();
        assertEquals("no-permission", f.refused(m, t -> { Game.kick(t, f.a); return 0; }).key);
        f.run(f.a, t -> { Game.transfer(t, f.a, m); return 0; });
        assertEquals(Role.OWNER, f.s().role(m)); assertEquals(Role.MANAGER, f.s().role(f.a));
    }
}
