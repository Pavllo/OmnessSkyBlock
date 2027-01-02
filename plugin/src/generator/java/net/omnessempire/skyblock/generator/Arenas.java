package net.omnessempire.skyblock.generator;

import java.util.List;
import net.omnessempire.skyblock.schem.Schematic;

/**
 * Eight original dungeon arenas, 49 × 49 blocks, closed on every side. The floor is y 0, players arrive in the south
 * and look north. Places of arrival, enemies and protected animals stay free, see {@link #FREE}.
 */
final class Arenas {
    static final List<String> IDS = List.of("crypt", "cave", "desert", "nether", "water", "end", "farm", "lab");
    static final int HALF = 24, ROOF = 18;
    /** x, z and radius of places without obstacles. */
    static final int[][] FREE = {{0, 15, 3}, {0, 0, 4}, {-12, -10, 4}, {12, -10, 4}, {0, -14, 4}, {-14, 2, 4}, {14, 2, 4}, {-7, -13, 4}, {7, -13, 4}};
    private static final int[][] PILLARS = {{6, 7}, {-6, 7}, {7, -4}, {-7, -4}, {19, 10}, {-19, 10}, {19, -5}, {-19, -5}, {12, 17}, {-12, 17}, {19, -17}, {-19, -17}};

    private Arenas() {}

    static Schematic arena(String id) {
        Schematic s = new Schematic(-HALF, -1, -HALF, HALF, ROOF, HALF);
        Build b = new Build(s, 900 + IDS.indexOf(id));
        switch (id) {
            case "crypt" -> crypt(b);
            case "cave" -> cave(b);
            case "desert" -> desert(b);
            case "nether" -> nether(b);
            case "water" -> water(b);
            case "end" -> end(b);
            case "farm" -> farm(b);
            default -> lab(b);
        }
        b.connect();
        return s;
    }

    private static boolean free(int x, int z) { for (int[] f : FREE) if (Math.abs(x - f[0]) <= f[2] && Math.abs(z - f[1]) <= f[2]) return true; return false; }

    private static void shell(Build b, String[] under, String[] floor, String[] wall, String[] roof) {
        for (int x = -HALF; x <= HALF; x++) for (int z = -HALF; z <= HALF; z++) {
            b.set(x, -1, z, b.pick(x, -1, z, under));
            b.set(x, 0, z, b.pick(x, 0, z, floor));
            b.set(x, ROOF, z, b.pick(x, ROOF, z, roof));
        }
        b.walls(-HALF, 1, -HALF, HALF, ROOF - 1, HALF, wall);
    }
    /** Lamps in the roof, the same light everywhere. */
    private static void lamps(Build b, String lamp, int step) { for (int x = -18; x <= 18; x += step) for (int z = -18; z <= 18; z += step) b.set(x, ROOF, z, lamp); }
    private static void pillar(Build b, int x, int z, int top, String foot, String shaft, String head) {
        b.box(x - 1, 1, z - 1, x + 1, 1, z + 1, foot);
        b.box(x, 2, z, x, top, z, shaft);
        if (top >= ROOF - 1) b.box(x - 1, ROOF - 1, z - 1, x + 1, ROOF - 1, z + 1, head); else b.set(x, top, z, head);
    }
    private static void ribs(Build b, String rib, int step) {
        for (int k = -HALF + step; k < HALF; k += step) for (int y = 1; y < ROOF; y++) { b.set(k, y, -HALF + 1, rib); b.set(-HALF + 1, y, k, rib); b.set(HALF - 1, y, k, rib); if (Math.abs(k) > 4) b.set(k, y, HALF - 1, rib); }
    }
    private static void disc(Build b, double r, String... p) { for (int x = -22; x <= 22; x++) for (int z = -22; z <= 22; z++) if (Math.abs(Math.hypot(x, z) - r) < 0.6) b.set(x, 0, z, b.pick(x, 0, z, p)); }

    private static void crypt(Build b) {
        shell(b, new String[]{"deepslate"}, new String[]{"deepslate_tiles", "deepslate_tiles", "cracked_deepslate_tiles", "deepslate_bricks"}, new String[]{"deepslate_bricks", "deepslate_bricks", "cracked_deepslate_bricks", "cobbled_deepslate"}, new String[]{"deepslate_bricks", "deepslate_tiles"});
        ribs(b, "polished_deepslate", 8);
        disc(b, 7, "chiseled_deepslate"); disc(b, 20, "polished_deepslate");
        for (int[] p : PILLARS) pillar(b, p[0], p[1], ROOF - 1, "polished_deepslate", "chiseled_deepslate", "deepslate_bricks");
        // Stone coffins along both sides.
        for (int z = -14; z <= 14; z += 7) for (int x : new int[]{-21, 21}) if (!free(x, z)) {
            b.box(x - 1, 1, z - 1, x, 1, z + 1, "chiseled_tuff_bricks");
            b.box(x - 1, 2, z - 1, x, 2, z + 1, Build.slab("deepslate_tile_slab", "bottom"));
        }
        for (int x = -3; x <= 3; x += 6) { b.box(x, 1, -22, x, 3, -22, "polished_deepslate"); b.set(x, 4, -22, "soul_lantern[hanging=false,waterlogged=false]"); }
        lamps(b, "verdant_froglight[axis=y]", 9);
    }

    private static void cave(Build b) {
        String[] rock = {"stone", "stone", "andesite", "tuff", "cobblestone"};
        shell(b, rock, new String[]{"stone", "andesite", "tuff", "gravel", "stone"}, rock, rock);
        for (int x = -23; x <= 23; x++) for (int z = -23; z <= 23; z++) {
            double r = Math.hypot(x, z), edge = 21 + b.noise(x / 5.0, z / 5.0, 1) * 4;
            int roof = 12 + (int) (b.noise(x / 6.0, z / 6.0, 2) * 6);
            boolean wall = r > edge && !free(x, z);
            for (int y = 1; y < ROOF; y++) if (wall || y >= roof) b.set(x, y, z, b.pick(x, y, z, rock));
            if (!wall && b.noise(x / 4.0, z / 4.0, 3) > 0.66) b.set(x, 0, z, "moss_block");
        }
        for (int[] p : PILLARS) { int h = 3 + (int) (b.rnd(p[0], 1, p[1]) * 4); for (int y = 1; y <= h; y++) { int w = y < h / 2 + 1 ? 1 : 0; for (int dx = -w; dx <= w; dx++) for (int dz = -w; dz <= w; dz++) if (Math.abs(dx) + Math.abs(dz) < 2) b.set(p[0] + dx, y, p[1] + dz, b.pick(p[0] + dx, y, p[1] + dz, rock)); } }
        for (int[] p : PILLARS) b.set(p[0], 0, p[1] + 2, "ochre_froglight[axis=y]");
        for (int x = -16; x <= 16; x += 8) for (int z = -16; z <= 16; z += 8) { int y = ROOF; while (y > 3 && !b.air(x, y - 1, z)) y--; if (y > 8) b.set(x, y, z, "ochre_froglight[axis=y]"); }
    }

    private static void desert(Build b) {
        shell(b, new String[]{"sandstone"}, new String[]{"smooth_sandstone", "sand", "sand", "cut_sandstone", "sandstone"}, new String[]{"sandstone", "cut_sandstone", "smooth_sandstone"}, new String[]{"smooth_sandstone", "sandstone"});
        ribs(b, "chiseled_sandstone", 6);
        disc(b, 8, "orange_terracotta", "cut_sandstone"); disc(b, 9, "blue_terracotta", "cut_sandstone");
        for (int i = 0; i < PILLARS.length; i++) { int[] p = PILLARS[i]; pillar(b, p[0], p[1], i % 3 == 1 ? 6 : ROOF - 1, "cut_sandstone", "sandstone_wall", "chiseled_sandstone"); if (i % 3 != 1) b.box(p[0], 2, p[1], p[0], ROOF - 2, p[1], "cut_sandstone"); else b.box(p[0], 2, p[1], p[0], 5, p[1], "cut_sandstone"); }
        // Steps of a buried pyramid in the north.
        for (int k = 0; k < 4; k++) b.box(-9 + 2 * k, 1 + k, -23, 9 - 2 * k, 1 + k, -20 - k, "smooth_sandstone");
        b.set(0, 5, -23, "gold_block");
        for (int x : new int[]{-21, 21}) for (int z : new int[]{-12, 4, 18}) if (!free(x, z)) { b.set(x, 1, z, "sandstone"); b.set(x, 2, z, Build.LANTERN); }
        lamps(b, "glowstone", 9);
    }

    private static void nether(Build b) {
        shell(b, new String[]{"blackstone"}, new String[]{"netherrack", "netherrack", "crimson_nylium", "blackstone", "nether_bricks"}, new String[]{"blackstone", "polished_blackstone_bricks", "cracked_polished_blackstone_bricks", "nether_bricks"}, new String[]{"blackstone", "netherrack"});
        ribs(b, Build.log("polished_basalt", "y"), 6);
        disc(b, 7, "polished_blackstone_bricks", "gilded_blackstone", "polished_blackstone_bricks");
        for (int i = 0; i < PILLARS.length; i++) {
            int[] p = PILLARS[i];
            if (i % 2 == 0) { pillar(b, p[0], p[1], ROOF - 1, "polished_blackstone", Build.log("basalt", "y"), "polished_blackstone_bricks"); continue; }
            for (int y = 1; y <= 7; y++) b.set(p[0], y, p[1], Build.log("crimson_stem", "y"));
            for (int y = 6; y <= 9; y++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (Math.abs(dx) + Math.abs(dz) + Math.abs(y - 8) <= 3 && b.air(p[0] + dx, y, p[1] + dz)) b.set(p[0] + dx, y, p[1] + dz, b.rnd(dx, y, dz) > 0.85 ? "shroomlight" : "nether_wart_block");
        }
        b.box(-5, 1, -23, 5, 4, -22, "chiseled_polished_blackstone"); b.box(-3, 1, -22, 3, 3, -22, "red_nether_bricks");
        lamps(b, "shroomlight", 9);
    }

    private static void water(Build b) {
        String[] brick = {"prismarine_bricks", "prismarine_bricks", "stone_bricks", "mossy_stone_bricks"};
        shell(b, new String[]{"stone_bricks"}, brick, brick, new String[]{"prismarine_bricks", "stone_bricks"});
        b.box(-HALF + 1, 1, -HALF + 1, HALF - 1, 6, HALF - 1, Build.WATER);
        // Dry landing in the south with steps of the same height as the water.
        for (int x = -7; x <= 7; x++) for (int z = 16; z <= 23; z++) for (int y = 1; y <= 6; y++) b.set(x, y, z, b.pick(x, y, z, brick));
        for (int x = -23; x <= 23; x++) for (int z = -23; z <= 23; z++) if (Math.max(Math.abs(x), Math.abs(z)) >= 22) b.set(x, 6, z, b.pick(x, 6, z, brick));
        for (int[] p : PILLARS) { if (Math.abs(p[0]) == 12) continue; for (int y = 1; y < ROOF; y++) for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) b.set(p[0] + dx, y, p[1] + dz, y % 5 == 4 ? "sea_lantern" : b.pick(p[0] + dx, y, p[1] + dz, brick)); }
        for (int x : new int[]{-5, 5}) { b.box(x, 7, 22, x, 8, 22, "prismarine_bricks"); b.set(x, 9, 22, Build.LANTERN); }
        for (int x = -16; x <= 16; x += 8) for (int z = -16; z <= 8; z += 8) b.set(x, 0, z, "sea_lantern");
        // Broken walls of the sunken ruin.
        for (int k = -4; k <= 4; k++) { int h = 1 + (int) (b.rnd(k, 7, 0) * 4); b.box(k, 1, -20, k, h, -20, "mossy_stone_bricks"); b.box(-20, 1, 15 + k / 2, -20, h, 15 + k / 2, "stone_bricks"); b.box(20, 1, 15 + k / 2, 20, h, 15 + k / 2, "stone_bricks"); }
        lamps(b, "sea_lantern", 9);
    }

    private static void end(Build b) {
        shell(b, new String[]{"end_stone"}, new String[]{"end_stone", "end_stone", "end_stone", "end_stone_bricks"}, new String[]{"end_stone_bricks", "purpur_block", "end_stone_bricks"}, new String[]{"black_stained_glass", "purple_stained_glass", "black_stained_glass"});
        ribs(b, Build.log("purpur_pillar", "y"), 6);
        disc(b, 7, "purpur_block"); disc(b, 20, "purpur_block", "end_stone_bricks");
        for (int i = 0; i < PILLARS.length; i++) { int[] p = PILLARS[i]; int top = i % 2 == 0 ? ROOF - 1 : 8; pillar(b, p[0], p[1], top, "end_stone_bricks", i % 2 == 0 ? Build.log("purpur_pillar", "y") : "obsidian", i % 2 == 0 ? "purpur_block" : "crying_obsidian"); if (top == 8) b.set(p[0], 9, p[1], "end_rod[facing=up]"); }
        lamps(b, "pearlescent_froglight[axis=y]", 6);
    }

    private static void farm(Build b) {
        shell(b, new String[]{"dirt"}, new String[]{Build.GRASS, Build.GRASS, Build.GRASS, Build.GRASS, "coarse_dirt"}, new String[]{"spruce_planks", "spruce_planks", "stripped_spruce_log[axis=y]"}, new String[]{"glass"});
        for (int x = -HALF; x <= HALF; x++) for (int z = -HALF; z <= HALF; z++) if (Math.max(Math.abs(x), Math.abs(z)) == HALF) for (int y = 1; y <= 2; y++) b.set(x, y, z, b.pick(x, y, z, "cobblestone", "mossy_cobblestone", "stone_bricks"));
        ribs(b, Build.log("dark_oak_log", "y"), 8);
        for (int z = -20; z <= 21; z++) for (int x = -1; x <= 1; x++) b.set(x, 0, z, b.pick(x, 0, z, "dirt_path", "coarse_dirt", "gravel"));
        for (int x = -18; x <= 18; x++) for (int z = -1; z <= 1; z++) b.set(x, 0, z, b.pick(x, 0, z, "dirt_path", "coarse_dirt"));
        for (int i = 0; i < PILLARS.length; i++) {
            int[] p = PILLARS[i];
            if (i % 2 == 0) { b.box(p[0] - 1, 1, p[1], p[0] + 1, 1, p[1] + 1, Build.log("hay_block", "x")); b.set(p[0], 2, p[1], Build.log("hay_block", "z")); }
            else { b.box(p[0], 1, p[1], p[0], 3, p[1], "dark_oak_fence"); b.set(p[0], 4, p[1], Build.LANTERN); }
        }
        // Barn front in the north.
        b.box(-8, 1, -23, 8, 7, -22, "red_terracotta"); b.box(-3, 1, -22, 3, 5, -22, "dark_oak_planks"); b.box(-2, 1, -22, 2, 4, -22, "stripped_dark_oak_log[axis=y]");
        for (int k = 0; k <= 8; k++) b.box(-8 + k, 8 + k / 2, -23, 8 - k, 8 + k / 2, -22, k % 2 == 0 ? "dark_oak_planks" : "red_terracotta");
        for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) if (b.air(x, 1, z) && b.s.type(x, 0, z).equals("grass_block") && b.rnd(x, 5, z) > 0.86) b.set(x, 1, z, b.pick(x, 6, z, "short_grass", "short_grass", "dandelion", "poppy"));
        lamps(b, "glowstone", 9);
    }

    private static void lab(Build b) {
        shell(b, new String[]{"gray_concrete"}, new String[]{"white_concrete", "white_concrete", "light_gray_concrete"}, new String[]{"white_concrete", "light_gray_concrete", "white_concrete"}, new String[]{"light_gray_concrete"});
        for (int x = -23; x <= 23; x++) for (int z = -23; z <= 23; z++) if (Math.floorMod(x, 6) == 0 || Math.floorMod(z, 6) == 0) b.set(x, 0, z, "gray_concrete");
        ribs(b, "iron_block", 6);
        for (int y : new int[]{3, 11}) b.walls(-HALF, y, -HALF, HALF, y, HALF, "cyan_concrete");
        disc(b, 7, "cyan_concrete");
        for (int i = 0; i < PILLARS.length; i++) {
            int[] p = PILLARS[i];
            b.box(p[0] - 1, 1, p[1] - 1, p[0] + 1, 1, p[1] + 1, "iron_block");
            b.box(p[0] - 1, 2, p[1] - 1, p[0] + 1, 5, p[1] + 1, i % 2 == 0 ? "cyan_stained_glass" : "lime_stained_glass");
            b.box(p[0], 2, p[1], p[0], 5, p[1], i % 2 == 0 ? "sea_lantern" : "verdant_froglight[axis=y]");
            b.box(p[0] - 1, 6, p[1] - 1, p[0] + 1, 6, p[1] + 1, "iron_block");
        }
        b.box(-6, 1, -23, 6, 1, -22, "smooth_quartz"); for (int x = -6; x <= 6; x += 3) b.set(x, 2, -22, "brewing_stand[has_bottle_0=true,has_bottle_1=false,has_bottle_2=true]");
        lamps(b, "sea_lantern", 6);
    }
}
