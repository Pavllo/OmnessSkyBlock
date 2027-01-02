package net.omnessempire.skyblock.data;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * Single writer storage. All changes of an island run one after another on the storage thread, so two
 * simultaneous clicks are always checked against the result of the first one.
 */
public final class Store implements AutoCloseable {
    public static final class Unavailable extends RuntimeException { Unavailable(Throwable t) { super("Storage is not available", t); } }
    public record Entry(String currency, long amount, String reason) {}
    public record Job(String id, UUID island, String kind, String target, String detail, String state, long coins, String materials, long created) {
        public Job with(String st) { return new Job(id, island, kind, target, detail, st, coins, materials, created); }
    }
    public record PlayerRow(UUID id, String name, String lang, boolean teamChat, String track) {}

    /** Working copy handed to a change. */
    public static final class Tx {
        public final IslandState s;
        public final long now;
        public final UUID actor;
        final List<Entry> ledger = new ArrayList<>();
        final Map<String, Job> jobs = new HashMap<>();
        boolean delete;
        final List<String> history = new ArrayList<>();
        Tx(IslandState s, long now, UUID actor) { this.s = s; this.now = now; this.actor = actor; }
        public void ledger(String currency, long amount, String reason) { if (amount != 0) ledger.add(new Entry(currency, amount, reason)); }
        public void job(Job j) { jobs.put(j.id, j); }
        public void deleteIsland() { delete = true; }
        public void history(String kind) { history.add(kind); }
        public List<Entry> entries() { return ledger; }
        /** Personal accounts changed together with the island. */
        public People people;
    }

    public record Weapon(int grade, int serial, String enchants) {}
    public record Delivery(String id, UUID player, String species, int amount, long at) {}
    private record WalletEntry(UUID player, long amount, long balance, String reason) {}

    /** Working copy of personal accounts. Nothing is visible before the commit. */
    public final class People {
        public final long now;
        private final Map<UUID, long[]> money = new HashMap<>();
        private final List<WalletEntry> log = new ArrayList<>();
        private final Map<UUID, java.util.Set<String>> firsts = new HashMap<>();
        private final Map<UUID, Map<String, Weapon>> weapons = new HashMap<>();
        private final List<Delivery> send = new ArrayList<>();
        private final List<Delivery> taken = new ArrayList<>();
        People(long now) { this.now = now; }
        private long[] account(UUID p) { return money.computeIfAbsent(p, k -> Store.this.wallets.getOrDefault(k, new long[2]).clone()); }
        public long coins(UUID p) { return account(p)[0]; }
        public void add(UUID p, long n, String reason) {
            long[] a = account(p);
            if (n == 0) return;
            if (a[0] + n < 0) throw new Reject("missing", "quantity", -n - a[0], "unit", "mobcoins");
            a[0] = Math.addExact(a[0], n);
            if (n > 0) a[1] = Math.addExact(a[1], n);
            log.add(new WalletEntry(p, n, a[0], reason));
        }
        /** True only the first time in the life of this player, whatever island they belong to. */
        public boolean first(UUID p, String challenge) { return !Store.this.hasFirst(p, challenge) && firsts.computeIfAbsent(p, k -> new java.util.HashSet<>()).add(challenge); }
        public Weapon weapon(UUID p, String id) { Weapon w = weapons.getOrDefault(p, Map.of()).get(id); return w != null ? w : Store.this.weapon(p, id); }
        public void weapon(UUID p, String id, Weapon w) { weapons.computeIfAbsent(p, k -> new HashMap<>()).put(id, w); }
        public void deliver(Delivery d) { send.add(d); }
        public void take(String id, UUID p) {
            Delivery d = Store.this.deliveries.get(id);
            if (d == null || !d.player.equals(p) || taken.contains(d)) throw new Reject("changed");
            taken.add(d);
        }
    }

    private final Database db;
    private final LongSupplier clock;
    private final ExecutorService thread = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "OmnessSkyBlock-storage"); t.setDaemon(true); return t; });
    private final Map<UUID, IslandState> islands = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> byPlayer = new ConcurrentHashMap<>();
    private final Map<Integer, UUID> byGrid = new ConcurrentHashMap<>();
    private final Map<UUID, PlayerRow> players = new ConcurrentHashMap<>();
    private final Map<UUID, long[]> wallets = new ConcurrentHashMap<>();
    private final Map<UUID, java.util.Set<String>> firsts = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, Weapon>> weapons = new ConcurrentHashMap<>();
    private final Map<String, Delivery> deliveries = new ConcurrentHashMap<>();
    private volatile Throwable failure;
    /** After an error the last commit may have happened or not, so the state is read again before the next operation. */
    private boolean stale;
    private final java.util.concurrent.atomic.AtomicBoolean asking = new java.util.concurrent.atomic.AtomicBoolean();
    /** Called once when the storage stops working and for every other error. */
    public Consumer<Throwable> onFailure = t -> { };
    public Runnable onRecovery = () -> { };

    public Store(Database db, LongSupplier clock) { this.db = db; this.clock = clock; }

    public void open() throws SQLException {
        try { thread.submit(() -> { db.migrate(); load(); return null; }).get(60, TimeUnit.SECONDS); }
        catch (java.util.concurrent.ExecutionException e) { throw e.getCause() instanceof SQLException s ? s : new SQLException(e.getCause()); }
        catch (Exception e) { throw new SQLException(e); }
    }

    private void load() throws SQLException {
        Map<UUID, IslandState> m = new HashMap<>();
        for (Table t : Table.values()) if (t.island) for (Object[] r : db.select(t, "")) {
            UUID id = UUID.fromString((String) r[0]);
            IslandState s = t == Table.ISLANDS ? m.computeIfAbsent(id, k -> new IslandState()) : m.get(id);
            if (s == null) throw new SQLException("Row without island in " + t.sql() + ": " + id);
            s.load(t, r);
        }
        for (Object[] r : db.select(Table.PLAYERS, "")) { UUID id = UUID.fromString((String) r[0]); players.put(id, new PlayerRow(id, (String) r[1], (String) r[2], ((Number) r[3]).longValue() != 0, (String) r[4])); }
        Map<UUID, long[]> money = new HashMap<>();
        for (Object[] r : db.select(Table.WALLETS, "")) money.put(UUID.fromString((String) r[0]), new long[]{((Number) r[1]).longValue(), ((Number) r[2]).longValue()});
        Map<UUID, java.util.Set<String>> done = new HashMap<>();
        for (Object[] r : db.select(Table.FIRSTS, "")) done.computeIfAbsent(UUID.fromString((String) r[0]), k -> ConcurrentHashMap.newKeySet()).add((String) r[1]);
        Map<UUID, Map<String, Weapon>> arms = new HashMap<>();
        for (Object[] r : db.select(Table.WEAPONS, "")) arms.computeIfAbsent(UUID.fromString((String) r[0]), k -> new ConcurrentHashMap<>()).put((String) r[1], new Weapon(((Number) r[2]).intValue(), ((Number) r[3]).intValue(), (String) r[4]));
        Map<String, Delivery> mail = new HashMap<>();
        for (Object[] r : db.select(Table.DELIVERIES, "")) mail.put((String) r[0], new Delivery((String) r[0], UUID.fromString((String) r[1]), (String) r[2], ((Number) r[3]).intValue(), ((Number) r[4]).longValue()));
        wallets.putAll(money); wallets.keySet().retainAll(money.keySet());
        firsts.putAll(done); firsts.keySet().retainAll(done.keySet());
        weapons.putAll(arms); weapons.keySet().retainAll(arms.keySet());
        deliveries.putAll(mail); deliveries.keySet().retainAll(mail.keySet());
        db.commit();
        for (IslandState old : List.copyOf(islands.values())) if (!m.containsKey(old.id)) forget(old);
        for (IslandState s : m.values()) { IslandState old = islands.get(s.id); publish(s); if (old != null && old.revision != s.revision) observer.changed(old, s, null); }
    }

    private void forget(IslandState s) {
        islands.remove(s.id); byGrid.remove(s.grid, s.id);
        s.members.keySet().forEach(u -> byPlayer.remove(u, s.id));
    }

    private void publish(IslandState s) {
        IslandState old = islands.put(s.id, s);
        if (old != null) for (UUID u : old.members.keySet()) if (!s.members.containsKey(u)) byPlayer.remove(u, s.id);
        s.members.keySet().forEach(u -> byPlayer.put(u, s.id));
        byGrid.put(s.grid, s.id);
    }

    /** Published state after a commit, on the storage thread. Used for notices. */
    public interface Observer { void changed(IslandState before, IslandState after, UUID actor); }
    public volatile Observer observer = (a, b, c) -> { };

    public Collection<IslandState> all() { return islands.values(); }
    public IslandState island(UUID id) { return id == null ? null : islands.get(id); }
    public IslandState ofPlayer(UUID p) { return island(byPlayer.get(p)); }
    public IslandState atGrid(int grid) { return island(byGrid.get(grid)); }
    public PlayerRow player(UUID id) { return players.getOrDefault(id, new PlayerRow(id, "", null, false, null)); }
    public Collection<PlayerRow> players() { return players.values(); }
    public long wallet(UUID p) { return wallets.getOrDefault(p, new long[2])[0]; }
    public long walletEarned(UUID p) { return wallets.getOrDefault(p, new long[2])[1]; }
    public boolean hasFirst(UUID p, String challenge) { return firsts.getOrDefault(p, java.util.Set.of()).contains(challenge); }
    public Weapon weapon(UUID p, String id) { return weapons.getOrDefault(p, Map.of()).get(id); }
    public List<Delivery> deliveries(UUID p) { return deliveries.values().stream().filter(d -> d.player.equals(p)).sorted(java.util.Comparator.comparingLong(Delivery::at)).toList(); }
    public boolean available() { return failure == null; }

    /** Finds out whether a failed storage works again. At most one question waits at a time. */
    public void probe() { if (failure != null && asking.compareAndSet(false, true)) submit(() -> null).whenComplete((v, e) -> asking.set(false)); }

    private <T> CompletableFuture<T> submit(Callable<T> c) {
        CompletableFuture<T> f = new CompletableFuture<>();
        try {
            thread.execute(() -> {
                try {
                    if (stale) { load(); stale = false; failure = null; onRecovery.run(); }
                    f.complete(c.call());
                }
                catch (Reject e) { db.rollback(); f.completeExceptionally(e); }
                catch (SQLException e) {
                    db.rollback();
                    boolean refused = Database.refused(e);
                    if (refused || failure == null) onFailure.accept(e);
                    if (!refused) { failure = e; stale = true; }
                    f.completeExceptionally(refused ? e : new Unavailable(e));
                }
                catch (Throwable e) { db.rollback(); onFailure.accept(e); f.completeExceptionally(e); }
            });
        } catch (java.util.concurrent.RejectedExecutionException e) { f.completeExceptionally(new Unavailable(e)); }
        return f;
    }

    /** Runs a change once. A repeated operation id is refused with "duplicate" and changes nothing. */
    public <T> CompletableFuture<T> change(UUID island, String op, String kind, UUID actor, Function<Tx, T> change) {
        return submit(() -> {
            if (!db.select(Table.OPERATIONS, "WHERE id=?", op).isEmpty()) throw new Reject("duplicate");
            IslandState old = islands.get(island);
            if (old == null) throw new Reject("no-island");
            Tx tx = new Tx(old.copy(), clock.getAsLong(), actor);
            tx.people = new People(tx.now);
            T result = change.apply(tx);
            commit(tx, old, op, kind);
            return result;
        });
    }

    /** A change of personal accounts that needs no island. */
    public <T> CompletableFuture<T> personal(String op, String kind, UUID actor, Function<People, T> change) {
        return submit(() -> {
            if (!db.select(Table.OPERATIONS, "WHERE id=?", op).isEmpty()) throw new Reject("duplicate");
            People w = new People(clock.getAsLong());
            T result = change.apply(w);
            save(w, op);
            db.run(Table.OPERATIONS.insert(), java.util.Arrays.asList(op, null, kind, actor == null ? null : actor.toString(), w.now));
            db.commit();
            publish(w);
            return result;
        });
    }

    private void save(People w, String op) throws SQLException {
        for (var e : w.money.entrySet()) {
            long[] was = wallets.get(e.getKey());
            if (was != null && java.util.Arrays.equals(was, e.getValue())) continue;
            if (was != null) db.run(Table.WALLETS.update(), List.of(e.getValue()[0], e.getValue()[1], e.getKey().toString()));
            else db.run(Table.WALLETS.insert(), List.of(e.getKey().toString(), e.getValue()[0], e.getValue()[1]));
        }
        long i = 0;
        for (WalletEntry e : w.log) db.run(Table.WALLET_LOG.insert(), List.of(op, i++, e.player.toString(), e.amount, e.balance, e.reason, w.now));
        for (var e : w.firsts.entrySet()) for (String c : e.getValue()) db.run(Table.FIRSTS.insert(), List.of(e.getKey().toString(), c, w.now));
        for (var e : w.weapons.entrySet()) for (var x : e.getValue().entrySet()) {
            db.run(Table.WEAPONS.delete(), List.of(e.getKey().toString(), x.getKey()));
            db.run(Table.WEAPONS.insert(), java.util.Arrays.asList(e.getKey().toString(), x.getKey(), (long) x.getValue().grade, (long) x.getValue().serial, x.getValue().enchants));
        }
        for (Delivery d : w.taken) db.run(Table.DELIVERIES.delete(), List.of(d.id));
        for (Delivery d : w.send) db.run(Table.DELIVERIES.insert(), List.of(d.id, d.player.toString(), d.species, (long) d.amount, d.at));
    }

    private void publish(People w) {
        wallets.putAll(w.money);
        w.firsts.forEach((p, s) -> firsts.computeIfAbsent(p, k -> ConcurrentHashMap.newKeySet()).addAll(s));
        w.weapons.forEach((p, m) -> weapons.computeIfAbsent(p, k -> new ConcurrentHashMap<>()).putAll(m));
        w.taken.forEach(d -> deliveries.remove(d.id));
        w.send.forEach(d -> deliveries.put(d.id, d));
    }

    /** Newest first. */
    public CompletableFuture<List<Object[]>> walletLog(UUID player, int limit) {
        return submit(() -> { var l = db.select(Table.WALLET_LOG, "WHERE player=? ORDER BY at DESC, seq DESC LIMIT " + limit, player.toString()); db.commit(); return l; });
    }

    private static final java.util.Map<Table, java.util.Map<List<Object>, List<Object>>> NONE = Map.of();

    private void commit(Tx tx, IslandState old, String op, String kind) throws SQLException {
        IslandState s = tx.s;
        String actor = tx.actor == null ? null : tx.actor.toString();
        if (tx.delete) {
            db.run("DELETE FROM osb_islands WHERE id=?", List.of(old.id.toString()));
            db.run("UPDATE osb_locations SET state='CLEANING' WHERE grid=?", List.of(old.grid));
        } else {
            s.check();
            if (old != null) s.revision = old.revision + 1;
            var before = old == null ? NONE : old.rows();
            var after = s.rows();
            // Members leave before others join, islands row first because of foreign keys.
            for (Table t : after.keySet()) {
                var b = before.getOrDefault(t, Map.of());
                var a = after.get(t);
                List<List<Object>> del = new ArrayList<>(), ins = new ArrayList<>(), upd = new ArrayList<>();
                for (var k : b.keySet()) if (!a.containsKey(k)) del.add(k);
                for (var e : a.entrySet()) {
                    List<Object> prev = b.get(e.getKey());
                    if (prev == null) { List<Object> r = new ArrayList<>(e.getKey()); r.addAll(e.getValue()); ins.add(r); }
                    else if (!prev.equals(e.getValue())) { List<Object> r = new ArrayList<>(e.getValue()); r.addAll(e.getKey()); upd.add(r); }
                }
                db.batch(t.delete(), del); db.batch(t.insert(), ins); db.batch(t.update(), upd);
            }
        }
        db.run(Table.OPERATIONS.insert(), java.util.Arrays.asList(op, s.id.toString(), kind, actor, tx.now));
        int i = 0;
        List<List<Object>> led = new ArrayList<>();
        for (Entry e : tx.ledger) led.add(java.util.Arrays.asList(op, (long) i++, s.id.toString(), actor, e.currency, e.amount, e.reason, tx.now));
        db.batch(Table.LEDGER.insert(), led);
        for (Job j : tx.jobs.values()) saveJob(j, tx.now);
        i = 0;
        for (String h : tx.history) db.run(Table.HISTORY.insert(), java.util.Arrays.asList(op + ":" + i++, s.owner.toString(), h, tx.now));
        if (tx.people != null) save(tx.people, op);
        db.commit();
        if (tx.people != null) publish(tx.people);
        if (tx.delete) forget(old);
        else { publish(s); observer.changed(old, s, tx.actor); }
    }

    private void saveJob(Job j, long now) throws SQLException {
        db.run(Table.JOBS.delete(), List.of(j.id));
        db.run(Table.JOBS.insert(), java.util.Arrays.asList(j.id, j.island.toString(), j.kind, j.target, j.detail, j.state, j.coins, j.materials, j.created, now));
    }

    /** Reserves a free location and stores a new island in the same transaction. */
    public CompletableFuture<IslandState> create(String op, IslandState fresh, Consumer<Tx> setup) {
        return submit(() -> {
            if (byPlayer.containsKey(fresh.owner)) throw new Reject("already-has-island");
            List<Object[]> free = db.select(Table.LOCATIONS, "WHERE state='FREE' ORDER BY grid LIMIT 1");
            int grid;
            if (!free.isEmpty()) {
                grid = ((Number) free.getFirst()[0]).intValue();
                db.run("UPDATE osb_locations SET state='USED', island=? WHERE grid=?", List.of(fresh.id.toString(), grid));
            } else {
                List<Object[]> last = db.select(Table.LOCATIONS, "ORDER BY grid DESC LIMIT 1");
                grid = last.isEmpty() ? 0 : ((Number) last.getFirst()[0]).intValue() + 1;
                db.run(Table.LOCATIONS.insert(), List.of(grid, "USED", fresh.id.toString()));
            }
            fresh.grid = grid;
            Tx tx = new Tx(fresh, clock.getAsLong(), fresh.owner);
            fresh.created = tx.now;
            setup.accept(tx);
            commit(tx, null, op, "create");
            return fresh;
        });
    }

    public CompletableFuture<Void> freeLocation(int grid) {
        return submit(() -> { db.run("UPDATE osb_locations SET state='FREE', island=NULL WHERE grid=?", List.of(grid)); db.commit(); return null; });
    }

    public CompletableFuture<Void> job(Job j) { return submit(() -> { saveJob(j, clock.getAsLong()); db.commit(); return null; }); }

    public CompletableFuture<List<Job>> jobs(String... states) {
        return submit(() -> {
            List<Job> l = new ArrayList<>();
            for (Object[] r : db.select(Table.JOBS, "WHERE state IN (" + String.join(",", java.util.Collections.nCopies(states.length, "?")) + ") ORDER BY created", (Object[]) states))
                l.add(new Job((String) r[0], UUID.fromString((String) r[1]), (String) r[2], (String) r[3], (String) r[4], (String) r[5], ((Number) r[6]).longValue(), (String) r[7], ((Number) r[8]).longValue()));
            db.commit();
            return l;
        });
    }

    /** Called after a clean start: worlds were saved, so placed jobs no longer need a check. */
    public CompletableFuture<Void> settlePlacedJobs() {
        return submit(() -> { db.run("UPDATE osb_jobs SET state='DONE' WHERE state='PLACED'", List.of()); db.commit(); return null; });
    }

    public CompletableFuture<Void> savePlayer(PlayerRow p) {
        return submit(() -> {
            db.run(Table.PLAYERS.delete(), List.of(p.id.toString()));
            db.run(Table.PLAYERS.insert(), java.util.Arrays.asList(p.id.toString(), p.name, p.lang, p.teamChat ? 1L : 0L, p.track));
            db.commit();
            players.put(p.id, p);
            return null;
        });
    }

    /** Newest first. currency null means every currency. */
    public CompletableFuture<List<Object[]>> ledger(UUID island, String currency, int limit) {
        return submit(() -> {
            List<Object[]> l = currency == null ? db.select(Table.LEDGER, "WHERE island=? ORDER BY at DESC, seq DESC LIMIT " + limit, island.toString())
                    : db.select(Table.LEDGER, "WHERE island=? AND currency=? ORDER BY at DESC, seq DESC LIMIT " + limit, island.toString(), currency);
            db.commit();
            return l;
        });
    }

    public CompletableFuture<Long> lastHistory(UUID owner, String kind) {
        return submit(() -> {
            var l = db.select(Table.HISTORY, "WHERE owner=? AND kind=? ORDER BY at DESC LIMIT 1", owner.toString(), kind);
            db.commit();
            return l.isEmpty() ? 0L : ((Number) l.getFirst()[3]).longValue();
        });
    }

    public CompletableFuture<Boolean> known(String op) {
        return submit(() -> { boolean b = !db.select(Table.OPERATIONS, "WHERE id=?", op).isEmpty(); db.commit(); return b; });
    }

    public CompletableFuture<Void> audit(UUID actor, String action) {
        return submit(() -> { db.run(Table.AUDIT.insert(), java.util.Arrays.asList(UUID.randomUUID().toString(), actor == null ? "console" : actor.toString(), action, clock.getAsLong())); db.commit(); return null; });
    }

    public CompletableFuture<List<Object[]>> auditLog(int limit) {
        return submit(() -> { var l = db.select(Table.AUDIT, "ORDER BY at DESC LIMIT " + limit); db.commit(); return l; });
    }

    /** Consistent copy of the database, used by backup and migration. */
    public <T> CompletableFuture<T> withDatabase(DbWork<T> w) { return submit(() -> w.run(db)); }
    public interface DbWork<T> { T run(Database db) throws Exception; }

    /** Waits until everything queued so far is stored. */
    public void flush() { try { submit(() -> null).get(30, TimeUnit.SECONDS); } catch (Exception ignored) { } }

    @Override public void close() {
        thread.shutdown();
        try { if (!thread.awaitTermination(30, TimeUnit.SECONDS)) thread.shutdownNow(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        db.close();
    }
}
