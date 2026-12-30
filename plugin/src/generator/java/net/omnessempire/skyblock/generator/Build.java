package net.omnessempire.skyblock.generator;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.omnessempire.skyblock.schem.Schematic;

/** Small drawing helpers shared by all builders. */
final class Build {
    final Schematic s;
    final long seed;

    Build(Schematic s, long seed) { this.s = s; this.seed = seed; }

    /** Deterministic hash in 0..1 for a lattice point. */
    static double hash(long seed, int x, int y, int z) {
        long h = seed ^ x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 31) >>> 11) / (double) (1L << 53);
    }

    double rnd(int x, int y, int z) { return hash(seed, x, y, z); }

    /** Smooth 2D value noise in 0..1. */
    double noise(double x, double z, int salt) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        double fx = x - ix, fz = z - iz;
        fx = fx * fx * (3 - 2 * fx); fz = fz * fz * (3 - 2 * fz);
        double a = rnd(ix, salt, iz), b = rnd(ix + 1, salt, iz), c = rnd(ix, salt, iz + 1), d = rnd(ix + 1, salt, iz + 1);
        return (a + (b - a) * fx) * (1 - fz) + (c + (d - c) * fx) * fz;
    }

    void set(int x, int y, int z, String b) { s.set(x, y, z, b); }
    boolean air(int x, int y, int z) { return Schematic.isAir(s.get(x, y, z)); }
    void ifAir(int x, int y, int z, String b) { if (s.contains(x, y, z) && air(x, y, z)) set(x, y, z, b); }

    void box(int x0, int y0, int z0, int x1, int y1, int z1, String b) {
        for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) set(x, y, z, b);
    }

    /** Hollow walls only, no floor or ceiling. */
    void walls(int x0, int y0, int z0, int x1, int y1, int z1, String... b) {
        for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++)
            if (x == x0 || x == x1 || z == z0 || z == z1) set(x, y, z, pick(x, y, z, b));
    }

    String pick(int x, int y, int z, String... b) { return b[(int) (rnd(x, y, z) * b.length)]; }

    static String stair(String block, String facing) { return stair(block, facing, "bottom"); }
    static String stair(String block, String facing, String half) {
        return block + "[facing=" + facing + ",half=" + half + ",shape=straight,waterlogged=false]";
    }
    static String slab(String block, String type) { return block + "[type=" + type + ",waterlogged=false]"; }
    static String log(String block, String axis) { return block + "[axis=" + axis + "]"; }
    static String leaves(String block) { return block + "[distance=1,persistent=true,waterlogged=false]"; }
    static final String LANTERN = "lantern[hanging=false,waterlogged=false]";
    static final String LANTERN_HUNG = "lantern[hanging=true,waterlogged=false]";
    static final String WATER = "water[level=0]", AIR = Schematic.AIR, GRASS = "grass_block[snowy=false]";

    void door(int x, int y, int z, String wood, String facing, String hinge) {
        String p = "_door[facing=" + facing + ",half=%s,hinge=" + hinge + ",open=false,powered=false]";
        set(x, y, z, wood + p.formatted("lower"));
        set(x, y + 1, z, wood + p.formatted("upper"));
    }

    /** Purple banner with the golden rhombus of OmnessEmpire. */
    void banner(int x, int y, int z, String state) {
        set(x, y, z, state);
        s.entity(x, y, z, "minecraft:banner", tree("patterns",
                List.of(tree("color", "yellow", "pattern", "minecraft:rhombus"), tree("color", "yellow", "pattern", "minecraft:border"))));
    }

    void sign(int x, int y, int z, String state, String... lines) {
        set(x, y, z, state);
        String[] l = {"", "", "", ""};
        System.arraycopy(lines, 0, l, 0, lines.length);
        Map<String, Object> empty = tree("messages", List.of("", "", "", ""), "color", "black", "has_glowing_text", (byte) 0);
        s.entity(x, y, z, "minecraft:sign", tree("front_text",
                tree("messages", List.of(l), "color", "black", "has_glowing_text", (byte) 0), "back_text", empty, "is_waxed", (byte) 1));
    }

    static Map<String, Object> tree(Object... kv) {
        Map<String, Object> m = new TreeMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    private static final Map<String, int[]> DIRS = Map.of("north", new int[]{0, -1}, "south", new int[]{0, 1}, "east", new int[]{1, 0}, "west", new int[]{-1, 0});

    /** Final pass: connects fences, walls and panes to their real neighbours. */
    void connect() {
        for (int y = s.offY; y <= s.maxY(); y++) for (int z = s.offZ; z <= s.maxZ(); z++) for (int x = s.offX; x <= s.maxX(); x++) {
            String t = s.type(x, y, z);
            boolean fence = t.endsWith("_fence"), wall = t.endsWith("_wall") && !t.contains("banner"), pane = t.endsWith("_pane") || t.endsWith("_bars");
            if (!fence && !wall && !pane) continue;
            Map<String, String> p = new TreeMap<>();
            p.put("waterlogged", "false");
            int n = 0;
            for (var d : DIRS.entrySet()) {
                boolean c = joins(s.get(x + d.getValue()[0], y, z + d.getValue()[1]), fence, wall, pane);
                if (c) n++;
                p.put(d.getKey(), wall ? (c ? "low" : "none") : String.valueOf(c));
            }
            if (wall) {
                boolean straight = n == 2 && (p.get("north").equals(p.get("south")) && p.get("east").equals(p.get("west")));
                p.put("up", String.valueOf(!straight || !air(x, y + 1, z)));
            }
            StringBuilder sb = new StringBuilder(t).append('[');
            p.forEach((k, v) -> sb.append(k).append('=').append(v).append(','));
            sb.setCharAt(sb.length() - 1, ']');
            s.blocks[s.at(x, y, z)] = (short) s.paletteId("minecraft:" + sb);
        }
    }

    private static boolean joins(String st, boolean fence, boolean wall, boolean pane) {
        String t = Schematic.typeOf(st);
        if (t.endsWith("_fence_gate")) return !pane;
        if (t.endsWith("_fence")) return fence;
        if (t.endsWith("_wall") && !t.contains("banner")) return wall || pane;
        if (t.endsWith("_pane") || t.endsWith("_bars")) return pane || wall;
        return FULL.matcher(t).matches();
    }

    static final java.util.regex.Pattern FULL = java.util.regex.Pattern.compile(
            "(?!.*(slab|stairs|leaves|carpet|coral_fan|amethyst_cluster|bud|sign|banner|door|button|plate)).*"
            + "(planks|bricks|_log|_wood|_stem|stone|andesite|diorite|granite|deepslate|tuff|basalt|sandstone|terracotta|concrete|copper|ice|snow_block|dirt|grass_block|bookshelf|wool|glowstone|shroomlight|sea_lantern|hay_block|nylium|calcite|glass|quartz_block|quartz_pillar|podzol|moss_block)");
}
