package net.omnessempire.skyblock.generator;

import static net.omnessempire.skyblock.generator.Build.*;

import net.omnessempire.skyblock.schem.Schematic;

/** The five starting islands. y=0 is the walkable surface, north is -Z. */
final class Islands {
    private Islands() {}

    interface Material { String at(int x, int y, int z, int depth, int columnDepth, double edge); }

    /**
     * Irregular cliff: a wobbling outline, terraces that shrink unevenly with depth and a few long ribs.
     * Returns the depth of every column (0 = no land).
     */
    private static int[][] land(Build b, double rx, double rz, int maxDepth, double[][] ribs, Material m) {
        return land(b, 0, 0, rx, rz, maxDepth, ribs, m);
    }

    /** Same cliff around another middle (mx, mz); ribs stay in template coordinates. */
    private static int[][] land(Build b, double mx, double mz, double rx, double rz, int maxDepth, double[][] ribs, Material m) {
        Schematic s = b.s;
        int[][] depth = new int[s.width][s.length];
        for (int z = s.offZ; z <= s.maxZ(); z++) for (int x = s.offX; x <= s.maxX(); x++) {
            double lx = x - mx, lz = z - mz;
            double a = Math.atan2(lz / rz, lx / rx);
            double wobble = 1 + 0.05 * Math.sin(3 * a + b.seed) + 0.04 * Math.sin(5 * a + 1.7) + 0.05 * (b.noise(x / 2.5, z / 2.5, 1) - 0.5);
            double e = Math.pow(Math.pow(Math.abs(lx) / rx, 2.6) + Math.pow(Math.abs(lz) / rz, 2.6), 1 / 2.6) / wobble;
            if (e > 1) continue;
            double cx = lx - rx * 0.12, cz = lz + rz * 0.1;
            double r = Math.hypot(cx / rx, cz / rz);
            double d = maxDepth * Math.max(0, 1 - Math.pow(r, 1.5)) + 1.2 + 2.2 * (b.noise(x / 2.0, z / 2.0, 2) - 0.35);
            for (double[] rib : ribs) d = Math.max(d, rib[2] - 2.1 * Math.hypot(x - rib[0], z - rib[1]) + b.rnd(x, 3, z));
            depth[x - s.offX][z - s.offZ] = (int) Math.max(1, Math.min(-s.offY + 1, Math.round(d)));
        }
        for (int z = s.offZ; z <= s.maxZ(); z++) for (int x = s.offX; x <= s.maxX(); x++) {
            int d = depth[x - s.offX][z - s.offZ];
            for (int y = 0; y > -d; y--) b.set(x, y, z, m.at(x, y, z, -y, d, 0));
        }
        return depth;
    }

    /** Hangs a decoration below some columns. */
    private static void hang(Build b, int[][] depth, double chance, java.util.function.BiFunction<Integer, Integer, String> part, int maxLen, int salt) {
        Schematic s = b.s;
        for (int i = 0; i < s.width; i++) for (int k = 0; k < s.length; k++) {
            int x = i + s.offX, z = k + s.offZ, d = depth[i][k];
            if (d < 2 || b.rnd(x, salt, z) > chance) continue;
            int len = 1 + (int) (b.rnd(x, salt + 1, z) * maxLen);
            for (int j = 0; j < len && b.s.contains(x, -d - j, z); j++) b.ifAir(x, -d - j, z, part.apply(j, len));
        }
    }

    private static void chest(Build b, int x, int y, int z, String facing) {
        b.set(x, y, z, "chest[facing=" + facing + ",type=single,waterlogged=false]");
    }

    static Schematic island(String id) {
        return switch (id) {
            case "default" -> castle();
            case "sand" -> sand();
            case "ice" -> ice();
            case "bedrock" -> bedrock();
            case "nether" -> nether();
            default -> throw new IllegalArgumentException(id);
        };
    }

    /** x, y, z of the starter chest. */
    static int[] chestOf(String id) {
        return switch (id) { case "default" -> new int[]{5, 1, 0}; case "sand" -> new int[]{-3, 1, -2}; default -> new int[]{-3, 1, 0}; };
    }

    // ------------------------------------------------------------------ Default

    private static Schematic castle() {
        // Arrival, door and generator pad stay where they were. The land reaches further north and west, so the castle stands well inside it.
        Schematic s = new Schematic(-16, -15, -16, 12, 17, 10);
        Build b = new Build(s, 101);
        int[][] depth = land(b, -2, -3, 12.4, 11.4, 11, new double[][]{{-4, -2, 13.5}, {5, -5, 10}, {-9, -6, 9.5}, {3, 4, 8}, {-3, -10, 8}},
                (x, y, z, d, col, e) -> d == 0 ? GRASS : d <= 2 && d < col - 1 || d == 1 ? "dirt"
                        : b.rnd(x, y, z) < 0.16 ? "andesite" : b.rnd(x, y, z) < 0.24 ? "cobblestone" : b.rnd(x, y, z) < 0.3 ? "mossy_cobblestone" : "stone");
        hang(b, depth, 0.1, (j, n) -> j == n - 1 ? "cave_vines[age=25,berries=false]" : "cave_vines_plant[berries=false]", 4, 40);

        // Foundation below the castle, so no wall ever hangs over the edge.
        for (int x = -9; x <= 2; x++) for (int z = -8; z <= -2; z++) {
            b.set(x, 0, z, b.pick(x, 0, z, "stone_bricks", "stone_bricks", "polished_andesite"));
            for (int y = -1; y >= -2; y--) b.ifAir(x, y, z, "stone");
        }
        String[] wall = {"stone_bricks", "stone_bricks", "stone_bricks", "stone_bricks", "cracked_stone_bricks", "mossy_stone_bricks"};
        String cu = "waxed_oxidized_cut_copper", stairs = cu + "_stairs";

        // Walled court x -4..2, z -8..-2 with battlements, a covered entrance passage and a wall walk.
        b.walls(-4, 1, -8, 2, 4, -2, wall);
        for (int x = -4; x <= 2; x++) for (int z = -8; z <= -2; z++) {
            boolean edge = x == -4 || x == 2 || z == -8 || z == -2;
            if (edge && (x + z) % 2 == 0) b.set(x, 5, z, b.pick(x, 5, z, wall));
            if (!edge && (z == -3 || z == -7)) b.set(x, 4, z, slab("stone_brick_slab", "top"));
        }
        for (int i = 0; i < 4; i++) b.set(1, 1 + i, -4 - i + (i > 2 ? 1 : 0), i == 3 ? AIR : stair("stone_brick_stairs", "north"));
        b.set(1, 1, -5, "stone_bricks"); b.box(1, 1, -6, 1, 2, -6, "stone_bricks"); b.box(1, 4, -7, 1, 4, -7, AIR); b.set(1, 3, -7, stair("stone_brick_stairs", "north")); b.box(1, 1, -7, 1, 2, -7, "stone_bricks");
        b.set(0, 3, -3, LANTERN_HUNG); b.set(-2, 3, -7, LANTERN_HUNG);
        b.set(-3, 1, -7, "crafting_table"); b.set(-2, 1, -7, "bookshelf"); b.set(-3, 1, -4, "potted_cornflower");
        // Entrance: two block wide passage under a stepped arch.
        b.door(-1, 1, -2, "dark_oak", "north", "left");
        b.door(0, 1, -2, "dark_oak", "north", "right");
        b.set(-1, 3, -2, stair("stone_brick_stairs", "west", "top")); b.set(0, 3, -2, stair("stone_brick_stairs", "east", "top"));
        for (int x : new int[]{-2, 1}) { b.box(x, 1, -1, x, 3, -1, "stone_bricks"); b.set(x, 4, -1, "stone_brick_wall"); }
        for (int x : new int[]{-4, 3}) { b.box(x, 1, 0, x, 3, 0, "oak_fence"); b.set(x, 3, 1, "oak_fence"); b.set(x, 2, 1, LANTERN_HUNG); }

        // Tower x -9..-5, z -8..-4 with an inner spiral stair to an open platform.
        b.walls(-9, 1, -8, -5, 8, -4, wall);
        b.box(-5, 1, -6, -4, 2, -6, AIR);
        b.set(-7, 5, -4, "stone_bricks"); b.banner(-7, 6, -3, "purple_wall_banner[facing=south]");
        b.box(-7, 1, -6, -7, 8, -6, "stone_bricks");
        String sb = "stone_brick_stairs";
        b.set(-6, 1, -5, stair(sb, "south"));
        b.set(-7, 2, -5, stair(sb, "west"));
        b.set(-8, 3, -5, stair(sb, "west"));
        b.set(-8, 4, -6, stair(sb, "north"));
        b.set(-8, 5, -7, stair(sb, "north"));
        b.set(-7, 6, -7, stair(sb, "east"));
        b.set(-6, 7, -7, stair(sb, "east"));
        b.set(-6, 8, -6, stair(sb, "south"));
        for (int[] p : new int[][]{{-6, -5}, {-7, -5}, {-8, -5}, {-8, -6}}) b.set(p[0], 8, p[1], "stone_bricks");
        for (int y : new int[]{3, 6}) { b.set(-9, y, -6, "iron_bars"); b.set(-7, y, -8, "iron_bars"); }
        for (int x = -9; x <= -5; x++) for (int z = -8; z <= -4; z++) if (x == -9 || x == -5 || z == -8 || z == -4) {
            boolean corner = (x == -9 || x == -5) && (z == -8 || z == -4);
            if (corner) b.box(x, 9, z, x, 11, z, "stone_bricks");
            else b.set(x, 9, z, (x + z) % 2 == 0 ? "stone_bricks" : slab("stone_brick_slab", "bottom"));
        }
        for (int i = 0; i < 3; i++) {
            int y = 12 + i, r = 3 - i;
            for (int d = -r; d <= r; d++) {
                b.set(-7 + d, y, -6 - r, stair(stairs, "south")); b.set(-7 + d, y, -6 + r, stair(stairs, "north"));
                if (Math.abs(d) < r) { b.set(-7 - r, y, -6 + d, stair(stairs, "east")); b.set(-7 + r, y, -6 + d, stair(stairs, "west")); }
            }
            if (i == 0) for (int x = -9; x <= -5; x++) for (int z = -8; z <= -4; z++) if (x == -9 || x == -5 || z == -8 || z == -4) b.set(x, 12, z, cu);
        }
        b.set(-7, 11, -6, LANTERN_HUNG); b.set(-7, 12, -6, "chain[axis=y]".replace("chain", "iron_chain"));
        b.set(-7, 13, -6, "iron_chain[axis=y]"); b.set(-7, 14, -6, cu); b.set(-7, 15, -6, cu);
        b.banner(-7, 16, -6, "purple_banner[rotation=0]");
        b.set(-7, 17, -6, AIR);

        // Low crenellated yard wall in front of the tower.
        for (int x = -9; x <= -5; x++) { b.set(x, 1, -2, "stone_bricks"); if (x % 2 != 0) b.set(x, 2, -2, "stone_bricks"); }
        b.set(-9, 1, -3, "stone_bricks"); b.set(-9, 2, -3, "stone_brick_wall");
        b.set(-7, 1, -3, "potted_red_tulip"); b.set(-6, 1, -3, "potted_oxeye_daisy");

        // Yard path, pond, tree, chest.
        for (int z = -1; z <= 5; z++) for (int x = -1; x <= 1; x++) if (x < 1 || z > 0) b.set(x, 0, z, b.pick(x, 0, z, "stone_bricks", "gravel", "cobblestone", "mossy_stone_bricks"));
        for (int x = -8; x <= -7; x++) for (int z = 2; z <= 3; z++) { b.set(x, 0, z, WATER); b.set(x, -1, z, "clay"); b.ifAir(x, -2, z, "stone"); }
        for (int x = -9; x <= -6; x++) for (int z = 1; z <= 4; z++) if (x == -9 || x == -6 || z == 1 || z == 4) { b.set(x, 0, z, (x + z) % 3 == 0 ? "mossy_cobblestone" : GRASS); b.ifAir(x, -1, z, "dirt"); }
        tree(b, 6, 1, -2, "oak", 6);
        chest(b, 5, 1, 0, "west");
        castleDetails(b);
        for (int[] f : new int[][]{{-4, 2, 0}, {-3, 4, 1}, {8, 1, 2}, {-5, 5, 3}, {3, 8, 0}, {-5, 0, 2}, {3, -4, 3}})
            if (s.type(f[0], 0, f[1]).equals("grass_block")) b.ifAir(f[0], 1, f[1], new String[]{"poppy", "cornflower", "short_grass", "oxeye_daisy"}[f[2]]);
        // Loose growth on the free grass. The middle and the generator corner stay open for building.
        for (int x = s.offX; x <= s.maxX(); x++) for (int z = s.offZ; z <= s.maxZ(); z++) {
            if (x >= -2 && x <= 8 && z >= -1 && z <= 6 || !s.type(x, 0, z).equals("grass_block") || b.rnd(x, 21, z) > 0.12) continue;
            b.ifAir(x, 1, z, b.pick(x, 22, z, "short_grass", "short_grass", "short_grass", "poppy", "oxeye_daisy", "cornflower"));
        }
        b.connect();
        return s;
    }

    /** Masonry relief, hall furnishing, footpath, lamps, boulders and shrubs around the castle. */
    private static void castleDetails(Build b) {
        String sb = "stone_brick_stairs";
        // Buttresses on the two free court walls and a sloped plinth around the tower.
        for (int x : new int[]{-3, 1}) { b.box(x, 1, -9, x, 2, -9, "stone_bricks"); b.set(x, 3, -9, stair(sb, "south")); }
        for (int z : new int[]{-7, -4}) { b.box(3, 1, z, 3, 2, z, "stone_bricks"); b.set(3, 3, z, stair(sb, "west")); }
        for (int i = -8; i <= -4; i++) { b.set(-10, 1, i, stair(sb, "east")); if (i != -4) b.set(i - 1, 1, -9, stair(sb, "south")); }
        b.set(-5, 1, -9, stair(sb, "south"));
        // Barred windows, banners beside the gate and one on the back of the tower.
        b.box(-1, 2, -8, -1, 3, -8, "iron_bars"); b.set(2, 3, -3, "iron_bars");
        b.banner(-3, 3, -1, "purple_wall_banner[facing=south]"); b.banner(2, 3, -1, "purple_wall_banner[facing=south]");
        b.banner(-7, 7, -9, "purple_wall_banner[facing=north]");
        for (int x = -1; x <= 0; x++) for (int z = -6; z <= -4; z++) b.set(x, 1, z, "purple_carpet");
        // Footpath from the yard around the back of the castle to the pond.
        for (int z = -10; z <= -1; z++) for (int x : new int[]{4, -11}) path(b, x, z);
        for (int x = -11; x <= 4; x++) path(b, x, -10);
        for (int x = -11; x <= -9; x++) path(b, x, 0);
        path(b, 2, 0); path(b, 3, -1);
        for (int[] l : new int[][]{{-12, -9}, {-4, -11}, {5, -9}, {-12, -1}}) { b.set(l[0], 1, l[1], "stone_brick_wall"); b.set(l[0], 2, l[1], LANTERN); }
        // Bench facing the pond.
        for (int x = -8; x <= -7; x++) b.set(x, 1, 5, stair("spruce_stairs", "south"));
        for (int[] p : new int[][]{{-13, -5, 2}, {-12, -5, 1}, {7, -8, 1}, {7, -9, 2}, {8, -8, 1}, {0, -12, 1}, {-1, -12, 2}, {-1, -13, 1}}) if (!b.air(p[0], 0, p[1]))
            for (int y = 1; y <= p[2]; y++) b.set(p[0], y, p[1], b.pick(p[0], y, p[1], "mossy_cobblestone", "cobblestone", "andesite"));
        for (int[] p : new int[][]{{-8, -12, 1}, {-7, -12, 2}, {-7, -11, 1}, {2, -11, 1}, {-13, -3, 1}, {8, -5, 1}, {8, -4, 1}, {-10, 3, 1}, {-3, 6, 1}}) if (!b.air(p[0], 0, p[1]))
            for (int y = 1; y <= p[2]; y++) b.ifAir(p[0], y, p[1], leaves(b.rnd(p[0], y, p[1]) < 0.45 ? "flowering_azalea_leaves" : "oak_leaves"));
    }

    private static void path(Build b, int x, int z) {
        if (b.s.type(x, 0, z).equals("grass_block") && b.air(x, 1, z)) b.set(x, 0, z, b.pick(x, 0, z, "dirt_path", "dirt_path", "dirt_path", b.air(x, -1, z) ? "dirt_path" : "gravel", "cobblestone"));
    }

    static void tree(Build b, int x, int y, int z, String wood, int h) {
        String leaf = leaves(wood + "_leaves");
        for (int dy = h - 3; dy <= h; dy++) {
            int r = dy == h ? 1 : h >= 6 && dy == h - 2 ? 3 : 2;
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.abs(dx) == r && Math.abs(dz) == r && (dy == h || r == 3 || b.rnd(x + dx, dy, z + dz) < 0.5)) continue;
                b.ifAir(x + dx, y + dy, z + dz, leaf);
            }
        }
        for (int i = 0; i < h; i++) b.set(x, y + i, z, log(wood + "_log", "y"));
    }

    /** Flat generator platform, always complete, with an underside. */
    private static void pad(Build b, String block) {
        for (int x = 2; x <= 7; x++) for (int z = 3; z <= 5; z++) {
            b.set(x, 0, z, block);
            b.ifAir(x, -1, z, b.s.get(4, -1, 3));
        }
    }

    // ------------------------------------------------------------------ Sand

    private static Schematic sand() {
        Schematic s = new Schematic(-9, -13, -8, 9, 10, 8);
        Build b = new Build(s, 202);
        String[] bands = {"chiseled_sandstone", "orange_terracotta", "cut_sandstone", "sandstone", "orange_terracotta", "chiseled_sandstone", "orange_terracotta", "sandstone", "orange_terracotta", "cut_sandstone", "orange_terracotta"};
        int[][] depth = land(b, 8.7, 7.7, 10, new double[][]{{-1, -1, 14.4}, {1, -1, 12}},
                (x, y, z, d, col, e) -> d == 0 ? (b.rnd(x, 0, z) < 0.12 || col < 2 ? "smooth_sandstone" : "sand") : bands[Math.min(d - 1 + (b.noise(x / 4.0, z / 4.0, 9) > 0.6 ? 1 : 0), bands.length - 1)]);
        // Raised rim of cut and red sandstone in the back.
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= -5; z++) if (depth[x - s.offX][z - s.offZ] > 1 && (z < -5 || Math.abs(x) > 5)) {
            b.set(x, 0, z, "sandstone"); b.set(x, 1, z, b.pick(x, 1, z, "smooth_sandstone", "red_sandstone", "cut_sandstone", slab("smooth_sandstone_slab", "bottom")));
        }
        for (int[] c : new int[][]{{-6, 3}, {-5, 4}, {-5, 5}, {-2, 5}, {-3, 6}, {7, 0}, {7, 1}, {6, 2}, {3, 1}, {-7, 1}}) if (!b.air(c[0], 0, c[1])) b.set(c[0], 0, c[1], "red_sandstone");
        // Shallow oasis on the right with a sealed clay bed.
        for (int x = 2; x <= 6; x++) for (int z = -4; z <= -1; z++) {
            b.set(x, -1, z, "clay"); b.ifAir(x, -2, z, "sandstone");
            b.set(x, 0, z, x == 2 || z == -4 && x == 6 ? "smooth_sandstone" : z == -4 || x == 6 ? "sand" : WATER);
        }
        for (int x = 1; x <= 7; x++) for (int z = -5; z <= 0; z++) if (b.air(x, 0, z)) { b.set(x, 0, z, "smooth_sandstone"); b.ifAir(x, -1, z, "sandstone"); }
        for (int[] c : new int[][]{{6, -3, 3}, {6, -2, 4}, {6, -1, 3}, {5, -4, 2}, {4, -4, 3}}) for (int i = 1; i <= c[2]; i++) b.set(c[0], i, c[1], "sugar_cane[age=0]");
        b.set(1, 0, -5, "sand"); for (int i = 1; i <= 3; i++) { for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, -1}}) b.set(1 + o[0], i, -5 + o[1], AIR); b.set(1, i, -5, "cactus[age=0]"); }
        b.set(-2, 0, -5, "sand"); b.set(-2, 1, -5, "dead_bush");
        // Leaning palm on the left with drooping fronds and shrubs at its foot.
        int[][] trunk = {{-6, 1, -1}, {-6, 2, -1}, {-5, 3, -1}, {-5, 4, -1}, {-4, 5, -1}, {-4, 6, -1}, {-3, 7, -1}};
        b.set(-6, 0, -1, "coarse_dirt");
        for (int[] q : new int[][]{{-5, 1, -1}, {-6, 1, 0}, {-6, 3, -1}, {-5, 2, -1}, {-5, 5, -1}, {-4, 7, -1}}) b.set(q[0], q[1], q[2], "jungle_wood[axis=y]");
        for (int[] q : trunk) b.set(q[0], q[1], q[2], log("jungle_log", "y"));
        String leaf = leaves("jungle_leaves");
        int px = -3, pz = -1;
        b.set(px, 8, pz, leaf); b.set(px, 9, pz, leaf);
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}}) {
            boolean dia = d[0] != 0 && d[1] != 0;
            for (int i = 1; i <= (dia ? 2 : 3); i++) b.ifAir(px + d[0] * i, 8, pz + d[1] * i, leaf);
            int e = dia ? 3 : 4;
            b.ifAir(px + d[0] * e, 7, pz + d[1] * e, leaf); b.ifAir(px + d[0] * e, 6, pz + d[1] * e, leaf);
            b.ifAir(px + d[0] * (e - 1), 7, pz + d[1] * (e - 1), leaf);
        }
        for (int[] q : new int[][]{{-7, 1, 0}, {-4, 1, -2}, {-4, 1, -3}, {-7, 1, -2}}) if (!b.air(q[0], 0, q[2])) b.ifAir(q[0], q[1], q[2], leaves("flowering_azalea_leaves"));
        chest(b, -3, 1, -2, "south");
        for (int[] l : new int[][]{{-3, 4}, {7, 2}}) { b.ifAir(l[0], 0, l[1], "sandstone"); b.set(l[0], 1, l[1], "oak_fence"); b.set(l[0], 2, l[1], LANTERN); }
        pad(b, "smooth_sandstone");
        stable(b);
        b.connect();
        return s;
    }

    /** Every gravity block needs a solid block directly below. */
    private static void stable(Build b) {
        Schematic s = b.s;
        for (int y = s.offY + 1; y <= s.maxY(); y++) for (int z = s.offZ; z <= s.maxZ(); z++) for (int x = s.offX; x <= s.maxX(); x++) {
            String t = s.type(x, y, z);
            if ((t.equals("sand") || t.equals("gravel")) && b.air(x, y - 1, z)) b.set(x, y - 1, z, "sandstone");
        }
    }

    // ------------------------------------------------------------------ Ice

    private static Schematic ice() {
        Schematic s = new Schematic(-9, -17, -8, 9, 12, 8);
        Build b = new Build(s, 303);
        int[][] depth = land(b, 8.7, 7.8, 9, new double[][]{{-4, -2, 13}, {3, 1, 11}, {6, -3, 8}, {-1, 5, 7}},
                (x, y, z, d, col, e) -> d == 0 ? (Math.hypot(x / 6.2, (z - 1) / 5.2) < 1 ? GRASS : "snow_block") : d == 1 && col > 2 ? "dirt" : b.noise(x / 2.0 + y, z / 2.0, 4) > 0.8 ? "packed_ice" : b.rnd(x, y, z) < 0.3 ? "diorite" : "stone");
        // Icicles taper to a point.
        hang(b, depth, 0.3, (j, n) -> j == 0 ? "packed_ice" : "blue_ice", 4, 50);
        // Snowy stone terraces along the back, one step at a time.
        for (int x = -4; x <= 7; x++) for (int z = -7; z <= -4; z++) {
            if (depth[x - s.offX][z - s.offZ] < 2) continue;
            int h = Math.min(-z - 3, x >= 1 ? 4 : 2);
            for (int y = 1; y <= h; y++) b.set(x, y, z, b.rnd(x, y, z) < 0.25 ? "dirt" : "stone");
            b.set(x, h + 1, z, "snow[layers=" + (1 + (int) (b.rnd(x, 7, z) * 3)) + "]");
        }
        // Cluster of ice spires on the right and a small frozen pond in front of it.
        for (int[] c : new int[][]{{3, -6, 10, 2}, {5, -5, 7, 1}, {1, -6, 6, 1}, {6, -3, 4, 1}}) for (int i = 0; i < c[2]; i++) {
            int w = i < c[2] / 2 ? c[3] : i < c[2] - 2 ? c[3] - 1 : 0;
            for (int dx = 0; dx <= w; dx++) for (int dz = 0; dz <= Math.min(1, w); dz++) if (depth[c[0] + dx - s.offX][c[1] + dz - s.offZ] > 0) b.set(c[0] + dx, 1 + i, c[1] + dz, b.rnd(c[0] + dx, i, dz) < 0.3 ? "blue_ice" : "packed_ice");
        }
        for (int x = 3; x <= 6; x++) for (int z = -2; z <= 0; z++) if (!(x == 3 && z == -2)) { b.set(x, 0, z, "packed_ice"); b.ifAir(x, -1, z, "stone"); }
        // Spruce: conical, snow on the tips.
        int tx = -5, tz = -1;
        b.set(tx, 0, tz, "dirt");
        for (int y = 2; y <= 10; y++) {
            int r = y >= 9 ? (y == 10 ? 0 : 1) : y <= 4 ? 3 - y % 2 : y % 2 == 0 ? 2 : 1;
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) if (Math.abs(dx) + Math.abs(dz) <= r + (r >= 2 ? 1 : 0) && b.s.contains(tx + dx, y, tz + dz) && tx + dx > -9) {
                b.ifAir(tx + dx, y, tz + dz, leaves("spruce_leaves"));
                if (Math.max(Math.abs(dx), Math.abs(dz)) == r) b.ifAir(tx + dx, y + 1, tz + dz, "snow[layers=1]");
            }
        }
        for (int y = 1; y <= 9; y++) b.set(tx, y, tz, log("spruce_log", "y"));
        // Snow layers must stand on something solid.
        for (int y = s.maxY(); y > s.offY; y--) for (int x = s.offX; x <= s.maxX(); x++) for (int z = s.offZ; z <= s.maxZ(); z++)
            if (s.type(x, y, z).equals("snow") && (b.air(x, y - 1, z) || y == 1 && z > -4 || s.type(x, y - 1, z).endsWith("ice"))) b.set(x, y, z, AIR);
        // Dry, ice free path and generator pad.
        for (int z = -2; z <= 5; z++) for (int x = -1; x <= 1; x++) if (z > 0 && z < 4 || z < 1 && x < 1) b.set(x, 0, z, b.rnd(x, 0, z) < 0.5 ? GRASS : "coarse_dirt");
        pad(b, "stone");
        chest(b, -3, 1, 0, "south");
        for (int[] q : new int[][]{{2, 1}, {-3, 3}, {-6, 2}, {1, 5}}) if (s.type(q[0], 0, q[1]).equals("grass_block")) b.ifAir(q[0], 1, q[1], q[0] == 2 ? "sweet_berry_bush[age=3]" : "short_grass");
        for (int[] l : new int[][]{{-3, 5}, {7, 1}}) { b.set(l[0], 1, l[1], "spruce_fence"); b.set(l[0], 2, l[1], LANTERN); }
        b.connect();
        return s;
    }

    // ------------------------------------------------------------------ Bedrock

    private static Schematic bedrock() {
        Schematic s = new Schematic(-9, -15, -8, 9, 9, 8);
        Build b = new Build(s, 404);
        int[][] depth = land(b, 8.7, 7.7, 10, new double[][]{{0, -1, 13.4}, {5, 1, 8}, {-5, -3, 9}},
                (x, y, z, d, col, e) -> d == 0 ? (b.noise(x / 2.2, z / 2.2, 3) > 0.6 || x < -4 ? GRASS : b.rnd(x, y, z) < 0.25 ? "mossy_cobblestone" : b.rnd(x, 9, z) < 0.5 ? "cobblestone" : "tuff")
                        : b.noise(x / 2.5, y / 2.0 + z / 2.5, 6) > 0.6 ? "tuff" : b.rnd(x, y, z) < 0.05 && d > 2 ? "deepslate_coal_ore" : b.rnd(x, y, z) < 0.2 ? "cobbled_deepslate" : "deepslate[axis=y]");
        // The very tip of the longest spike is a grass block, no template contains real bedrock.
        int bx = 0, bz = 0, max = 0;
        for (int i = 0; i < s.width; i++) for (int k = 0; k < s.length; k++) if (depth[i][k] > max) { max = depth[i][k]; bx = i + s.offX; bz = k + s.offZ; }
        b.set(bx, -max, bz, "grass_block[snowy=false]");
        // Stepped quarry on the right with amethyst on its tops and a timber crane.
        for (int x = -1; x <= 7; x++) for (int z = -7; z <= -3; z++) {
            if (depth[x - s.offX][z - s.offZ] < 2) continue;
            int h = Math.max(1, Math.min(5, (z <= -6 ? 4 : z == -5 ? 3 : z == -4 ? 2 : 1) + (x >= 2 && x <= 4 ? 1 : x < 1 ? -1 : 0)));
            for (int y = 1; y <= h; y++) b.set(x, y, z, b.pick(x, y, z, "deepslate[axis=y]", "cobbled_deepslate", "tuff", "tuff_bricks"));
            if (h == 1 && b.rnd(x, 4, z) < 0.4) b.set(x, 1, z, "mossy_cobblestone");
        }
        b.box(0, 1, -5, 1, 2, -3, AIR);
        for (int[] a : new int[][]{{3, -6}, {5, -5}, {1, -6}, {4, -4}}) {
            int y = 1; while (!b.air(a[0], y, a[1])) y++;
            b.set(a[0], y - 1, a[1], "amethyst_block"); b.set(a[0], y, a[1], "amethyst_cluster[facing=up,waterlogged=false]");
        }
        b.box(6, 1, -2, 6, 4, -2, log("spruce_log", "y")); b.box(6, 5, -2, 8, 5, -2, log("spruce_log", "x")); b.set(7, 4, -2, stair("spruce_stairs", "west", "top"));
        b.set(5, 5, -2, "spruce_planks"); b.set(8, 4, -2, "iron_chain[axis=y]"); b.set(8, 3, -2, LANTERN_HUNG); b.ifAir(6, 0, -2, "tuff");
        // Two posts and a lintel hold the drift open.
        b.box(-1, 1, -3, -1, 2, -3, log("spruce_log", "y")); b.box(2, 1, -3, 2, 2, -3, log("spruce_log", "y")); b.box(-1, 3, -3, 2, 3, -3, log("spruce_log", "x"));
        // Timber props carrying the southern edge.
        hang(b, depth, 0.1, (j, n) -> "pointed_dripstone[thickness=" + (n == 1 ? "tip" : j == n - 1 ? "tip" : j == n - 2 ? "frustum" : j == 0 ? "base" : "middle") + ",vertical_direction=down,waterlogged=false]", 3, 70);
        b.set(bx, -max - 1, bz, AIR);
        for (int z = -2; z <= 5; z++) for (int x = -1; x <= 1; x++) if (z < 5) b.set(x, 0, z, b.pick(x, 0, z, "cobblestone", "mossy_cobblestone", "tuff"));
        pad(b, "polished_tuff");
        // Survivable soil with a small tree.
        for (int x = -7; x <= -4; x++) for (int z = -4; z <= 4; z++) if (!b.air(x, 0, z)) { b.set(x, 0, z, GRASS); if (b.air(x, 1, z) && b.rnd(x, 8, z) < 0.3) b.set(x, 1, z, "short_grass"); }
        tree(b, -5, 1, -2, "oak", 6);
        b.set(-4, 1, -2, "oak_wood[axis=y]"); b.set(-5, 1, -1, "oak_wood[axis=y]"); b.set(-4, 0, -2, GRASS); b.set(-4, 1, 0, "sweet_berry_bush[age=3]");
        chest(b, -3, 1, 0, "south");
        for (int[] l : new int[][]{{-3, 4}, {7, 1}}) { b.ifAir(l[0], 0, l[1], "tuff"); b.set(l[0], 1, l[1], "oak_fence"); b.set(l[0], 2, l[1], LANTERN); }
        b.connect();
        return s;
    }

    // ------------------------------------------------------------------ Nether

    private static Schematic nether() {
        Schematic s = new Schematic(-9, -16, -8, 9, 15, 8);
        Build b = new Build(s, 505);
        int[][] depth = land(b, 8.7, 7.7, 10, new double[][]{{-3, -2, 13}, {4, -1, 10}, {1, 4, 8}},
                (x, y, z, d, col, e) -> d == 0 ? "crimson_nylium" : d <= 2 && d < col - 1 ? "netherrack" : b.noise(x / 1.6, z / 1.6, 8) > 0.6 ? "basalt[axis=y]"
                        : b.rnd(x, y, z) < 0.12 ? "gilded_blackstone" : b.rnd(x, y, z) < 0.5 ? "blackstone" : "netherrack");
        hang(b, depth, 0.16, (j, n) -> j == n - 1 ? "weeping_vines[age=25]" : "weeping_vines_plant", 5, 60);
        // Basalt columns piled up on the right.
        for (int[] c : new int[][]{{4, -6, 8}, {5, -6, 9}, {3, -5, 5}, {5, -5, 7}, {6, -4, 6}, {4, -4, 3}, {2, -6, 4}, {7, -3, 4}, {6, -3, 2}, {1, -6, 2}, {7, -2, 2}, {3, -4, 2}}) {
            b.ifAir(c[0], 0, c[1], "blackstone"); b.ifAir(c[0], -1, c[1], "blackstone");
            for (int y = 1; y <= c[2]; y++) b.set(c[0], y, c[1], c[2] < 4 ? "blackstone" : y == c[2] ? "polished_basalt[axis=y]" : "basalt[axis=y]");
        }
        // Huge crimson fungus, trunk 1, wide cap with shroomlights and vines.
        int tx = -4, tz = -2;
        for (int y = 1; y <= 9; y++) { b.set(tx, y, tz, "crimson_stem[axis=y]"); if (y < 9) { b.set(tx + 1, y, tz, "crimson_stem[axis=y]"); b.set(tx, y, tz - 1, "crimson_stem[axis=y]"); b.set(tx + 1, y, tz - 1, "crimson_stem[axis=y]"); } }
        for (int y = 7; y <= 11; y++) {
            int r = y == 11 ? 2 : y == 10 ? 3 : 4;
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                double q = Math.hypot(dx, dz);
                if (q > r + 0.4 || y == 7 && q < 3.2 || y == 8 && q < 2.4) continue;
                b.ifAir(tx + dx, y, tz + dz, b.rnd(dx, y, dz) < 0.09 ? "shroomlight" : "nether_wart_block");
            }
        }
        for (int[] l : new int[][]{{2, 1}, {-2, 1}, {1, -2}, {-1, -2}, {0, 3}}) if (!b.air(tx + l[0], 8, tz + l[1])) b.set(tx + l[0], 8, tz + l[1], "shroomlight");
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            int x = tx + dx, z = tz + dz;
            if (!s.contains(x, 7, z) || s.type(x, 7, z).equals("air") || b.rnd(x, 12, z) > 0.35 || Math.abs(x) < 2 && z > -2) continue;
            int n = 1 + (int) (b.rnd(x, 13, z) * 3);
            for (int j = 0; j < n; j++) b.ifAir(x, 6 - j, z, j == n - 1 ? "weeping_vines[age=25]" : "weeping_vines_plant");
        }
        for (int z = -1; z <= 5; z++) for (int x = -1; x <= 1; x++) b.set(x, 0, z, b.pick(x, 0, z, "polished_blackstone_bricks", "polished_blackstone", "polished_blackstone_bricks"));
        pad(b, "polished_blackstone");
        for (int x = -7; x <= -5; x++) for (int z = 3; z <= 4; z++) if (!b.air(x, 0, z)) b.set(x, 0, z, GRASS);
        for (int[] f : new int[][]{{-2, 1}, {3, -3}, {-5, 0}, {6, 0}, {2, -4}, {-4, 5}}) if (s.type(f[0], 0, f[1]).equals("crimson_nylium")) b.ifAir(f[0], 1, f[1], b.rnd(f[0], 9, f[1]) < 0.4 ? "crimson_fungus" : "crimson_roots");
        chest(b, -3, 1, 0, "south");
        for (int[] f : new int[][]{{-6, 1}, {2, -3}, {5, 0}, {0, -4}, {-3, 4}}) if (s.type(f[0], 0, f[1]).equals("crimson_nylium")) b.set(f[0], 1, f[1], "warped_roots");
        for (int[] l : new int[][]{{-3, 5}, {7, 1}}) { b.ifAir(l[0], 0, l[1], "blackstone"); b.set(l[0], 1, l[1], "crimson_fence"); b.set(l[0], 2, l[1], LANTERN); }
        b.connect();
        return s;
    }
}
