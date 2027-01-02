package net.omnessempire.skyblock.config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.omnessempire.skyblock.config.Settings.Text;

/** Dungeons, spawners, stacks, MobCoins, weapons, enchants and mining cubes. Immutable like {@link Settings}. */
public final class Play {
    public static final List<String> BRANCHES = List.of("undead", "cave", "desert", "nether", "water", "end", "illager", "farm", "lab");
    public static final List<String> ARENAS = List.of("crypt", "cave", "desert", "nether", "water", "end", "farm", "lab");
    public static final List<String> TOOLS = List.of("SWORD", "AXE", "SPEAR", "TRIDENT", "MACE", "BOW", "CROSSBOW", "PICKAXE");
    public static final List<String> ENCHANTS = List.of("lovac", "krvopija", "ostrina_lova", "usporavanje", "rudarska_sreca", "zurba");

    /** count is for one player, rider is null without a rider. */
    public record Group(String species, String rider, int count) {}
    public record Challenge(String id, Text name, String branch, String arena, String mode, int tier, List<String> requires, List<List<Group>> waves, Group fin, int finalHealth, List<String> protect, int hold, boolean ranged) {
        /** Every species that really appears in this challenge. */
        public Set<String> species() {
            Set<String> l = new java.util.LinkedHashSet<>(protect);
            for (List<Group> w : waves) for (Group g : w) { l.add(g.species); if (g.rider != null) l.add(g.rider); }
            if (fin != null) { l.add(fin.species); if (fin.rider != null) l.add(fin.rider); }
            return l;
        }
    }
    public record Tier(int seconds, int cooldown, long first, long repeat, int xp) {}
    public record Species(String id, boolean enabled, Text name, String challenge, long price, String environment, long mobcoins, int maxStack, int size, String reason) {}
    public record Weapon(String id, Text name, String item, String target, String ability, long[] power, int cooldown, long[] coins, long[] bonus) { public int max() { return coins.length; } }
    public record Enchant(String id, Text name, String icon, List<String> on, long[] values, long[] xp, int cooldown, int seconds) {
        public int max() { return values.length; }
        public long value(int level) { return level <= 0 ? 0 : values[Math.min(level, values.length) - 1]; }
    }
    public record Side(long coins, long storage) {}
    public record Ore(String item, long sell, int xp) {}

    // dungeons.yml
    public final String world;
    public final int copies, maxActive, maxPlayers, maxAlive, inviteSeconds, countdown, arenaCountdown, pause, reconnect, leave, stuck, countPercent, healthPercent, finalPercent, finalHealth, protectHealth, minPoints;
    public final List<String> commands;
    public final Map<Integer, Tier> tiers = new LinkedHashMap<>();
    public final Map<String, Challenge> challenges = new LinkedHashMap<>();
    // spawners.yml
    public final int maxSpawnerStack, interval, playerRange, spawnRange, nearbyLimit, islandMobs, checksPerTick;
    public final long[] spawnerLimits;
    public final Map<String, Species> species = new LinkedHashMap<>();
    // stacking.yml
    public final int maxStack, mergeRadius;
    public final boolean natural, environmentDrops, ai;
    // mobcoins.yml
    public final int saveSeconds;
    public final boolean mcAlias;
    // weapons.yml, enchants.yml
    public final int maxBonus;
    public final Map<String, Weapon> weapons = new LinkedHashMap<>();
    public final Map<String, Enchant> enchants = new LinkedHashMap<>();
    // cubes.yml
    public final int cubesPerIsland, cubeRange, cubeBlocks, cubeSave, cubeMargin;
    public final Map<Integer, Side> sides = new LinkedHashMap<>();
    public final List<Map<String, Integer>> quality = new ArrayList<>();
    public final long[] qualityCoins, tempoCoins, tempoSeconds;
    public final Map<String, Ore> ores = new LinkedHashMap<>();

    Play(Function<String, Yml> f) {
        Yml d = f.apply("dungeons.yml");
        world = Settings.world(d, "world", "omness_dungeons");
        copies = d.integer("copies", 2, 1, 8);
        maxActive = d.integer("max-active", 4, 1, 64);
        maxPlayers = d.integer("max-players", 6, 1, 20);
        maxAlive = d.integer("max-alive", 24, 4, 100);
        inviteSeconds = d.integer("invite-seconds", 120, 10, 3600);
        countdown = d.integer("countdown-seconds", 5, 1, 60);
        arenaCountdown = d.integer("arena-countdown-seconds", 10, 3, 120);
        pause = d.integer("pause-seconds", 8, 1, 120);
        reconnect = d.integer("reconnect-seconds", 60, 0, 600);
        leave = d.integer("leave-seconds", 10, 1, 120);
        stuck = d.integer("stuck-seconds", 25, 5, 600);
        countPercent = d.integer("scaling.count-percent", 50, 0, 500);
        healthPercent = d.integer("scaling.health-percent", 15, 0, 500);
        finalPercent = d.integer("scaling.final-health-percent", 35, 0, 500);
        finalHealth = d.integer("final-health-percent", 250, 100, 5000);
        protectHealth = d.integer("protect-health", 60, 1, 1000);
        minPoints = d.integer("contribution.min-points", 20, 0, 100000);
        commands = d.strings("allowed-commands").stream().map(s -> s.toLowerCase(java.util.Locale.ROOT)).toList();
        for (String k : d.sub("tiers").keys()) {
            Yml y = d.sub("tiers." + k);
            if (!k.matches("[1-9]")) { d.error("tiers." + k, "use a number from 1 to 9"); continue; }
            tiers.put(Integer.parseInt(k), new Tier(y.integer("seconds", 600, 60, 7200), y.integer("cooldown-seconds", 600, 0, 604800), y.num("first", 0, 0, 1_000_000), y.num("repeat", 0, 0, 1_000_000), y.integer("vanilla-xp", 0, 0, 100000)));
        }
        for (String id : d.sub("challenges").keys()) {
            Yml y = d.sub("challenges." + id);
            if (!y.bool("enabled", true)) continue;
            if (!id.matches("[a-z0-9_]{1,40}")) { y.error("name", "ids use lower case letters, digits and _"); continue; }
            String branch = one(y, "branch", BRANCHES), arena = one(y, "arena", ARENAS), mode = one(y, "mode", List.of("SLAY", "DEFEND", "SURVIVE"));
            int tier = y.integer("tier", 1, 1, 9);
            if (!tiers.containsKey(tier)) y.error("tier", "unknown tier " + tier);
            List<List<Group>> waves = new ArrayList<>();
            for (String w : y.strings("waves")) { List<Group> l = new ArrayList<>(); for (String g : w.split(",")) { Group x = group(y, "waves", g); if (x != null) l.add(x); } waves.add(l); }
            if (waves.isEmpty()) y.error("waves", "add at least one wave");
            Group fin = y.has("final") ? group(y, "final", y.str("final", "")) : null;
            List<String> protect = y.strings("protect");
            for (String s : protect) if (!Settings.entityCheck.test(s)) y.error("protect", "unknown species " + s);
            if (mode.equals("SLAY") && fin == null) y.error("final", "SLAY needs a final enemy");
            if (mode.equals("DEFEND") && protect.isEmpty()) y.error("protect", "DEFEND needs at least one species to protect");
            challenges.put(id, new Challenge(id, Settings.text(y, "name"), branch, arena, mode, tier, y.strings("requires"), waves, fin, y.integer("final-health-percent", finalHealth, 100, 5000), protect, y.integer("hold-seconds", 40, 5, 600), y.bool("ranged", false)));
        }
        for (Challenge c : challenges.values()) for (String r : c.requires) if (!challenges.containsKey(r)) d.error("challenges." + c.id + ".requires", "unknown challenge " + r);
        Set<String> open = new HashSet<>();
        for (boolean more = true; more; ) { more = false; for (Challenge c : challenges.values()) if (!open.contains(c.id) && open.containsAll(c.requires)) more |= open.add(c.id); }
        for (String id : challenges.keySet()) if (!open.contains(id)) d.error("challenges." + id + ".requires", "this challenge can never be opened");

        Yml s = f.apply("spawners.yml");
        maxSpawnerStack = s.integer("max-spawner-stack", 64, 1, 1024);
        spawnerLimits = s.nums("limit-values", new long[]{8, 24, 64, 160}, true);
        if (spawnerLimits.length == 0) s.error("limit-values", "add at least one value");
        interval = s.integer("production.interval-seconds", 20, 1, 3600);
        playerRange = s.integer("production.player-range", 24, 4, 128);
        spawnRange = s.integer("production.spawn-range", 4, 1, 16);
        nearbyLimit = s.integer("production.max-entities-nearby", 4, 1, 64);
        islandMobs = s.integer("production.max-entities-island", 80, 1, 1000);
        checksPerTick = s.integer("production.checks-per-tick", 12, 1, 1000);
        for (String id : s.sub("species").keys()) {
            Yml y = s.sub("species." + id);
            boolean on = y.bool("enabled", true);
            if (!Settings.entityCheck.test(id)) { s.error("species." + id, "this server has no such species"); continue; }
            String ch = y.str("challenge", "");
            if (on) {
                // A species for sale without a challenge that really shows it could never be unlocked honestly.
                if (!challenges.containsKey(ch)) y.error("challenge", "a species for sale needs an existing challenge");
                else if (!challenges.get(ch).species().contains(id)) y.error("challenge", "challenge " + ch + " never shows " + id);
                if (y.num("price", 0, 0, 1_000_000_000) <= 0) y.error("price", "a species for sale needs a price");
            } else y.need("reason");
            species.put(id, new Species(id, on, Settings.text(y, "name"), ch, y.num("price", 0, 0, 1_000_000_000), on ? one(y, "environment", List.of("GROUND", "WATER", "AIR", "LAVA")) : "GROUND",
                    y.num("mobcoins", 0, 0, 100_000), y.integer("max-stack", 0, 0, 10_000), y.integer("size", 1, 1, 4), y.str("reason", "")));
        }
        for (Challenge c : challenges.values()) for (String id : c.species()) if (!species.containsKey(id)) d.error("challenges." + c.id, "species " + id + " is missing in spawners.yml");

        Yml t = f.apply("stacking.yml");
        maxStack = t.integer("max-stack", 128, 1, 10_000);
        mergeRadius = t.integer("merge-radius", 8, 1, 32);
        natural = t.bool("natural", false);
        environmentDrops = t.bool("environment-drops", true);
        ai = t.bool("ai", true);

        Yml m = f.apply("mobcoins.yml");
        saveSeconds = m.integer("save-seconds", 3, 1, 60);
        mcAlias = m.bool("mc-alias", true);

        Yml w = f.apply("weapons.yml");
        maxBonus = w.integer("max-bonus-percent", 150, 0, 1000);
        for (String id : w.sub("weapons").keys()) {
            Yml y = w.sub("weapons." + id);
            if (!y.bool("enabled", true)) continue;
            long[] coins = y.nums("coins", new long[0], false), bonus = y.nums("bonus-percent", new long[0], true), power = y.nums("power", new long[0], true);
            if (coins.length == 0) { y.error("coins", "add at least one price"); coins = new long[]{1}; }
            for (long c : coins) if (c <= 0) y.error("coins", "prices must be positive");
            if (bonus.length != coins.length) { y.error("bonus-percent", "needs one value for each price"); bonus = java.util.Arrays.copyOf(bonus, coins.length); }
            if (power.length != coins.length) { y.error("power", "needs one value for each price"); power = java.util.Arrays.copyOf(power, coins.length); }
            weapons.put(id, new Weapon(id, Settings.text(y, "name"), Settings.material(y, "item"), one(y, "target", List.of("ALL", "UNDEAD", "FLYING", "NETHER", "AQUATIC")),
                    one(y, "ability", List.of("SHIELD", "SMITE", "SNIPER", "FIRE", "TIDE", "EMPEROR")), power, y.integer("cooldown-seconds", 0, 0, 3600), coins, bonus));
        }

        Yml e = f.apply("enchants.yml");
        for (String id : e.sub("enchants").keys()) {
            Yml y = e.sub("enchants." + id);
            if (!ENCHANTS.contains(id)) { e.error("enchants." + id, "unknown enchant, use one of " + String.join(", ", ENCHANTS)); continue; }
            if (!y.bool("enabled", true)) continue;
            List<String> on = y.strings("on");
            for (String o : on) if (!TOOLS.contains(o)) y.error("on", "unknown tool group " + o);
            long[] v = y.nums("values", new long[0], true), xp = y.nums("xp", new long[0], false);
            if (v.length == 0 || v.length > 10) { y.error("values", "add one to ten levels"); v = new long[]{1}; }
            if (xp.length != v.length) { y.error("xp", "needs one price for each level"); xp = java.util.Arrays.copyOf(xp, v.length); }
            for (long x : xp) if (x <= 0 || x > 10_000_000) y.error("xp", "prices must be positive");
            enchants.put(id, new Enchant(id, Settings.text(y, "name"), Settings.material(y, "icon"), on, v, xp, y.integer("cooldown-seconds", 0, 0, 3600), y.integer("seconds", 1, 1, 60)));
        }

        Yml c = f.apply("cubes.yml");
        cubesPerIsland = c.integer("max-per-island", 3, 1, 7);
        cubeRange = c.integer("player-range", 48, 8, 128);
        cubeBlocks = c.integer("regen-blocks-per-tick", 40, 1, 2000);
        cubeSave = c.integer("save-seconds", 3, 1, 60);
        cubeMargin = c.integer("margin", 1, 0, 8);
        for (String k : c.sub("sides").keys()) {
            if (!k.equals("3") && !k.equals("5")) { c.error("sides." + k, "use 3 or 5"); continue; }
            sides.put(Integer.parseInt(k), new Side(c.num("sides." + k + ".coins", 0, 1, 1_000_000_000), c.num("sides." + k + ".storage", 512, 1, 10_000_000)));
        }
        if (sides.size() != 2) c.error("sides", "both sizes are needed");
        for (String k : c.sub("blocks").keys()) {
            Yml y = c.sub("blocks." + k);
            if (!Settings.isMaterial(k)) c.error("blocks." + k, "unknown material");
            ores.put(k, new Ore(Settings.material(y, "item"), y.num("sell", 0, 0, 1_000_000), y.integer("xp", 0, 0, 1000)));
        }
        for (Yml q : c.list("quality.weights")) {
            Map<String, Integer> l = new LinkedHashMap<>();
            int sum = 0;
            for (String k : q.keys()) { if (!ores.containsKey(k)) q.error(k, "describe this block under blocks"); int n = q.integer(k, 0, 1, 100); l.put(k, n); sum += n; }
            if (sum != 100) c.error("quality.weights." + quality.size(), "weights add up to " + sum + " instead of 100");
            quality.add(l);
        }
        if (quality.isEmpty()) { c.error("quality.weights", "add at least one level"); quality.add(Map.of("STONE", 100)); }
        qualityCoins = prices(c, "quality.coins", quality.size() - 1);
        long[] sec = c.nums("tempo.seconds", new long[]{45}, false);
        for (long x : sec) if (x < 1) c.error("tempo.seconds", "use at least one second");
        tempoSeconds = sec.length == 0 ? new long[]{45} : sec;
        tempoCoins = prices(c, "tempo.coins", tempoSeconds.length - 1);
    }

    private static long[] prices(Yml y, String k, int n) {
        long[] p = y.nums(k, new long[0], false);
        if (p.length != n) { y.error(k, "needs exactly " + n + " prices"); p = java.util.Arrays.copyOf(p, n); }
        return p;
    }

    private static String one(Yml y, String k, List<String> all) {
        String s = y.need(k);
        if (!all.contains(s)) { y.error(k, "use one of " + String.join(", ", all)); return all.getFirst(); }
        return s;
    }

    private static final Pattern GROUP = Pattern.compile("([A-Z_]+)(?:\\+([A-Z_]+))? x(\\d{1,2})");
    private static Group group(Yml y, String k, String text) {
        Matcher m = GROUP.matcher(text.trim());
        if (!m.matches()) { y.error(k, "write for example \"ZOMBIE x4\", found " + text); return null; }
        for (int i = 1; i <= 2; i++) if (m.group(i) != null && !Settings.entityCheck.test(m.group(i))) y.error(k, "unknown species " + m.group(i));
        int n = Integer.parseInt(m.group(3));
        if (n < 1) y.error(k, "the count starts at 1");
        return new Group(m.group(1), m.group(2), Math.max(1, n));
    }

    /** Species unlocked together by winning this challenge. */
    public List<Species> unlocks(String challenge) { return species.values().stream().filter(s -> s.enabled && s.challenge.equals(challenge)).toList(); }
    public Species sale(String id) { Species s = species.get(id); return s != null && s.enabled ? s : null; }
    public int stackLimit(String id) { Species s = species.get(id); return s != null && s.maxStack > 0 ? s.maxStack : maxStack; }
}
