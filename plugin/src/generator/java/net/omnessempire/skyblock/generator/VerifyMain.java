package net.omnessempire.skyblock.generator;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.omnessempire.skyblock.rules.FarmLayout;
import net.omnessempire.skyblock.schem.Schematic;
import net.omnessempire.skyblock.schem.SpongeV3;
import org.yaml.snakeyaml.Yaml;

/** Reads every exported file back and fails the build on any structural or agronomic mistake. */
public final class VerifyMain {
    private static final Map<String, Map<String, Set<String>>> STATES = new HashMap<>();
    private static final Set<String> FORBIDDEN = Set.of("command_block", "chain_command_block", "repeating_command_block", "structure_block",
            "jigsaw", "barrier", "nether_portal", "end_portal", "spawner", "lava", "fire", "tnt");
    /** Default arrival height of islands, see worlds.island-spawn-y. */
    private static final int SPAWN_Y = 20;
    private final List<String> errors = new ArrayList<>();
    private final StringBuilder report = new StringBuilder("# Provjera predložaka\n\nSvi redci dolaze iz ponovno učitanih .schem datoteka.\n\n"
            + "| Datoteka | Veličina | Blokova | Stanja | Oranica / navodnjeno | Biljaka | Status |\n|---|---|---:|---:|---:|---:|---|\n");

    @SuppressWarnings("unchecked")
    public static void main(String[] a) throws Exception {
        loadStates();
        Path root = Path.of(a[1]);
        VerifyMain v = new VerifyMain();
        Map<String, Object> manifest;
        try (InputStream in = Files.newInputStream(root.resolve("schematics/manifest.json"))) { manifest = (Map<String, Object>) new Yaml().load(in); }
        List<Map<String, Object>> list = (List<Map<String, Object>>) manifest.get("templates");
        if (list.size() != 40) v.errors.add("Expected 40 files, found " + list.size());
        for (Map<String, Object> m : list) {
            Path p = root.resolve((String) m.get("path"));
            if (!GenerateMain.sha(p).equals(m.get("sha256"))) v.errors.add(p + ": checksum differs from the manifest");
            Schematic s;
            try (InputStream in = Files.newInputStream(p)) { s = SpongeV3.read(in); }
            v.check((String) m.get("path"), (String) m.get("kind"), (String) m.get("id"), s, m);
        }
        Path rep = Path.of(a[2]);
        Files.createDirectories(rep.getParent());
        if (!v.errors.isEmpty()) v.report.append("\n## Pogreške\n\n- ").append(String.join("\n- ", v.errors)).append('\n');
        Files.writeString(rep, v.report);
        if (!v.errors.isEmpty()) {
            v.errors.stream().limit(40).forEach(System.err::println);
            throw new IllegalStateException(v.errors.size() + " template errors");
        }
        System.out.println("Verified " + list.size() + " schematics");
    }

    static void loadStates() throws Exception {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(VerifyMain.class.getResourceAsStream("/blockstates-1.21.11.tsv")))) {
            for (String l; (l = r.readLine()) != null; ) {
                String[] p = l.split("\t", -1);
                Map<String, Set<String>> props = new HashMap<>();
                if (!p[1].isEmpty()) for (String e : p[1].split(";")) { String[] q = e.split("=", -1); props.put(q[0], Set.of(q[1].split("\\|"))); }
                STATES.put(p[0], props);
            }
        }
    }

    static String stateError(String st) {
        var props = STATES.get(Schematic.typeOf(st));
        if (props == null) return "unknown block " + st;
        int i = st.indexOf('[');
        if (i >= 0) for (String e : st.substring(i + 1, st.length() - 1).split(",")) {
            String[] q = e.split("=", -1);
            if (!props.containsKey(q[0]) || !props.get(q[0]).contains(q[1])) return "invalid state " + st;
        }
        return null;
    }

    private void check(String path, String kind, String id, Schematic s, Map<String, Object> m) {
        int before = errors.size();
        if (s.dataVersion != Schematic.DATA_VERSION) err(path, "wrong DataVersion " + s.dataVersion);
        if (!List.of(s.width, s.height, s.length).equals(m.get("size"))) err(path, "size differs from manifest");
        if (s.solidCount() != (int) m.get("blocks")) err(path, "block count differs");
        // Also unused palette entries count, so no file can ever mention bedrock.
        for (String st : s.palette) if (Schematic.typeOf(st).equals("bedrock")) err(path, "bedrock in the palette");
        boolean[] used = new boolean[s.palette.size()];
        for (short b : s.blocks) used[b] = true;
        int states = 0;
        for (int i = 0; i < used.length; i++) if (used[i]) {
            states++;
            String e = stateError(s.palette.get(i));
            if (e != null) err(path, e);
            if (FORBIDDEN.contains(Schematic.typeOf(s.palette.get(i)))) err(path, "forbidden " + s.palette.get(i));
        }
        physics(path, kind, s);
        int[] water = {0, 0};
        int plants = 0;
        switch (kind) {
            case "island" -> island(path, id, s, m);
            case "farm" -> {
                water = hydration(path, s, 0, 0, 99, 99);
                plants = FarmLayout.of(id).roots().size();
                if (s.width != 100 || s.length != 100 || s.offX != 0 || s.offY != 0 || s.offZ != 0) err(path, "farm is not 100 x 100 at the origin");
                farmCycle(path, id);
            }
            case "garden", "preview" -> {
                if (s.width != 320 || s.length != 320) err(path, "garden is not 320 x 320");
                for (int x = -160; x <= 159; x++) for (int z = -160; z <= 159; z++) {
                    if (kind.equals("garden") && Schematic.isAir(s.get(x, 0, z))) err(path, "hole at " + x + "," + z);
                    if (Schematic.isAir(s.get(x, -1, z))) err(path, "open sealing layer at " + x + "," + z);
                }
                if (kind.equals("garden")) for (int y = 1; y <= s.maxY(); y++) for (int x = -9; x <= 9; x++) for (int z = -8; z <= 8; z++)
                    if (!Schematic.isAir(s.get(x, y, z))) err(path, "cottage zone is not empty at " + x + "," + y + "," + z);
                if (kind.equals("preview")) for (String plot : net.omnessempire.skyblock.rules.GardenGrid.farms()) {
                    int x0 = net.omnessempire.skyblock.rules.GardenGrid.minX(plot), z0 = net.omnessempire.skyblock.rules.GardenGrid.minZ(plot);
                    int[] w = hydration(path + " " + plot, s, x0, z0, x0 + 99, z0 + 99);
                    water[0] += w[0]; water[1] += w[1];
                }
                Set<Long> reach = walk(s, 0, 1, 14);
                for (String plot : net.omnessempire.skyblock.rules.GardenGrid.farms()) {
                    double[] e = net.omnessempire.skyblock.rules.GardenGrid.entrance(plot);
                    if (!reach.contains(key((int) Math.floor(e[0]), 1, (int) Math.floor(e[1])))) err(path, "no walkable way to " + plot);
                }
            }
            case "cottage" -> {
                if (s.offX != -9 || s.offY != 1 || s.offZ != -8 || s.width != 19 || s.height != 17 || s.length != 17) err(path, "wrong cottage volume " + s);
                if (!s.type(0, 1, 5).endsWith("_door")) err(path, "door is missing");
                Set<Long> reach = walk(s, 0, 1, 8);
                if (!reach.contains(key(0, 1, 0))) err(path, "interior cannot be reached");
            }
            case "arena" -> arena(path, id, s);
            default -> { }
        }
        report.append("| ").append(path).append(" | ").append(s.width).append(" × ").append(s.height).append(" × ").append(s.length).append(" | ")
                .append(s.solidCount()).append(" | ").append(states).append(" | ").append(water[0]).append(" / ").append(water[1]).append(" | ").append(plants)
                .append(" | ").append(errors.size() == before ? "PROŠAO" : "PAO").append(" |\n");
    }

    private void err(String path, String e) { errors.add(path + ": " + e); }

    /** Support of gravity blocks, hanging parts and plants. */
    private void physics(String path, String kind, Schematic s) {
        for (int y = s.offY; y <= s.maxY(); y++) for (int z = s.offZ; z <= s.maxZ(); z++) for (int x = s.offX; x <= s.maxX(); x++) {
            String st = s.get(x, y, z);
            if (Schematic.isAir(st)) continue;
            String t = Schematic.typeOf(st), below = s.type(x, y - 1, z), above = s.type(x, y + 1, z);
            boolean floor = y == s.offY;
            String at = " at " + x + "," + y + "," + z;
            if ((t.equals("sand") || t.equals("gravel") || t.equals("red_sand")) && !floor && !solid(s, x, y - 1, z)) err(path, "unsupported " + t + at);
            if (t.equals("lantern")) {
                boolean hung = st.contains("hanging=true");
                if (hung ? above.equals("air") : !floor && below.equals("air")) err(path, "floating lantern" + at);
            }
            if ((t.endsWith("_carpet") || t.equals("snow") || t.startsWith("potted_") || t.endsWith("_sign") || t.equals("short_grass") || t.equals("sweet_berry_bush")
                    || t.endsWith("_mushroom") || t.equals("nether_wart") || t.endsWith("_door") || t.equals("purple_banner")) && !floor && below.equals("air")) err(path, "unsupported " + t + at);
            if ((t.equals("poppy") || t.equals("cornflower") || t.equals("allium") || t.equals("dandelion") || t.equals("short_grass") || t.endsWith("tulip") && !t.startsWith("potted_") || t.equals("oxeye_daisy") || t.equals("azure_bluet"))
                    && !floor && !Set.of("grass_block", "dirt", "podzol", "moss_block", "coarse_dirt").contains(below)) err(path, t + " on " + below + at);
            if (t.startsWith("weeping_vines") || t.startsWith("cave_vines")) if (y < s.maxY() && above.equals("air")) err(path, "hanging plant without support" + at);
            if (t.equals("water") && !kind.equals("cottage")) for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}}) {
                int nx = x + d[0], ny = y + d[1], nz = z + d[2];
                if (!s.contains(nx, ny, nz)) { if (kind.equals("farm") && y >= 1) err(path, "pool leaves the plot" + at); continue; }
                if (!holdsWater(s.get(nx, ny, nz))) err(path, "water can escape" + at + " into " + s.get(nx, ny, nz));
            }
            if (t.equals("cactus")) for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
                if (solid(s, x + d[0], y, z + d[1])) err(path, "cactus touches a block" + at);
            if (t.equals("sugar_cane") && !below.equals("sugar_cane")) {
                boolean wet = false;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) wet |= s.type(x + d[0], y - 1, z + d[1]).equals("water");
                if (!wet) err(path, "dry sugar cane" + at);
            }
            if (t.equals("farmland") && solid(s, x, y + 1, z)) err(path, "farmland is covered" + at);
        }
    }

    static boolean holdsWater(String st) {
        String t = Schematic.typeOf(st);
        return !Schematic.isAir(st) && (t.equals("water") || t.contains("kelp") || st.contains("waterlogged=true") || Schematic.typeOf(st).matches(
                ".*(planks|bricks|stone|dirt|sand|glass|farmland|grass_block|clay|_block|terracotta|andesite|cobblestone|path|sea_lantern).*") && !t.contains("slab") && !t.contains("stairs") && !t.contains("wall"));
    }

    private static final java.util.regex.Pattern THIN = java.util.regex.Pattern.compile("air|water|.*(carpet|door|sign|banner|poppy|flower|allium|dandelion|short_grass|tulip|daisy|bluet|_bush|torch|vines.*|kelp.*|sugar_cane|crop|wheat|potatoes|carrots|beetroots|stem|_mushroom|nether_wart|roots|fungus|lantern|chain|cluster|dripstone|rod|sea_pickle|cocoa|sapling)");

    static boolean solid(Schematic s, int x, int y, int z) {
        String t = s.type(x, y, z);
        return t.endsWith("crimson_stem") || !t.equals("snow") && !THIN.matcher(t).matches() || t.equals("sea_lantern");
    }

    /** Returns farmland cells and how many have a water source within 4 blocks on the same level inside the same plot. */
    static List<int[]> dry(Schematic s, int x0, int z0, int x1, int z1, int[] count) {
        List<int[]> l = new ArrayList<>();
        for (int y = s.offY; y <= s.maxY(); y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
            if (!s.type(x, y, z).equals("farmland")) continue;
            count[0]++;
            boolean wet = false;
            for (int dx = -4; dx <= 4 && !wet; dx++) for (int dz = -4; dz <= 4 && !wet; dz++)
                if (x + dx >= x0 && x + dx <= x1 && z + dz >= z0 && z + dz <= z1) wet = s.get(x + dx, y, z + dz).equals("minecraft:water[level=0]");
            if (wet) count[1]++; else l.add(new int[]{x, y, z});
        }
        return l;
    }

    private int[] hydration(String path, Schematic s, int x0, int z0, int x1, int z1) {
        int[] c = new int[2];
        for (int[] p : dry(s, x0, z0, x1, z1, c)) err(path, "dry farmland at " + p[0] + "," + p[1] + "," + p[2]);
        return c;
    }

    /** Closed shell, free arrival and fighting places, and a way from the arrival to every place. */
    private void arena(String path, String id, Schematic s) {
        if (s.width != 49 || s.length != 49 || s.offX != -24 || s.offZ != -24) err(path, "arena is not 49 x 49");
        for (int x = -24; x <= 24; x++) for (int z = -24; z <= 24; z++) {
            if (!solid(s, x, 0, z)) err(path, "hole in the floor at " + x + "," + z);
            if (!solid(s, x, Arenas.ROOF, z)) err(path, "hole in the roof at " + x + "," + z);
            if (Math.max(Math.abs(x), Math.abs(z)) == 24) for (int y = 1; y < Arenas.ROOF; y++) if (!solid(s, x, y, z)) err(path, "hole in the wall at " + x + "," + y + "," + z);
        }
        boolean water = id.equals("water");
        for (int[] f : Arenas.FREE) for (int x = f[0] - 2; x <= f[0] + 2; x++) for (int z = f[1] - 2; z <= f[1] + 2; z++) {
            if (water && f[1] == 15) continue;
            for (int y = 1; y <= 4; y++) { String t = s.type(x, y, z); if (water ? !t.equals("water") : solid(s, x, y, z)) err(path, "fighting place is blocked at " + x + "," + y + "," + z + " by " + t); }
        }
        if (water) { for (int x = -2; x <= 2; x++) for (int z = 18; z <= 20; z++) if (!solid(s, x, 6, z) || !s.type(x, 7, z).equals("air") || !s.type(x, 8, z).equals("air")) err(path, "arrival is not free at " + x + "," + z); return; }
        Set<Long> reach = walk(s, 0, 1, 14);
        for (int[] f : Arenas.FREE) if (!reach.contains(key(f[0], 1, f[1]))) err(path, "no way to " + f[0] + "," + f[1]);
    }

    private void island(String path, String id, Schematic s, Map<String, Object> m) {
        int chests = 0, lowest = s.maxY();
        for (int y = s.offY; y <= s.maxY(); y++) for (int z = s.offZ; z <= s.maxZ(); z++) for (int x = s.offX; x <= s.maxX(); x++) {
            String t = s.type(x, y, z);
            if (!t.equals("air")) lowest = Math.min(lowest, y);
            if (t.equals("chest")) chests++;
        }
        if (SPAWN_Y - 1 + lowest <= -64) err(path, "lowest block would leave the world");
        System.out.println(id + ": lowest block Y=" + (SPAWN_Y - 1 + lowest));
        if (chests != 1) err(path, "chest count " + chests);
        for (int x = -1; x <= 1; x++) for (int z = 1; z <= 3; z++) {
            if (!solid(s, x, 0, z)) err(path, "arrival is not solid at " + x + "," + z);
            for (int y = 1; y <= 3; y++) if (!s.type(x, y, z).equals("air")) err(path, "arrival is blocked at " + x + "," + y + "," + z + " by " + s.type(x, y, z));
        }
        for (int x = 3; x <= 7; x++) for (int z = 3; z <= 5; z++) {
            if (!solid(s, x, 0, z)) err(path, "generator pad has a hole at " + x + "," + z);
            if (solid(s, x, 1, z)) err(path, "generator pad is blocked at " + x + "," + z);
            if (s.type(x, 1, z).endsWith("log")) err(path, "wood on the generator pad");
        }
        Set<Long> reach = walk(s, 0, 1, 2);
        int[] c = Islands.chestOf(id);
        boolean near = false;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) near |= reach.contains(key(c[0] + dx, 1, c[2] + dz));
        if (!near) err(path, "chest cannot be reached");
        if (!reach.contains(key(5, 1, 4))) err(path, "generator pad cannot be reached");
        if (id.equals("default")) {
            if (!reach.contains(key(-1, 1, -4))) err(path, "castle hall cannot be reached");
            if (!reach.contains(key(-8, 9, -5))) err(path, "tower platform cannot be reached");
        }
    }

    /** Harvest and regrowth of every single plant in the real layout. */
    private void farmCycle(String path, String id) {
        FarmLayout f = FarmLayout.of(id);
        Schematic ripe = Garden.farm(id, true), young = Garden.farm(id, false);
        for (int i = 0; i < ripe.palette.size(); i++) { String e = stateError(ripe.palette.get(i)); if (e != null) err(path, "ripe " + e); }
        physics(path + " (zrelo)", "farm", ripe);
        for (FarmLayout.Pos p : f.roots()) {
            if (f.harvest(young::get, p).mature()) err(path, "young plant counts as ripe at " + p);
            FarmLayout.Harvest h = f.harvest(ripe::get, p);
            if (!h.mature() || h.units() < 1) { err(path, "ripe plant cannot be harvested at " + p); continue; }
            for (FarmLayout.Edit e : h.edits()) ripe.set(e.x(), e.y(), e.z(), e.state());
            if (f.harvest(ripe::get, p).mature()) err(path, "plant can be harvested twice at " + p);
            if (f.managedGrowth()) {
                for (int i = 0; i < 4; i++) for (FarmLayout.Edit e : f.regrow(ripe::get, p)) ripe.set(e.x(), e.y(), e.z(), e.state());
                if (!f.harvest(ripe::get, p).mature()) err(path, "managed crop does not regrow at " + p);
                for (FarmLayout.Edit e : f.harvest(ripe::get, p).edits()) ripe.set(e.x(), e.y(), e.z(), e.state());
            }
        }
        physics(path + " (pobrano)", "farm", ripe);
    }

    static long key(int x, int y, int z) { return ((long) (x + 512) << 40) | ((long) (y + 512) << 20) | (z + 512); }

    /** Flood fill for a player two blocks high who can step one block up and fall up to three. */
    static Set<Long> walk(Schematic s, int sx, int sy, int sz) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{sx, sy, sz}); seen.add(key(sx, sy, sz));
        while (!q.isEmpty()) {
            int[] p = q.poll();
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = p[0] + d[0], z = p[2] + d[1];
                if (x < s.offX || x > s.maxX() || z < s.offZ || z > s.maxZ()) continue;
                for (int y = p[1] + 1; y >= p[1] - 3; y--) {
                    if (y > p[1] && solid(s, p[0], p[1] + 2, p[2])) continue;
                    if (solid(s, x, y, z) || solid(s, x, y + 1, z)) { if (y <= p[1]) break; else continue; }
                    boolean ground = solid(s, x, y - 1, z) || y - 1 < s.offY && s.offY >= 1;
                    if (!ground || s.type(x, y - 1, z).matches(".*(fence|wall|water|leaves)")) continue;
                    if (seen.add(key(x, y, z))) q.add(new int[]{x, y, z});
                    break;
                }
            }
        }
        return seen;
    }
}
