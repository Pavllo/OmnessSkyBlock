package net.omnessempire.skyblock.data;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Everything a team owns. Published instances are never changed: a transaction works on a copy and
 * the copy replaces the published one only after the database commit.
 */
public final class IslandState {
    public enum Role { MEMBER, MANAGER, OWNER }
    public enum PlotState { LOCKED, EMPTY, BUILDING, ACTIVE, RECOVERY }
    public record Member(String name, Role role, long seen) {}
    public record Warp(double x, double y, double z, float yaw, float pitch, boolean open) {}
    public record Plot(PlotState state, String crop, String previous, int revision, String job) {}
    public record OrderRow(long at, long day, long count) {}
    public record Mail(String player, String item, long amount) {}
    /** serial changes on every issue, so an older copy stops working. */
    public record Tool(int serial, boolean issued, int mode, long harvests, int coverage, int bounty, int insight, long insightCount) {
        public static final Tool NEW = new Tool(0, false, 0, 0, 0, 0, 0, 0);
    }

    public record Unlock(String source, long at) {}
    /** code is also written into the block, so a block restored by a crash is recognised. */
    public record Spawner(String species, int amount, String code) {}
    /** A bought mining cube. It stays owned when it is taken down, spot is its lowest corner. */
    public record Cube(String spot, int side, int quality, int tempo, boolean placed, Map<String, Long> items) {
        public long stored() { return items.values().stream().mapToLong(Long::longValue).sum(); }
        public Cube with(Map<String, Long> n) { return new Cube(spot, side, quality, tempo, placed, n); }
    }

    public UUID id, owner;
    public String name = "", type = "default", skin = "classic";
    /** BUILDING, READY or DELETING. */
    public String status = "BUILDING";
    /** NONE, BUILDING, STARTER (B1 usable) or READY. */
    public String garden = "NONE";
    public int grid;
    public boolean locked = true;
    public long revision, created, coins, coinsReserved, xpTotal, xpSaldo, xpReserved, skinAt, worth, spawnerCount;
    public double homeX, homeY, homeZ;
    public float homeYaw, homePitch;
    public boolean homeSet;
    public Map<UUID, Member> members = new LinkedHashMap<>();
    /** "ROLE:permission" to value, only differences from the defaults. */
    public Map<String, Boolean> perms = new TreeMap<>();
    public Map<UUID, String> bans = new LinkedHashMap<>();
    public Map<String, Warp> warps = new TreeMap<>();
    public Map<String, Integer> upgrades = new TreeMap<>();
    public Map<String, Long> stock = new TreeMap<>(), reserved = new TreeMap<>(), counters = new TreeMap<>(), progress = new TreeMap<>(), claims = new TreeMap<>();
    public Map<String, Plot> plots = new TreeMap<>();
    public TreeSet<String> licenses = new TreeSet<>(), skins = new TreeSet<>();
    public Map<String, OrderRow> orders = new TreeMap<>();
    public Map<UUID, Tool> tools = new LinkedHashMap<>();
    public Map<String, Mail> mail = new TreeMap<>();

    public Map<String, Unlock> unlocks = new TreeMap<>();
    public Map<String, Spawner> spawners = new TreeMap<>();
    /** Cube records are immutable, every change replaces one. */
    public Map<String, Cube> cubes = new TreeMap<>();

    /** Spawner units, not blocks. */
    public int spawnerUnits() { return spawners.values().stream().mapToInt(Spawner::amount).sum(); }

    public IslandState copy() {
        IslandState s = new IslandState();
        s.id = id; s.owner = owner; s.name = name; s.type = type; s.skin = skin; s.status = status; s.garden = garden; s.grid = grid; s.locked = locked;
        s.revision = revision; s.created = created; s.coins = coins; s.coinsReserved = coinsReserved; s.xpTotal = xpTotal; s.xpSaldo = xpSaldo; s.xpReserved = xpReserved;
        s.skinAt = skinAt; s.worth = worth; s.spawnerCount = spawnerCount;
        s.homeX = homeX; s.homeY = homeY; s.homeZ = homeZ; s.homeYaw = homeYaw; s.homePitch = homePitch; s.homeSet = homeSet;
        s.members = new LinkedHashMap<>(members); s.perms = new TreeMap<>(perms); s.bans = new LinkedHashMap<>(bans); s.warps = new TreeMap<>(warps);
        s.upgrades = new TreeMap<>(upgrades); s.stock = new TreeMap<>(stock); s.reserved = new TreeMap<>(reserved); s.counters = new TreeMap<>(counters);
        s.progress = new TreeMap<>(progress); s.claims = new TreeMap<>(claims); s.plots = new TreeMap<>(plots); s.licenses = new TreeSet<>(licenses);
        s.skins = new TreeSet<>(skins); s.orders = new TreeMap<>(orders); s.tools = new LinkedHashMap<>(tools); s.mail = new TreeMap<>(mail);
        s.unlocks = new TreeMap<>(unlocks); s.spawners = new TreeMap<>(spawners); s.cubes = new TreeMap<>(cubes);
        return s;
    }

    public Role role(UUID player) { Member m = members.get(player); return m == null ? null : m.role; }
    public long coinsFree() { return coins - coinsReserved; }
    public long xpFree() { return xpSaldo - xpReserved; }
    public long stock(String item) { return stock.getOrDefault(item, 0L); }
    public long stockFree(String item) { return stock(item) - reserved.getOrDefault(item, 0L); }
    public int upgrade(String key) { return upgrades.getOrDefault(key, 0); }
    public Plot plot(String id) { return plots.getOrDefault(id, new Plot(PlotState.LOCKED, null, null, 0, null)); }
    public Tool tool(UUID player) { return tools.getOrDefault(player, Tool.NEW); }
    public List<String> unlocked() {
        List<String> l = new ArrayList<>();
        plots.forEach((k, v) -> { if (v.state != PlotState.LOCKED) l.add(k); });
        return l;
    }

    /** Database invariants. A violation aborts the transaction. */
    public void check() {
        if (coinsReserved < 0 || coins < coinsReserved) throw new IllegalStateException("coins invariant broken: " + coins + "/" + coinsReserved);
        if (xpReserved < 0 || xpSaldo < xpReserved || xpTotal < xpSaldo) throw new IllegalStateException("Farming XP invariant broken: " + xpTotal + "/" + xpSaldo + "/" + xpReserved);
        stock.forEach((k, v) -> { if (v < 0 || v < reserved.getOrDefault(k, 0L)) throw new IllegalStateException("stock invariant broken: " + k + " " + v); });
        reserved.forEach((k, v) -> { if (v < 0 || v > stock(k)) throw new IllegalStateException("reservation invariant broken: " + k + " " + v); });
        if (members.values().stream().filter(m -> m.role == Role.OWNER).count() != 1 || role(owner) != Role.OWNER) throw new IllegalStateException("exactly one owner is required");
        spawners.forEach((k, v) -> { if (v.amount <= 0) throw new IllegalStateException("spawner invariant broken: " + k + " " + v.amount); });
        cubes.forEach((k, v) -> v.items.forEach((m, n) -> { if (n <= 0) throw new IllegalStateException("cube storage invariant broken: " + k + " " + m + " " + n); }));
    }

    // ------------------------------------------------------------------ rows

    private static Object b(boolean v) { return v ? 1L : 0L; }

    /** Every table row of this island: key columns first, island id always leads. */
    public Map<Table, Map<List<Object>, List<Object>>> rows() {
        Map<Table, Map<List<Object>, List<Object>>> r = new EnumMap<>(Table.class);
        for (Table t : Table.values()) if (t.island) r.put(t, new LinkedHashMap<>());
        String i = id.toString();
        r.get(Table.ISLANDS).put(List.of(i), java.util.Arrays.asList(owner.toString(), name, type, skin, status, garden, (long) grid, b(locked), revision, created,
                coins, coinsReserved, xpTotal, xpSaldo, xpReserved, skinAt, worth, spawnerCount, homeX, homeY, homeZ, (double) homeYaw, (double) homePitch, b(homeSet)));
        members.forEach((k, v) -> r.get(Table.MEMBERS).put(List.of(i, k.toString()), List.of(v.name, v.role.name(), v.seen)));
        perms.forEach((k, v) -> r.get(Table.PERMISSIONS).put(List.of(i, k), List.of(b(v))));
        bans.forEach((k, v) -> r.get(Table.BANS).put(List.of(i, k.toString()), List.of(v)));
        warps.forEach((k, v) -> r.get(Table.WARPS).put(List.of(i, k), List.of(v.x, v.y, v.z, (double) v.yaw, (double) v.pitch, b(v.open))));
        upgrades.forEach((k, v) -> r.get(Table.UPGRADES).put(List.of(i, k), List.of((long) v)));
        TreeSet<String> items = new TreeSet<>(stock.keySet());
        items.addAll(reserved.keySet());
        for (String k : items) r.get(Table.STOCK).put(List.of(i, k), List.of(stock(k), reserved.getOrDefault(k, 0L)));
        counters.forEach((k, v) -> r.get(Table.COUNTERS).put(List.of(i, k), List.of(v)));
        progress.forEach((k, v) -> r.get(Table.PROGRESS).put(List.of(i, k), List.of(v)));
        claims.forEach((k, v) -> r.get(Table.CLAIMS).put(List.of(i, k), List.of(v)));
        plots.forEach((k, v) -> r.get(Table.PLOTS).put(List.of(i, k), java.util.Arrays.asList(v.state.name(), v.crop, v.previous, (long) v.revision, v.job)));
        licenses.forEach(k -> r.get(Table.LICENSES).put(List.of(i, k), List.of(1L)));
        skins.forEach(k -> r.get(Table.SKINS).put(List.of(i, k), List.of(1L)));
        orders.forEach((k, v) -> r.get(Table.ORDERS).put(List.of(i, k), List.of(v.at, v.day, v.count)));
        tools.forEach((k, v) -> r.get(Table.TOOLS).put(List.of(i, k.toString()), List.of((long) v.serial, b(v.issued), (long) v.mode, v.harvests, (long) v.coverage, (long) v.bounty, (long) v.insight, v.insightCount)));
        mail.forEach((k, v) -> r.get(Table.MAIL).put(List.of(i, k), java.util.Arrays.asList(v.player, v.item, v.amount)));
        unlocks.forEach((k, v) -> r.get(Table.UNLOCKS).put(List.of(i, k), List.of(v.source, v.at)));
        spawners.forEach((k, v) -> r.get(Table.SPAWNER_BLOCKS).put(List.of(i, k), List.of(v.species, (long) v.amount, v.code)));
        cubes.forEach((k, v) -> {
            r.get(Table.CUBES).put(List.of(i, k), List.of(v.spot, (long) v.side, (long) v.quality, (long) v.tempo, b(v.placed)));
            v.items.forEach((m, n) -> r.get(Table.CUBE_ITEMS).put(List.of(i, k, m), List.of(n)));
        });
        return r;
    }

    private static int n(Object o) { return ((Number) o).intValue(); }
    private static long l(Object o) { return ((Number) o).longValue(); }
    private static double d(Object o) { return ((Number) o).doubleValue(); }
    private static String s(Object o) { return (String) o; }

    /** Applies one loaded row, columns in table order. */
    public void load(Table t, Object[] c) {
        switch (t) {
            case ISLANDS -> {
                id = UUID.fromString(s(c[0])); owner = UUID.fromString(s(c[1])); name = s(c[2]); type = s(c[3]); skin = s(c[4]); status = s(c[5]); garden = s(c[6]);
                grid = n(c[7]); locked = l(c[8]) != 0; revision = l(c[9]); created = l(c[10]); coins = l(c[11]); coinsReserved = l(c[12]); xpTotal = l(c[13]); xpSaldo = l(c[14]);
                xpReserved = l(c[15]); skinAt = l(c[16]); worth = l(c[17]); spawnerCount = l(c[18]); homeX = d(c[19]); homeY = d(c[20]); homeZ = d(c[21]);
                homeYaw = (float) d(c[22]); homePitch = (float) d(c[23]); homeSet = l(c[24]) != 0;
            }
            case MEMBERS -> members.put(UUID.fromString(s(c[1])), new Member(s(c[2]), Role.valueOf(s(c[3])), l(c[4])));
            case PERMISSIONS -> perms.put(s(c[1]), l(c[2]) != 0);
            case BANS -> bans.put(UUID.fromString(s(c[1])), s(c[2]));
            case WARPS -> warps.put(s(c[1]), new Warp(d(c[2]), d(c[3]), d(c[4]), (float) d(c[5]), (float) d(c[6]), l(c[7]) != 0));
            case UPGRADES -> upgrades.put(s(c[1]), n(c[2]));
            case STOCK -> { stock.put(s(c[1]), l(c[2])); if (l(c[3]) != 0) reserved.put(s(c[1]), l(c[3])); }
            case COUNTERS -> counters.put(s(c[1]), l(c[2]));
            case PROGRESS -> progress.put(s(c[1]), l(c[2]));
            case CLAIMS -> claims.put(s(c[1]), l(c[2]));
            case PLOTS -> plots.put(s(c[1]), new Plot(PlotState.valueOf(s(c[2])), s(c[3]), s(c[4]), n(c[5]), s(c[6])));
            case LICENSES -> licenses.add(s(c[1]));
            case SKINS -> skins.add(s(c[1]));
            case ORDERS -> orders.put(s(c[1]), new OrderRow(l(c[2]), l(c[3]), l(c[4])));
            case TOOLS -> tools.put(UUID.fromString(s(c[1])), new Tool(n(c[2]), l(c[3]) != 0, n(c[4]), l(c[5]), n(c[6]), n(c[7]), n(c[8]), l(c[9])));
            case MAIL -> mail.put(s(c[1]), new Mail(s(c[2]), s(c[3]), l(c[4])));
            case UNLOCKS -> unlocks.put(s(c[1]), new Unlock(s(c[2]), l(c[3])));
            case SPAWNER_BLOCKS -> spawners.put(s(c[1]), new Spawner(s(c[2]), n(c[3]), s(c[4])));
            case CUBES -> cubes.put(s(c[1]), new Cube(s(c[2]), n(c[3]), n(c[4]), n(c[5]), l(c[6]) != 0, Map.of()));
            case CUBE_ITEMS -> cubes.computeIfPresent(s(c[1]), (k, v) -> { Map<String, Long> m = new TreeMap<>(v.items); m.put(s(c[2]), l(c[3])); return v.with(m); });
            default -> throw new IllegalArgumentException(t.name());
        }
    }
}
