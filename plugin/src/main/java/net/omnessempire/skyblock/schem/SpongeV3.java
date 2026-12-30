package net.omnessempire.skyblock.schem;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Reader and writer for Sponge Schematic Specification version 3. */
public final class SpongeV3 {
    private SpongeV3() {}

    public static void write(Schematic s, String name, OutputStream raw) throws IOException {
        // Compact the palette in order of first use so equal volumes always give equal bytes.
        int[] remap = new int[s.palette.size()];
        java.util.Arrays.fill(remap, -1);
        Map<String, Object> palette = new LinkedHashMap<>();
        ByteArrayOutputStream data = new ByteArrayOutputStream(s.blocks.length + 1024);
        for (short b : s.blocks) {
            if (remap[b] < 0) {
                remap[b] = palette.size();
                palette.put(s.palette.get(b), remap[b]);
            }
            int v = remap[b];
            while ((v & ~0x7F) != 0) { data.write((v & 0x7F) | 0x80); v >>>= 7; }
            data.write(v);
        }
        List<Object> entities = new ArrayList<>();
        for (Schematic.BlockEntity b : s.blockEntities) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("Pos", new int[]{b.x() - s.offX, b.y() - s.offY, b.z() - s.offZ});
            e.put("Id", b.id());
            e.put("Data", b.data());
            entities.add(e);
        }
        Map<String, Object> blocks = new LinkedHashMap<>();
        blocks.put("Palette", palette);
        blocks.put("Data", data.toByteArray());
        blocks.put("BlockEntities", entities);
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("Version", 3);
        root.put("DataVersion", s.dataVersion);
        root.put("Metadata", new LinkedHashMap<>(Map.of("Name", name)));
        root.put("Width", (short) s.width);
        root.put("Height", (short) s.height);
        root.put("Length", (short) s.length);
        root.put("Offset", new int[]{s.offX, s.offY, s.offZ});
        root.put("Blocks", blocks);
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(raw)))) {
            Nbt.writeRoot(out, Map.of("Schematic", root));
        }
    }

    @SuppressWarnings("unchecked")
    public static Schematic read(InputStream raw) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw)))) {
            Map<String, Object> root = (Map<String, Object>) Nbt.readRoot(in).get("Schematic");
            if (root == null) throw new IOException("Missing Schematic compound");
            if (!Integer.valueOf(3).equals(root.get("Version"))) throw new IOException("Only Sponge version 3 is supported");
            int w = ((Short) root.get("Width")) & 0xFFFF, h = ((Short) root.get("Height")) & 0xFFFF,
                    l = ((Short) root.get("Length")) & 0xFFFF;
            int[] off = root.get("Offset") instanceof int[] a ? a : new int[3];
            if (off.length != 3) throw new IOException("Offset must have three values");
            Schematic s = new Schematic(off[0], off[1], off[2], off[0] + w - 1, off[1] + h - 1, off[2] + l - 1);
            s.dataVersion = (Integer) root.get("DataVersion");
            Map<String, Object> blocks = (Map<String, Object>) root.get("Blocks");
            Map<Integer, Short> ids = new LinkedHashMap<>();
            for (var e : ((Map<String, Object>) blocks.get("Palette")).entrySet())
                ids.put((Integer) e.getValue(), (short) s.paletteId(e.getKey()));
            byte[] data = (byte[]) blocks.get("Data");
            int p = 0;
            for (int i = 0; i < s.blocks.length; i++) {
                int v = 0, shift = 0;
                while (true) {
                    if (p >= data.length || shift > 28) throw new IOException("Damaged block data at index " + i);
                    int b = data[p++];
                    v |= (b & 0x7F) << shift;
                    if ((b & 0x80) == 0) break;
                    shift += 7;
                }
                Short id = ids.get(v);
                if (id == null) throw new IOException("Block data uses unknown palette id " + v);
                s.blocks[i] = id;
            }
            if (p != data.length) throw new IOException("Unexpected data after the last block");
            if (root.get("Entities") instanceof List<?> e && !e.isEmpty())
                throw new IOException("Entities are not allowed in templates");
            if (blocks.get("BlockEntities") instanceof List<?> list)
                for (Object o : list) {
                    Map<String, Object> e = (Map<String, Object>) o;
                    int[] pos = (int[]) e.get("Pos");
                    int x = pos[0] + off[0], y = pos[1] + off[1], z = pos[2] + off[2];
                    if (!s.contains(x, y, z)) throw new IOException("Block entity outside the volume");
                    Object d = e.get("Data");
                    s.entity(x, y, z, (String) e.get("Id"), d == null ? Map.of() : (Map<String, Object>) d);
                }
            return s;
        } catch (ClassCastException | NullPointerException | IllegalArgumentException e) {
            throw new IOException("Damaged schematic structure: " + e.getMessage(), e);
        }
    }
}
