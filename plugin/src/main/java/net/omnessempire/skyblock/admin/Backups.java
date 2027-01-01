package net.omnessempire.skyblock.admin;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.data.Database;
import net.omnessempire.skyblock.data.Migration;
import org.bukkit.World;

/** Consistent copies of worlds and data, and the move to the other storage backend. All changes are frozen meanwhile. */
public final class Backups {
    private final OmnessSkyBlock pl;
    private boolean running;
    /** Data already moved to the other backend. Nothing may change here before the restart. */
    private volatile boolean migrated;
    public Backups(OmnessSkyBlock pl) { this.pl = pl; }

    /** Freezes, saves and copies. The returned future ends on the main thread with the folder. */
    public CompletableFuture<Path> backup(boolean stayFrozen) {
        CompletableFuture<Path> r = new CompletableFuture<>();
        if (running) { r.completeExceptionally(new net.omnessempire.skyblock.data.Reject("backup-running")); return r; }
        if (!pl.jobs.tasks().isEmpty()) { r.completeExceptionally(new net.omnessempire.skyblock.data.Reject("jobs-running")); return r; }
        running = true;
        pl.menus.closeAll();
        pl.harvest.flush();
        pl.ranking.save();
        pl.frozen = true;
        List<World> worlds = new ArrayList<>();
        for (World w : new World[]{pl.worlds.islands, pl.worlds.garden, pl.worlds.nether, pl.worlds.end}) if (w != null) worlds.add(w);
        List<Boolean> auto = worlds.stream().map(World::isAutoSave).toList();
        for (World w : worlds) { w.setAutoSave(false); w.save(true); }
        List<Path> folders = worlds.stream().map(w -> w.getWorldFolder().toPath()).toList();
        Path dir = pl.dataPath("backups/" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")));
        CompletableFuture.supplyAsync(() -> {
            try {
                Files.createDirectories(dir);
                pl.store.withDatabase(db -> { Database to = Database.sqlite(dir.resolve("data.db")); try { return Migration.copy(db, to, () -> { }); } finally { to.close(); } }).join();
                for (Path f : folders) copy(f, dir.resolve("worlds").resolve(f.getFileName()));
                for (String f : List.of("config.yml", "farme.yml", "garden.yml", "narudzbe.yml", "omnitool.yml", "poruke.yml", "menus.yml", "worth.yml")) if (Files.exists(pl.dataPath(f))) Files.copy(pl.dataPath(f), dir.resolve(f));
                copy(pl.dataPath("misije"), dir.resolve("misije"));
                if (Files.isDirectory(pl.dataPath("schematics"))) copy(pl.dataPath("schematics"), dir.resolve("schematics"));
                return dir;
            } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
        }).whenComplete((v, e) -> pl.sync(() -> {
            for (int i = 0; i < worlds.size(); i++) worlds.get(i).setAutoSave(auto.get(i));
            running = false;
            if (!stayFrozen || e != null) pl.frozen = migrated;
            if (e != null) r.completeExceptionally(e); else r.complete(v);
        }));
        return r;
    }

    private static void copy(Path from, Path to) throws IOException {
        Files.walkFileTree(from, new SimpleFileVisitor<>() {
            @Override public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes a) throws IOException { Files.createDirectories(to.resolve(from.relativize(d).toString())); return FileVisitResult.CONTINUE; }
            @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException { if (!f.getFileName().toString().equals("session.lock")) Files.copy(f, to.resolve(from.relativize(f).toString())); return FileVisitResult.CONTINUE; }
        });
    }

    /** Connects to the target and refuses one that already holds data. */
    public CompletableFuture<Void> check(String target) {
        return CompletableFuture.runAsync(() -> {
            try { Database to = pl.database(target); try { to.migrate(); for (var t : net.omnessempire.skyblock.data.Table.values()) if (!to.select(t, "LIMIT 1").isEmpty()) throw new java.sql.SQLException("Target is not empty: " + t.sql()); to.commit(); } finally { to.close(); } }
            catch (java.sql.SQLException e) { throw new java.util.concurrent.CompletionException(e); }
        });
    }

    /** Check, backup, copy, comparison of every row. Changes stay frozen until the restart with the new storage type. */
    public CompletableFuture<Map<String, Integer>> migrate(String target) {
        if (migrated) return CompletableFuture.failedFuture(new net.omnessempire.skyblock.data.Reject("maintenance"));
        return check(target).thenCompose(v -> {
            CompletableFuture<Path> b = new CompletableFuture<>();
            pl.sync(() -> backup(true).whenComplete((p, e) -> { if (e != null) b.completeExceptionally(e); else b.complete(p); }));
            return b;
        }).thenCompose(p -> pl.store.withDatabase(db -> { Database to = pl.database(target); try { return Migration.copy(db, to, () -> { }); } finally { to.close(); } }))
          .whenComplete((v, e) -> { if (e == null) migrated = true; else pl.sync(() -> pl.frozen = migrated); });
    }
}
