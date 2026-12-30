package net.omnessempire.skyblock.data;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Append only log of changes that already happened in the world or an inventory but are not in the
 * database yet. After a crash the lines are applied again, the operation id prevents a second payout.
 */
public final class HarvestJournal implements AutoCloseable {
    private final Path file;
    private final FileChannel ch;

    public HarvestJournal(Path file) throws IOException {
        this.file = file;
        Files.createDirectories(file.getParent());
        ch = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
    }

    public static List<String> leftovers(Path file) throws IOException {
        if (!Files.exists(file)) return List.of();
        List<String> l = new ArrayList<>();
        String t = Files.readString(file);
        // A line without its end marker was cut by the crash and never counted.
        for (String s : t.split("\n")) if (s.endsWith("|#")) l.add(s.substring(0, s.length() - 2));
        return l;
    }

    public synchronized void append(String line) throws IOException {
        ByteBuffer b = ByteBuffer.wrap((line + "|#\n").getBytes(StandardCharsets.UTF_8));
        while (b.hasRemaining()) ch.write(b);
    }

    /** Safe only when no batch is waiting for its commit. */
    public synchronized void clear() throws IOException { ch.truncate(0); }

    public synchronized long size() throws IOException { return ch.size(); }
    @Override public void close() throws IOException { ch.close(); }
}
