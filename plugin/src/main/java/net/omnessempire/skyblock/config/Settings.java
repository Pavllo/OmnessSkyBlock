package net.omnessempire.skyblock.config;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import net.omnessempire.skyblock.rules.FarmLayout;
import net.omnessempire.skyblock.rules.GardenGrid;

/** Immutable, fully validated configuration. A new instance replaces the old one only when it has no errors. */
public final class Settings {
    /** Replaced by the server with a real registry lookup. */
    public static volatile Predicate<String> materialCheck = s -> s.matches("[A-Z][A-Z0-9_]*");
    public static boolean isMaterial(String s) { return materialCheck.test(s); }
    /** Living species of this server, replaced the same way. */
    public static volatile Predicate<String> entityCheck = s -> s.matches("[A-Z][A-Z0-9_]*");

    public record Text(String hr, String en) { public String get(String lang) { return "en".equals(lang) ? en : hr; } }
    public record Upgrade(boolean enabled, long[] values, long[] coins) { public int max() { return values.length - 1; } }
    public record Generator(boolean enabled, List<Map<String, Integer>> weights, long[] coins) {}
    public record Crop(String id, boolean enabled, Text name, String product, long license, long coins, Map<String, Long> materials, long sell, int yield) {}
    public record Npc(String id, boolean enabled, String role, int x, int z) {}
    public record Style(String id, boolean enabled, long minXp) {}
    public record GardenUpgrade(boolean enabled, long[] values, long[] xp) {}
    public record Order(String id, boolean enabled, Text name, String repeat, long cooldown, Map<String, Long> needs, long xp, long coins) {}
    public record ToolStep(long harvests, long coins, long xp) {}
    public record ToolBranch(boolean enabled, long[] values, List<ToolStep> steps) {}
    public record Objective(String type, String key, long amount) {}
    public record Mission(String id, String file, boolean enabled, String category, Text name, Text description, String icon, String scope, String repeat, long cooldown,
                          List<String> requires, List<Objective> objectives, long coins, long xp, Map<String, Long> stock, Map<String, Long> items) {
        /** Progress survives text edits and restarts from zero only when the goals change. */
        public String structure() { return Integer.toHexString((objectives.toString() + scope + repeat).hashCode()); }
    }

    public static final List<String> OBJECTIVES = List.of("MINE_GENERATED", "HARVEST", "DELIVER_STOCK", "CRAFT", "FISH", "KILL", "ORDER_COMPLETE", "UNLOCK_PLOT", "UPGRADE");
    public static final List<String> FEATURES = List.of("teams", "team-chat", "visits", "warps", "ranking", "mission-system", "island-upgrades", "border-display",
            "ore-generator", "spawner-limit", "garden", "omnitool", "garden-npcs", "cottage-skins", "garden-harvest-xp", "garden-orders", "garden-farming-xp", "garden-upgrades",
            "garden-auto-replant", "garden-manual-sowing", "garden-selling", "resource-costs", "coins", "vault-bridge", "sounds", "particles", "void-rescue", "generator-rescue", "reset",
            "dungeons", "spawner-stacks", "mob-stacking", "mobcoins", "weapons", "xp-enchants", "mining-cubes");

    public final String serverName, defaultLang, fallbackLang, storageType, sqliteFile, mysqlHost, mysqlDatabase, mysqlUserEnv, mysqlPasswordEnv;
    public final boolean playerLang, mysqlTls, netherEnabled, endEnabled;
    public final int mysqlPort, spacing, groundY, islandSpawnY, startRadius, maxRadius;
    public final String islandWorld, gardenWorld, netherWorld, endWorld;
    public final Map<String, Boolean> templates = new LinkedHashMap<>(), features = new LinkedHashMap<>();
    public final Upgrade radius, teamSize, spawners;
    public final Generator generator;
    public final int jobsActive, jobsBlocks, jobsMs, jobsPending, jobsTimeout, jobsChunks;
    public final long[] plotXp;
    public final Map<String, Crop> crops = new LinkedHashMap<>();
    public final String starterCrop;
    public final long[] levels;
    public final int harvestUnits, harvestReward, harvestCap, skinCooldown;
    public final Map<String, Npc> npcs = new LinkedHashMap<>();
    public final Map<String, Style> styles = new LinkedHashMap<>();
    public final GardenUpgrade granary, sales, workshop;
    public final Map<String, Order> orders = new LinkedHashMap<>();
    public final Map<String, Mission> missions = new LinkedHashMap<>();
    public final int toolTicks, toolActionbar;
    public final ToolBranch coverage, bounty, insight;
    public final Map<String, Long> worth = new HashMap<>();
    public final Map<String, Long> starterItems;
    public final int recreateHours, regrowSeconds, gardenTickSpeed, deleteDelay;
    public final ZoneId zone;
    /** Dungeons, spawners, stacks, weapons, enchants and cubes. */
    public final Play play;
    public final List<String> errors = new ArrayList<>();

    /** files maps relative names (config.yml, misije/x.yml ...) to their text. */
    public Settings(Map<String, String> files) {
        java.util.function.Function<String, Yml> f = n -> {
            if (!files.containsKey(n)) errors.add(n + ": file is missing");
            return Yml.parse(n, files.getOrDefault(n, "{}"), errors::add);
        };
        Yml c = f.apply("config.yml");
        serverName = c.str("server-name", "OmnessEmpire");
        defaultLang = lang(c, "language.default", "hr");
        fallbackLang = lang(c, "language.fallback", "en");
        playerLang = c.bool("language.allow-player-choice", true);
        storageType = c.str("storage.type", "sqlite");
        if (!storageType.equals("sqlite") && !storageType.equals("mysql")) c.error("storage.type", "use sqlite or mysql");
        sqliteFile = c.str("storage.sqlite.file", "data/omness.db");
        if (sqliteFile.contains("..") || sqliteFile.startsWith("/")) c.error("storage.sqlite.file", "must stay inside the plugin folder");
        mysqlHost = c.str("storage.mysql.host", "localhost");
        mysqlPort = c.integer("storage.mysql.port", 3306, 1, 65535);
        mysqlDatabase = c.str("storage.mysql.database", "omness");
        if (!mysqlDatabase.matches("[A-Za-z0-9_]+")) c.error("storage.mysql.database", "use letters, digits and _");
        mysqlUserEnv = c.str("storage.mysql.user-env", "OMNESS_DB_USER");
        mysqlPasswordEnv = c.str("storage.mysql.password-env", "OMNESS_DB_PASSWORD");
        mysqlTls = c.bool("storage.mysql.tls", true);
        islandWorld = world(c, "worlds.islands", "omness_islands");
        gardenWorld = world(c, "worlds.garden", "omness_garden");
        netherEnabled = c.bool("worlds.nether.enabled", false);
        netherWorld = world(c, "worlds.nether.name", "omness_nether");
        endEnabled = c.bool("worlds.end.enabled", false);
        endWorld = world(c, "worlds.end.name", "omness_end");
        if (Set.of(islandWorld, gardenWorld, netherWorld, endWorld).size() != 4) c.error("worlds", "world names must differ");
        spacing = c.integer("worlds.spacing", 512, 416, 8192);
        if (spacing % 16 != 0) c.error("worlds.spacing", "must be a multiple of 16");
        groundY = c.integer("worlds.ground-y", 100, 0, 250);
        // The lowest allowed template layer (-40) must stay above the bottom of the world (-64).
        islandSpawnY = c.integer("worlds.island-spawn-y", 20, -20, 250);
        startRadius = c.integer("worlds.start-radius", 32, 16, 256);
        maxRadius = c.integer("worlds.max-radius", 192, startRadius, 4000);
        if (maxRadius * 2 + 32 > spacing) c.error("worlds.max-radius", "islands would touch, lower it or raise spacing");
        for (String t : List.of("default", "sand", "ice", "bedrock", "nether")) templates.put(t, c.bool("templates." + t, true));
        if (!templates.containsValue(true)) c.error("templates", "at least one island must stay enabled");
        for (String k : c.sub("features").keys()) if (!FEATURES.contains(k)) c.error("features." + k, "unknown feature");
        for (String k : FEATURES) features.put(k, c.bool("features." + k, !Set.of("vault-bridge", "reset").contains(k)));
        radius = upgrade(c, "radius", new long[]{32}, new long[0]);
        if (radius.values[0] != startRadius) c.error("upgrades.radius.values", "first value must equal worlds.start-radius");
        if (radius.values[radius.max()] > maxRadius) c.error("upgrades.radius.values", "largest value exceeds worlds.max-radius");
        teamSize = upgrade(c, "team-size", new long[]{4}, new long[0]);
        spawners = upgrade(c, "spawners", new long[]{2}, new long[0]);
        generator = generator(c);
        jobsActive = c.integer("jobs.max-active", 2, 1, 16);
        jobsBlocks = c.integer("jobs.global-max-blocks-per-tick", 2000, 16, 200000);
        jobsMs = c.integer("jobs.global-budget-ms", 2, 1, 40);
        jobsPending = c.integer("jobs.max-pending", 64, 1, 10000);
        jobsTimeout = c.integer("jobs.timeout-seconds", 180, 10, 86400);
        jobsChunks = c.integer("jobs.chunk-requests-in-flight", 8, 1, 64);
        ZoneId z = ZoneId.of("Europe/Zagreb");
        try { z = ZoneId.of(c.str("daily-timezone", "Europe/Zagreb")); } catch (RuntimeException e) { c.error("daily-timezone", "unknown time zone"); }
        zone = z;
        Map<String, Long> st0 = c.amounts("starter.items");
        starterItems = st0.isEmpty() ? new LinkedHashMap<>(STARTER) : st0;
        recreateHours = c.integer("starter.recreate-cooldown-hours", 24, 0, 8760);
        deleteDelay = c.integer("starter.delete-delay-seconds", 60, 0, 86400);
        regrowSeconds = c.integer("growth.managed-regrow-seconds", 300, 1, 86400);
        gardenTickSpeed = c.integer("growth.garden-random-tick-speed", 3, 0, 1000);

        Yml fm = f.apply("farme.yml");
        plotXp = fm.nums("plots.unlock-farming-xp", new long[]{60, 120, 200, 320, 480, 700, 950}, false);
        if (plotXp.length != 7) fm.error("plots.unlock-farming-xp", "exactly seven prices are needed");
        fixed(fm, "plots.size", GardenGrid.PLOT); fixed(fm, "plots.path-width", 4); fixed(fm, "plots.outer-margin", 6);
        if (!GardenGrid.HUB.equals(fm.str("plots.protected-hub", "B2"))) fm.error("plots.protected-hub", "templates are built around B2");
        if (!GardenGrid.STARTER.equals(fm.str("plots.starter", "B1"))) fm.error("plots.starter", "templates start with B1");
        for (String id : fm.sub("crops").keys()) {
            Yml y = fm.sub("crops." + id);
            if (FarmLayout.of(id) == null) { fm.error("crops." + id, "no farm template with this id"); continue; }
            String product = material(y, "product");
            crops.put(id, new Crop(id, y.bool("enabled", true), text(y, "name"), product, y.num("license-farming-xp", 0, 0, 1_000_000), y.num("build.coins", 0, 0, 1_000_000_000),
                    y.amounts("build.materials"), y.num("sell", 1, 0, 1_000_000), y.integer("yield", DEFAULT_YIELD.getOrDefault(id, 1), 1, 64)));
        }
        String st = fm.str("plots.starter-crop", "wheat");
        if (!crops.containsKey(st) || !crops.get(st).enabled) { fm.error("plots.starter-crop", "must name an enabled crop"); st = crops.isEmpty() ? "wheat" : crops.keySet().iterator().next(); }
        starterCrop = st;

        Yml g = f.apply("garden.yml");
        levels = g.nums("xp.level-thresholds", new long[]{0}, true);
        if (levels.length == 0 || levels[0] != 0) g.error("xp.level-thresholds", "the first level starts at 0");
        harvestUnits = g.integer("xp.harvest.units", 64, 1, 1_000_000);
        harvestReward = g.integer("xp.harvest.reward", 4, 0, 1_000_000);
        harvestCap = g.integer("xp.harvest.daily-cap", 200, 0, 100_000_000);
        for (String id : g.sub("npcs").keys()) {
            Yml y = g.sub("npcs." + id);
            String role = y.need("role");
            if (!List.of("ORDERS", "PROGRESS", "BUILDER", "COTTAGE").contains(role)) y.error("role", "use ORDERS, PROGRESS, BUILDER or COTTAGE");
            int x = y.integer("x", 0, -49, 48), nz = y.integer("z", 0, -49, 48);
            if (Math.abs(x) <= 9 && Math.abs(nz) <= 8) y.error("x", "this place is reserved for the cottage");
            npcs.put(id, new Npc(id, y.bool("enabled", true), role, x, nz));
        }
        skinCooldown = g.integer("cottage.switch-cooldown-seconds", 60, 0, 86400);
        for (String id : g.sub("cottage.styles").keys()) styles.put(id, new Style(id, g.bool("cottage.styles." + id + ".enabled", true), g.num("cottage.styles." + id + ".min-total-xp", 0, 0, Long.MAX_VALUE / 4)));
        if (!styles.containsKey("classic") || styles.get("classic").minXp != 0) g.error("cottage.styles.classic", "the first cottage must be free");
        granary = gardenUpgrade(g, "granary", "capacity-per-product", 16384);
        sales = gardenUpgrade(g, "sales", "bonus-percent", 0);
        workshop = gardenUpgrade(g, "workshop", "construction-discount-percent", 0);
        for (long v : workshop.values) if (v > 100) g.error("upgrades.workshop.construction-discount-percent", "discount cannot exceed 100");

        Yml o = f.apply("narudzbe.yml");
        for (String id : o.sub("orders").keys()) {
            Yml y = o.sub("orders." + id);
            String r = repeat(y);
            if (r.equals("COOLDOWN") && !y.has("cooldown-seconds")) y.error("cooldown-seconds", "required for COOLDOWN");
            Map<String, Long> needs = y.amounts("needs");
            if (needs.isEmpty()) y.error("needs", "add at least one item");
            for (String mat : needs.keySet()) if (crops.values().stream().noneMatch(k -> k.product.equals(mat) && k.enabled) && y.bool("enabled", true)) y.error("needs." + mat, "no enabled crop produces this item");
            orders.put(id, new Order(id, y.bool("enabled", true), text(y, "name"), r, y.num("cooldown-seconds", 0, 1, 31_536_000), needs, y.num("rewards.farming-xp", 0, 0, 1_000_000), y.num("rewards.coins", 0, 0, 1_000_000_000)));
        }

        Yml t = f.apply("omnitool.yml");
        toolTicks = t.integer("min-ticks-per-swing", 2, 1, 100);
        toolActionbar = t.integer("actionbar-interval-ticks", 20, 5, 200);
        material(t, "item");
        fixed(t, "max-targets-per-swing", 9);
        List<String> modes = t.strings("upgrades.coverage.modes");
        if (!modes.equals(List.of("SINGLE", "ROW_3", "SQUARE_3"))) t.error("upgrades.coverage.modes", "use SINGLE, ROW_3, SQUARE_3 in this order");
        coverage = branch(t, "coverage", new long[]{1, 3, 9});
        bounty = branch(t, "bounty", t.nums("upgrades.bounty.extra-one-chance-percent", new long[]{0}, true));
        insight = branch(t, "insight", t.nums("upgrades.insight.bonus-xp-per-64", new long[]{0}, true));

        play = new Play(f);
        if (Set.of(islandWorld, gardenWorld, netherWorld, endWorld).contains(play.world)) c.error("worlds", "world names must differ from the dungeon world");
        if (on("dungeons") && !on("mobcoins")) c.error("features.dungeons", "dungeon rewards need mobcoins");
        if (on("weapons") && !on("mobcoins")) c.error("features.weapons", "weapons are paid with mobcoins");
        if ((on("spawner-stacks") || on("mining-cubes")) && !on("coins")) c.error("features.coins", "spawners and mining cubes are paid with coins");
        if (on("spawner-stacks") && !on("dungeons")) c.error("features.spawner-stacks", "spawners are unlocked in dungeons");
        if (files.containsKey("worth.yml")) {
            Yml w = f.apply("worth.yml").sub("blocks");
            for (String k : w.keys()) { if (!isMaterial(k)) w.error(k, "unknown material"); else worth.put(k, w.num(k, 0, 0, 1_000_000_000)); }
        }
        for (var e : new TreeMap<>(files).entrySet()) if (e.getKey().startsWith("misije/")) mission(Yml.parse(e.getKey(), e.getValue(), errors::add));
        requirements();
        if (on("garden") && on("garden-farming-xp") && !on("garden-harvest-xp") && !on("garden-orders") && !on("mission-system"))
            c.error("features.garden-farming-xp", "nothing can earn Farming XP, enable garden-harvest-xp, garden-orders or mission-system, or turn garden-farming-xp off");
        if (on("garden") && on("coins") && !on("garden-orders") && !on("garden-selling") && !on("mission-system"))
            c.error("features.coins", "nothing can earn coins, enable garden-selling, garden-orders or mission-system, or turn coins off");
    }

    private static final Map<String, Integer> DEFAULT_YIELD = Map.of("potato", 2, "carrot", 2, "melon", 4, "cocoa", 3, "nether_wart", 3, "sweet_berries", 2, "chorus", 4);

    private static final Map<String, Long> STARTER = new LinkedHashMap<>();
    static {
        STARTER.put("LAVA_BUCKET", 1L); STARTER.put("WATER_BUCKET", 2L); STARTER.put("OAK_SAPLING", 2L); STARTER.put("DIRT", 8L); STARTER.put("OAK_LOG", 4L);
        STARTER.put("BREAD", 8L); STARTER.put("TORCH", 8L); STARTER.put("WOODEN_PICKAXE", 1L);
    }

    /** Items a team may keep in the shared stock: everything used by a price, order, mission or crop. */
    public Set<String> stockItems() {
        Set<String> l = new java.util.TreeSet<>();
        crops.values().forEach(k -> { l.add(k.product); l.addAll(k.materials.keySet()); });
        orders.values().forEach(o -> l.addAll(o.needs.keySet()));
        missions.values().forEach(m -> { l.addAll(m.stock.keySet()); m.objectives.forEach(o -> { if (o.type.equals("DELIVER_STOCK")) l.add(o.key); }); });
        return l;
    }

    /** Values that cannot change while the server runs. */
    public String geometry() { return String.join("|", storageType, sqliteFile, mysqlHost, "" + mysqlPort, mysqlDatabase, islandWorld, gardenWorld, netherWorld, endWorld, "" + netherEnabled, "" + endEnabled, "" + spacing, "" + groundY, "" + islandSpawnY, play.world, "" + play.copies); }

    public boolean on(String feature) { return features.getOrDefault(feature, false); }

    private static String lang(Yml y, String k, String d) {
        String s = y.str(k, d);
        if (!s.equals("hr") && !s.equals("en")) { y.error(k, "use hr or en"); return d; }
        return s;
    }

    static String world(Yml y, String k, String d) {
        String s = y.str(k, d);
        if (!s.matches("[a-z0-9_]{1,48}")) { y.error(k, "use lower case letters, digits and _"); return d; }
        return s;
    }

    private static void fixed(Yml y, String k, long v) { if (y.num(k, v, 0, 100000) != v) y.error(k, "templates are built for " + v); }

    static String material(Yml y, String k) {
        String s = y.need(k);
        if (!s.isEmpty() && !isMaterial(s)) y.error(k, "unknown material " + s);
        return s;
    }

    static Text text(Yml y, String k) { return new Text(y.need(k + ".hr"), y.need(k + ".en")); }

    private static String repeat(Yml y) {
        String r = y.str("repeat", "ONCE");
        if (!List.of("ONCE", "DAILY", "WEEKLY", "COOLDOWN").contains(r)) { y.error("repeat", "use ONCE, DAILY, WEEKLY or COOLDOWN"); return "ONCE"; }
        return r;
    }

    private Upgrade upgrade(Yml c, String k, long[] dv, long[] dc) {
        Yml y = c.sub("upgrades." + k);
        long[] v = y.nums("values", dv, true), p = y.nums("coins", dc, false);
        if (v.length == 0) { y.error("values", "add at least the free first value"); v = dv; }
        if (p.length != v.length - 1) { y.error("coins", "needs exactly one price less than values"); p = java.util.Arrays.copyOf(p, v.length - 1); }
        return new Upgrade(y.bool("enabled", true), v, p);
    }

    private Generator generator(Yml c) {
        Yml y = c.sub("upgrades.generator");
        List<Map<String, Integer>> l = new ArrayList<>();
        for (Yml w : y.list("weights")) {
            Map<String, Integer> m = new LinkedHashMap<>();
            int sum = 0;
            for (String k : w.keys()) {
                if (!isMaterial(k)) w.error(k, "unknown material");
                int n = w.integer(k, 0, 1, 100);
                m.put(k, n); sum += n;
            }
            if (sum != 100) y.error("weights." + l.size(), "weights add up to " + sum + " instead of 100");
            l.add(m);
        }
        long[] p = y.nums("coins", new long[0], false);
        if (l.isEmpty()) l.add(Map.of("COBBLESTONE", 100));
        if (p.length != l.size() - 1) { y.error("coins", "needs exactly one price less than weights"); p = java.util.Arrays.copyOf(p, l.size() - 1); }
        return new Generator(y.bool("enabled", true), l, p);
    }

    private static GardenUpgrade gardenUpgrade(Yml g, String k, String values, long d) {
        Yml y = g.sub("upgrades." + k);
        long[] v = y.nums(values, new long[]{d}, true), p = y.nums("farming-xp", new long[0], false);
        if (v.length == 0 || p.length != v.length - 1) { y.error("farming-xp", "needs exactly one price less than " + values); p = java.util.Arrays.copyOf(p, Math.max(0, v.length - 1)); }
        return new GardenUpgrade(y.bool("enabled", true), v, p);
    }

    private static ToolBranch branch(Yml t, String k, long[] values) {
        Yml y = t.sub("upgrades." + k);
        List<ToolStep> l = new ArrayList<>();
        for (Yml s : y.list("steps")) l.add(new ToolStep(s.num("personal-harvests", 0, 0, Long.MAX_VALUE / 4), s.num("coins", 0, 0, 1_000_000_000), s.num("farming-xp", 0, 0, 1_000_000_000)));
        if (l.size() != values.length - 1) y.error("steps", "needs " + (values.length - 1) + " steps");
        return new ToolBranch(y.bool("enabled", true), values, l);
    }

    private void mission(Yml y) {
        String id = y.need("id");
        if (id.isEmpty()) return;
        if (!id.matches("[a-z0-9_]{1,48}")) { y.error("id", "use lower case letters, digits and _"); return; }
        if (missions.containsKey(id)) { y.error("id", "duplicate id " + id + ", already used in " + missions.get(id).file); return; }
        String scope = y.str("scope", "ISLAND");
        if (!scope.equals("ISLAND") && !scope.equals("PLAYER")) y.error("scope", "use ISLAND or PLAYER");
        String repeat = repeat(y);
        if (repeat.equals("COOLDOWN") && !y.has("cooldown-seconds")) y.error("cooldown-seconds", "required for COOLDOWN");
        List<Objective> obj = new ArrayList<>();
        for (Yml o : y.list("objectives")) {
            String type = o.need("type"), key = "*";
            if (!OBJECTIVES.contains(type)) { o.error("type", "unknown objective " + type + ", use one of " + String.join(", ", OBJECTIVES)); continue; }
            switch (type) {
                case "MINE_GENERATED", "DELIVER_STOCK", "CRAFT" -> key = material(o, "material");
                case "FISH" -> { if (o.has("material")) key = material(o, "material"); }
                case "HARVEST" -> { key = o.str("crop", "*"); if (!key.equals("*") && !crops.containsKey(key)) o.error("crop", "unknown crop " + key);
                    if (!o.bool("mature", true)) o.error("mature", "only ripe plants can be counted"); }
                case "KILL" -> key = o.str("entity", "*").toUpperCase(java.util.Locale.ROOT);
                case "ORDER_COMPLETE" -> { key = o.str("order", "*"); if (!key.equals("*") && !orders.containsKey(key)) o.error("order", "unknown order " + key); }
                case "UPGRADE" -> { key = o.str("upgrade", "*"); if (!List.of("*", "radius", "team-size", "spawners", "generator", "granary", "sales", "workshop", "coverage", "bounty", "insight").contains(key)) o.error("upgrade", "unknown upgrade " + key); }
                default -> { }
            }
            if (!o.has("amount")) o.error("amount", "required value is missing");
            obj.add(new Objective(type, key, o.num("amount", 1, 1, 1_000_000_000)));
        }
        if (obj.isEmpty()) y.error("objectives", "add at least one valid objective");
        for (String k : y.sub("rewards").keys()) if (!List.of("coins", "farming-xp", "stock", "items").contains(k)) y.error("rewards." + k, "unknown reward");
        long coins = y.num("rewards.coins", 0, 1, 1_000_000_000), xp = y.num("rewards.farming-xp", 0, 1, 1_000_000);
        Map<String, Long> stock = y.amounts("rewards.stock"), items = y.amounts("rewards.items");
        if (coins == 0 && xp == 0 && stock.isEmpty() && items.isEmpty()) y.error("rewards", "add at least one valid reward");
        if (scope.equals("PLAYER") && (xp > 0 || coins > 0 || !stock.isEmpty())) y.error("rewards", "PLAYER missions may only give items to the personal mailbox");
        String icon = material(y, "icon");
        missions.put(id, new Mission(id, y.file, y.bool("enabled", true), y.str("category", "island"), text(y, "name"), text(y, "description"), icon, scope, repeat,
                y.num("cooldown-seconds", 0, 1, 31_536_000), y.strings("requires"), obj, coins, xp, stock, items));
    }

    private void requirements() {
        for (Mission m : missions.values()) {
            for (String r : m.requires) if (!missions.containsKey(r)) errors.add(m.file + ": requires: unknown mission " + r);
            Set<String> path = new HashSet<>();
            if (cycle(m.id, m.id, path)) errors.add(m.file + ": requires: missions depend on each other in a circle");
        }
    }

    private boolean cycle(String start, String at, Set<String> seen) {
        Mission m = missions.get(at);
        if (m == null) return false;
        for (String r : m.requires) if (r.equals(start) || seen.add(r) && cycle(start, r, seen)) return true;
        return false;
    }

    /** False when a goal can never be finished with the current switches. */
    public boolean available(Mission m) {
        if (!m.enabled) return false;
        for (Objective o : m.objectives) {
            boolean ok = switch (o.type) {
                case "MINE_GENERATED" -> true;
                case "HARVEST" -> on("garden") && (o.key.equals("*") || crops.get(o.key).enabled);
                case "ORDER_COMPLETE" -> on("garden") && on("garden-orders") && (o.key.equals("*") || orders.get(o.key).enabled);
                case "UNLOCK_PLOT" -> on("garden");
                case "UPGRADE" -> switch (o.key) {
                    case "granary", "sales", "workshop" -> on("garden") && on("garden-upgrades");
                    case "coverage", "bounty", "insight" -> on("garden") && on("omnitool");
                    case "*" -> on("island-upgrades") || on("garden") && on("garden-upgrades");
                    default -> on("island-upgrades");
                };
                default -> true;
            };
            if (!ok) return false;
        }
        for (String r : m.requires) if (!missions.containsKey(r) || !available(missions.get(r))) return false;
        return true;
    }

    public int level(long totalXp) {
        int l = 1;
        while (l < levels.length && totalXp >= levels[l]) l++;
        return l;
    }
}
