package net.omnessempire.skyblock.game;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.omnessempire.skyblock.config.Settings;
import net.omnessempire.skyblock.config.Settings.Crop;
import net.omnessempire.skyblock.config.Settings.Mission;
import net.omnessempire.skyblock.config.Settings.Objective;
import net.omnessempire.skyblock.config.Settings.Order;
import net.omnessempire.skyblock.config.Settings.ToolBranch;
import net.omnessempire.skyblock.config.Settings.ToolStep;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.IslandState.Member;
import net.omnessempire.skyblock.data.IslandState.OrderRow;
import net.omnessempire.skyblock.data.IslandState.Plot;
import net.omnessempire.skyblock.data.IslandState.PlotState;
import net.omnessempire.skyblock.data.IslandState.Role;
import net.omnessempire.skyblock.data.IslandState.Tool;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.data.Store.Job;
import net.omnessempire.skyblock.data.Store.Tx;
import net.omnessempire.skyblock.rules.GardenGrid;

/** All game rules. Every method works on a transaction copy and either succeeds completely or throws {@link Reject}. */
public final class Game {
    public static final String COINS = "COINS", XP = "XP";
    public static final List<String> ISLAND_UPGRADES = List.of("radius", "team-size", "spawners", "generator"), GARDEN_UPGRADES = List.of("granary", "sales", "workshop"),
            TOOL_BRANCHES = List.of("coverage", "bounty", "insight");

    private Game() {}

    // ------------------------------------------------------------------ helpers

    public static void need(Tx t, Perm p) { if (!Perm.can(t.s, t.actor, p)) throw new Reject("no-permission"); }
    private static void feature(Settings c, String f) { if (!c.on(f)) throw new Reject("feature-off"); }

    /** Calendar day that never goes back, so a changed clock cannot reopen a period. */
    public static long day(Tx t, Settings c) {
        long d = Math.max(today(t.now, c.zone), t.s.counters.getOrDefault("day", 0L));
        t.s.counters.put("day", d);
        return d;
    }
    public static long today(long now, ZoneId z) { return Instant.ofEpochMilli(now).atZone(z).toLocalDate().toEpochDay(); }
    private static long dayView(IslandState s, Settings c, long now) { return Math.max(today(now, c.zone), s.counters.getOrDefault("day", 0L)); }

    public static void addCoins(Tx t, long n, String why) {
        if (n < 0) throw new IllegalArgumentException("negative income");
        t.s.coins = Math.addExact(t.s.coins, n);
        t.ledger(COINS, n, why);
    }

    public static void addXp(Tx t, Settings c, long n, String why) {
        if (n < 0) throw new IllegalArgumentException("negative income");
        t.s.xpTotal = Math.addExact(t.s.xpTotal, n);
        t.s.xpSaldo = Math.addExact(t.s.xpSaldo, n);
        t.ledger(XP, n, why);
        unlockSkins(t.s, c);
    }

    private static void unlockSkins(IslandState s, Settings c) { c.styles.values().forEach(st -> { if (s.xpTotal >= st.minXp()) s.skins.add(st.id()); }); }

    /** Pays from the free balance. Shortage names the exact missing amount and changes nothing. */
    public static void pay(Tx t, Settings c, long coins, long xp, String why) {
        coins = c.on("coins") ? coins : 0; xp = c.on("garden-farming-xp") ? xp : 0;
        if (coins < 0 || xp < 0) throw new IllegalArgumentException("negative price");
        if (t.s.coinsFree() < coins) throw new Reject("missing", "quantity", coins - t.s.coinsFree(), "unit", "money");
        if (t.s.xpFree() < xp) throw new Reject("missing", "quantity", xp - t.s.xpFree(), "unit", "xp");
        t.s.coins -= coins; t.s.xpSaldo -= xp;
        t.ledger(COINS, -coins, why); t.ledger(XP, -xp, why);
    }

    public static long capacity(IslandState s, Settings c) {
        return c.on("garden-upgrades") || s.upgrade("granary") > 0 ? c.granary.values()[Math.min(s.upgrade("granary"), c.granary.values().length - 1)] : c.granary.values()[0];
    }

    public static void addStock(Tx t, String item, long n) { t.s.stock.merge(item, n, Math::addExact); }

    /** Rewards that do not fit go to the island mailbox and are never lost. */
    private static void rewardStock(Tx t, Settings c, String item, long n, String why, String mailId) {
        long room = Math.max(0, capacity(t.s, c) - t.s.stock(item)), in = Math.min(room, n);
        if (in > 0) addStock(t, item, in);
        if (n > in) t.s.mail.put(mailId + ":" + item, new IslandState.Mail(null, item, n - in));
        t.ledger(item, n, why);
    }

    private static void takeStock(Tx t, Map<String, Long> need, String why) {
        for (var e : need.entrySet()) if (t.s.stockFree(e.getKey()) < e.getValue())
            throw new Reject("missing", "quantity", e.getValue() - t.s.stockFree(e.getKey()), "unit", e.getKey());
        need.forEach((k, v) -> { t.s.stock.merge(k, -v, Long::sum); if (t.s.stock.get(k) == 0) t.s.stock.remove(k); t.ledger(k, -v, why); });
    }

    // ------------------------------------------------------------------ island and team

    public static void setup(Tx t, Settings c, String ownerName) {
        IslandState s = t.s;
        s.members.put(s.owner, new Member(ownerName, Role.OWNER, t.now));
        s.licenses.add(c.starterCrop);
        // A new island has no spawners from before, so nothing is ever recognised as old property.
        s.counters.put(PlayRules.SCANNED, 1L);
        unlockSkins(s, c);
    }

    public static int teamLimit(IslandState s, Settings c) { return (int) c.teamSize.values()[Math.min(level(s, c, "team-size"), c.teamSize.max())]; }
    public static int radius(IslandState s, Settings c) { return (int) c.radius.values()[Math.min(s.upgrade("radius"), c.radius.max())]; }
    public static int spawnerLimit(IslandState s, Settings c) { return (int) spawnerLimits(c)[Math.min(level(s, c, "spawners"), spawnerLimits(c).length - 1)]; }
    /** Units with stacking, single blocks without it. */
    public static long[] spawnerLimits(Settings c) { return c.on("spawner-stacks") ? c.play.spawnerLimits : c.spawners.values(); }
    public static Map<String, Integer> generator(IslandState s, Settings c) { return c.generator.weights().get(Math.min(level(s, c, "generator"), c.generator.weights().size() - 1)); }
    private static int level(IslandState s, Settings c, String k) { return c.on("island-upgrades") ? s.upgrade(k) : 0; }

    public static void join(Tx t, Settings c, UUID inviter, UUID player, String name) {
        feature(c, "teams");
        if (!Perm.can(t.s, inviter, Perm.INVITE)) throw new Reject("invite-invalid");
        if (t.s.bans.containsKey(player)) throw new Reject("banned");
        if (t.s.members.containsKey(player)) throw new Reject("already-member");
        if (t.s.members.size() >= teamLimit(t.s, c)) throw new Reject("team-full");
        t.s.members.put(player, new Member(name, Role.MEMBER, t.now));
    }

    private static void removeMember(Tx t, UUID player) {
        t.s.members.remove(player);
        Tool tool = t.s.tools.get(player);
        if (tool != null) t.s.tools.put(player, new Tool(tool.serial() + 1, false, tool.mode(), tool.harvests(), tool.coverage(), tool.bounty(), tool.insight(), tool.insightCount()));
    }

    public static void leave(Tx t) {
        Role r = t.s.role(t.actor);
        if (r == null) throw new Reject("no-island");
        if (r == Role.OWNER) throw new Reject("owner-cannot-leave");
        removeMember(t, t.actor);
    }

    private static void outranks(Tx t, UUID target) {
        Role a = t.s.role(t.actor), b = t.s.role(target);
        if (b == null) throw new Reject("not-member");
        if (a == null || a.compareTo(b) <= 0) throw new Reject("no-permission");
    }

    public static void kick(Tx t, UUID target) { need(t, Perm.KICK); outranks(t, target); removeMember(t, target); }

    public static void setRole(Tx t, UUID target, Role role) {
        outranks(t, target);
        if (t.s.role(t.actor) != Role.OWNER || role == Role.OWNER) throw new Reject("no-permission");
        Member m = t.s.members.get(target);
        t.s.members.put(target, new Member(m.name(), role, m.seen()));
    }

    /** Runs only after the recipient confirmed. */
    public static void transfer(Tx t, UUID from, UUID to) {
        if (t.s.role(from) != Role.OWNER || !from.equals(t.s.owner)) throw new Reject("no-permission");
        if (t.s.role(to) == null) throw new Reject("not-member");
        if (from.equals(to)) return;
        Member a = t.s.members.get(from), b = t.s.members.get(to);
        t.s.members.put(from, new Member(a.name(), Role.MANAGER, a.seen()));
        t.s.members.put(to, new Member(b.name(), Role.OWNER, b.seen()));
        t.s.owner = to;
    }

    public static void setPerm(Tx t, Role role, Perm p, boolean value) {
        if (t.s.role(t.actor) != Role.OWNER || role == Role.OWNER) throw new Reject("no-permission");
        t.s.perms.put(role.name() + ":" + p.key, value);
    }

    public static void ban(Tx t, UUID target, String name) {
        need(t, Perm.BAN);
        if (t.s.members.containsKey(target)) throw new Reject("already-member");
        t.s.bans.put(target, name);
    }

    // ------------------------------------------------------------------ upgrades

    public record Price(long coins, long xp) {}

    public static int maxLevel(Settings c, String k) {
        return switch (k) {
            case "radius" -> c.radius.max(); case "team-size" -> c.teamSize.max(); case "spawners" -> c.spawners.max(); case "generator" -> c.generator.weights().size() - 1;
            case "granary" -> c.granary.values().length - 1; case "sales" -> c.sales.values().length - 1; case "workshop" -> c.workshop.values().length - 1;
            default -> throw new Reject("unknown-upgrade");
        };
    }

    public static boolean upgradeEnabled(Settings c, String k) {
        if (ISLAND_UPGRADES.contains(k)) return c.on("island-upgrades") && switch (k) { case "radius" -> c.radius.enabled(); case "team-size" -> c.teamSize.enabled() && c.on("teams");
            case "spawners" -> c.spawners.enabled() && c.on("spawner-limit"); default -> c.generator.enabled() && c.on("ore-generator"); };
        return c.on("garden") && c.on("garden-upgrades") && switch (k) { case "granary" -> c.granary.enabled(); case "sales" -> c.sales.enabled() && c.on("garden-selling"); case "workshop" -> c.workshop.enabled() && c.on("coins"); default -> false; };
    }

    /** Price of the step from the given level, null at the maximum. */
    public static Price upgradePrice(Settings c, String k, int level) {
        if (level >= maxLevel(c, k)) return null;
        return switch (k) {
            case "radius" -> new Price(c.radius.coins()[level], 0); case "team-size" -> new Price(c.teamSize.coins()[level], 0);
            case "spawners" -> new Price(c.spawners.coins()[level], 0); case "generator" -> new Price(c.generator.coins()[level], 0);
            case "granary" -> new Price(0, c.granary.xp()[level]); case "sales" -> new Price(0, c.sales.xp()[level]); default -> new Price(0, c.workshop.xp()[level]);
        };
    }

    /** expected is the level shown to the player, so an outdated window or a double click cannot buy the next step. */
    public static Price upgrade(Tx t, Settings c, String k, int expected) {
        need(t, ISLAND_UPGRADES.contains(k) ? Perm.UPGRADE : Perm.GARDEN_UPGRADE);
        need(t, Perm.SPEND);
        if (!upgradeEnabled(c, k)) throw new Reject("feature-off");
        if (t.s.upgrade(k) != expected) throw new Reject("changed");
        Price p = upgradePrice(c, k, expected);
        if (p == null) throw new Reject("max-level");
        pay(t, c, p.coins, p.xp, "upgrade:" + k);
        t.s.upgrades.put(k, expected + 1);
        event(t, c, t.actor, "UPGRADE", k, 1);
        return p;
    }

    // ------------------------------------------------------------------ garden plots

    public static long plotPrice(IslandState s, Settings c) {
        int n = (int) s.unlocked().stream().filter(p -> !p.equals(GardenGrid.STARTER)).count();
        return n < c.plotXp.length ? c.plotXp[n] : 0;
    }

    public static long unlockPlot(Tx t, Settings c, String plot, long shownPrice) {
        feature(c, "garden"); need(t, Perm.UNLOCK); need(t, Perm.SPEND);
        if (!GardenGrid.isPlot(plot) || plot.equals(GardenGrid.HUB)) throw new Reject("plot-hub");
        if (t.s.plot(plot).state() != PlotState.LOCKED) throw new Reject("already-unlocked", "plot", plot);
        if (!GardenGrid.reachable(plot, t.s.unlocked())) throw new Reject("not-adjacent", "plot", plot);
        long price = plotPrice(t.s, c);
        if (price != shownPrice) throw new Reject("changed");
        pay(t, c, 0, price, "plot:" + plot);
        t.s.plots.put(plot, new Plot(PlotState.EMPTY, null, null, 1, null));
        event(t, c, t.actor, "UNLOCK_PLOT", "*", 1);
        return price;
    }

    public static Crop crop(Settings c, String id) {
        Crop k = c.crops.get(id);
        if (k == null || !k.enabled()) throw new Reject("crop-off");
        return k;
    }

    public static long license(Tx t, Settings c, String crop) {
        feature(c, "garden"); need(t, Perm.UNLOCK); need(t, Perm.SPEND);
        Crop k = crop(c, crop);
        if (t.s.licenses.contains(crop)) throw new Reject("already-licensed");
        pay(t, c, 0, k.license(), "license:" + crop);
        t.s.licenses.add(crop);
        return k.license();
    }

    public static long buildCoins(IslandState s, Settings c, Crop k) {
        if (!c.on("coins")) return 0;
        long d = c.on("garden-upgrades") ? c.workshop.values()[Math.min(s.upgrade("workshop"), c.workshop.values().length - 1)] : 0;
        return Math.ceilDiv(Math.multiplyExact(k.coins(), 100 - d), 100L);
    }

    public static Map<String, Long> buildMaterials(Settings c, Crop k) { return c.on("resource-costs") ? k.materials() : Map.of(); }

    /** Checks everything, reserves the price and stores the job in the same transaction. */
    public static Job reserveBuild(Tx t, Settings c, String plot, String crop, String jobId, int expectedRevision, long shownCoins) {
        feature(c, "garden");
        Plot p = t.s.plot(plot);
        boolean replace = p.state() == PlotState.ACTIVE;
        need(t, replace ? Perm.REPLACE : Perm.GARDEN_BUILD); need(t, Perm.SPEND);
        if (plot.equals(GardenGrid.HUB)) throw new Reject("plot-hub");
        if (p.state() == PlotState.LOCKED) throw new Reject("locked", "plot", plot);
        if (p.state() != PlotState.EMPTY && !replace) throw new Reject("plot-busy", "plot", plot);
        if (p.revision() != expectedRevision) throw new Reject("changed");
        if (!t.s.garden.equals("READY")) throw new Reject("garden-building");
        Crop k = crop(c, crop);
        if (!t.s.licenses.contains(crop)) throw new Reject("no-license", "crop", crop);
        long coins = buildCoins(t.s, c, k);
        if (coins != shownCoins) throw new Reject("changed");
        Map<String, Long> mats = buildMaterials(c, k);
        if (t.s.coinsFree() < coins) throw new Reject("missing", "quantity", coins - t.s.coinsFree(), "unit", "money");
        for (var e : mats.entrySet()) if (t.s.stockFree(e.getKey()) < e.getValue()) throw new Reject("missing", "quantity", e.getValue() - t.s.stockFree(e.getKey()), "unit", e.getKey());
        t.s.coinsReserved += coins;
        mats.forEach((m, n) -> t.s.reserved.merge(m, n, Long::sum));
        return startJob(t, plot, crop, p, jobId, coins, mats);
    }

    private static Job startJob(Tx t, String plot, String crop, Plot p, String jobId, long coins, Map<String, Long> mats) {
        t.s.plots.put(plot, new Plot(PlotState.BUILDING, crop, p.state() == PlotState.ACTIVE ? p.crop() : null, p.revision() + 1, jobId));
        Job j = new Job(jobId, t.s.id, "FARM", plot, crop, "RESERVED", coins, encode(mats), t.now);
        t.job(j);
        return j;
    }

    /** Free young crop on the starter plot, for a team that lost everything. */
    public static Job restoreStarter(Tx t, Settings c, String jobId) {
        feature(c, "garden"); need(t, Perm.GARDEN_BUILD);
        Plot p = t.s.plot(GardenGrid.STARTER);
        if (p.state() != PlotState.ACTIVE) throw new Reject("plot-busy", "plot", GardenGrid.STARTER);
        long wait = t.s.counters.getOrDefault("starter.reset", 0L) + 600_000 - t.now;
        if (wait > 0) throw new Reject("cooldown", "seconds", Math.ceilDiv(wait, 1000L));
        t.s.counters.put("starter.reset", t.now);
        return startJob(t, GardenGrid.STARTER, c.starterCrop, p, jobId, 0, Map.of());
    }

    public static String encode(Map<String, Long> m) { return String.join(",", m.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).toList()); }
    public static Map<String, Long> decode(String s) {
        Map<String, Long> m = new LinkedHashMap<>();
        if (s != null && !s.isEmpty()) for (String e : s.split(",")) m.put(e.split("=")[0], Long.parseLong(e.split("=")[1]));
        return m;
    }

    private static Plot owned(Tx t, Job j) {
        Plot p = t.s.plot(j.target());
        if (!j.id().equals(p.job()) || p.state() != PlotState.BUILDING && p.state() != PlotState.RECOVERY) throw new Reject("duplicate");
        return p;
    }

    private static void release(Tx t, Job j) {
        t.s.coinsReserved -= j.coins();
        decode(j.materials()).forEach((k, n) -> { long left = t.s.reserved.getOrDefault(k, 0L) - n; if (left == 0) t.s.reserved.remove(k); else t.s.reserved.put(k, left); });
    }

    /** Turns the reservation into one payment and opens the plot. */
    public static void finishBuild(Tx t, Job j) {
        Plot p = owned(t, j);
        release(t, j);
        t.s.coins -= j.coins();
        t.ledger(COINS, -j.coins(), "build:" + j.target() + ":" + j.detail());
        decode(j.materials()).forEach((k, n) -> { t.s.stock.merge(k, -n, Long::sum); if (t.s.stock.get(k) == 0) t.s.stock.remove(k); t.ledger(k, -n, "build:" + j.target() + ":" + j.detail()); });
        t.s.plots.put(j.target(), new Plot(PlotState.ACTIVE, j.detail(), null, p.revision() + 1, null));
        t.job(j.with("PLACED"));
    }

    /** Releases the reservation and returns to the previous farm. Total XP is never touched. */
    public static void cancelBuild(Tx t, Job j) {
        Plot p = owned(t, j);
        release(t, j);
        t.s.plots.put(j.target(), new Plot(p.previous() == null ? PlotState.EMPTY : PlotState.ACTIVE, p.previous(), null, p.revision() + 1, null));
        t.job(j.with("CANCELLED"));
    }

    // ------------------------------------------------------------------ harvest

    /** Result of accepted swings. products already contain the yield bonus, plants counts logical plants. */
    public record Batch(String id, UUID player, Map<String, Long> plants, Map<String, Long> products, long toolPlants) {}
    public record HarvestResult(long xp) {}

    public static HarvestResult harvest(Tx t, Settings c, Batch b) {
        b.products.forEach((k, v) -> { addStock(t, k, v); t.ledger(k, v, "harvest"); });
        long plants = b.plants.values().stream().mapToLong(Long::longValue).sum();
        Tool tool = t.s.tool(b.player);
        long gain = 0, insight = tool.insightCount();
        if (c.on("garden-harvest-xp") && c.on("garden-farming-xp")) {
            long d = day(t, c);
            if (t.s.counters.getOrDefault("harvest.day", 0L) < d) { t.s.counters.put("harvest.day", d); t.s.counters.put("harvest.earned", 0L); }
            long earned = t.s.counters.getOrDefault("harvest.earned", 0L), room = Math.max(0, c.harvestCap - earned);
            long sum = t.s.counters.getOrDefault("harvest.rest", 0L) + plants;
            gain = sum / c.harvestUnits * c.harvestReward;
            if (tool.insight() > 0 && c.insight.enabled() && c.on("omnitool")) {
                insight += b.toolPlants;
                gain += insight / 64 * c.insight.values()[Math.min(tool.insight(), c.insight.values().length - 1)];
                insight %= 64;
            }
            gain = Math.min(gain, room);
            t.s.counters.put("harvest.rest", room - gain <= 0 ? 0L : sum % c.harvestUnits);
            t.s.counters.put("harvest.earned", earned + gain);
            if (gain > 0) addXp(t, c, gain, "harvest");
        }
        if (b.toolPlants > 0) t.s.tools.put(b.player, new Tool(tool.serial(), tool.issued(), tool.mode(), tool.harvests() + b.toolPlants, tool.coverage(), tool.bounty(), tool.insight(), insight));
        b.plants.forEach((k, v) -> event(t, c, b.player, "HARVEST", k, v));
        return new HarvestResult(gain);
    }

    // ------------------------------------------------------------------ orders and selling

    public record Offer(Order order, String cooldownKey, boolean ready, long waitMillis) {}

    /** Configured orders plus one generated order for every planted crop without its own repeatable recipe. */
    public static List<Offer> offers(IslandState s, Settings c, long now) {
        List<Offer> l = new ArrayList<>();
        if (!c.on("garden-orders") || !c.on("garden")) return l;
        java.util.Set<String> planted = new java.util.LinkedHashSet<>(), covered = new java.util.HashSet<>();
        s.plots.values().forEach(p -> { if (p.state() == PlotState.ACTIVE && c.crops.containsKey(p.crop())) planted.add(p.crop()); });
        java.util.Set<String> products = new java.util.HashSet<>();
        planted.forEach(k -> products.add(c.crops.get(k).product()));
        for (Order o : c.orders.values()) {
            if (!o.enabled()) continue;
            if (!o.repeat().equals("ONCE")) covered.addAll(o.needs().keySet());
            boolean possible = o.needs().entrySet().stream().allMatch(e -> products.contains(e.getKey()) || s.stockFree(e.getKey()) >= e.getValue());
            Offer f = offer(s, c, o, o.id(), now);
            if (f != null && possible) l.add(f);
        }
        for (String k : planted) {
            Crop p = c.crops.get(k);
            if (!p.enabled() || covered.contains(p.product())) continue;
            l.add(offer(s, c, new Order("auto_" + k, true, p.name(), "COOLDOWN", 180, Map.of(p.product(), 32L), 12, Math.floorDiv(p.sell() * 32 * 110, 100L)), "auto", now));
        }
        return l;
    }

    private static Offer offer(IslandState s, Settings c, Order o, String key, long now) {
        OrderRow r = s.orders.get(key);
        if (r == null) return new Offer(o, key, true, 0);
        return switch (o.repeat()) {
            case "ONCE" -> null;
            case "COOLDOWN" -> { long w = r.at() + o.cooldown() * 1000 - now; yield new Offer(o, key, w <= 0, Math.max(0, w)); }
            default -> {
                long d = dayView(s, c, now);
                boolean ready = o.repeat().equals("DAILY") ? r.day() < d : week(r.day()) < week(d);
                yield new Offer(o, key, ready, ready ? 0 : nextDay(o.repeat().equals("DAILY") ? d + 1 : week(d) + 7, c.zone) - now);
            }
        };
    }

    private static long week(long day) { return LocalDate.ofEpochDay(day).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay(); }
    private static long nextDay(long day, ZoneId z) { return LocalDate.ofEpochDay(day).atStartOfDay(z).toInstant().toEpochMilli(); }

    public static Order order(Tx t, Settings c, String id) {
        feature(c, "garden-orders"); need(t, Perm.ORDERS);
        Offer f = offers(t.s, c, t.now).stream().filter(o -> o.order.id().equals(id)).findFirst().orElseThrow(() -> new Reject("order-gone"));
        if (!f.ready) throw new Reject("cooldown", "seconds", Math.ceilDiv(f.waitMillis, 1000L));
        takeStock(t, f.order.needs(), "order:" + id);
        OrderRow r = t.s.orders.get(f.cooldownKey);
        t.s.orders.put(f.cooldownKey, new OrderRow(t.now, day(t, c), r == null ? 1 : r.count() + 1));
        if (c.on("coins")) addCoins(t, f.order.coins(), "order:" + id);
        if (c.on("garden-farming-xp")) addXp(t, c, f.order.xp(), "order:" + id);
        event(t, c, t.actor, "ORDER_COMPLETE", id, 1);
        return f.order;
    }

    public static long price(IslandState s, Settings c, Crop k, long amount) {
        long b = c.on("garden-upgrades") ? c.sales.values()[Math.min(s.upgrade("sales"), c.sales.values().length - 1)] : 0;
        return Math.floorDiv(Math.multiplyExact(Math.multiplyExact(k.sell(), amount), 100 + b), 100L);
    }

    /** amount -1 sells everything that is not reserved. */
    public static long[] sell(Tx t, Settings c, String product, long amount) {
        feature(c, "garden-selling"); feature(c, "coins"); need(t, Perm.SELL);
        Crop k = c.crops.values().stream().filter(x -> x.product().equals(product)).findFirst().orElseThrow(() -> new Reject("not-sellable"));
        long n = amount == -1 ? t.s.stockFree(product) : amount;
        if (n <= 0) throw new Reject("missing", "quantity", 1L, "unit", product);
        takeStock(t, Map.of(product, n), "sell");
        long money = price(t.s, c, k, n);
        addCoins(t, money, "sell:" + product);
        return new long[]{n, money};
    }

    public static void deposit(Tx t, Settings c, String item, long n) {
        need(t, Perm.STOCK_DEPOSIT);
        if (n <= 0 || t.s.stock(item) + n > capacity(t.s, c)) throw new Reject("stock-full");
        addStock(t, item, n);
        t.ledger(item, n, "deposit");
    }

    public static void withdraw(Tx t, String item, long n) {
        need(t, Perm.STOCK_WITHDRAW);
        if (n <= 0) throw new Reject("bad-number");
        takeStock(t, Map.of(item, n), "withdraw");
    }

    /** Missions that this change completed, for one short notice. */
    public static List<Mission> newlyReady(IslandState before, IslandState after, Settings c, UUID player, long now) {
        if (before == null || !c.on("mission-system") || before.progress.equals(after.progress)) return List.of();
        List<Mission> l = new ArrayList<>();
        for (Mission m : c.missions.values()) if (c.available(m) && view(after, c, m, player, now).status == Status.READY && view(before, c, m, player, now).status != Status.READY) l.add(m);
        return l;
    }

    /** Takes up to max items, the rest stays in the mailbox. */
    public static IslandState.Mail takeMail(Tx t, String id, long max) {
        IslandState.Mail m = t.s.mail.get(id);
        if (m == null) throw new Reject("duplicate");
        if (m.player() == null) need(t, Perm.CLAIM); else if (!m.player().equals(t.actor.toString())) throw new Reject("no-permission");
        long n = Math.min(max, m.amount());
        if (n <= 0) throw new Reject("inventory-full");
        if (n == m.amount()) t.s.mail.remove(id); else t.s.mail.put(id, new IslandState.Mail(m.player(), m.item(), m.amount() - n));
        return new IslandState.Mail(m.player(), m.item(), n);
    }

    // ------------------------------------------------------------------ missions

    public enum Status { LOCKED, ACTIVE, READY, CLAIMED, WAITING }
    public record View(Mission mission, Status status, long[] progress, long waitMillis) {}

    private static String subject(Mission m, UUID player) { return m.scope().equals("PLAYER") ? player.toString() : "island"; }

    private static String period(IslandState s, Settings c, Mission m, String subject, long now) {
        long d = dayView(s, c, now);
        return switch (m.repeat()) {
            case "DAILY" -> "d" + d;
            case "WEEKLY" -> "w" + week(d);
            case "COOLDOWN" -> {
                long n = s.counters.getOrDefault("cycle:" + m.id() + ":" + subject, 0L);
                Long at = s.claims.get(claimKey(m, subject, "c" + n));
                yield "c" + (at != null && now >= at + m.cooldown() * 1000 ? n + 1 : n);
            }
            default -> "once";
        };
    }

    private static String claimKey(Mission m, String subject, String period) { return m.id() + "|" + subject + "|" + period; }
    private static String progressKey(Mission m, String subject, String period, int i) { return m.id() + "|" + m.structure() + "|" + subject + "|" + period + "|" + i; }

    public static View view(IslandState s, Settings c, Mission m, UUID player, long now) {
        String sub = subject(m, player), per = period(s, c, m, sub, now);
        long[] p = new long[m.objectives().size()];
        boolean full = true;
        for (int i = 0; i < p.length; i++) {
            p[i] = s.progress.getOrDefault(progressKey(m, sub, per, i), 0L);
            full &= p[i] >= m.objectives().get(i).amount();
        }
        Long claimed = s.claims.get(claimKey(m, sub, per));
        if (claimed != null) {
            for (int i = 0; i < p.length; i++) p[i] = m.objectives().get(i).amount();
            if (m.repeat().equals("ONCE")) return new View(m, Status.CLAIMED, p, 0);
            long d = dayView(s, c, now);
            long next = switch (m.repeat()) { case "DAILY" -> nextDay(d + 1, c.zone); case "WEEKLY" -> nextDay(week(d) + 7, c.zone); default -> claimed + m.cooldown() * 1000; };
            return new View(m, Status.WAITING, p, Math.max(0, next - now));
        }
        for (String r : m.requires()) if (s.claims.keySet().stream().noneMatch(k -> k.startsWith(r + "|"))) return new View(m, Status.LOCKED, p, 0);
        return new View(m, full ? Status.READY : Status.ACTIVE, p, 0);
    }

    /** Counts one successful event for every open mission. */
    public static void event(Tx t, Settings c, UUID player, String type, String key, long n) {
        if (!c.on("mission-system") || n <= 0) return;
        for (Mission m : c.missions.values()) {
            boolean relevant = false;
            for (Objective o : m.objectives()) relevant |= o.type().equals(type) && (o.key().equals("*") || o.key().equals(key));
            if (!relevant || !c.available(m)) continue;
            View v = view(t.s, c, m, player, t.now);
            if (v.status != Status.ACTIVE) continue;
            for (int i = 0; i < m.objectives().size(); i++) {
                Objective o = m.objectives().get(i);
                if (o.type().equals(type) && (o.key().equals("*") || o.key().equals(key))) addProgress(t, c, m, player, i, n);
            }
        }
    }

    private static void addProgress(Tx t, Settings c, Mission m, UUID player, int i, long n) {
        day(t, c);
        String sub = subject(m, player), per = period(t.s, c, m, sub, t.now), key = progressKey(m, sub, per, i);
        String head = m.id() + "|", mid = "|" + sub + "|";
        t.s.progress.keySet().removeIf(k -> k.startsWith(head) && k.contains(mid) && !k.contains("|" + per + "|"));
        t.s.progress.merge(key, n, (a, b) -> Math.min(m.objectives().get(i).amount(), a + b));
        t.s.progress.compute(key, (k, v) -> Math.min(m.objectives().get(i).amount(), v));
    }

    private static Mission mission(Settings c, String id) {
        feature(c, "mission-system");
        Mission m = c.missions.get(id);
        if (m == null || !c.available(m)) throw new Reject("mission-gone");
        return m;
    }

    /** Hands over all stock goals together or nothing at all. */
    public static Map<String, Long> deliver(Tx t, Settings c, String id) {
        Mission m = mission(c, id);
        need(t, Perm.CLAIM);
        View v = view(t.s, c, m, t.actor, t.now);
        if (v.status != Status.ACTIVE) throw new Reject("mission-not-open");
        Map<String, Long> all = new LinkedHashMap<>();
        for (int i = 0; i < v.progress.length; i++) { Objective o = m.objectives().get(i); if (o.type().equals("DELIVER_STOCK") && v.progress[i] < o.amount()) all.merge(o.key(), o.amount(), Long::sum); }
        if (all.isEmpty()) throw new Reject("mission-not-open");
        takeStock(t, all, "mission:" + id);
        for (int i = 0; i < v.progress.length; i++) { Objective o = m.objectives().get(i); if (o.type().equals("DELIVER_STOCK")) addProgress(t, c, m, t.actor, i, o.amount()); }
        return all;
    }

    public static Mission claim(Tx t, Settings c, String id) {
        Mission m = mission(c, id);
        if (m.scope().equals("ISLAND")) need(t, Perm.CLAIM); else if (t.s.role(t.actor) == null) throw new Reject("no-permission");
        View v = view(t.s, c, m, t.actor, t.now);
        if (v.status == Status.CLAIMED || v.status == Status.WAITING) throw new Reject("already-claimed");
        if (v.status != Status.READY) throw new Reject("mission-not-open");
        day(t, c);
        String sub = subject(m, t.actor), per = period(t.s, c, m, sub, t.now);
        t.s.claims.keySet().removeIf(k -> k.startsWith(m.id() + "|" + sub + "|"));
        t.s.claims.put(claimKey(m, sub, per), t.now);
        if (per.startsWith("c")) t.s.counters.put("cycle:" + m.id() + ":" + sub, Long.parseLong(per.substring(1)));
        String why = "mission:" + id;
        if (c.on("coins")) addCoins(t, m.coins(), why);
        if (c.on("garden-farming-xp") && c.on("garden")) addXp(t, c, m.xp(), why);
        String ref = id + ":" + per + ":" + (sub.length() > 8 ? sub.substring(0, 8) : sub);
        m.stock().forEach((k, n) -> rewardStock(t, c, k, n, why, ref));
        m.items().forEach((k, n) -> t.s.mail.put(ref + ":i:" + k, new IslandState.Mail(m.scope().equals("PLAYER") ? t.actor.toString() : null, k, n)));
        return m;
    }

    // ------------------------------------------------------------------ OmniTool

    public static ToolBranch branch(Settings c, String k) { return switch (k) { case "coverage" -> c.coverage; case "bounty" -> c.bounty; case "insight" -> c.insight; default -> throw new Reject("unknown-upgrade"); }; }
    public static int branchLevel(Tool t, String k) { return switch (k) { case "coverage" -> t.coverage(); case "bounty" -> t.bounty(); default -> t.insight(); }; }
    public static boolean branchEnabled(Settings c, String k) { return c.on("omnitool") && branch(c, k).enabled() && (!k.equals("insight") || c.on("garden-farming-xp") && c.on("garden-harvest-xp")); }

    /** Every issue invalidates the previous copy. */
    public static Tool issueTool(Tx t, Settings c) {
        feature(c, "omnitool");
        if (t.s.role(t.actor) == null) throw new Reject("no-permission");
        Tool o = t.s.tool(t.actor);
        Tool n = new Tool(o.serial() + 1, true, o.mode(), o.harvests(), o.coverage(), o.bounty(), o.insight(), o.insightCount());
        t.s.tools.put(t.actor, n);
        return n;
    }

    public static int toolMode(Tx t, Settings c) {
        Tool o = t.s.tool(t.actor);
        int max = c.coverage.enabled() ? o.coverage() : 0, mode = o.mode() >= max ? 0 : o.mode() + 1;
        t.s.tools.put(t.actor, new Tool(o.serial(), o.issued(), mode, o.harvests(), o.coverage(), o.bounty(), o.insight(), o.insightCount()));
        return mode;
    }

    public static ToolStep upgradeTool(Tx t, Settings c, UUID target, String k, int expected) {
        need(t, Perm.SPEND); need(t, Perm.TOOL_UPGRADE);
        if (!branchEnabled(c, k)) throw new Reject("feature-off");
        if (t.s.role(target) == null) throw new Reject("not-member");
        Tool o = t.s.tool(target);
        int lv = branchLevel(o, k);
        if (lv != expected) throw new Reject("changed");
        List<ToolStep> steps = branch(c, k).steps();
        if (lv >= steps.size()) throw new Reject("max-level");
        ToolStep st = steps.get(lv);
        if (o.harvests() < st.harvests()) throw new Reject("missing", "quantity", st.harvests() - o.harvests(), "unit", "harvests");
        pay(t, c, st.coins(), st.xp(), "tool:" + k);
        t.s.tools.put(target, new Tool(o.serial(), o.issued(), o.mode(), o.harvests(), o.coverage() + (k.equals("coverage") ? 1 : 0), o.bounty() + (k.equals("bounty") ? 1 : 0),
                o.insight() + (k.equals("insight") ? 1 : 0), o.insightCount()));
        event(t, c, target, "UPGRADE", k, 1);
        return st;
    }

    // ------------------------------------------------------------------ cottage

    public static boolean ownsSkin(IslandState s, Settings c, String id) { return s.skins.contains(id) || !c.on("garden-farming-xp"); }

    public static Job skin(Tx t, Settings c, String id, String jobId) {
        feature(c, "cottage-skins"); need(t, Perm.SKIN);
        var st = c.styles.get(id);
        if (st == null || !st.enabled()) throw new Reject("feature-off");
        if (!ownsSkin(t.s, c, id)) throw new Reject("skin-locked", "quantity", st.minXp() - t.s.xpTotal);
        if (id.equals(t.s.skin)) throw new Reject("skin-same");
        if (!t.s.garden.equals("READY")) throw new Reject("garden-building");
        long w = t.s.skinAt + c.skinCooldown * 1000L - t.now;
        if (w > 0) throw new Reject("cooldown", "seconds", Math.ceilDiv(w, 1000L));
        t.s.skinAt = t.now;
        Job j = new Job(jobId, t.s.id, "SKIN", id, t.s.skin, "RESERVED", 0, "", t.now);
        t.s.skin = id;
        t.job(j);
        return j;
    }
}
