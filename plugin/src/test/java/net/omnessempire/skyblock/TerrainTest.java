package net.omnessempire.skyblock;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import net.kyori.adventure.nbt.BinaryTagIO;
import net.kyori.adventure.nbt.BinaryTagTypes;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.omnessempire.skyblock.schem.Schematic;
import net.omnessempire.skyblock.schem.SpongeV3;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/** TER-01 and SCHEM-01 with a second NBT library, GARDEN-02 counted here without the generator's own check. */
class TerrainTest {
    private static final Path ROOT = Path.of(System.getProperty("schematics.dir"));

    record Plain(int[] off, int w, int h, int l, String[] at) {
        String get(int x, int y, int z) { x -= off[0]; y -= off[1]; z -= off[2]; return x < 0 || y < 0 || z < 0 || x >= w || y >= h || z >= l ? "minecraft:air" : at[(y * l + z) * w + x]; }
    }

    private static Plain plain(InputStream in) throws Exception {
        CompoundBinaryTag r = BinaryTagIO.unlimitedReader().read(in, BinaryTagIO.Compression.GZIP);
        if (r.get("Schematic") != null) r = r.getCompound("Schematic");
        assertEquals(3, r.getInt("Version")); assertEquals(4671, r.getInt("DataVersion"));
        CompoundBinaryTag b = r.getCompound("Blocks"), p = b.getCompound("Palette");
        String[] names = new String[p.keySet().size()];
        for (String k : p.keySet()) names[p.getInt(k)] = k;
        int w = r.getShort("Width"), h = r.getShort("Height"), l = r.getShort("Length"), i = 0;
        String[] at = new String[w * h * l];
        byte[] d = b.getByteArray("Data");
        for (int n = 0; n < at.length; n++) { int v = 0, s = 0; byte c; do { c = d[i++]; v |= (c & 127) << s; s += 7; } while (c < 0); at[n] = names[v]; }
        assertEquals(d.length, i);
        return new Plain(r.getIntArray("Offset"), w, h, l, at);
    }

    @SuppressWarnings("unchecked") private static List<Map<String, Object>> manifest() throws Exception {
        return (List<Map<String, Object>>) ((Map<String, Object>) new Yaml().load(Files.readString(ROOT.resolve("schematics/manifest.json")))).get("templates");
    }

    @Test void secondReaderSeesTheSameBlocksAndNoBedrock() throws Exception {
        int n = 0;
        for (Map<String, Object> m : manifest()) {
            Path f = ROOT.resolve((String) m.get("path"));
            byte[] raw = Files.readAllBytes(f);
            assertEquals(m.get("sha256"), HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw)), f.toString());
            Plain p = plain(new ByteArrayInputStream(raw));
            Schematic s = SpongeV3.read(new ByteArrayInputStream(raw));
            assertArrayEquals(new int[]{s.offX, s.offY, s.offZ}, p.off);
            for (int y = s.offY; y <= s.maxY(); y++) for (int z = s.offZ; z <= s.maxZ(); z++) for (int x = s.offX; x <= s.maxX(); x++) {
                String a = p.get(x, y, z);
                if (!a.equals(s.get(x, y, z))) fail(f + " " + x + "," + y + "," + z + " " + a);
                if (a.startsWith("minecraft:bedrock")) fail("bedrock in " + f);
            }
            if (!((String) m.get("path")).startsWith("schematics/")) continue;
            n++;
            try (InputStream in = getClass().getResourceAsStream("/" + m.get("path"))) { assertArrayEquals(raw, in.readAllBytes(), "file inside the plugin " + f); }
        }
        assertEquals(38, n);
    }

    @Test void writingAndReadingKeepsAnAsymmetricTemplate() throws Exception {
        Schematic s = new Schematic(-3, -2, -5, 4, 1, 1);
        s.set(-3, -2, -5, "minecraft:gold_block"); s.set(4, -2, -5, "minecraft:iron_block"); s.set(-3, 1, 1, "minecraft:diamond_block");
        s.set(2, 0, -4, "minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]");
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        SpongeV3.write(s, "probe", o);
        Plain p = plain(new ByteArrayInputStream(o.toByteArray()));
        assertEquals("minecraft:gold_block", p.get(-3, -2, -5)); assertEquals("minecraft:iron_block", p.get(4, -2, -5)); assertEquals("minecraft:diamond_block", p.get(-3, 1, 1));
        assertEquals("minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]", p.get(2, 0, -4));
    }

    private static List<String> dry(Plain p, int[] count, Set<String> removed) {
        List<String> bad = new ArrayList<>();
        for (int x = 0; x < 100; x++) for (int z = 0; z < 100; z++) {
            if (!p.get(x, 0, z).startsWith("minecraft:farmland")) continue;
            count[0]++;
            boolean wet = false;
            for (int a = Math.max(0, x - 4); a <= Math.min(99, x + 4); a++) for (int b = Math.max(0, z - 4); b <= Math.min(99, z + 4); b++) wet |= p.get(a, 0, b).equals("minecraft:water[level=0]") && !removed.contains(a + "," + b);
            if (!wet) bad.add(x + "," + z);
        }
        return bad;
    }

    @Test void everyFarmlandHasWaterInItsOwnPlot() throws Exception {
        Map<String, Integer> seen = new TreeMap<>();
        for (Map<String, Object> m : manifest()) {
            if (!"farm".equals(m.get("kind"))) continue;
            Plain p; try (InputStream in = Files.newInputStream(ROOT.resolve((String) m.get("path")))) { p = plain(in); }
            int[] n = {0};
            assertEquals(List.of(), dry(p, n, Set.of()), (String) m.get("id"));
            if (n[0] > 0) seen.put((String) m.get("id"), n[0]);
            if (m.get("id").equals("sugar_cane")) for (int x = 0; x < 100; x++) for (int z = 0; z < 100; z++) if (p.get(x, 1, z).startsWith("minecraft:sugar_cane")) {
                boolean side = false;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) side |= x + d[0] >= 0 && x + d[0] < 100 && z + d[1] >= 0 && z + d[1] < 100 && p.get(x + d[0], 0, z + d[1]).equals("minecraft:water[level=0]");
                assertTrue(side, "cane " + x + "," + z);
            }
        }
        System.out.println("farmland cells checked " + seen);
        assertEquals(8, seen.size(), seen.toString());
    }

    @Test void missingWaterIsReportedCellByCell() throws Exception {
        Plain p; try (InputStream in = Files.newInputStream(ROOT.resolve("schematics/farms/wheat.schem"))) { p = plain(in); }
        // The outermost channel is the only source of the first columns.
        int c = 0; while (!p.get(c, 0, 0).startsWith("minecraft:water")) c++;
        assertEquals(4, c);
        Set<String> gone = new HashSet<>(); for (int z = 0; z < 100; z++) gone.add(c + "," + z);
        List<String> bad = dry(p, new int[1], gone);
        for (int z = 0; z < 100; z++) assertTrue(bad.contains("0," + z));
        Schematic s = new Schematic(0, 0, 0, 5, 0, 5);
        s.set(0, 0, 0, "minecraft:water[level=0]");
        for (int[] q : new int[][]{{4, 4}, {5, 0}, {0, 5}}) s.set(q[0], 0, q[1], "minecraft:farmland[moisture=7]");
        ByteArrayOutputStream o = new ByteArrayOutputStream(); SpongeV3.write(s, "probe", o);
        assertEquals(List.of("0,5", "5,0"), dry(plain(new ByteArrayInputStream(o.toByteArray())), new int[1], Set.of()));
    }

    @Test void brokenFileIsRefused() throws Exception {
        byte[] raw = Files.readAllBytes(ROOT.resolve("schematics/farms/potato.schem"));
        assertThrows(java.io.IOException.class, () -> SpongeV3.read(new ByteArrayInputStream(Arrays.copyOf(raw, raw.length / 2))));
        assertThrows(java.io.IOException.class, () -> SpongeV3.read(new ByteArrayInputStream("not a schematic".getBytes())));
    }
}
