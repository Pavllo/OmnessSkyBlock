package net.omnessempire.skyblock;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;
import net.omnessempire.skyblock.data.Database;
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
    @Test void reallyMySql8() throws Exception {
        try (Database d = fresh("v"); var s = d.connection().createStatement(); var r = s.executeQuery("SELECT VERSION()")) { r.next(); assertTrue(r.getString(1).startsWith("8."), r.getString(1)); }
    }
}
