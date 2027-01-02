package net.omnessempire.skyblock.world;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.omnessempire.skyblock.schem.Schematic;
import net.omnessempire.skyblock.schem.SpongeV3;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.plugin.Plugin;

/** Loads templates from the plugin folder when replaced there, otherwise from the JAR. */
public final class Templates {
    /** phase: 0 solid, 1 liquid, 2 plants and attached parts. */
    public record Template(String id, Schematic s, BlockData[] data, byte[] phase) {}

    private static final Set<Material> FORBIDDEN = Set.of(Material.COMMAND_BLOCK, Material.CHAIN_COMMAND_BLOCK, Material.REPEATING_COMMAND_BLOCK, Material.STRUCTURE_BLOCK, Material.JIGSAW,
            Material.SPAWNER, Material.TRIAL_SPAWNER, Material.NETHER_PORTAL, Material.END_PORTAL, Material.END_GATEWAY, Material.LAVA, Material.BARRIER, Material.LIGHT, Material.TNT, Material.FIRE, Material.BEDROCK);
    private final Plugin plugin;
    private final Map<String, Template> cache = new ConcurrentHashMap<>();

    public Templates(Plugin plugin) { this.plugin = plugin; }

    public void reload() { cache.clear(); anchors = null; }

    /** Arrival and chest position of an island, relative to its centre. */
    public record Anchor(double x, double y, double z, float yaw, int chestX, int chestY, int chestZ) {}
    private Map<String, Anchor> anchors;

    /** Reads the manifest in the plugin folder when an administrator replaced templates, otherwise the one in the JAR. */
    public synchronized Anchor anchor(String island) throws IOException {
        if (anchors == null) {
            Map<String, Anchor> m = new java.util.HashMap<>();
            try (InputStream in = plugin.getResource("schematics/manifest.json")) { read(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8), m); }
            Path local = plugin.getDataFolder().toPath().resolve("schematics/manifest.json");
            if (Files.isRegularFile(local, java.nio.file.LinkOption.NOFOLLOW_LINKS)) read(Files.readString(local), m);
            anchors = m;
        }
        Anchor a = anchors.get(island);
        if (a == null) throw new IOException("No anchors for island " + island);
        return a;
    }

    private static void read(String json, Map<String, Anchor> m) throws IOException {
        try {
            for (var e : com.google.gson.JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("templates")) {
                var o = e.getAsJsonObject();
                if (!o.get("kind").getAsString().equals("island")) continue;
                var a = o.getAsJsonObject("anchors"); var s = a.getAsJsonArray("spawn"); var c = a.getAsJsonArray("chest");
                m.put(o.get("id").getAsString(), new Anchor(s.get(0).getAsDouble(), s.get(1).getAsDouble(), s.get(2).getAsDouble(), a.get("spawnYaw").getAsFloat(), c.get(0).getAsInt(), c.get(1).getAsInt(), c.get(2).getAsInt()));
            }
        } catch (RuntimeException e) { throw new IOException("Invalid manifest.json: " + e.getMessage(), e); }
    }

    public Template get(String id) throws IOException {
        Template t = cache.get(id);
        if (t == null) cache.put(id, t = load(id));
        return t;
    }

    private Template load(String id) throws IOException {
        if (!id.matches("[a-z_]+(/[a-z_]+)*")) throw new IOException("Invalid template id " + id);
        Path base = plugin.getDataFolder().toPath().resolve("schematics").toAbsolutePath().normalize(), local = base.resolve(id + ".schem").normalize();
        Schematic s;
        if (local.startsWith(base) && Files.isRegularFile(local, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            if (Files.size(local) > 16_000_000) throw new IOException(id + ": file is too large");
            try (InputStream in = Files.newInputStream(local)) { s = SpongeV3.read(in); }
        } else try (InputStream in = plugin.getResource("schematics/" + id + ".schem")) {
            if (in == null) throw new IOException("Template " + id + " does not exist");
            s = SpongeV3.read(in);
        }
        return check(id, s);
    }

    public static Template check(String id, Schematic s) throws IOException {
        int[] max = id.startsWith("islands/") ? new int[]{-24, -40, -24, 24, 60, 24} : id.startsWith("farms/") ? new int[]{0, 0, 0, 99, 30, 99}
                : id.startsWith("arenas/") ? new int[]{-24, -4, -24, 24, 22, 24} : id.startsWith("garden/cottages/") ? new int[]{-9, 1, -8, 9, 17, 8} : new int[]{-160, -90, -160, 159, 60, 159};
        if (s.offX < max[0] || s.offY < max[1] || s.offZ < max[2] || s.maxX() > max[3] || s.maxY() > max[4] || s.maxZ() > max[5]) throw new IOException(id + ": template leaves its allowed volume");
        if (id.startsWith("farms/") && (s.width != 100 || s.length != 100)) throw new IOException(id + ": farm must be 100 x 100");
        BlockData[] d = new BlockData[s.palette.size()];
        byte[] phase = new byte[d.length];
        for (int i = 0; i < d.length; i++) {
            String st = s.palette.get(i);
            try { d[i] = Bukkit.createBlockData(st); } catch (IllegalArgumentException e) { throw new IOException(id + ": unknown block state " + st); }
            Material m = d[i].getMaterial();
            if (FORBIDDEN.contains(m)) throw new IOException(id + ": " + m + " is not allowed in templates");
            phase[i] = (byte) (m == Material.WATER ? 1 : m.isAir() || m.isOccluding() || m == Material.FARMLAND || !attached(st) ? 0 : 2);
        }
        return new Template(id, s, d, phase);
    }

    private static final java.util.regex.Pattern ATTACHED = java.util.regex.Pattern.compile(".*(stem|wheat|potatoes|carrots|beetroots|crop|torch|flower|lantern|carpet|door|sign|banner|vines|kelp|pickle|bamboo|cactus|cane|cocoa|wart|mushroom|bush|poppy|tulip|daisy|bluet|allium|dandelion|grass|roots|fungus|snow|cluster|dripstone|potted|chorus|rod|chain|bed).*");
    private static boolean attached(String state) {
        String t = Schematic.typeOf(state);
        return ATTACHED.matcher(t).matches() && !t.equals("grass_block") && !t.equals("snow_block") && !t.endsWith("_wart_block") && !t.equals("crimson_stem") && !t.equals("sea_lantern");
    }
}
