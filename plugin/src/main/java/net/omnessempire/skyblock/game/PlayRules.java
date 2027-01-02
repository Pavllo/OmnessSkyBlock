package net.omnessempire.skyblock.game;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.omnessempire.skyblock.config.Play;
import net.omnessempire.skyblock.config.Settings;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.IslandState.Cube;
import net.omnessempire.skyblock.data.IslandState.Spawner;
import net.omnessempire.skyblock.data.IslandState.Unlock;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.data.Store.Delivery;
import net.omnessempire.skyblock.data.Store.People;
import net.omnessempire.skyblock.data.Store.Tx;
import net.omnessempire.skyblock.data.Store.Weapon;

/** Rules of dungeons, spawners, weapons and cubes on a transaction copy, like {@link Game}. */
public final class PlayRules {
    /** Counter of islands whose older spawners were already recognised. */
    public static final String SCANNED = "spawner.scan";
    private PlayRules() {}

    private static void feature(Settings c, String f) { if (!c.on(f)) throw new Reject("feature-off"); }

    // ------------------------------------------------------------------ dungeons

    public static long wins(IslandState s, String challenge) { return s.counters.getOrDefault("dungeon.wins." + challenge, 0L); }

    /** Milliseconds until the island may repeat a challenge. */
    public static long wait(IslandState s, Settings c, Play.Challenge ch, long now) {
        Long at = s.counters.get("dungeon.at." + ch.id());
        return at == null ? 0 : Math.max(0, at + c.play.tiers.get(ch.tier()).cooldown() * 1000L - now);
    }

    public static boolean open(IslandState s, Play.Challenge ch) { return ch.requires().stream().allMatch(r -> wins(s, r) > 0); }

    /** One win: species for the island once, coins for each active player, the first bonus once in a life. */
    public static Map<UUID, Long> win(Tx t, Play.Challenge ch, Play.Tier tier, Collection<String> species, Collection<UUID> players) {
        for (String id : species) t.s.unlocks.putIfAbsent(id, new Unlock("dungeon:" + ch.id(), t.now));
        t.s.counters.merge("dungeon.wins." + ch.id(), 1L, Long::sum);
        t.s.counters.put("dungeon.at." + ch.id(), t.now);
        Map<UUID, Long> paid = new TreeMap<>();
        for (UUID p : players) {
            long n = t.people.first(p, ch.id()) ? tier.first() : tier.repeat();
            t.people.add(p, n, "dungeon:" + ch.id());
            paid.put(p, n);
        }
        t.history("dungeon-win");
        return paid;
    }

    // ------------------------------------------------------------------ spawners

    public static void unlocked(IslandState s, String species) { if (!s.unlocks.containsKey(species)) throw new Reject("spawner-locked"); }

    /** Pays and leaves the item in the personal mailbox of bought spawners in one step. */
    public static Delivery buySpawner(Tx t, Settings c, String species, int amount, String id) {
        feature(c, "spawner-stacks"); feature(c, "coins");
        Game.need(t, Perm.SPEND);
        Play.Species sp = c.play.sale(species);
        if (sp == null) throw new Reject("spawner-gone");
        unlocked(t.s, species);
        if (amount < 1 || amount > c.play.maxSpawnerStack) throw new Reject("bad-number");
        Game.pay(t, c, Math.multiplyExact(sp.price(), (long) amount), 0, "spawner");
        Delivery d = new Delivery(id, t.actor, species, amount, t.now);
        t.people.deliver(d);
        return d;
    }

    private static void room(Tx t, Settings c, int amount) {
        if (!c.on("spawner-limit")) return;
        int limit = Game.spawnerLimit(t.s, c);
        if (t.s.spawnerUnits() + amount > limit) throw new Reject("spawner-limit", "limit", limit);
    }

    public static void placeSpawner(Tx t, Settings c, String spot, String species, int amount, String code) {
        feature(c, "spawner-stacks");
        Game.need(t, Perm.BUILD); Game.need(t, Perm.SPAWNERS);
        unlocked(t.s, species);
        if (t.s.spawners.containsKey(spot)) throw new Reject("changed");
        if (amount < 1 || amount > c.play.maxSpawnerStack) throw new Reject("bad-number");
        room(t, c, amount);
        t.s.spawners.put(spot, new Spawner(species, amount, code));
    }

    public static void addSpawner(Tx t, Settings c, String spot, String species, int amount) {
        feature(c, "spawner-stacks");
        Game.need(t, Perm.SPAWNERS);
        unlocked(t.s, species);
        Spawner s = t.s.spawners.get(spot);
        if (s == null || !s.species().equals(species)) throw new Reject("changed");
        if (amount < 1) throw new Reject("bad-number");
        if (s.amount() + amount > c.play.maxSpawnerStack) throw new Reject("stack-full", "limit", c.play.maxSpawnerStack);
        room(t, c, amount);
        t.s.spawners.put(spot, new Spawner(species, s.amount() + amount, s.code()));
    }

    /** Units leave the block and wait for the player. Returns what stays in the block. */
    public static int takeSpawner(Tx t, String spot, int amount, String id) {
        Game.need(t, Perm.SPAWNERS);
        Spawner s = t.s.spawners.get(spot);
        if (s == null || amount < 1 || s.amount() < amount) throw new Reject("changed");
        if (s.amount() == amount) t.s.spawners.remove(spot); else t.s.spawners.put(spot, new Spawner(s.species(), s.amount() - amount, s.code()));
        t.people.deliver(new Delivery(id, t.actor, s.species(), amount, t.now));
        return s.amount() - amount;
    }

    /** Spawners from before this version: kept, recorded and their species recognised, once for each island. */
    public static void legacy(Tx t, Map<String, Spawner> found) {
        if (t.s.counters.containsKey(SCANNED)) return;
        found.forEach((spot, s) -> { if (t.s.spawners.putIfAbsent(spot, s) == null) t.s.unlocks.putIfAbsent(s.species(), new Unlock("legacy", t.now)); });
        t.s.counters.put(SCANNED, t.now);
        t.history("spawner-legacy");
    }

    public static void admin(Tx t, String species, boolean on, String reason) {
        if (on) t.s.unlocks.putIfAbsent(species, new Unlock("admin:" + reason, t.now)); else t.s.unlocks.remove(species);
    }

    // ------------------------------------------------------------------ weapons

    public static int buyWeapon(People w, UUID p, Play.Weapon x, int have) {
        Weapon now = w.weapon(p, x.id());
        int grade = now == null ? 0 : now.grade();
        if (grade != have) throw new Reject("changed");
        if (grade >= x.max()) throw new Reject("max-level");
        w.add(p, -x.coins()[grade], "weapon:" + x.id());
        w.weapon(p, x.id(), new Weapon(grade + 1, now == null ? 1 : now.serial(), now == null ? "" : now.enchants()));
        return grade + 1;
    }

    // ------------------------------------------------------------------ mining cubes

    private static Cube cube(Tx t, String id) { Cube c = t.s.cubes.get(id); if (c == null) throw new Reject("changed"); return c; }

    public static String buyCube(Tx t, Settings c, int side) {
        feature(c, "mining-cubes"); feature(c, "coins");
        Game.need(t, Perm.SPEND); Game.need(t, Perm.CUBE_MANAGE);
        if (t.s.cubes.size() >= c.play.cubesPerIsland) throw new Reject("cubes-full", "limit", c.play.cubesPerIsland);
        Game.pay(t, c, c.play.sides.get(side).coins(), 0, "cube");
        int n = 1;
        while (t.s.cubes.containsKey("k" + n)) n++;
        t.s.cubes.put("k" + n, new Cube("", side, 0, 0, false, Map.of()));
        return "k" + n;
    }

    /** True when two cubes with their free edge would touch. Spots are lowest corners in the same world. */
    public static boolean overlap(int[] a, int sa, int[] b, int sb, int margin) {
        for (int i = 0; i < 3; i++) if (a[i] + sa + margin <= b[i] || b[i] + sb + margin <= a[i]) return false;
        return true;
    }
    public static int[] corner(String spot) { String[] p = spot.split(":"); return new int[]{Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3])}; }

    public static Cube placeCube(Tx t, Settings c, String id, String spot) {
        feature(c, "mining-cubes");
        Game.need(t, Perm.BUILD); Game.need(t, Perm.CUBE_MANAGE);
        Cube x = cube(t, id);
        if (x.placed()) throw new Reject("changed");
        for (Cube o : t.s.cubes.values()) if (o.placed() && overlap(corner(o.spot()), o.side(), corner(spot), x.side(), c.play.cubeMargin)) throw new Reject("cube-blocked");
        Cube n = new Cube(spot, x.side(), x.quality(), x.tempo(), true, x.items());
        t.s.cubes.put(id, n);
        return n;
    }

    /** Storage, levels and the cube itself stay with the island. */
    public static Cube liftCube(Tx t, String id) {
        Game.need(t, Perm.CUBE_MANAGE);
        Cube x = cube(t, id);
        if (!x.placed()) throw new Reject("changed");
        t.s.cubes.put(id, new Cube("", x.side(), x.quality(), x.tempo(), false, x.items()));
        return x;
    }

    public static void upgradeCube(Tx t, Settings c, String id, boolean quality, int have) {
        feature(c, "mining-cubes"); feature(c, "coins");
        Game.need(t, Perm.SPEND); Game.need(t, Perm.CUBE_MANAGE);
        Cube x = cube(t, id);
        int now = quality ? x.quality() : x.tempo();
        long[] coins = quality ? c.play.qualityCoins : c.play.tempoCoins;
        if (now != have) throw new Reject("changed");
        if (now >= coins.length) throw new Reject("max-level");
        Game.pay(t, c, coins[now], 0, "cube");
        t.s.cubes.put(id, new Cube(x.spot(), x.side(), quality ? now + 1 : x.quality(), quality ? x.tempo() : now + 1, x.placed(), x.items()));
    }

    /** Mined blocks. Everything above the capacity was refused before mining, the rest is cut here once more. */
    public static void store(Tx t, Settings c, String id, Map<String, Long> mined) {
        Cube x = t.s.cubes.get(id);
        if (x == null) return;
        Map<String, Long> m = new TreeMap<>(x.items());
        long room = Math.max(0, c.play.sides.get(x.side()).storage() - x.stored());
        for (var e : mined.entrySet()) { long n = Math.min(room, e.getValue()); if (n > 0) { m.merge(e.getKey(), n, Math::addExact); room -= n; } }
        t.s.cubes.put(id, x.with(m));
    }

    private static long take(Tx t, String id, String item, long amount) {
        Cube x = cube(t, id);
        long have = x.items().getOrDefault(item, 0L), n = Math.min(have, amount);
        if (n <= 0) throw new Reject("changed");
        Map<String, Long> m = new TreeMap<>(x.items());
        if (have == n) m.remove(item); else m.put(item, have - n);
        t.s.cubes.put(id, x.with(m));
        return n;
    }

    /** Moves products to the personal part of the island mailbox, from there they reach the inventory. */
    public static long withdrawCube(Tx t, String id, String item, long amount, String mail) {
        Game.need(t, Perm.CUBE_MINE); Game.need(t, Perm.STOCK_WITHDRAW);
        long n = take(t, id, item, amount);
        t.s.mail.put(mail, new IslandState.Mail(t.actor.toString(), item, n));
        return n;
    }

    /** item null sells everything. Returns the coins. */
    public static long sellCube(Tx t, Settings c, String id, String item) {
        feature(c, "coins");
        Game.need(t, Perm.SELL);
        Map<String, Long> price = new TreeMap<>();
        c.play.ores.values().forEach(o -> price.put(o.item(), o.sell()));
        long sum = 0;
        for (String k : item != null ? java.util.List.of(item) : java.util.List.copyOf(cube(t, id).items().keySet())) {
            long each = price.getOrDefault(k, 0L);
            if (each <= 0) { if (item != null) throw new Reject("not-sellable"); continue; }
            sum = Math.addExact(sum, Math.multiplyExact(each, take(t, id, k, Long.MAX_VALUE)));
        }
        if (sum <= 0) throw new Reject("not-sellable");
        Game.addCoins(t, sum, "cube-sell");
        return sum;
    }
}
