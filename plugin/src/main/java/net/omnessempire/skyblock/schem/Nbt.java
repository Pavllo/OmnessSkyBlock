package net.omnessempire.skyblock.schem;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal NBT codec for the subset used by Sponge schematics. Java types map one to one to tags:
 * Byte, Short, Integer, Long, Float, Double, byte[], String, List, Map, int[], long[].
 */
public final class Nbt {
    private static final int MAX_DEPTH = 64;
    private static final int MAX_ARRAY = 64 * 1024 * 1024;

    private Nbt() {}

    public static void writeRoot(DataOutputStream out, Map<String, ?> root) throws IOException {
        out.writeByte(10);
        out.writeUTF("");
        writePayload(out, root);
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> readRoot(DataInputStream in) throws IOException {
        if (in.readUnsignedByte() != 10) throw new IOException("NBT root is not a compound");
        in.readUTF();
        return (Map<String, Object>) readPayload(in, 10, 0);
    }

    private static int id(Object v) {
        return switch (v) {
            case Byte b -> 1;
            case Short s -> 2;
            case Integer i -> 3;
            case Long l -> 4;
            case Float f -> 5;
            case Double d -> 6;
            case byte[] a -> 7;
            case String s -> 8;
            case List<?> l -> 9;
            case Map<?, ?> m -> 10;
            case int[] a -> 11;
            case long[] a -> 12;
            default -> throw new IllegalArgumentException("Unsupported NBT value " + v.getClass());
        };
    }

    private static void writePayload(DataOutputStream out, Object v) throws IOException {
        switch (v) {
            case Byte b -> out.writeByte(b);
            case Short s -> out.writeShort(s);
            case Integer i -> out.writeInt(i);
            case Long l -> out.writeLong(l);
            case Float f -> out.writeFloat(f);
            case Double d -> out.writeDouble(d);
            case byte[] a -> { out.writeInt(a.length); out.write(a); }
            case String s -> out.writeUTF(s);
            case List<?> l -> {
                out.writeByte(l.isEmpty() ? 0 : id(l.getFirst()));
                out.writeInt(l.size());
                for (Object e : l) writePayload(out, e);
            }
            case Map<?, ?> m -> {
                for (var e : m.entrySet()) {
                    out.writeByte(id(e.getValue()));
                    out.writeUTF((String) e.getKey());
                    writePayload(out, e.getValue());
                }
                out.writeByte(0);
            }
            case int[] a -> { out.writeInt(a.length); for (int i : a) out.writeInt(i); }
            case long[] a -> { out.writeInt(a.length); for (long i : a) out.writeLong(i); }
            default -> throw new IllegalArgumentException("Unsupported NBT value " + v.getClass());
        }
    }

    private static int length(DataInputStream in) throws IOException {
        int n = in.readInt();
        if (n < 0 || n > MAX_ARRAY) throw new IOException("NBT array length out of range: " + n);
        return n;
    }

    private static Object readPayload(DataInputStream in, int id, int depth) throws IOException {
        if (depth > MAX_DEPTH) throw new IOException("NBT is nested too deeply");
        return switch (id) {
            case 1 -> in.readByte();
            case 2 -> in.readShort();
            case 3 -> in.readInt();
            case 4 -> in.readLong();
            case 5 -> in.readFloat();
            case 6 -> in.readDouble();
            case 7 -> {
                int n = length(in);
                byte[] a = in.readNBytes(n);
                if (a.length != n) throw new IOException("Truncated NBT byte array");
                yield a;
            }
            case 8 -> in.readUTF();
            case 9 -> {
                int type = in.readUnsignedByte();
                int n = length(in);
                List<Object> l = new ArrayList<>(Math.min(n, 1024));
                for (int i = 0; i < n; i++) l.add(readPayload(in, type, depth + 1));
                yield l;
            }
            case 10 -> {
                Map<String, Object> m = new LinkedHashMap<>();
                for (int t = in.readUnsignedByte(); t != 0; t = in.readUnsignedByte()) {
                    String k = in.readUTF();
                    m.put(k, readPayload(in, t, depth + 1));
                }
                yield m;
            }
            case 11 -> {
                int[] a = new int[length(in)];
                for (int i = 0; i < a.length; i++) a[i] = in.readInt();
                yield a;
            }
            case 12 -> {
                long[] a = new long[length(in)];
                for (int i = 0; i < a.length; i++) a[i] = in.readLong();
                yield a;
            }
            default -> throw new IOException("Unknown NBT tag " + id);
        };
    }
}
