package net.omnessempire.skyblock.generator;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.omnessempire.skyblock.schem.Schematic;
import net.omnessempire.skyblock.schem.SpongeV3;

/** Orthographic renderer for re-read templates: top, angled and (for islands and gardens) from below. */
public final class RenderMain {
    public static void main(String[] a) throws Exception {
        Path root = Path.of(a[0]), out = Path.of(a[1]);
        List<Path> files;
        try (Stream<Path> w = Files.walk(root)) { files = w.filter(p -> p.toString().endsWith(".schem")).sorted().toList(); }
        files.parallelStream().forEach(p -> {
            try { render(root.relativize(p).toString().replace(".schem", "").replace("schematics/", ""), p, out); }
            catch (Exception e) { throw new IllegalStateException(p.toString(), e); }
        });
        System.out.println("Rendered " + files.size() + " schematics to " + out);
    }

    private static void render(String name, Path p, Path out) throws Exception {
        Schematic s;
        try (InputStream in = Files.newInputStream(p)) { s = SpongeV3.read(in); }
        int px = s.width >= 300 ? 4 : s.width >= 100 ? 10 : 24;
        save(out, name + "-top", top(s, px));
        save(out, name + "-angle", angle(s, s.offX, s.offZ, s.maxX(), s.maxZ(), s.width >= 300 ? 3 : s.width >= 100 ? 6 : 20, false));
        if (name.startsWith("islands") || s.width >= 300) save(out, name + "-below", angle(s, s.offX, s.offZ, s.maxX(), s.maxZ(), s.width >= 300 ? 3 : 20, true));
        if (name.startsWith("farms/")) {
            String id = name.substring(6);
            save(out, name + "-young-detail", angle(s, 0, 76, 23, 99, 24, false));
            Schematic ripe = Garden.farm(id, true);
            save(out, name + "-ripe-detail", angle(ripe, 0, 76, 23, 99, 24, false));
        }
        if (name.contains("garden/base") || name.contains("previews")) save(out, name + "-hub", angle(s, -30, -20, 29, 36, 14, false));
    }

    private static void save(Path out, String name, BufferedImage i) throws Exception {
        Path f = out.resolve(name + ".png");
        Files.createDirectories(f.getParent());
        ImageIO.write(i, "png", f.toFile());
    }

    private static BufferedImage top(Schematic s, int px) {
        BufferedImage img = new BufferedImage(s.width * px, s.length * px, BufferedImage.TYPE_INT_RGB);
        for (int z = 0; z < s.length; z++) for (int x = 0; x < s.width; x++) {
            int rgb = 0x10141c, y = s.maxY();
            for (; y >= s.offY; y--) {
                String st = s.get(x + s.offX, y, z + s.offZ);
                if (Schematic.isAir(st)) continue;
                double f = 0.72 + 0.28 * (y - s.offY) / Math.max(1, s.height - 1);
                rgb = shade(color(st), f * jitter(x, y, z));
                break;
            }
            for (int j = 0; j < px; j++) for (int i = 0; i < px; i++) img.setRGB(x * px + i, z * px + j, i == 0 || j == 0 ? shade(rgb, 0.93) : rgb);
        }
        return img;
    }

    /** Boxes of one block in sixteenths: x0 y0 z0 x1 y1 z1. */
    private static double[][] shape(String st) {
        String t = Schematic.typeOf(st);
        if (t.endsWith("_slab")) return st.contains("type=top") ? box(0, 8, 0, 16, 16, 16) : box(0, 0, 0, 16, 8, 16);
        if (t.endsWith("_stairs")) {
            double[] low = {0, 0, 0, 16, 8, 16};
            double[] hi = st.contains("facing=south") ? new double[]{0, 8, 8, 16, 16, 16} : st.contains("facing=north") ? new double[]{0, 8, 0, 16, 16, 8}
                    : st.contains("facing=east") ? new double[]{8, 8, 0, 16, 16, 16} : new double[]{0, 8, 0, 8, 16, 16};
            return new double[][]{low, hi};
        }
        if (t.equals("farmland") || t.equals("dirt_path")) return box(0, 0, 0, 16, 15, 16);
        if (t.equals("water")) return box(0, 0, 0, 16, 14, 16);
        if (t.endsWith("_carpet")) return box(0, 0, 0, 16, 1, 16);
        if (t.equals("snow")) return box(0, 0, 0, 16, 2 * (st.charAt(st.indexOf("layers=") + 7) - '0'), 16);
        if (t.endsWith("lantern") && !t.startsWith("sea")) return st.contains("hanging=true") ? box(5, 2, 5, 11, 10, 11) : box(5, 0, 5, 11, 8, 11);
        if (t.endsWith("_fence") || t.endsWith("_pane") || t.endsWith("_bars") || t.endsWith("_wall") && !t.contains("banner")) {
            boolean wall = t.endsWith("_wall");
            double r = wall ? 4 : t.endsWith("_fence") ? 2 : 1, h = wall ? 14 : 14;
            java.util.ArrayList<double[]> l = new java.util.ArrayList<>();
            l.add(new double[]{8 - r, 0, 8 - r, 8 + r, 16, 8 + r});
            double q = wall ? 3 : 1;
            for (String d : List.of("north", "south", "east", "west")) if (st.contains(d + "=true") || st.contains(d + "=low")) l.add(switch (d) {
                case "north" -> new double[]{8 - q, wall ? 0 : 5, 0, 8 + q, h, 8}; case "south" -> new double[]{8 - q, wall ? 0 : 5, 8, 8 + q, h, 16};
                case "east" -> new double[]{8, wall ? 0 : 5, 8 - q, 16, h, 8 + q}; default -> new double[]{0, wall ? 0 : 5, 8 - q, 8, h, 8 + q}; });
            return l.toArray(double[][]::new);
        }
        if (t.endsWith("_wall_banner")) return st.contains("north") ? box(1, -12, 14, 15, 14, 16) : box(1, -12, 0, 15, 14, 2);
        if (t.endsWith("_banner")) return new double[][]{{7, 0, 7, 9, 16, 9}, {1, 4, 9, 15, 30, 10}};
        if (t.endsWith("_sign")) return new double[][]{{7, 0, 7, 9, 9, 9}, {1, 9, 7, 15, 16, 9}};
        if (t.endsWith("_door")) return st.contains("facing=north") ? box(0, 0, 13, 16, 16, 16) : box(0, 0, 0, 16, 16, 3);
        if (t.endsWith("_bed")) return box(0, 3, 0, 16, 9, 16);
        if (t.equals("chest")) return box(1, 0, 1, 15, 14, 15);
        if (t.equals("cactus")) return box(1, 0, 1, 15, 16, 15);
        if (t.equals("chorus_plant")) return box(4, 0, 4, 12, 16, 12);
        if (t.equals("chorus_flower")) return box(2, 0, 2, 14, 14, 14);
        if (t.equals("bamboo") || t.equals("end_rod") || t.endsWith("chain")) return st.contains("leaves=large") ? new double[][]{{7, 0, 7, 9, 16, 9}, {2, 9, 7, 14, 12, 9}, {7, 5, 2, 9, 8, 14}} : box(7, 0, 7, 9, 16, 9);
        if (t.equals("cocoa")) { double r = st.contains("age=2") ? 4 : st.contains("age=1") ? 3 : 2; return st.contains("east") ? box(14 - 2 * r, 5, 8 - r, 15, 12, 8 + r) : st.contains("west") ? box(1, 5, 8 - r, 1 + 2 * r, 12, 8 + r)
                : st.contains("south") ? box(8 - r, 5, 14 - 2 * r, 8 + r, 12, 15) : box(8 - r, 5, 1, 8 + r, 12, 1 + 2 * r); }
        if (t.equals("sea_pickle")) { int n = st.charAt(st.indexOf("pickles=") + 8) - '0'; double[][] all = {{6, 0, 6, 10, 6, 10}, {1, 0, 1, 5, 5, 5}, {11, 0, 2, 15, 7, 6}, {3, 0, 11, 7, 6, 15}}; return Arrays.copyOf(all, n); }
        if (t.startsWith("potted_")) return new double[][]{{5, 0, 5, 11, 6, 11}, {6, 6, 6, 10, 14, 10}};
        if (PLANT.matcher(t).matches()) {
            double h = 14;
            int i = st.indexOf("age=");
            if (i > 0 && !t.startsWith("sugar") && !t.contains("vines") && !t.startsWith("kelp")) {
                int age = st.charAt(i + 4) - '0', max = t.matches("beetroots|nether_wart|sweet_berry_bush") ? 3 : t.equals("pitcher_crop") ? 4 : t.equals("torchflower_crop") ? 3 : 7;
                h = 3 + 11.0 * age / max;
            }
            if (t.endsWith("_mushroom") || t.equals("short_grass")) h = 7;
            return new double[][]{{2, 0, 7, 14, h, 9}, {7, 0, 2, 9, h, 14}};
        }
        return box(0, 0, 0, 16, 16, 16);
    }

    private static final java.util.regex.Pattern PLANT = java.util.regex.Pattern.compile("(?!attached).*(wheat|potatoes|carrots|beetroots|_crop|melon_stem|pumpkin_stem|sugar_cane|nether_wart|_mushroom|berry_bush|kelp|kelp_plant|vines|vines_plant|poppy|cornflower|allium|dandelion|short_grass|tulip|daisy|bluet|dead_bush|torchflower|sunflower|crimson_roots|crimson_fungus|torch|cluster|dripstone)");

    /** Golden rhombus on banners, drawn as thin boxes in front of the cloth. */
    private static double[][] emblem(String st) {
        String t = Schematic.typeOf(st);
        if (!t.endsWith("banner")) return new double[0][];
        boolean wall = t.endsWith("_wall_banner");
        double z0 = wall ? (st.contains("north") ? 13.5 : 2) : 10, y0 = wall ? -10 : 6;
        double[][] l = new double[5][];
        for (int i = 0; i < 5; i++) { double w = 5 - 2 * Math.abs(i - 2); l[i] = new double[]{8 - w, y0 + i * 4, z0, 8 + w, y0 + i * 4 + 4, z0 + 0.5}; }
        return l;
    }

    private static double[][] box(double... b) { return new double[][]{b}; }

    /** View from the south east corner, 30 degrees down, or mirrored from below. Uses a depth buffer. */
    private static BufferedImage angle(Schematic s, int x0, int z0, int x1, int z1, int scale, boolean below) {
        double ca = Math.cos(Math.toRadians(35)), sa = Math.sin(Math.toRadians(35)), tilt = Math.toRadians(below ? -28 : 36), st = Math.sin(tilt), ct = Math.cos(tilt);
        int yLow = s.offY, yHigh = s.maxY();
        double[] bb = {1e9, 1e9, -1e9, -1e9};
        for (int c = 0; c < 8; c++) {
            double[] p = project((c & 1) == 0 ? x0 : x1 + 1, (c & 2) == 0 ? yLow : yHigh + 1, (c & 4) == 0 ? z0 : z1 + 1, ca, sa, st, ct);
            bb[0] = Math.min(bb[0], p[0]); bb[1] = Math.min(bb[1], p[1]); bb[2] = Math.max(bb[2], p[0]); bb[3] = Math.max(bb[3], p[1]);
        }
        int w = (int) ((bb[2] - bb[0]) * scale) + 20, h = (int) ((bb[3] - bb[1]) * scale) + 20;
        int[] rgb = new int[w * h];
        float[] depth = new float[w * h];
        Arrays.fill(depth, Float.NEGATIVE_INFINITY);
        for (int j = 0; j < h; j++) Arrays.fill(rgb, j * w, (j + 1) * w, lerp(0x9fc4e8, 0xe4eef6, (double) j / h));
        for (int y = yLow; y <= yHigh; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
            String b = s.get(x, y, z);
            if (Schematic.isAir(b)) continue;
            if (hidden(s, x + 1, y, z) && hidden(s, x, y, z + 1) && hidden(s, x, below ? y - 1 : y + 1, z) && x < x1 && z < z1) continue;
            int col = shade(color(b), jitter(x, y, z));
            double[][] parts = shape(b), extra = emblem(b);
            for (int n = 0; n < parts.length + extra.length; n++) {
                double[] q = n < parts.length ? parts[n] : extra[n - parts.length];
                if (n == parts.length) col = 0xf3c529;
                double ax = x + q[0] / 16, ay = y + q[1] / 16, az = z + q[2] / 16, bx = x + q[3] / 16, by = y + q[4] / 16, bz = z + q[5] / 16;
                double[][] f = below ? new double[][]{{ax, ay, az, bx, ay, az, bx, ay, bz, ax, ay, bz}} : new double[][]{{ax, by, az, bx, by, az, bx, by, bz, ax, by, bz}};
                quad(rgb, depth, w, h, f[0], shade(topColor(b, col, below), below ? 0.62 : 1.0), bb, scale, ca, sa, st, ct);
                quad(rgb, depth, w, h, new double[]{ax, ay, bz, bx, ay, bz, bx, by, bz, ax, by, bz}, shade(col, 0.84), bb, scale, ca, sa, st, ct);
                quad(rgb, depth, w, h, new double[]{bx, ay, az, bx, ay, bz, bx, by, bz, bx, by, az}, shade(col, 0.68), bb, scale, ca, sa, st, ct);
            }
        }
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        img.setRGB(0, 0, w, h, rgb, 0, w);
        return img;
    }

    private static int topColor(String st, int col, boolean below) {
        String t = Schematic.typeOf(st);
        return !below && t.equals("grass_block") ? shade(0x6fae46, (col & 255) / 90.0 * 0.3 + 0.75) : !below && t.equals("mycelium") ? 0x7d6b77 : !below && t.equals("crimson_nylium") ? 0x9c2b2b : !below && t.equals("podzol") ? 0x7a5a2c : col;
    }

    private static boolean hidden(Schematic s, int x, int y, int z) {
        String b = s.get(x, y, z);
        return !Schematic.isAir(b) && Build.FULL.matcher(Schematic.typeOf(b)).matches();
    }

    private static double[] project(double x, double y, double z, double ca, double sa, double st, double ct) {
        double rx = x * ca - z * sa, rz = x * sa + z * ca;       // camera looks towards -rz
        return new double[]{rx, -(y * ct) + rz * st, rz * ct + y * st};
    }

    private static void quad(int[] rgb, float[] depth, int w, int h, double[] v, int col, double[] bb, int scale, double ca, double sa, double st, double ct) {
        double[][] p = new double[4][];
        for (int i = 0; i < 4; i++) {
            p[i] = project(v[i * 3], v[i * 3 + 1], v[i * 3 + 2], ca, sa, st, ct);
            p[i][0] = (p[i][0] - bb[0]) * scale + 10; p[i][1] = (p[i][1] - bb[1]) * scale + 10;
        }
        tri(rgb, depth, w, h, p[0], p[1], p[2], col);
        tri(rgb, depth, w, h, p[0], p[2], p[3], col);
    }

    private static void tri(int[] rgb, float[] depth, int w, int h, double[] a, double[] b, double[] c, int col) {
        double area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
        if (Math.abs(area) < 1e-9) return;
        int x0 = (int) Math.max(0, Math.floor(Math.min(a[0], Math.min(b[0], c[0])))), x1 = (int) Math.min(w - 1, Math.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
        int y0 = (int) Math.max(0, Math.floor(Math.min(a[1], Math.min(b[1], c[1])))), y1 = (int) Math.min(h - 1, Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            double px = x + 0.5, py = y + 0.5;
            double u = ((b[0] - px) * (c[1] - py) - (b[1] - py) * (c[0] - px)) / area, v = ((c[0] - px) * (a[1] - py) - (c[1] - py) * (a[0] - px)) / area, t = 1 - u - v;
            if (u < -1e-6 || v < -1e-6 || t < -1e-6) continue;
            float d = (float) (u * a[2] + v * b[2] + t * c[2]);
            int i = y * w + x;
            if (d > depth[i]) { depth[i] = d; rgb[i] = col; }
        }
    }

    private static double jitter(int x, int y, int z) { return 0.94 + 0.1 * Build.hash(5, x, y, z); }

    static int shade(int c, double f) {
        int r = (int) Math.min(255, (c >> 16 & 255) * f), g = (int) Math.min(255, (c >> 8 & 255) * f), b = (int) Math.min(255, (c & 255) * f);
        return r << 16 | g << 8 | b;
    }

    private static int lerp(int a, int b, double t) {
        int r = 0;
        for (int sh = 0; sh <= 16; sh += 8) r |= (int) ((a >> sh & 255) * (1 - t) + (b >> sh & 255) * t) << sh;
        return r;
    }

    private static final Map<String, Integer> CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static final String[][] COLORS = {
            {"water", "3f76d8"}, {"grass_block", "8a6844"}, {"short_grass", "6fae46"}, {"farmland", "5a3820"}, {"coarse_dirt", "6f4f33"}, {"dirt", "866043"}, {"podzol", "6b4a24"}, {"mycelium", "6d5a50"},
            {"waxed_oxidized", "4fa889"}, {"red_sandstone", "b5621f"}, {"sandstone", "dccb94"}, {"soul_sand", "4d3a2e"}, {"sand", "dfd3a2"}, {"clay", "a0a6b3"},
            {"brown_terracotta", "4d3323"}, {"light_blue_terracotta", "716d8a"}, {"purple_concrete", "641f9c"}, {"warped_roots", "148a7c"}, {"lightning_rod", "c46e52"}, {"white_terracotta", "d1b2a1"}, {"orange_terracotta", "a15325"}, {"yellow_terracotta", "ba8523"}, {"terracotta", "985e43"},
            {"mossy_cobblestone", "6e7a5a"}, {"mossy_stone_bricks", "72795f"}, {"cobbled_deepslate", "4c4c50"}, {"deepslate_coal", "38383a"}, {"polished_deepslate", "48484a"}, {"deepslate", "535356"}, {"tuff", "6c6d64"},
            {"polished_andesite", "848685"}, {"andesite", "888888"}, {"diorite", "c0c0c2"}, {"polished_blackstone", "353039"}, {"gilded_blackstone", "4a3524"}, {"blackstone", "2b2329"}, {"end_stone", "dbde9e"},
            {"prismarine", "63ab9e"}, {"stone", "7f7f7f"}, {"basalt", "4a494e"}, {"bedrock", "2a2a2a"}, {"netherrack", "6f3535"}, {"crimson_nylium", "7a2a2a"}, {"crimson_stem", "6d2a44"}, {"crimson_roots", "a5202f"}, {"crimson_fungus", "b8222c"}, {"crimson", "7a3a53"},
            {"nether_wart_block", "7e0a0a"}, {"nether_wart", "8f1a1e"}, {"nether_brick", "2f171b"}, {"weeping_vines", "9c1717"}, {"cave_vines", "5a7a2a"}, {"shroomlight", "f2a04c"}, {"sea_lantern", "dbeae4"}, {"lantern", "f4b459"}, {"glass", "a9c9e8"},
            {"flowering_azalea_leaves", "a57fa0"}, {"azalea_leaves", "6d8a38"}, {"spruce_leaves", "3f6340"}, {"jungle_leaves", "459a26"}, {"cherry_leaves", "eab4cf"}, {"leaves", "4f8f33"},
            {"stripped_oak", "b89355"}, {"dark_oak_log", "3d2b17"}, {"dark_oak", "4a3118"}, {"spruce_log", "3c2712"}, {"spruce", "745531"}, {"jungle_log", "574419"}, {"jungle", "a5774f"}, {"cherry", "4a2f39"}, {"oak_log", "6d5533"}, {"oak", "a88754"},
            {"blue_ice", "74a8fc"}, {"ice", "9dbdf5"}, {"snow", "f4fafa"}, {"amethyst", "9a6fd0"}, {"dripstone", "85695a"}, {"calcite", "dfe0dc"},
            {"purple", "7b2fa8"}, {"light_blue", "6fb6da"}, {"lime", "78b81f"}, {"orange", "ea7a18"}, {"yellow", "f3c529"}, {"red_wool", "a42a24"}, {"red_mushroom", "d82a28"}, {"brown_mushroom", "99745a"}, {"white", "e6e9ea"},
            {"smooth_quartz", "ece6df"}, {"quartz", "ece6df"}, {"gold_block", "f5d23c"}, {"hay_block", "bf9a1c"}, {"bricks", "96614f"}, {"brick", "96614f"}, {"purpur", "a97da9"}, {"moss_block", "5a6e2e"},
            {"wheat", "d8bb52"}, {"potatoes", "7fa83c"}, {"carrots", "e98b24"}, {"beetroots", "a13a34"}, {"pitcher_crop", "5c8fb5"}, {"torchflower", "f08a2a"}, {"attached_", "8a9a3a"}, {"_stem", "7fa03a"}, {"melon", "6f9222"}, {"pumpkin", "cc7a1c"},
            {"sugar_cane", "94c065"}, {"cactus", "5a8029"}, {"bamboo", "6c9a2a"}, {"cocoa[age=2", "b5662a"}, {"cocoa", "8c8a3a"}, {"sweet_berry_bush[age=3", "b03a3a"}, {"sweet_berry_bush", "3f6a42"}, {"kelp", "57932f"}, {"chorus_flower", "a884a8"}, {"chorus", "664466"},
            {"sea_pickle", "6b7a2c"}, {"brain_coral", "cf5b9f"}, {"tube_coral", "3157cf"}, {"fire_coral", "a3232e"}, {"horn_coral", "d8c842"}, {"bubble_coral", "a51aa2"},
            {"poppy", "d2302a"}, {"dandelion", "f4d92c"}, {"cornflower", "4668d8"}, {"daisy", "e8e8e0"}, {"allium", "b06fd6"}, {"red_tulip", "d0402a"}, {"pink_tulip", "e4a8c8"}, {"tulip", "e07a3a"}, {"bluet", "e4ebe0"}, {"sunflower", "f2ca2c"}, {"dead_bush", "8a6430"},
            {"torch", "f7c55a"}, {"chest", "a2772f"}, {"barrel", "82623a"}, {"composter", "70482a"}, {"bookshelf", "a0824f"}, {"crafting_table", "8a6038"}, {"lectern", "ab8850"}, {"loom", "8f7657"}, {"furnace", "6e6e6e"}, {"campfire", "5a4428"}, {"iron", "9a9aa0"}, {"end_rod", "f0e8e0"}, {"potted", "7c4536"}, {"gravel", "837f7e"}, {"_bed", "c04040"}};

    static int color(String st) {
        return CACHE.computeIfAbsent(st, k -> {
            String n = k.substring(k.indexOf(':') + 1);
            if (k.contains("berries=true")) return 0xf0a02c;
            String type = Schematic.typeOf(k);
            for (String[] c : COLORS) if ((c[0].indexOf('[') > 0 ? n : type).contains(c[0])) return Integer.parseInt(c[1], 16);
            return 0xff00ff;
        });
    }
}
