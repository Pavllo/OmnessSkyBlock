package net.omnessempire.skyblock.rules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Explicit planting plan of one 100 x 100 farm. The same object generates the template and tells
 * the server which logical plant a clicked block belongs to, how it is harvested and how it regrows.
 * Coordinates are 0..99 on X and Z, y=0 is the soil.
 */
public abstract class FarmLayout {
    public static final int SIZE = 100;
    /** Water columns of an irrigated bed, exactly as specified in GARDEN.md. */
    public static final int[] CHANNELS = {4, 12, 20, 28, 36, 45, 54, 63, 71, 79, 87, 95};
    static final String WATER = "minecraft:water[level=0]", AIR = "minecraft:air";

    public interface Sink { void set(int x, int y, int z, String state); }
    public interface Blocks { String get(int x, int y, int z); }
    public record Pos(int x, int y, int z) {}
    public record Edit(int x, int y, int z, String state) {}
    /** units is the number of harvested segments, multiplied by the configured yield. */
    public record Harvest(boolean mature, int units, List<Edit> edits) {
        static final Harvest NO = new Harvest(false, 0, List.of());
    }

    public final String id;
    /** Highest layer the farm may ever use. The whole volume 0..maxY is cleared on replacement. */
    public final int maxY;
    /** Distance to look for the next plant when a wide swing is used. */
    final int reachX, reachZ;

    FarmLayout(String id, int maxY, int reachX, int reachZ) {
        this.id = id; this.maxY = maxY; this.reachX = reachX; this.reachZ = reachZ;
    }

    /** Soil, rims, water, supports and decoration. */
    public abstract void infrastructure(Sink s);
    /** Root of the plant that owns this block, or null. */
    public abstract Pos plant(int x, int y, int z);
    public abstract List<Edit> young(Pos root);
    public abstract List<Edit> mature(Pos root);
    public abstract Harvest harvest(Blocks b, Pos root);
    /** Empties a single cell when automatic replanting is off. Null when the plant keeps its base. */
    public List<Edit> bare(Pos root) { return null; }
    /** Extra growth step for crops without natural regrowth. Empty when nature does it. */
    public List<Edit> regrow(Blocks b, Pos root) { return List.of(); }
    public boolean managedGrowth() { return false; }
    /** True when vanilla growth into this block with this type is part of the crop. */
    public boolean allowsGrowth(int x, int y, int z, String type) { return plant(x, y, z) != null; }

    public final List<Pos> roots() {
        List<Pos> l = new ArrayList<>();
        for (int y = 1; y <= maxY; y++)
            for (int z = 0; z < SIZE; z++)
                for (int x = 0; x < SIZE; x++) {
                    Pos p = plant(x, y, z);
                    if (p != null && p.x == x && p.y == y && p.z == z) l.add(p);
                }
        return l;
    }

    public final void build(Sink s, boolean ripe) {
        infrastructure(s);
        for (Pos p : roots()) for (Edit e : ripe ? mature(p) : young(p)) s.set(e.x, e.y, e.z, e.state);
    }

    /** Next plant from root in one direction. Never leaves the plot and never skips over a plant. */
    public final Pos neighbour(Pos r, int dx, int dz) {
        int reach = dx != 0 ? reachX : reachZ;
        for (int k = 1; k <= reach; k++) {
            int x = r.x + dx * k, z = r.z + dz * k;
            if (x < 0 || z < 0 || x >= SIZE || z >= SIZE) return null;
            Pos p = plant(x, r.y, z);
            if (p != null) return p.equals(r) ? null : p;
        }
        return null;
    }

    /** Targets of a swing: 1, a row of 3 along Z, or a 3 x 3 square. Each logical plant once. */
    public final List<Pos> targets(Pos root, int mode) {
        List<Pos> l = new ArrayList<>();
        l.add(root);
        if (mode == 0) return l;
        List<Pos> spine = new ArrayList<>(List.of(root));
        if (mode == 2) for (int d : new int[]{-1, 1}) add(spine, neighbour(root, d, 0));
        for (Pos p : spine) {
            add(l, p);
            add(l, neighbour(p, 0, -1));
            add(l, neighbour(p, 0, 1));
        }
        return l;
    }

    private static void add(List<Pos> l, Pos p) { if (p != null && !l.contains(p)) l.add(p); }

    static String type(String s) {
        int a = s.indexOf(':') + 1, b = s.indexOf('[');
        return b < 0 ? s.substring(a) : s.substring(a, b);
    }

    static String prop(String s, String key) {
        int i = s.indexOf(key + "=");
        if (i < 0) return "";
        int j = i + key.length() + 1, e = j;
        while (e < s.length() && s.charAt(e) != ',' && s.charAt(e) != ']') e++;
        return s.substring(j, e);
    }

    static boolean channel(int x) { return Arrays.binarySearch(CHANNELS, x) >= 0; }

    static void fill(Sink s, int x0, int y0, int z0, int x1, int y1, int z1, String b) {
        for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) s.set(x, y, z, b);
    }

    // ---------------------------------------------------------------- registry

    private static final Map<String, FarmLayout> ALL = new TreeMap<>();
    static {
        for (FarmLayout f : List.of(
                new Bed("wheat", "wheat[age=%d]", 7), new Bed("potato", "potatoes[age=%d]", 7),
                new Bed("carrot", "carrots[age=%d]", 7), new Bed("beetroot", "beetroots[age=%d]", 3),
                new Torchflower(), new Pitcher(), new Fruit("melon"), new Fruit("pumpkin"),
                new Column("sugar_cane"), new Column("cactus"), new Bamboo(), new Cocoa(), new Wart(),
                new Mushroom("red_mushroom"), new Mushroom("brown_mushroom"), new Bush(), new Kelp(),
                new GlowBerries(), new Chorus(), new SeaPickle())) ALL.put(f.id, f);
    }

    public static FarmLayout of(String id) { return ALL.get(id); }
    public static java.util.Set<String> ids() { return ALL.keySet(); }

    // ---------------------------------------------------------------- irrigated beds

    /** 88 planted columns, 12 water channels, slab bridges with lanterns. */
    static class Bed extends FarmLayout {
        private final String crop; private final int max;
        Bed(String id, String crop, int max) { this(id, crop, max, 2); }
        Bed(String id, String crop, int max, int maxY) {
            super(id, maxY, 1, 1); this.crop = "minecraft:" + crop; this.max = max;
        }
        @Override public void infrastructure(Sink s) {
            fill(s, 0, 0, 0, 99, 0, 99, "minecraft:farmland[moisture=7]");
            for (int c : CHANNELS) {
                fill(s, c, 0, 0, c, 0, 99, WATER);
                for (int z : new int[]{16, 33, 50, 67, 84}) s.set(c, 1, z, "minecraft:smooth_sandstone_slab[type=bottom,waterlogged=false]");
                s.set(c, 1, 8, "minecraft:smooth_sandstone_slab[type=top,waterlogged=false]");
                s.set(c, 2, 8, "minecraft:lantern[hanging=false,waterlogged=false]");
                s.set(c, 1, 91, "minecraft:smooth_sandstone_slab[type=top,waterlogged=false]");
                s.set(c, 2, 91, "minecraft:lantern[hanging=false,waterlogged=false]");
            }
        }
        @Override public Pos plant(int x, int y, int z) { return y != 1 || channel(x) ? null : new Pos(x, 1, z); }
        @Override public List<Edit> young(Pos r) { return List.of(new Edit(r.x, 1, r.z, crop.formatted(0))); }
        @Override public List<Edit> mature(Pos r) { return List.of(new Edit(r.x, 1, r.z, crop.formatted(max))); }
        @Override public List<Edit> bare(Pos r) { return List.of(new Edit(r.x, 1, r.z, AIR)); }
        @Override public Harvest harvest(Blocks b, Pos r) {
            return b.get(r.x, 1, r.z).equals(crop.formatted(max)) ? new Harvest(true, 1, young(r)) : Harvest.NO;
        }
    }

    static final class Torchflower extends Bed {
        Torchflower() { super("torchflower", "torchflower_crop[age=%d]", 1); }
        @Override public List<Edit> mature(Pos r) { return List.of(new Edit(r.x, 1, r.z, "minecraft:torchflower")); }
        @Override public Harvest harvest(Blocks b, Pos r) {
            return type(b.get(r.x, 1, r.z)).equals("torchflower") ? new Harvest(true, 1, young(r)) : Harvest.NO;
        }
    }

    static final class Pitcher extends Bed {
        Pitcher() { super("pitcher_plant", "pitcher_crop[age=%d,half=lower]", 4); }
        @Override public Pos plant(int x, int y, int z) { return y < 1 || y > 2 || channel(x) ? null : new Pos(x, 1, z); }
        @Override public List<Edit> young(Pos r) {
            return List.of(new Edit(r.x, 2, r.z, AIR), new Edit(r.x, 1, r.z, "minecraft:pitcher_crop[age=0,half=lower]"));
        }
        @Override public List<Edit> bare(Pos r) {
            return List.of(new Edit(r.x, 2, r.z, AIR), new Edit(r.x, 1, r.z, AIR));
        }
        @Override public List<Edit> mature(Pos r) {
            return List.of(new Edit(r.x, 1, r.z, "minecraft:pitcher_crop[age=4,half=lower]"),
                    new Edit(r.x, 2, r.z, "minecraft:pitcher_crop[age=4,half=upper]"));
        }
        @Override public Harvest harvest(Blocks b, Pos r) {
            String s = b.get(r.x, 1, r.z);
            return type(s).equals("pitcher_crop") && prop(s, "age").equals("4") ? new Harvest(true, 1, young(r)) : Harvest.NO;
        }
    }

    /** Pattern P S S P V P S S P H repeated ten times along X. */
    static final class Fruit extends FarmLayout {
        private static final String PATTERN = "PSSPVPSSPH";
        private final String fruit;
        Fruit(String id) { super(id, 2, 3, 1); fruit = "minecraft:" + id; }
        @Override public void infrastructure(Sink s) {
            for (int x = 0; x < SIZE; x++) {
                String soil = switch (PATTERN.charAt(x % 10)) {
                    case 'P' -> "minecraft:dirt";
                    case 'S' -> "minecraft:farmland[moisture=7]";
                    case 'V' -> WATER;
                    default -> "minecraft:smooth_sandstone";
                };
                fill(s, x, 0, 0, x, 0, 99, soil);
                if (PATTERN.charAt(x % 10) == 'S') for (int z = 0; z < SIZE; z++) s.set(x, 1, z, "minecraft:" + id + "_stem[age=0]");
                if (PATTERN.charAt(x % 10) == 'H') for (int z : new int[]{10, 50, 89}) {
                    s.set(x, 1, z, "minecraft:oak_fence[east=false,north=false,south=false,waterlogged=false,west=false]");
                    s.set(x, 2, z, "minecraft:lantern[hanging=false,waterlogged=false]");
                }
            }
        }
        private int stem(int x) { return x + (x % 10 == 0 || x % 10 == 5 ? 1 : -1); }
        @Override public Pos plant(int x, int y, int z) {
            return y == 1 && PATTERN.charAt(x % 10) == 'P' ? new Pos(x, 1, z) : null;
        }
        /** Empty fruit cell. The stem itself is infrastructure and is planted with the soil. */
        @Override public List<Edit> young(Pos r) { return List.of(new Edit(r.x, 1, r.z, AIR)); }
        @Override public List<Edit> mature(Pos r) {
            int st = stem(r.x);
            return List.of(new Edit(r.x, 1, r.z, fruit), new Edit(st, 1, r.z,
                    "minecraft:attached_" + id + "_stem[facing=" + (st > r.x ? "west" : "east") + "]"));
        }
        @Override public Harvest harvest(Blocks b, Pos r) {
            if (!b.get(r.x, 1, r.z).equals(fruit)) return Harvest.NO;
            List<Edit> l = new ArrayList<>(young(r));
            int st = stem(r.x);
            if (type(b.get(st, 1, r.z)).startsWith("attached_"))
                l.add(new Edit(st, 1, r.z, "minecraft:" + id + "_stem[age=7]"));
            return new Harvest(true, 1, l);
        }
        @Override public boolean allowsGrowth(int x, int y, int z, String type) {
            return y == 1 && (PATTERN.charAt(x % 10) == 'P' ? type.equals(id) : PATTERN.charAt(x % 10) == 'S');
        }
    }

    // ---------------------------------------------------------------- columns

    /** Sugar cane in rows T V T H and cactus on separated sand. Only segments above the base are cut. */
    static final class Column extends FarmLayout {
        private final boolean cane; private final String block;
        Column(String id) {
            super(id, 4, 2, id.equals("sugar_cane") ? 1 : 2);
            cane = id.equals("sugar_cane"); block = "minecraft:" + id + "[age=0]";
        }
        @Override public void infrastructure(Sink s) {
            for (int x = 0; x < SIZE; x++) {
                if (cane) fill(s, x, 0, 0, x, 0, 99, switch (x % 4) {
                    case 1 -> WATER; case 3 -> "minecraft:smooth_sandstone"; default -> "minecraft:sand"; });
                else fill(s, x, 0, 0, x, 0, 99, x % 10 >= 8 ? "minecraft:smooth_sandstone" : "minecraft:sand");
                if (x % 20 == 19) for (int z : new int[]{12, 50, 88}) {
                    s.set(x, 1, z, "minecraft:sandstone_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]");
                    s.set(x, 2, z, "minecraft:lantern[hanging=false,waterlogged=false]");
                }
            }
        }
        @Override public Pos plant(int x, int y, int z) {
            if (y < 1 || y > 4) return null;
            boolean here = cane ? x % 4 == 0 || x % 4 == 2 : x % 10 < 8 && x % 2 == 1 && z % 2 == 1 && z < 98;
            return here ? new Pos(x, 1, z) : null;
        }
        @Override public List<Edit> young(Pos r) { return List.of(new Edit(r.x, 1, r.z, block)); }
        @Override public List<Edit> mature(Pos r) {
            return List.of(new Edit(r.x, 1, r.z, block), new Edit(r.x, 2, r.z, block), new Edit(r.x, 3, r.z, block));
        }
        @Override public Harvest harvest(Blocks b, Pos r) {
            int top = 1;
            while (top < 4 && type(b.get(r.x, top + 1, r.z)).equals(id)) top++;
            if (top < 2 || !type(b.get(r.x, 1, r.z)).equals(id)) return Harvest.NO;
            List<Edit> l = new ArrayList<>();
            if (top < 4 && type(b.get(r.x, top + 1, r.z)).equals("cactus_flower")) l.add(new Edit(r.x, top + 1, r.z, AIR));
            for (int y = top; y >= 2; y--) l.add(new Edit(r.x, y, r.z, AIR));
            return new Harvest(true, top - 1, l);
        }
        @Override public boolean allowsGrowth(int x, int y, int z, String type) {
            return y <= 3 && plant(x, y, z) != null && type.equals(id);
        }
    }

    static final class Bamboo extends FarmLayout {
        static final int TOP = 8;
        Bamboo() { super("bamboo", TOP, 2, 2); }
        private static String stalk(String leaves) { return "minecraft:bamboo[age=1,leaves=" + leaves + ",stage=0]"; }
        @Override public void infrastructure(Sink s) {
            for (int x = 0; x < SIZE; x++) fill(s, x, 0, 0, x, 0, 99, x % 10 >= 8 ? "minecraft:dirt_path" : x % 2 == 0 ? "minecraft:podzol[snowy=false]" : "minecraft:grass_block[snowy=false]");
            for (int x = 8; x < SIZE; x += 10) for (int z = 5; z < SIZE; z += 30) {
                s.set(x, 1, z, "minecraft:stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]");
                s.set(x, 2, z, "minecraft:lantern[hanging=false,waterlogged=false]");
            }
        }
        @Override public Pos plant(int x, int y, int z) {
            return y >= 1 && y <= TOP && x % 10 < 8 && x % 2 == 0 && z % 2 == 0 ? new Pos(x, 1, z) : null;
        }
        @Override public List<Edit> young(Pos r) { return List.of(new Edit(r.x, 1, r.z, stalk("none"))); }
        @Override public List<Edit> mature(Pos r) {
            List<Edit> l = new ArrayList<>();
            for (int y = 1; y <= 7; y++) l.add(new Edit(r.x, y, r.z, stalk(y < 5 ? "none" : y == 5 ? "small" : "large")));
            return l;
        }
        @Override public Harvest harvest(Blocks b, Pos r) {
            int top = 1;
            while (top < TOP && type(b.get(r.x, top + 1, r.z)).equals("bamboo")) top++;
            if (top < 4) return Harvest.NO;
            List<Edit> l = new ArrayList<>();
            for (int y = top; y >= 2; y--) l.add(new Edit(r.x, y, r.z, AIR));
            l.add(new Edit(r.x, 1, r.z, stalk("none")));
            return new Harvest(true, top - 1, l);
        }
    }

    // ---------------------------------------------------------------- special crops

    /** Jungle trunks every five blocks, eight pods on each. The pod itself is the plant. */
    static final class Cocoa extends FarmLayout {
        Cocoa() { super("cocoa", 6, 5, 5); }
        @Override public void infrastructure(Sink s) {
            fill(s, 0, 0, 0, 99, 0, 99, "minecraft:podzol[snowy=false]");
            for (int x = 2; x < SIZE; x += 5) for (int z = 2; z < SIZE; z += 5) {
                fill(s, x, 1, z, x, 4, z, "minecraft:jungle_log[axis=y]");
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                    s.set(x + dx, 5, z + dz, "minecraft:jungle_leaves[distance=" + (dx == 0 && dz == 0 ? 1 : dx == 0 || dz == 0 ? 2 : 3) + ",persistent=true,waterlogged=false]");
                s.set(x, 6, z, "minecraft:jungle_leaves[distance=2,persistent=true,waterlogged=false]");
                if ((x + z) % 20 == 4) s.set(x + 1, 4, z + 1, "minecraft:lantern[hanging=true,waterlogged=false]");
            }
        }
        private static String facing(int x, int z) {
            int mx = x % 5, mz = z % 5;
            if (mz == 2) return mx == 1 ? "east" : mx == 3 ? "west" : null;
            if (mx == 2) return mz == 1 ? "south" : mz == 3 ? "north" : null;
            return null;
        }
        @Override public Pos plant(int x, int y, int z) {
            return (y == 2 || y == 3) && facing(x, z) != null ? new Pos(x, y, z) : null;
        }
        private Edit pod(Pos r, int age) {
            return new Edit(r.x, r.y, r.z, "minecraft:cocoa[age=" + age + ",facing=" + facing(r.x, r.z) + "]");
        }
        @Override public List<Edit> young(Pos r) { return List.of(pod(r, 0)); }
        @Override public List<Edit> mature(Pos r) { return List.of(pod(r, 2)); }
        @Override public Harvest harvest(Blocks b, Pos r) {
            return b.get(r.x, r.y, r.z).equals(pod(r, 2).state) ? new Harvest(true, 1, young(r)) : Harvest.NO;
        }
    }

    static final class Wart extends FarmLayout {
        Wart() { super("nether_wart", 2, 1, 1); }
        @Override public void infrastructure(Sink s) {
            for (int x = 0; x < SIZE; x++) {
                fill(s, x, 0, 0, x, 0, 99, x % 10 == 9 ? "minecraft:dirt_path" : "minecraft:soul_sand");
                if (x % 20 == 9) for (int z = 10; z < SIZE; z += 20) {
                    s.set(x, 1, z, "minecraft:nether_brick_fence[east=false,north=false,south=false,waterlogged=false,west=false]");
                    s.set(x, 2, z, "minecraft:lantern[hanging=false,waterlogged=false]");
                }
            }
        }
        @Override public Pos plant(int x, int y, int z) { return y == 1 && x % 10 != 9 ? new Pos(x, 1, z) : null; }
        @Override public List<Edit> young(Pos r) { return List.of(new Edit(r.x, 1, r.z, "minecraft:nether_wart[age=0]")); }
        @Override public List<Edit> mature(Pos r) { return List.of(new Edit(r.x, 1, r.z, "minecraft:nether_wart[age=3]")); }
        @Override public List<Edit> bare(Pos r) { return List.of(new Edit(r.x, 1, r.z, AIR)); }
        @Override public Harvest harvest(Blocks b, Pos r) {
            return b.get(r.x, 1, r.z).equals("minecraft:nether_wart[age=3]") ? new Harvest(true, 1, young(r)) : Harvest.NO;
        }
    }

    /** Mycelium beds below four roofed sheds, so red and brown mushrooms have their own building. */
    static final class Mushroom extends FarmLayout {
        private final String block;
        Mushroom(String id) { super(id, 9, 2, 2); block = "minecraft:" + id; }
        private static boolean aisle(int v) { return v % 10 == 9 || v % 10 == 0; }
        @Override public void infrastructure(Sink s) {
            fill(s, 0, 0, 0, 99, 0, 99, "minecraft:mycelium[snowy=false]");
            String plank = id.equals("red_mushroom") ? "spruce" : "dark_oak";
            for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) if (aisle(x)) s.set(x, 0, z, "minecraft:dirt_path");
            // Closed back wall with lanterns, open towards the south.
            for (int x = 0; x < SIZE; x++) if (!aisle(x)) { fill(s, x, 1, 0, x, 5, 0, "minecraft:" + plank + (x % 10 == 1 || x % 10 == 8 ? "_log[axis=y]" : "_planks")); if (x % 10 == 4) s.set(x, 1, 1, "minecraft:lantern[hanging=false,waterlogged=false]"); }
            for (int bx = 0; bx < SIZE; bx += 50) for (int bz = 0; bz < SIZE; bz += 50) {
                int x0 = bx + 3, x1 = bx + 46, z0 = bz + 3, z1 = bz + 46;
                String log = "minecraft:" + plank + "_log[axis=y]";
                for (int x : new int[]{x0 + 6, bx + 29, bx + 39}) for (int z : new int[]{z0, bz + 24, z1}) {
                    int px = x - x % 10 + 9;
                    fill(s, px, 1, z, px, 5, z, log);
                    s.set(px + 1, 5, z, "minecraft:shroomlight");
                }
                for (int step = 0; step < 4; step++) {
                    int y = 6 + step, a = x0 + step * 6, c = x1 - step * 6;
                    for (int x = a; x <= c; x++) for (int z = z0; z <= z1; z++)
                        if (step == 3 || x < a + 6 || x > c - 6)
                            s.set(x, y, z, "minecraft:" + plank + "_slab[type=bottom,waterlogged=false]");
                }
            }
        }
        @Override public Pos plant(int x, int y, int z) {
            return y == 1 && z > 0 && !aisle(x) && x % 2 == 0 && z % 2 == 0 ? new Pos(x, 1, z) : null;
        }
        @Override public List<Edit> young(Pos r) { return List.of(new Edit(r.x, 1, r.z, AIR)); }
        @Override public List<Edit> mature(Pos r) { return List.of(new Edit(r.x, 1, r.z, block)); }
        @Override public Harvest harvest(Blocks b, Pos r) {
            return b.get(r.x, 1, r.z).equals(block) ? new Harvest(true, 1, young(r)) : Harvest.NO;
        }
        @Override public boolean managedGrowth() { return true; }
        @Override public List<Edit> regrow(Blocks b, Pos r) { return b.get(r.x, 1, r.z).equals(AIR) ? mature(r) : List.of(); }
        @Override public boolean allowsGrowth(int x, int y, int z, String type) { return false; }
    }

    static final class Bush extends FarmLayout {
        Bush() { super("sweet_berries", 3, 1, 1); }
        @Override public void infrastructure(Sink s) {
            for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) {
                boolean path = x % 6 >= 4 || z % 25 == 12;
                s.set(x, 0, z, path ? "minecraft:coarse_dirt" : "minecraft:grass_block[snowy=false]");
                if (x % 24 == 5 && z % 25 == 5) {
                    fill(s, x, 1, z, x, 2, z, "minecraft:spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]");
                    s.set(x, 3, z, "minecraft:lantern[hanging=false,waterlogged=false]");
                }
            }
        }
        @Override public Pos plant(int x, int y, int z) { return y == 1 && x % 6 < 4 && z % 25 != 12 ? new Pos(x, 1, z) : null; }
        private static List<Edit> bush(Pos r, int age) { return List.of(new Edit(r.x, 1, r.z, "minecraft:sweet_berry_bush[age=" + age + "]")); }
        @Override public List<Edit> young(Pos r) { return bush(r, 0); }
        @Override public List<Edit> mature(Pos r) { return bush(r, 3); }
        @Override public Harvest harvest(Blocks b, Pos r) {
            return b.get(r.x, 1, r.z).equals("minecraft:sweet_berry_bush[age=3]") ? new Harvest(true, 1, bush(r, 1)) : Harvest.NO;
        }
    }

    /** Walled pools three blocks deep with stairs and walkable stone tops every ten blocks. */
    abstract static class Pool extends FarmLayout {
        final int depth; final String floor;
        Pool(String id, int depth, String floor, int reach) { super(id, depth + 1, reach, reach); this.depth = depth; this.floor = floor; }
        static boolean wall(int x, int z) { return x % 11 == 0 || z == 0 || z == 99 || z == 49 || z == 50; }
        @Override public void infrastructure(Sink s) {
            for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) {
                if (wall(x, z)) {
                    boolean glass = (z == 0 || z == 99) && x % 11 != 0 || (x == 0 || x == 99) && z % 11 != 0;
                    s.set(x, 0, z, "minecraft:prismarine_bricks");
                    for (int y = 1; y <= depth; y++) s.set(x, y, z, glass ? "minecraft:light_blue_stained_glass" : "minecraft:prismarine_bricks");
                } else {
                    s.set(x, 0, z, bottom(x, z));
                    for (int y = 1; y <= depth; y++) s.set(x, y, z, WATER);
                }
                if (x % 22 == 0 && z % 33 == 0) s.set(x, depth + 1, z, "minecraft:sea_lantern");
            }
            // Stairs cut into both ends of the odd walls. They stay dry because glass or brick closes both sides.
            for (int x = 11; x < 90; x += 22) for (int i = 0; i < depth; i++) {
                for (int y = i + 2; y <= depth; y++) { s.set(x, y, i, AIR); s.set(x, y, 99 - i, AIR); }
                s.set(x, i + 1, i, stair("south"));
                s.set(x, i + 1, 99 - i, stair("north"));
            }
            for (int x = 11; x < 90; x += 22) for (int side = -1; side <= 1; side += 2) for (int i = 0; i < depth; i++) {
                fill(s, x + side, 0, i, x + side, depth, i, "minecraft:prismarine_bricks");
                fill(s, x + side, 0, 99 - i, x + side, depth, 99 - i, "minecraft:prismarine_bricks");
            }
        }
        String bottom(int x, int z) { return floor; }
        private static String stair(String facing) {
            return "minecraft:prismarine_brick_stairs[facing=" + facing + ",half=bottom,shape=straight,waterlogged=false]";
        }
        final boolean water(int x, int z) {
            if (wall(x, z)) return false;
            int m = x % 22;
            return !((m == 10 || m == 12) && (z < depth || z > 99 - depth));
        }
    }

    static final class Kelp extends Pool {
        Kelp() { super("kelp", 3, "minecraft:sand", 2); }
        @Override public Pos plant(int x, int y, int z) {
            return y >= 1 && y <= 3 && water(x, z) && x % 2 == z % 2 ? new Pos(x, 1, z) : null;
        }
        @Override public List<Edit> young(Pos r) { return List.of(new Edit(r.x, 1, r.z, "minecraft:kelp[age=0]")); }
        @Override public List<Edit> mature(Pos r) {
            return List.of(new Edit(r.x, 1, r.z, "minecraft:kelp_plant"), new Edit(r.x, 2, r.z, "minecraft:kelp_plant"),
                    new Edit(r.x, 3, r.z, "minecraft:kelp[age=25]"));
        }
        @Override public Harvest harvest(Blocks b, Pos r) {
            int top = 1;
            while (top < 3 && type(b.get(r.x, top + 1, r.z)).startsWith("kelp")) top++;
            if (top < 2) return Harvest.NO;
            List<Edit> l = new ArrayList<>();
            for (int y = top; y >= 2; y--) l.add(new Edit(r.x, y, r.z, WATER));
            l.addAll(young(r));
            return new Harvest(true, top - 1, l);
        }
    }

    static final class SeaPickle extends Pool {
        private static final String[] CORAL = {"brain", "tube", "fire", "horn", "bubble"};
        SeaPickle() { super("sea_pickle", 2, null, 2); }
        @Override String bottom(int x, int z) { return "minecraft:" + CORAL[(x / 3 + z / 4) % 5] + "_coral_block"; }
        @Override public Pos plant(int x, int y, int z) { return y == 1 && water(x, z) && x % 2 == z % 2 ? new Pos(x, 1, z) : null; }
        private static List<Edit> pickles(Pos r, int n) {
            return List.of(new Edit(r.x, 1, r.z, "minecraft:sea_pickle[pickles=" + n + ",waterlogged=true]"));
        }
        @Override public List<Edit> young(Pos r) { return pickles(r, 1); }
        @Override public List<Edit> mature(Pos r) { return pickles(r, 4); }
        @Override public Harvest harvest(Blocks b, Pos r) {
            return b.get(r.x, 1, r.z).equals(pickles(r, 4).getFirst().state) ? new Harvest(true, 3, young(r)) : Harvest.NO;
        }
        @Override public boolean managedGrowth() { return true; }
        @Override public List<Edit> regrow(Blocks b, Pos r) {
            String s = b.get(r.x, 1, r.z);
            if (!type(s).equals("sea_pickle")) return List.of();
            int n = Integer.parseInt(prop(s, "pickles"));
            return n < 4 ? pickles(r, n + 1) : List.of();
        }
        @Override public boolean allowsGrowth(int x, int y, int z, String type) { return false; }
    }

    /** Spruce frames with a two block vine under every beam block. */
    static final class GlowBerries extends FarmLayout {
        GlowBerries() { super("glow_berries", 5, 4, 1); }
        @Override public void infrastructure(Sink s) {
            for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) {
                s.set(x, 0, z, x % 4 == 1 ? "minecraft:moss_block" : x % 4 == 3 ? "minecraft:dirt_path" : "minecraft:grass_block[snowy=false]");
                if (x % 4 != 1) continue;
                s.set(x, 4, z, "minecraft:spruce_log[axis=z]");
                if (z % 11 == 0) { fill(s, x, 1, z, x, 3, z, "minecraft:spruce_log[axis=y]"); s.set(x, 1, z, "minecraft:stone_bricks"); }
                if (z % 33 == 0) s.set(x, 5, z, "minecraft:lantern[hanging=false,waterlogged=false]");
            }
        }
        @Override public Pos plant(int x, int y, int z) {
            return (y == 2 || y == 3) && x % 4 == 1 && z % 11 != 0 ? new Pos(x, 3, z) : null;
        }
        private static List<Edit> vine(Pos r, boolean ripe) {
            return List.of(new Edit(r.x, 3, r.z, "minecraft:cave_vines_plant[berries=" + ripe + "]"),
                    new Edit(r.x, 2, r.z, "minecraft:cave_vines[age=25,berries=" + ripe + "]"));
        }
        @Override public List<Edit> young(Pos r) { return vine(r, false); }
        @Override public List<Edit> mature(Pos r) { return vine(r, true); }
        private static int ripe(Blocks b, Pos r) {
            int n = 0;
            for (int y = 2; y <= 3; y++) if (prop(b.get(r.x, y, r.z), "berries").equals("true")) n++;
            return n;
        }
        @Override public Harvest harvest(Blocks b, Pos r) {
            int n = ripe(b, r);
            return n == 2 ? new Harvest(true, n, young(r)) : Harvest.NO;
        }
        @Override public boolean managedGrowth() { return true; }
        @Override public List<Edit> regrow(Blocks b, Pos r) { return ripe(b, r) < 2 ? mature(r) : List.of(); }
        @Override public boolean allowsGrowth(int x, int y, int z, String type) { return false; }
    }

    /** One small chorus tree per 5 x 5 tile. All of its branches belong to one root. */
    static final class Chorus extends FarmLayout {
        Chorus() { super("chorus", 5, 5, 5); }
        @Override public void infrastructure(Sink s) {
            for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) {
                boolean edge = x % 25 == 0 || z % 25 == 0;
                s.set(x, 0, z, edge ? "minecraft:purpur_block" : "minecraft:end_stone");
                if (x % 25 == 0 && z % 25 == 0) s.set(x, 1, z, "minecraft:end_rod[facing=up]");
            }
        }
        @Override public Pos plant(int x, int y, int z) {
            if (y < 1 || y > 4 || z % 5 != 2) return null;
            int m = x % 5;
            if (m == 2) return new Pos(x, 1, z);
            return m == 3 && y >= 3 ? new Pos(x - 1, 1, z) : null;
        }
        private static String stem(boolean up, boolean down, boolean east, boolean west) {
            return "minecraft:chorus_plant[down=" + down + ",east=" + east + ",north=false,south=false,up=" + up + ",west=" + west + "]";
        }
        @Override public List<Edit> young(Pos r) {
            return List.of(new Edit(r.x + 1, 4, r.z, AIR), new Edit(r.x, 4, r.z, AIR), new Edit(r.x + 1, 3, r.z, AIR),
                    new Edit(r.x, 3, r.z, AIR), new Edit(r.x, 2, r.z, AIR), new Edit(r.x, 1, r.z, "minecraft:chorus_flower[age=0]"));
        }
        @Override public List<Edit> mature(Pos r) {
            return List.of(new Edit(r.x, 1, r.z, stem(true, true, false, false)), new Edit(r.x, 2, r.z, stem(true, true, false, false)),
                    new Edit(r.x, 3, r.z, stem(true, true, true, false)), new Edit(r.x + 1, 3, r.z, stem(true, false, false, true)),
                    new Edit(r.x, 4, r.z, "minecraft:chorus_flower[age=5]"), new Edit(r.x + 1, 4, r.z, "minecraft:chorus_flower[age=5]"));
        }
        @Override public Harvest harvest(Blocks b, Pos r) {
            return type(b.get(r.x, 4, r.z)).equals("chorus_flower") && type(b.get(r.x, 1, r.z)).equals("chorus_plant")
                    ? new Harvest(true, 1, young(r)) : Harvest.NO;
        }
        @Override public boolean managedGrowth() { return true; }
        @Override public List<Edit> regrow(Blocks b, Pos r) {
            return type(b.get(r.x, 1, r.z)).equals("chorus_flower") ? mature(r) : List.of();
        }
        @Override public boolean allowsGrowth(int x, int y, int z, String type) { return false; }
    }
}
