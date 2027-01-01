package net.omnessempire.skyblock;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.omnessempire.skyblock.data.Database;
import net.omnessempire.skyblock.data.Migration;
import net.omnessempire.skyblock.data.Store;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Same checks on a private MySQL 8 instance started by .tools/mysql.sh. Skipped, never faked, without it. */
@EnabledIfEnvironmentVariable(named = "OSB_MYSQL_PORT", matches = "\\d+")
class MySqlTest extends StorageTest {
    private static final Set<String> MADE = new HashSet<>();
    private final String run = "t" + Long.toString(System.nanoTime(), 36);
    static boolean offered() { return System.getenv("OSB_MYSQL_PORT") != null && !System.getenv("OSB_MYSQL_PORT").isEmpty(); }
    private static int port() { return Integer.parseInt(System.getenv("OSB_MYSQL_PORT")); }
    static Database fresh(String name) throws Exception {
        String n = "osb_" + name + "_" + Long.toString(System.nanoTime(), 36);
        return named(n);
    }
    private static synchronized Database named(String n) throws Exception {
        if (MADE.add(n)) { Database d = Database.mysql("127.0.0.1", port(), "mysql", "root", "", false); d.run("CREATE DATABASE " + n + " CHARACTER SET utf8mb4", java.util.List.of()); d.close(); }
        return Database.mysql("127.0.0.1", port(), n, "root", "", false);
    }
    @Override protected Database open(String name) throws Exception { return named("osb_" + run + "_" + name); }
    @Override protected Database other(String name) throws Exception { return Database.sqlite(dir.resolve(name + ".db")); }

    @Test void unreachableServerNeverFallsBack() throws Exception {
        assertThrows(SQLException.class, () -> new Fixture(Database.mysql("127.0.0.1", 1, "omness", "u", "p", false)));
        try (var l = java.nio.file.Files.list(dir)) { assertEquals(0, l.count(), "no local database appears"); }
    }
    private static long id(Database d) throws SQLException { try (var s = d.connection().createStatement(); var r = s.executeQuery("SELECT CONNECTION_ID()")) { r.next(); return r.getLong(1); } }
    private static void kill(long id) throws Exception { try (Database d = fresh("kill"); var s = d.connection().createStatement()) { s.execute("KILL " + id); } }

    @Test void aLostConnectionNeverStoresHalfOfAChange() throws Exception {
        Fixture f = new Fixture(open("k")).start();
        f.give(100, 0);
        assertThrows(Store.Unavailable.class, () -> Fixture.get(f.store.withDatabase(d -> {
            d.run("UPDATE osb_islands SET coins=1 WHERE id=?", List.of(f.island.toString()));
            kill(id(d));
            d.run("UPDATE osb_islands SET xp_total=1 WHERE id=?", List.of(f.island.toString())); d.commit();
            return 0;
        })));
        f.give(5, 0);
        assertEquals(105, f.s().coins); assertEquals(0, f.s().xpTotal);
        f.close();
    }
    @Test void anIdleConnectionIsReplacedAlsoAfterABackup() throws Exception {
        Fixture f = new Fixture(open("l")).start();
        f.give(100, 0);
        long id = Fixture.get(f.store.withDatabase(MySqlTest::id));
        try (Database copy = other("copy")) { Fixture.get(f.store.withDatabase(d -> Migration.copy(d, copy, () -> { }))); }
        kill(id);
        f.give(5, 0);
        assertEquals(105, f.s().coins); assertTrue(f.store.available());
        f.close();
    }
    @Test void aTooLongIdIsNoOutage() throws Exception {
        Fixture f = new Fixture(open("m")).start();
        f.give(100, 0);
        assertThrows(SQLException.class, () -> Fixture.get(f.store.change(f.island, "x".repeat(65), "test", null, t -> { t.s.coins = 1; return 0; })));
        assertTrue(f.store.available()); assertEquals(100, f.s().coins);
        f.give(5, 0);
        assertEquals(105, f.s().coins);
        f.close();
    }
    @Test void reallyMySql8() throws Exception {
        try (Database d = fresh("v"); var s = d.connection().createStatement(); var r = s.executeQuery("SELECT VERSION()")) { r.next(); assertTrue(r.getString(1).startsWith("8."), r.getString(1)); }
    }
}
