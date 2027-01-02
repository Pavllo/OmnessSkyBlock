package net.omnessempire.skyblock.data;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** One connection to SQLite or MySQL 8. Owned by the single storage thread. */
public final class Database implements AutoCloseable {
    public static final int SCHEMA = 3;
    public final boolean mysql;
    private final String url;
    private final Properties props = new Properties();
    private Connection con;
    /** A statement ran since the last commit. A connection lost now must not be replaced, half of the change would be stored. */
    private boolean inside;

    private Database(boolean mysql, String url) { this.mysql = mysql; this.url = url; }

    public static Database sqlite(Path file) throws SQLException {
        try { Files.createDirectories(file.toAbsolutePath().getParent()); Class.forName("org.sqlite.JDBC"); }
        catch (Exception e) { throw new SQLException("Cannot prepare " + file, e); }
        return new Database(false, "jdbc:sqlite:" + file);
    }

    public static Database mysql(String host, int port, String database, String user, String password, boolean tls) throws SQLException {
        Database d = new Database(true, "jdbc:mysql://" + host + ":" + port + "/" + database);
        d.props.putAll(java.util.Map.of("user", user, "password", password, "sslMode", tls ? "REQUIRED" : "PREFERRED", "connectTimeout", "5000", "socketTimeout", "15000",
                "characterEncoding", "UTF-8", "rewriteBatchedStatements", "true", "allowPublicKeyRetrieval", tls ? "false" : "true"));
        try { new com.mysql.cj.jdbc.Driver(); } catch (SQLException e) { throw new SQLException("MySQL driver is missing", e); }
        return d;
    }

    /** Opens or revalidates the connection. Never falls back to another backend. */
    public Connection connection() throws SQLException {
        if (inside) { if (con == null || con.isClosed()) throw new SQLException("The connection was lost in the middle of a change"); return con; }
        if (con != null && !con.isClosed() && (!mysql || con.isValid(3))) return con;
        closeQuietly();
        Connection c = mysql ? new com.mysql.cj.jdbc.Driver().connect(url, props) : DriverManager.getConnection(url);
        if (c == null) throw new SQLException("No driver accepted the connection");
        if (!mysql) try (Statement s = c.createStatement()) {
            s.execute("PRAGMA journal_mode=WAL");
            s.execute("PRAGMA synchronous=FULL");
            s.execute("PRAGMA foreign_keys=ON");
            s.execute("PRAGMA busy_timeout=5000");
        }
        c.setAutoCommit(false);
        if (mysql) c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        return con = c;
    }

    /** Versioned migrations. Running them again changes nothing. */
    public void migrate() throws SQLException {
        Connection c = connection();
        try (Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS osb_schema (version " + (mysql ? "BIGINT" : "INTEGER") + " NOT NULL PRIMARY KEY)");
            int v = 0;
            try (ResultSet r = s.executeQuery("SELECT MAX(version) FROM osb_schema")) { if (r.next()) v = r.getInt(1); }
            if (v > SCHEMA) throw new SQLException("Database schema " + v + " is newer than this plugin (" + SCHEMA + ")");
            if (v < 1) {
                for (Table t : Table.values()) s.execute(t.create(mysql));
                s.execute("INSERT INTO osb_schema VALUES (1)");
            }
            if (v < 2) {
                s.execute("CREATE INDEX osb_ledger_island ON osb_ledger (island, at)");
                s.execute("CREATE INDEX osb_jobs_state ON osb_jobs (state)");
                s.execute("INSERT INTO osb_schema VALUES (2)");
            }
            if (v < 3) {
                for (Table t : Table.values()) s.execute(t.create(mysql));
                s.execute("CREATE INDEX osb_wallet_log_player ON osb_wallet_log (player, at)");
                s.execute("INSERT INTO osb_schema VALUES (3)");
            }
            c.commit();
        } catch (SQLException e) { rollback(); throw e; }
    }

    private Connection use() throws SQLException { Connection c = connection(); inside = true; return c; }

    public List<Object[]> select(Table t, String suffix, Object... args) throws SQLException {
        try (PreparedStatement p = use().prepareStatement("SELECT " + String.join(",", t.columns) + " FROM " + t.sql() + " " + suffix)) {
            bind(p, List.of(args));
            p.setQueryTimeout(15);
            List<Object[]> l = new ArrayList<>();
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    Object[] o = new Object[t.columns.size()];
                    for (int i = 0; i < o.length; i++) {
                        o[i] = switch (t.types.get(i)) { case "L" -> r.getLong(i + 1); case "D" -> r.getDouble(i + 1); default -> r.getString(i + 1); };
                        if (r.wasNull()) o[i] = null;
                    }
                    l.add(o);
                }
            }
            return l;
        }
    }

    public int run(String sql, List<?> args) throws SQLException {
        try (PreparedStatement p = use().prepareStatement(sql)) { bind(p, args); p.setQueryTimeout(15); return p.executeUpdate(); }
    }

    public void batch(String sql, List<List<Object>> rows) throws SQLException {
        if (rows.isEmpty()) return;
        try (PreparedStatement p = use().prepareStatement(sql)) {
            for (List<Object> r : rows) { bind(p, r); p.addBatch(); }
            p.executeBatch();
        }
    }

    private static void bind(PreparedStatement p, List<?> a) throws SQLException {
        for (int i = 0; i < a.size(); i++) p.setObject(i + 1, a.get(i));
    }

    /** Only this change is impossible: a value is too long, out of range or already taken. The storage works and a repetition would not help. */
    static boolean refused(SQLException e) {
        String s = e.getSQLState(); // SQLite has only its own numbers: too big, constraint, mismatch
        return s == null ? e.getErrorCode() >= 18 && e.getErrorCode() <= 20 : s.startsWith("22") || s.startsWith("23");
    }

    public void commit() throws SQLException { con.commit(); inside = false; }
    public void rollback() { inside = false; try { if (con != null) con.rollback(); } catch (SQLException e) { closeQuietly(); } }
    private void closeQuietly() { inside = false; try { if (con != null) con.close(); } catch (SQLException ignored) { } con = null; }

    @Override public void close() {
        if (!mysql && con != null) try (Statement s = con.createStatement()) { con.commit(); con.setAutoCommit(true); s.execute("PRAGMA wal_checkpoint(TRUNCATE)"); } catch (SQLException ignored) { }
        closeQuietly();
    }
}
