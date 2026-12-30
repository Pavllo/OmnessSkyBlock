package net.omnessempire.skyblock.generator;

import static net.omnessempire.skyblock.generator.Build.*;

import java.util.Map;
import net.omnessempire.skyblock.rules.FarmLayout;
import net.omnessempire.skyblock.rules.GardenGrid;
import net.omnessempire.skyblock.schem.Schematic;

/** Garden base, farm templates and assembled previews. */
final class Garden {
    private Garden() {}

    record Anchor(int x, int z) {}

    static Schematic base(Map<String, Anchor> npcs) {
        Schematic s = new Schematic(-160, -62, -160, 159, 13, 159);
        Build b = new Build(s, 606);
        body(b);
        surface(b);
        margin(b);
        hub(b, npcs);
        for (String p : GardenGrid.PLOTS) if (!p.equals(GardenGrid.HUB)) plotSign(b, p);
        gate(b);
        b.connect();
        return s;
    }

    /** Closed rock shell with stepped ribs. The inside is hollow and cannot be reached. */
    private static void body(Build b) {
        Schematic s = b.s;
        int n = 320;
        int[][] d = new int[n][n];
        for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) {
            int edge = Math.min(Math.min(i, n - 1 - i), Math.min(k, n - 1 - k));
            double along = (edge == i || edge == n - 1 - i) ? k : i;
            double rib = Math.pow(Math.max(0, Math.sin(along / 11.0 + 3 * b.noise(along / 30.0, edge == i ? 1 : 7, 21))), 3) * 9;
            double terrace = 3 + Math.floor((edge + rib) / 3.0) * 2.0;
            // One stone cone that narrows to a tip below the square.
            double r = Math.hypot(i - 159.5, k - 159.5) / 226;
            double hill = 9 + 50 * Math.pow(Math.max(0, 1 - r * 1.25), 1.35) + 7 * (b.noise(i / 26.0, k / 26.0, 22) - 0.5) + 4 * b.noise(i / 9.0, k / 9.0, 23);
            double depth = Math.min(terrace + 2.5 * b.noise(i / 4.0, k / 4.0, 24), hill);
            d[i][k] = (int) depth;
        }
        for (int q = 0; q < 26; q++) {                       // longer single spikes
            int cx = 14 + (int) (b.rnd(q, 1, 9) * 292), cz = 14 + (int) (b.rnd(q, 2, 9) * 292), base = d[cx][cz];
            for (int i = -6; i <= 6; i++) for (int k = -6; k <= 6; k++) {
                int x = cx + i, z = cz + k;
                if (x < 0 || z < 0 || x >= n || z >= n) continue;
                d[x][z] = Math.min(61, (int) Math.max(d[x][z], base + 12 - 2.6 * Math.hypot(i, k) + b.rnd(x, 5, z)));
            }
        }
        for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) {
            int low = d[i][k];
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = i + o[0], z = k + o[1];
                low = Math.min(low, x < 0 || z < 0 || x >= n || z >= n ? 0 : d[x][z]);
            }
            int x = i - 160, z = k - 160;
            for (int y = -1; y >= -d[i][k]; y--) {
                if (y < -3 && -y < low - 1) continue;        // hollow core
                double r = b.rnd(x, y, z);
                b.set(x, y, z, y >= -2 ? (r < 0.75 ? "dirt" : "coarse_dirt") : b.noise(x / 5.0 + y, z / 5.0, 25) > 0.66 ? "andesite"
                        : r < 0.12 ? "cobblestone" : r < 0.18 ? "mossy_cobblestone" : r < 0.24 ? "tuff" : "stone");
            }
            int edge = Math.min(Math.min(i, n - 1 - i), Math.min(k, n - 1 - k));
            if (b.rnd(x, 30, z) < (edge < 12 ? 0.16 : 0.03)) {
                int len = 2 + (int) (b.rnd(x, 31, z) * 5), top = -d[i][k] - 1;
                for (int j = 0; j < len && top - j >= s.offY; j++)
                    b.ifAir(x, top - j, z, j == len - 1 || top - j == s.offY ? "cave_vines[age=25,berries=false]" : "cave_vines_plant[berries=false]");
            }
        }
    }

    private static void surface(Build b) {
        for (int x = -160; x <= 159; x++) for (int z = -160; z <= 159; z++) {
            String plot = GardenGrid.plotAt(x, z);
            if (plot == null) {
                double r = b.rnd(x, 0, z);
                b.set(x, 0, z, r < 0.62 ? "smooth_sandstone" : r < 0.9 ? "cut_sandstone" : "sandstone");
            } else {
                b.set(x, 0, z, GRASS);
                double r = b.rnd(x, 1, z);
                if (plot.equals(GardenGrid.HUB)) continue;
                if (r < 0.10) b.set(x, 1, z, "short_grass");
                else if (r < 0.108) b.set(x, 1, z, new String[]{"poppy", "dandelion", "cornflower", "oxeye_daisy"}[(int) (b.rnd(x, 2, z) * 4)]);
            }
        }
        // Low sandstone rim with timber corners around every farm. It stands on the path, never on the plot.
        for (String p : GardenGrid.farms()) {
            int x0 = GardenGrid.minX(p) - 1, z0 = GardenGrid.minZ(p) - 1, x1 = x0 + 101, z1 = z0 + 101;
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                if (x > x0 && x < x1 && z > z0 && z < z1) continue;
                boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                b.set(x, 1, z, corner ? log("dark_oak_log", "y") : slab("cut_sandstone_slab", "bottom"));
            }
        }
        // Lamps on every crossing.
        for (int x : new int[]{-52, 51}) for (int z : new int[]{-52, 51}) {
            lamp(b, x, z);
            b.banner(x, 3, z + 1, "purple_wall_banner[facing=south]"); b.banner(x, 3, z - 1, "purple_wall_banner[facing=north]");
        }
    }

    private static void lamp(Build b, int x, int z) {
        b.set(x, 1, z, "stone_bricks"); b.set(x, 2, z, "dark_oak_fence"); b.set(x, 3, z, "dark_oak_fence");
        b.set(x, 4, z, "sea_lantern"); b.set(x, 5, z, slab("waxed_cut_copper_slab", "bottom"));
    }

    private static void margin(Build b) {
        for (int i = -160; i <= 159; i++) for (int side = 0; side < 4; side++) {
            for (int depth = 0; depth < 3; depth++) {
                int x = side == 0 ? -160 + depth : side == 1 ? 159 - depth : i, z = side == 2 ? -160 + depth : side == 3 ? 159 - depth : i;
                if (side == 3 && Math.abs(i) <= 6) continue;
                if (depth == 0) {
                    b.set(x, 0, z, "stone_bricks");
                    if (i % 10 == 0) { b.set(x, 1, z, "stone_bricks"); b.set(x, 2, z, "dark_oak_fence"); b.set(x, 3, z, "sea_lantern"); b.set(x, 4, z, slab("waxed_cut_copper_slab", "bottom")); }
                    else if (b.air(x, 1, z)) b.set(x, 1, z, "dark_oak_fence");
                } else if (Math.max(Math.abs(2 * x + 1), Math.abs(2 * z + 1)) == 319 - 2 * depth) {
                    b.set(x, 0, z, GRASS);
                    double r = b.rnd(x, 11, z);
                    if (depth == 1 && r < 0.7) b.set(x, 1, z, r < 0.3 ? leaves("flowering_azalea_leaves") : r < 0.42 ? "allium" : r < 0.52 ? "poppy" : r < 0.62 ? "azure_bluet" : "cornflower");
                    else if (depth == 2 && r < 0.25) b.set(x, 1, z, r < 0.12 ? "dandelion" : "short_grass");
                }
            }
        }
    }

    private static void plotSign(Build b, String p) {
        int c = p.charAt(0) - 'A', r = p.charAt(1) - '1', cx = GardenGrid.minX(p) + 50, cz = GardenGrid.minZ(p) + 50;
        int x, z, rot;
        if (r == 0) { x = cx + 3; z = -53; rot = 0; }
        else if (r == 2) { x = cx + 3; z = 52; rot = 8; }
        else if (c == 0) { x = -53; z = cz + 3; rot = 12; }
        else { x = 52; z = cz + 3; rot = 4; }
        b.sign(x, 1, z, "oak_sign[rotation=" + rot + ",waterlogged=false]", "", p, p.equals("B1") ? "OmnessEmpire" : "/garden plots");
    }

    private static final String[] ROOF = {"red", "purple", "yellow", "light_blue"};

    private static void hub(Build b, Map<String, Anchor> npcs) {
        // Four approaches and a ring around the cottage zone.
        for (int x = -50; x <= 49; x++) for (int z = -50; z <= 49; z++) {
            int ax = Math.max(Math.abs(x), 0), az = Math.abs(z);
            boolean cross = ax <= 2 || az <= 2;
            boolean ring = ax <= 11 && az <= 10 && (ax >= 10 || az >= 9);
            boolean square = z >= -14 && z <= 26 && ax <= 26 && !(ax > 11 && ax < 25 && z < -4 && z > -13);
            if ((cross || ring || square) && !(ax <= 9 && az <= 8 && !cross)) {
                double r = b.rnd(x, 0, z);
                b.set(x, 0, z, r < 0.6 ? "smooth_sandstone" : r < 0.85 ? "cut_sandstone" : "polished_andesite");
            }
        }
        b.box(-6, 0, -5, 6, 0, 5, "oak_planks");
        b.box(-1, 0, 6, 1, 0, 8, "smooth_sandstone");
        int i = 0;
        for (String id : new String[]{"mara", "vid", "luka", "iva"}) {
            Anchor a = npcs.get(id);
            stall(b, a.x(), a.z(), a.x() < 0 ? -1 : 1, ROOF[i++], id);
        }
        for (int[] t : new int[][]{{-33, -28}, {33, -28}, {-33, 34}, {33, 34}}) {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                boolean rim = Math.abs(x) == 2 || Math.abs(z) == 2;
                b.set(t[0] + x, 1, t[1] + z, rim ? "stone_bricks" : GRASS);
            }
            bigTree(b, t[0], t[1], t[0] < 0 == t[1] < 0 ? "cherry" : "oak");
        }
        fountain(b, 0, 34);
        for (int[] q : new int[][]{{-6, -16}, {6, -16}, {-20, -5}, {20, -5}, {-11, 34}, {11, 34}}) bench(b, q[0], q[1]);
        for (int q = 13; q <= 45; q += 8) for (int side = -1; side <= 1; side += 2) {
            lamp(b, 4 * side, -q); if (q > 24 && q != 29 && q != 37) lamp(b, 4 * side, q);
            lamp(b, -q - 10 > -49 ? -q - 6 : -48, 4 * side); lamp(b, Math.min(q + 6, 48), 4 * side);
        }
        // Flower beds with hedges in the four quarters.
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) for (int x = 14; x <= 24; x++) for (int z = 12; z <= 22; z++) {
            int wx = sx * x, wz = sz * z - (sz > 0 ? -16 : 4);
            if (!b.air(wx, 1, wz)) continue;
            boolean rim = x == 14 || x == 24 || z == 12 || z == 22;
            if (rim) { if (x != 19 && z != 17) b.set(wx, 1, wz, leaves("oak_leaves")); }
            else if ((x + z) % 2 == 0) b.set(wx, 1, wz, new String[]{"allium", "cornflower", "red_tulip", "oxeye_daisy", "pink_tulip"}[(x / 2 + z) % 5]);
        }
        for (int x = -49; x <= 48; x++) for (int z = -49; z <= 48; z++)
            if (b.s.type(x, 0, z).equals("grass_block") && b.air(x, 1, z) && !(Math.abs(x) <= 9 && Math.abs(z) <= 8) && b.rnd(x, 14, z) < 0.07) b.set(x, 1, z, "short_grass");
    }

    /** Market stall: open front towards the square, NPC stands under the canopy. */
    private static void stall(Build b, int nx, int nz, int out, String color, String id) {
        int back = nx + 3 * out, front = nx - out;
        for (int x = Math.min(back, front); x <= Math.max(back, front); x++) for (int z = nz - 2; z <= nz + 2; z++) b.set(x, 0, z, "spruce_planks");
        for (int z : new int[]{nz - 2, nz + 2}) { b.box(front, 1, z, front, 3, z, "spruce_fence"); b.box(back, 1, z, back, 3, z, log("spruce_log", "y")); }
        for (int x = Math.min(back, front); x <= Math.max(back, front); x++) for (int z = nz - 2; z <= nz + 2; z++)
            b.set(x, 4, z, (z - nz) % 2 == 0 ? color + "_wool" : "white_wool");
        for (int z = nz - 1; z <= nz + 1; z++) {
            b.set(back, 1, z, "spruce_planks");
            b.set(back, 2, z, z == nz ? "spruce_planks" : "spruce_fence");
        }
        int side = nx + out;
        b.set(side, 1, nz - 2, "barrel[facing=up,open=false]"); b.set(side, 1, nz + 2, "composter[level=0]");
        b.set(side, 2, nz - 2, switch (id) { case "mara" -> "hay_block[axis=y]"; case "vid" -> "potted_oak_sapling"; case "luka" -> "bricks"; default -> "potted_pink_tulip"; });
        b.set(nx + 2 * out, 3, nz, LANTERN_HUNG);
        String name = Character.toUpperCase(id.charAt(0)) + id.substring(1);
        String[] role = switch (id) { case "mara" -> new String[]{"trgovkinja", "Orders"}; case "vid" -> new String[]{"vrtlar", "Gardener"};
            case "luka" -> new String[]{"graditelj", "Builder"}; default -> new String[]{"uređivačica", "Cottage"}; };
        b.sign(front, 1, nz + (nz > 12 ? 3 : -3), "oak_sign[rotation=" + (out < 0 ? 12 : 4) + ",waterlogged=false]", "", name, role[0], role[1]);
    }

    private static void bench(Build b, int x, int z) {
        for (int i = 0; i < 3; i++) b.set(x - 1 + i, 1, z, stair("oak_stairs", z < 0 ? "north" : "south"));
    }

    private static void bigTree(Build b, int x, int z, String wood) {
        for (int i = 2; i <= 7; i++) b.set(x, i, z, log(wood + "_log", "y"));
        for (int dy = 5; dy <= 10; dy++) {
            int r = dy == 5 || dy == 9 ? 3 : dy == 10 ? 1 : 4;
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++)
                if (Math.hypot(dx, dz) <= r + 0.3 && b.rnd(x + dx, dy, z + dz) > 0.08) b.ifAir(x + dx, dy, z + dz, leaves(wood + "_leaves"));
        }
    }

    /** Round tiered fountain inside a flower ring, with a walkable circle around it. */
    private static void fountain(Build b, int cx, int cz) {
        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
            double r = Math.hypot(x, z);
            int wx = cx + x, wz = cz + z;
            if (r > 8.3) continue;
            b.set(wx, 1, wz, AIR);
            if (r > 5.4) b.set(wx, 0, wz, b.rnd(wx, 0, wz) < 0.5 ? "stone_bricks" : "polished_andesite");
            else if (r > 4.4) { b.set(wx, 0, wz, GRASS); b.set(wx, 1, wz, (x + z) % 2 == 0 ? "allium" : "pink_tulip"); }
            else if (r > 3.3) { b.set(wx, 0, wz, "stone_bricks"); b.set(wx, 1, wz, "chiseled_stone_bricks"); }
            else { b.set(wx, 0, wz, "stone_bricks"); b.set(wx, 1, wz, WATER); }
        }
        b.box(cx - 1, 1, cz - 1, cx + 1, 2, cz + 1, "stone_bricks");
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (Math.max(Math.abs(x), Math.abs(z)) == 2 && Math.abs(x) + Math.abs(z) < 4) b.set(cx + x, 2, cz + z, "chiseled_stone_bricks");
        b.box(cx, 3, cz, cx, 4, cz, "stone_brick_wall"); b.set(cx, 5, cz, "sea_lantern"); b.set(cx, 6, cz, slab("waxed_cut_copper_slab", "bottom"));
    }

    /** Small gatehouse: dark timber on stone bases, weathered copper gable, two lanterns and a double fence gate. */
    private static void gate(Build b) {
        String cu = "waxed_oxidized_cut_copper", post = log("dark_oak_log", "y");
        for (int x = -2; x <= 2; x++) for (int z = 153; z <= 159; z++) if (z > 153) b.set(x, 0, z, "stone_bricks");
        for (int x : new int[]{-3, 3}) for (int z : new int[]{156, 159}) { b.box(x, 1, z, x, 2, z, "stone_bricks"); b.box(x, 3, z, x, 5, z, post); }
        for (int side = -1; side <= 1; side += 2) for (int x = 4; x <= 6; x++) for (int z = 158; z <= 159; z++) { b.set(side * x, 0, z, "stone_bricks"); b.set(side * x, 1, z, "stone_bricks"); if (z == 159) b.set(side * x, 2, z, "dark_oak_fence"); }
        for (int z = 156; z <= 159; z++) {
            b.box(-3, 6, z, 3, 6, z, "dark_oak_planks");
            for (int i = 0; i < 4; i++) {
                b.set(-4 + i, 6 + i, z, stair(cu + "_stairs", "east")); b.set(4 - i, 6 + i, z, stair(cu + "_stairs", "west"));
                if (z == 156 || z == 159) for (int x = -3 + i; x <= 3 - i; x++) b.set(x, 6 + i, z, "dark_oak_planks");
            }
            b.set(0, 10, z, slab(cu + "_slab", "bottom")); b.set(0, 9, z, "dark_oak_planks");
        }
        for (int z : new int[]{157, 158}) for (int i = 1; i < 4; i++) { b.set(-4 + i, 6 + i, z, stair(cu + "_stairs", "east")); b.set(4 - i, 6 + i, z, stair(cu + "_stairs", "west")); }
        b.box(-2, 1, 159, -1, 1, 159, "dark_oak_fence"); b.box(1, 1, 159, 2, 1, 159, "dark_oak_fence");
        for (int x = -1; x <= 0; x++) b.set(x, 1, 159, "dark_oak_fence_gate[facing=south,in_wall=false,open=false,powered=false]");
        b.set(-2, 5, 157, LANTERN_HUNG); b.set(2, 5, 157, LANTERN_HUNG);
        b.banner(-3, 5, 155, "purple_wall_banner[facing=north]"); b.banner(3, 5, 155, "purple_wall_banner[facing=north]");
    }

    static Schematic farm(String id, boolean ripe) {
        FarmLayout f = FarmLayout.of(id);
        Schematic s = new Schematic(0, 0, 0, 99, f.maxY, 99);
        f.build(s::set, ripe);
        return s;
    }

    static final Map<String, String> DEVELOPED = Map.of("A1", "carrot", "B1", "wheat", "C1", "pumpkin", "A2", "sugar_cane",
            "C2", "cocoa", "A3", "beetroot", "B3", "potato", "C3", "melon");

    /** Same layers and order as the server: base, cottage, farms with their whole volume cleared. */
    static Schematic assemble(Schematic base, Schematic cottage, Map<String, String> farms) {
        Schematic s = new Schematic(base.offX, base.offY, base.offZ, base.maxX(), 17, base.maxZ());
        s.overlay(base, 0, 0, 0);
        s.overlay(cottage, 0, 0, 0);
        for (var e : new java.util.TreeMap<>(farms).entrySet()) {
            Schematic f = farm(e.getValue(), true);
            int x0 = GardenGrid.minX(e.getKey()), z0 = GardenGrid.minZ(e.getKey());
            for (int y = 0; y <= f.maxY(); y++) for (int z = 0; z < 100; z++) for (int x = 0; x < 100; x++) s.set(x0 + x, y, z0 + z, f.get(x, y, z));
        }
        return s;
    }
}
