package net.omnessempire.skyblock.generator;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.omnessempire.skyblock.rules.FarmLayout;
import net.omnessempire.skyblock.schem.Schematic;
import net.omnessempire.skyblock.schem.SpongeV3;
import org.yaml.snakeyaml.Yaml;

/** Writes 38 production templates, 2 assembled previews and manifest.json. Same input gives the same bytes. */
public final class GenerateMain {
    static final List<String> ISLANDS = List.of("default", "sand", "ice", "bedrock", "nether");
    private static final int REVISION = 1;

    public static void main(String[] a) throws Exception {
        generate(Path.of(a[0]), Path.of(a[1]));
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> yaml(Path p) throws IOException {
        try (InputStream in = Files.newInputStream(p)) { return (Map<String, Object>) new Yaml().load(in); }
    }

    @SuppressWarnings("unchecked")
    public static void generate(Path resources, Path out) throws Exception {
        Map<String, Object> garden = yaml(resources.resolve("garden.yml"));
        Map<String, Object> crops = (Map<String, Object>) yaml(resources.resolve("farme.yml")).get("crops");
        Map<String, Object> styles = (Map<String, Object>) ((Map<String, Object>) garden.get("cottage")).get("styles");
        if (!crops.keySet().equals(FarmLayout.ids())) throw new IllegalStateException("farme.yml and FarmLayout differ: " + crops.keySet());
        Map<String, Garden.Anchor> npcs = new LinkedHashMap<>();
        ((Map<String, Map<String, Object>>) garden.get("npcs")).forEach((k, v) -> npcs.put(k, new Garden.Anchor((int) v.get("x"), (int) v.get("z"))));

        List<Map<String, Object>> manifest = new ArrayList<>();
        for (String id : ISLANDS) {
            int[] c = Islands.chestOf(id);
            save(out, "schematics/islands/" + id + ".schem", "island", id, 101 * (ISLANDS.indexOf(id) + 1), Islands.island(id),
                    Map.of("spawn", List.of(0.5, 1, 2.5), "spawnYaw", 180, "chest", List.of(c[0], c[1], c[2]), "generatorPad", List.of(3, 1, 3, 7, 1, 5)), manifest);
        }
        Schematic base = Garden.base(npcs);
        Map<String, Object> anchors = new LinkedHashMap<>();
        anchors.put("arrival", List.of(0.5, 1, 14.5)); anchors.put("arrivalYaw", 180);
        npcs.forEach((k, v) -> anchors.put("npc." + k, List.of(v.x(), 1, v.z())));
        save(out, "schematics/garden/base.schem", "garden", "base", 606, base, anchors, manifest);
        Schematic classic = null;
        for (String id : styles.keySet()) {
            Schematic s = Cottages.cottage(id);
            if (id.equals("classic")) classic = s;
            save(out, "schematics/garden/cottages/" + id + ".schem", "cottage", id, 700 + id.hashCode() % 50, s,
                    Map.of("door", List.of(0, 1, 5), "clear", List.of(-9, 1, -8, 9, 17, 8)), manifest);
        }
        for (String id : crops.keySet())
            save(out, "schematics/farms/" + id + ".schem", "farm", id, 0, Garden.farm(id, false),
                    Map.of("rowAxis", "z", "clearHeight", FarmLayout.of(id).maxY, "plants", FarmLayout.of(id).roots().size()), manifest);
        for (String id : Arenas.IDS)
            save(out, "schematics/arenas/" + id + ".schem", "arena", id, 900 + Arenas.IDS.indexOf(id), Arenas.arena(id), Map.of("entry", id.equals("water") ? List.of(0.5, 7, 18.5) : List.of(0.5, 1, 14.5), "entryYaw", 180), manifest);
        save(out, "previews/garden-start.schem", "preview", "garden-start", 606, Garden.assemble(base, classic, Map.of("B1", "wheat")), Map.of("farms", Map.of("B1", "wheat")), manifest);
        save(out, "previews/garden-developed.schem", "preview", "garden-developed", 606, Garden.assemble(base, classic, Garden.DEVELOPED), Map.of("farms", new java.util.TreeMap<>(Garden.DEVELOPED)), manifest);

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("format", "Sponge Schematic 3");
        root.put("dataVersion", Schematic.DATA_VERSION);
        root.put("minecraft", "1.21.11");
        root.put("templates", manifest);
        String json = json(root, "");
        Files.writeString(out.resolve("schematics/manifest.json"), json);
        Files.writeString(out.resolve("previews/manifest.json"), json);
        System.out.println("Wrote " + manifest.size() + " schematics to " + out);
    }

    private static void save(Path out, String rel, String kind, String id, long seed, Schematic s, Map<String, ?> anchors, List<Map<String, Object>> manifest) throws Exception {
        Path p = out.resolve(rel);
        Files.createDirectories(p.getParent());
        try (OutputStream o = Files.newOutputStream(p)) { SpongeV3.write(s, id, o); }
        TreeSet<String> mats = new TreeSet<>();
        for (short v : s.blocks) if (v != 0) mats.add(Schematic.typeOf(s.palette.get(v)));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("path", rel); m.put("kind", kind); m.put("id", id); m.put("revision", id.equals("bedrock") || id.equals("default") ? REVISION + 1 : REVISION); m.put("seed", seed);
        m.put("size", List.of(s.width, s.height, s.length)); m.put("offset", List.of(s.offX, s.offY, s.offZ));
        m.put("blocks", s.solidCount()); m.put("blockEntities", s.blockEntities.size()); m.put("materials", List.copyOf(mats));
        m.put("sha256", sha(p)); m.put("anchors", new java.util.TreeMap<>(anchors));
        manifest.add(m);
    }

    static String sha(Path p) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(p)));
    }

    static String json(Object o, String pad) {
        return switch (o) {
            case Map<?, ?> m -> {
                StringBuilder b = new StringBuilder("{\n");
                int i = 0;
                for (var e : m.entrySet()) b.append(pad).append("  \"").append(e.getKey()).append("\": ").append(json(e.getValue(), pad + "  ")).append(++i < m.size() ? ",\n" : "\n");
                yield b.append(pad).append("}").toString();
            }
            case List<?> l -> {
                boolean nested = !l.isEmpty() && l.getFirst() instanceof Map;
                StringBuilder b = new StringBuilder("[");
                for (int i = 0; i < l.size(); i++) b.append(i > 0 ? ", " : "").append(nested ? "\n" + pad + "  " : "").append(json(l.get(i), pad + "  "));
                yield b.append(nested ? "\n" + pad : "").append("]").toString();
            }
            case Number n -> n.toString();
            default -> "\"" + o.toString().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        };
    }
}
