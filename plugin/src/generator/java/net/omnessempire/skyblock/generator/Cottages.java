package net.omnessempire.skyblock.generator;

import static net.omnessempire.skyblock.generator.Build.*;

import net.omnessempire.skyblock.schem.Schematic;

/**
 * Four cottage looks in the shared volume x -9..9, y 1..17, z -8..8 with one southern door at (0, 1, 5).
 * They share the timber body, porch and flower boxes. Roof, gable and details give each its own silhouette.
 */
final class Cottages {
    private Cottages() {}

    private static final String CU = "waxed_oxidized_cut_copper";

    static Schematic cottage(String id) {
        Schematic s = new Schematic(-9, 1, -8, 9, 17, 8);
        Build b = new Build(s, 700 + id.hashCode() % 50);
        switch (id) {
            case "classic" -> {
                body(b, 4, "white_terracotta", "yellow_stained_glass_pane");
                roof(b, CU, CU + "_stairs", "white_terracotta", false);
                b.banner(0, 7, 7, "purple_wall_banner[facing=south]");
                chimney(b, "stone_bricks", "bricks");
                interior(b, "spruce", "lime", "white");
            }
            case "harvest" -> {
                body(b, 4, "white_terracotta", "yellow_stained_glass_pane");
                roof(b, "hay_block[axis=x]", null, "white_terracotta", false);
                chimney(b, "dark_oak_planks", "dark_oak_planks");
                for (int side = -1; side <= 1; side += 2) for (int x = 3; x <= 5; x++) { b.set(side * x, 4, 7, (x % 2 == 0 ? "white" : "red") + "_wool"); b.set(side * x, 4, 6, (x % 2 == 0 ? "white" : "red") + "_wool"); }
                for (int[] p : new int[][]{{-8, 1, 5}, {-8, 1, 4}, {-8, 2, 5}, {8, 1, 5}, {8, 1, 4}, {8, 2, 4}, {-8, 1, -4}}) b.set(p[0], p[1], p[2], "hay_block[axis=y]");
                b.set(-7, 1, 7, "barrel[facing=up,open=false]"); b.set(8, 1, 6, "carved_pumpkin[facing=south]"); b.set(8, 2, 5, "pumpkin");
                interior(b, "oak", "yellow", "yellow");
            }
            case "alpine" -> {
                body(b, 4, "spruce_planks", "yellow_stained_glass_pane");
                roof(b, "light_blue_terracotta", null, "spruce_planks", true);
                chimney(b, "stone_bricks", "bricks");
                b.set(4, 15, -3, "snow[layers=2]");
                for (int x = -2; x <= 2; x++) if (x != 0) b.set(x, 5, 7, leaves(x % 2 == 0 ? "spruce_leaves" : "flowering_azalea_leaves"));
                for (int x : new int[]{-8, 8}) { b.set(x, 1, 6, leaves("spruce_leaves")); b.set(x, 2, 6, "snow[layers=1]"); b.set(x, 1, 5, "snow_block"); }
                interior(b, "spruce", "light_blue", "light_blue");
            }
            case "imperial" -> imperial(b);
            default -> throw new IllegalArgumentException(id);
        }
        // Shared clear corridor from the door to the square.
        b.box(-1, 1, 6, 1, 3, 8, AIR);
        b.connect();
        return s;
    }

    /** Dark timber frame on a stone base, lit windows, flower boxes, lanterns beside the common door. */
    private static void body(Build b, int h, String fill, String pane) {
        String post = log("dark_oak_log", "y");
        b.walls(-6, 1, -5, 6, h, 5, fill);
        b.walls(-6, 1, -5, 6, 1, 5, "stone_bricks");
        for (int x : new int[]{-6, -2, 2, 6}) for (int z : new int[]{-5, 5}) { b.box(x, 2, z, x, h, z, post); }
        for (int x : new int[]{-6, 6}) b.box(x, 2, 0, x, h, 0, post);
        for (int side = -1; side <= 1; side += 2) {
            for (int z : new int[]{-5, 5}) { b.box(side * 4, 2, z, side * 4, 3, z, pane); b.set(side * 3, 2, z, pane); b.set(side * 3, 3, z, pane); }
            for (int z : new int[]{-3, 3}) b.box(side * 6, 2, z, side * 6, 3, z, pane);
            // Stone footings, lantern brackets and flower boxes.
            b.set(side * 6, 1, 6, "stone_bricks"); b.set(side * 2, 1, 6, "stone_bricks"); b.set(side * 2, 2, 6, LANTERN);
            for (int x = 3; x <= 5; x++) b.set(side * x, 1, 6, x == 4 ? leaves("azalea_leaves") : leaves("flowering_azalea_leaves"));
        }
        b.box(0, 2, -5, 0, 3, -5, pane);
        b.door(0, 1, 5, "spruce", "north", "left");
        b.set(0, 3, 5, "dark_oak_planks"); b.set(-1, 1, 5, "stone_bricks"); b.set(1, 1, 5, "stone_bricks");
        b.box(-6, 4, -4, 6, 4, 4, slab("dark_oak_slab", "top"));
    }

    /** Broad gable along X with a higher middle gable facing the square. Blocks instead of stairs when stairs is null. */
    private static void roof(Build b, String block, String stairs, String fill, boolean snow) {
        for (int i = 0; i <= 6; i++) {
            int z = 6 - i, y = 5 + i;
            for (int x = -7; x <= 7; x++) for (int side = -1; side <= 1; side += 2) {
                if (z == 0) { b.set(x, y, 0, block); continue; }
                b.set(x, y, side * z, stairs == null ? block : stair(stairs, side < 0 ? "south" : "north"));
                if (stairs == null && i > 0) b.set(x, y - 1, side * z, block);
            }
            for (int x : new int[]{-6, 6}) for (int k = -z + 1; k <= z - 1; k++) if (Math.abs(k) <= 5 && (b.air(x, y, k))) b.set(x, y, k, k == 0 ? log("dark_oak_log", "y") : fill);
        }
        // Middle gable, two blocks higher than the main ridge.
        for (int z = 0; z <= 7; z++) for (int i = 0; i <= 5; i++) {
            int y = 8 + i, w = 5 - i;
            if (w == 0) { b.set(0, y, z, block); continue; }
            b.set(-w, y, z, stairs == null ? block : stair(stairs, "east")); b.set(w, y, z, stairs == null ? block : stair(stairs, "west"));
            for (int x = -w + 1; x < w; x++) if (z == 0 || z == 6) b.set(x, y, z, x == 0 && i < 4 ? log("dark_oak_log", "y") : fill); else b.set(x, y, z, AIR);
        }
        for (int x = -4; x <= 4; x++) for (int y = 5; y <= 7; y++) b.set(x, y, 6, Math.abs(x) == 4 || y == 5 ? log("dark_oak_log", y == 5 ? "x" : "y") : fill);
        for (int y = 5; y <= 7; y++) for (int z = 1; z <= 5; z++) for (int x = -3; x <= 3; x++) if (y + z > 12 || z < 12 - y) b.set(x, y, z, AIR);
        for (int x = -1; x <= 1; x += 2) b.box(x, 6, 6, x, 8, 6, "yellow_stained_glass_pane");
        b.box(-4, 5, 7, 4, 5, 7, slab("dark_oak_slab", "top"));
        if (!snow) return;
        for (int x = -8; x <= 8; x++) for (int z = -7; z <= 7; z++) for (int y = 17; y >= 5; y--) {
            String t = b.s.type(x, y, z);
            if (t.equals("air")) continue;
            if (t.equals("light_blue_terracotta") && y < 17 && b.rnd(x / 3, y, z) < 0.75) b.set(x, y + 1, z, "snow[layers=" + (1 + (int) (b.rnd(x, y, z) * 3)) + "]");
            break;
        }
    }

    private static void chimney(Build b, String stone, String cap) {
        for (int y = 1; y <= 14; y++) b.set(4, y, -3, y == 14 ? cap : stone);
        b.set(4, 1, -3, "furnace[facing=south,lit=false]");
    }

    private static void interior(Build b, String wood, String carpet, String bed) {
        b.set(-5, 1, -4, "bookshelf"); b.set(-5, 2, -4, "bookshelf"); b.set(-4, 1, -4, "lectern[facing=south,has_book=false,powered=false]");
        b.set(-5, 1, -2, "crafting_table"); b.set(-5, 1, -1, "loom[facing=east]");
        b.set(-5, 1, 2, stair(wood + "_stairs", "west")); b.set(-4, 1, 2, wood + "_fence"); b.set(-4, 2, 2, "white_carpet"); b.set(-3, 1, 2, stair(wood + "_stairs", "east"));
        b.set(4, 1, -4, bed + "_bed[facing=east,occupied=false,part=foot]"); b.set(5, 1, -4, bed + "_bed[facing=east,occupied=false,part=head]");
        b.set(5, 1, -3, "potted_fern"); b.set(5, 1, 1, "composter[level=0]"); b.set(5, 1, 2, "potted_azure_bluet");
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 3; z++) b.set(x, 1, z, carpet + "_carpet");
        b.set(0, 3, 0, LANTERN_HUNG);
    }

    /** Crenellated stone crown around a purple pyramid with a golden tip. */
    private static void imperial(Build b) {
        body(b, 4, "white_terracotta", "yellow_stained_glass_pane");
        b.box(-6, 5, -5, 6, 5, 5, "stone_bricks");
        b.walls(-7, 5, -6, 7, 5, 6, "stone_bricks", "polished_andesite");
        for (int x = -7; x <= 7; x++) for (int z = -6; z <= 6; z++) if (Math.abs(x) == 7 || Math.abs(z) == 6) {
            boolean corner = Math.abs(x) >= 6 && Math.abs(z) >= 5;
            b.set(x, 6, z, "stone_bricks");
            if (corner || (x + z) % 2 == 0) b.set(x, 7, z, "chiseled_stone_bricks");
            if (Math.abs(x) == 7 && Math.abs(z) == 6) { b.set(x, 8, z, "stone_bricks"); b.set(x, 9, z, "gold_block"); }
        }
        for (int i = 0; i < 7; i++) for (int x = -5 + i; x <= 5 - i; x++) for (int z = -5 + i; z <= 5 - i; z++) if (Math.max(Math.abs(x), Math.abs(z)) == 5 - i) b.set(x, 6 + (i > 0 ? i + 1 : 0), z, "purple_concrete");
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) if (Math.max(Math.abs(x), Math.abs(z)) == 4) b.set(x, 7, z, "purple_concrete");
        for (int y = 12; y <= 13; y++) b.set(0, y, 0, "purple_concrete");
        b.set(0, 14, 0, "gold_block"); b.set(0, 15, 0, "gold_block"); b.set(0, 16, 0, "lightning_rod[facing=up,powered=false,waterlogged=false]");
        // Four round-looking corner towers with purple caps.
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) {
            int cx = sx * 8, cz = sz * 7;
            b.box(cx - 1, 1, cz - 1, cx + 1, 9, cz + 1, "stone_bricks");
            for (int y : new int[]{4, 7}) { b.set(cx + sx, y, cz, "purple_stained_glass"); b.set(cx, y, cz + sz, "purple_stained_glass"); }
            b.box(cx - 1, 10, cz - 1, cx + 1, 10, cz + 1, "purple_concrete");
            b.set(cx, 11, cz, "purple_concrete"); b.set(cx - 1, 11, cz, "purple_concrete"); b.set(cx + 1, 11, cz, "purple_concrete"); b.set(cx, 11, cz - 1, "purple_concrete"); b.set(cx, 11, cz + 1, "purple_concrete");
            b.set(cx, 12, cz, "purple_concrete"); b.set(cx, 13, cz, "gold_block");
        }
        // Stepped stone gable above the door.
        for (int i = 0; i < 4; i++) for (int x = -3 + i; x <= 3 - i; x++) b.set(x, 5 + i, 6, "stone_bricks");
        b.banner(0, 7, 7, "purple_wall_banner[facing=south]");
        for (int x : new int[]{-6, 6}) { b.banner(x, 4, 6, "purple_wall_banner[facing=south]"); }
        interior(b, "dark_oak", "purple", "purple");
        b.set(5, 1, 3, "gold_block"); b.set(5, 2, 3, "potted_allium");
    }
}
