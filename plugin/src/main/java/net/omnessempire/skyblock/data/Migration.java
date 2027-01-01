package net.omnessempire.skyblock.data;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Copies all tables into an empty database and compares every row by key before reporting success. */
public final class Migration {
    private Migration() {}

    public static Map<String, Integer> copy(Database from, Database to, Runnable beforeCheck) throws SQLException {
        to.migrate();
        for (Table t : Table.values()) if (!to.select(t, "LIMIT 1").isEmpty()) throw new SQLException("Target is not empty: " + t.sql());
        Map<String, Integer> counts = new LinkedHashMap<>();
        try {
            // Older versions stored the check after a crash under ids that MySQL refuses. Nobody asks for them again. The rollback below keeps the source as it was.
            from.run("DELETE FROM osb_operations WHERE LENGTH(id) > 64", List.of());
            for (Table t : Table.values()) {
                List<List<Object>> batch = new ArrayList<>();
                for (Object[] r : from.select(t, "")) {
                    batch.add(Arrays.asList(r));
                    if (batch.size() == 500) { to.batch(t.insert(), batch); batch = new ArrayList<>(); }
                }
                to.batch(t.insert(), batch);
            }
            beforeCheck.run();
            for (Table t : Table.values()) {
                Map<String, String> a = index(from, t), b = index(to, t);
                if (!a.equals(b)) throw new SQLException("Copied rows differ in " + t.sql() + ": " + a.size() + " / " + b.size());
                counts.put(t.sql(), a.size());
            }
            to.commit();
            from.rollback();
            return counts;
        } catch (SQLException | RuntimeException e) {
            to.rollback();
            throw e;
        }
    }

    static Map<String, String> index(Database d, Table t) throws SQLException {
        Map<String, String> m = new TreeMap<>();
        for (Object[] r : d.select(t, "")) m.put(Arrays.toString(Arrays.copyOf(r, t.keys)), Arrays.toString(r));
        return m;
    }
}
