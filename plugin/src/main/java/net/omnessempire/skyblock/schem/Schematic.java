package net.omnessempire.skyblock.schem;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dense block volume. Coordinates passed to {@link #get} and {@link #set} are relative to the
 * template anchor. offset is the position of the minimum corner relative to that anchor, exactly
 * as in the Sponge v3 "Offset" field, so it is applied once when pasting.
 */
public final class Schematic {
    public static final int DATA_VERSION = 4671;
    public static final String AIR = "minecraft:air";

    public record BlockEntity(int x, int y, int z, String id, Map<String, Object> data) {}

    public final int offX, offY, offZ, width, height, length;
    public final List<String> palette = new ArrayList<>();
    private final Map<String, Integer> index = new LinkedHashMap<>();
    /** Order: x + z * width + y * width * length. */
    public final short[] blocks;
    public final List<BlockEntity> blockEntities = new ArrayList<>();
    public int dataVersion = DATA_VERSION;

    public Schematic(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        offX = minX; offY = minY; offZ = minZ;
        width = maxX - minX + 1; height = maxY - minY + 1; length = maxZ - minZ + 1;
        if (width <= 0 || height <= 0 || length <= 0 || (long) width * height * length > 64_000_000L)
            throw new IllegalArgumentException("Invalid schematic volume");
        blocks = new short[width * height * length];
        paletteId(AIR);
    }

    public int paletteId(String state) {
        Integer i = index.get(state);
        if (i != null) return i;
        if (palette.size() >= Short.MAX_VALUE) throw new IllegalStateException("Palette is full");
        palette.add(state);
        index.put(state, palette.size() - 1);
        return palette.size() - 1;
    }

    public int maxX() { return offX + width - 1; }
    public int maxY() { return offY + height - 1; }
    public int maxZ() { return offZ + length - 1; }

    public boolean contains(int x, int y, int z) {
        return x >= offX && y >= offY && z >= offZ && x <= maxX() && y <= maxY() && z <= maxZ();
    }

    public int at(int x, int y, int z) {
        return (x - offX) + (z - offZ) * width + (y - offY) * width * length;
    }

    public String get(int x, int y, int z) {
        return contains(x, y, z) ? palette.get(blocks[at(x, y, z)]) : AIR;
    }

    /** Block id without namespace and properties. */
    public String type(int x, int y, int z) { return typeOf(get(x, y, z)); }

    public static String typeOf(String state) {
        int from = state.indexOf(':') + 1, to = state.indexOf('[');
        return to < 0 ? state.substring(from) : state.substring(from, to);
    }

    public static boolean isAir(String state) {
        return state.equals(AIR) || state.equals("minecraft:cave_air") || state.equals("minecraft:void_air");
    }

    public void set(int x, int y, int z, String state) {
        if (!contains(x, y, z))
            throw new IndexOutOfBoundsException(state + " at " + x + "," + y + "," + z + " leaves the template");
        String s = state.startsWith("minecraft:") ? state : "minecraft:" + state;
        blocks[at(x, y, z)] = (short) paletteId(s);
        blockEntities.removeIf(b -> b.x == x && b.y == y && b.z == z);
    }

    public void entity(int x, int y, int z, String id, Map<String, Object> data) {
        blockEntities.add(new BlockEntity(x, y, z, id, data));
    }

    /** Copies non-air blocks of another template, applying its offset once. */
    public void overlay(Schematic o, int dx, int dy, int dz) {
        for (int y = o.offY; y <= o.maxY(); y++)
            for (int z = o.offZ; z <= o.maxZ(); z++)
                for (int x = o.offX; x <= o.maxX(); x++) {
                    String s = o.get(x, y, z);
                    if (!isAir(s)) set(x + dx, y + dy, z + dz, s);
                }
        for (BlockEntity b : o.blockEntities) entity(b.x + dx, b.y + dy, b.z + dz, b.id, b.data);
    }

    public int solidCount() {
        int n = 0;
        for (short b : blocks) if (!isAir(palette.get(b))) n++;
        return n;
    }

    public boolean sameContent(Schematic o) {
        if (offX != o.offX || offY != o.offY || offZ != o.offZ || width != o.width || height != o.height
                || length != o.length) return false;
        for (int i = 0; i < blocks.length; i++)
            if (!palette.get(blocks[i]).equals(o.palette.get(o.blocks[i]))) return false;
        return key(blockEntities).equals(key(o.blockEntities));
    }

    private static List<String> key(List<BlockEntity> l) {
        return l.stream().map(b -> b.x + "," + b.y + "," + b.z + b.id + b.data).sorted().toList();
    }

    @Override public String toString() {
        return width + "x" + height + "x" + length + Arrays.asList(offX, offY, offZ);
    }
}
