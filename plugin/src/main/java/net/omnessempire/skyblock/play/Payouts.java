package net.omnessempire.skyblock.play;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.config.Play;
import net.omnessempire.skyblock.data.HarvestJournal;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.data.Store.Delivery;
import net.omnessempire.skyblock.game.PlayRules;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Everything that is paid out for something that already happened: kills, mined cube blocks, dungeon wins and spawner
 * items. Small payouts are collected, each is journaled at once, and the operation id prevents a second payout.
 */
public final class Payouts {
    private static final class Batch { final String op; final Map<String, Long> sums = new LinkedHashMap<>(); Batch(String op) { this.op = op; } }
    private final OmnessSkyBlock pl;
    private final HarvestJournal journal;
    private List<String> leftovers;
    private final Map<UUID, Batch> coins = new HashMap<>(), cubes = new HashMap<>();
    /** Sent to the storage but not confirmed yet, so a full cube stays full. */
    private final Map<UUID, Map<String, Long>> sending = new HashMap<>();
    private final Set<UUID> giving = new java.util.HashSet<>();
    private int outstanding, ticks;
    private boolean recovered;

    public Payouts(OmnessSkyBlock pl) throws IOException {
        this.pl = pl;
        Path file = pl.dataPath("data/play-journal.log");
        leftovers = HarvestJournal.leftovers(file);
        journal = new HarvestJournal(file);
    }

    private void line(Object... c) {
        StringBuilder b = new StringBuilder();
        for (Object o : c) b.append(b.isEmpty() ? "" : "|").append(o);
        try { journal.append(b.toString()); } catch (IOException e) { throw new Reject("storage"); }
    }
    private void release() { outstanding--; tidy(); }
    private void tidy() {
        if (!recovered || outstanding > 0 || !coins.isEmpty() || !cubes.isEmpty()) return;
        try { if (journal.size() > 0) journal.clear(); } catch (IOException e) { pl.getLogger().warning("Play journal: " + e.getMessage()); }
    }
    private void watch(CompletableFuture<?> f, String what) {
        outstanding++;
        f.whenComplete((v, e) -> pl.sync(() -> { if (e != null) pl.getLogger().severe(what + " could not be stored: " + e); release(); }));
    }

    // ------------------------------------------------------------------ MobCoins of kills

    public void kill(UUID player, long n) {
        if (n <= 0) return;
        Batch b = coins.computeIfAbsent(player, k -> new Batch("kills:" + UUID.randomUUID()));
        line("M", b.op, player, n);
        b.sums.merge("coins", n, Long::sum);
    }
    public long pending(UUID player) { Batch b = coins.get(player); return b == null ? 0 : b.sums.getOrDefault("coins", 0L); }

    private CompletableFuture<Boolean> personal(String op, String kind, java.util.function.Consumer<net.omnessempire.skyblock.data.Store.People> f) {
        return pl.insist(() -> pl.store.personal(op, kind, null, w -> { f.accept(w); return true; })
                .exceptionally(e -> { if (OmnessSkyBlock.cause(e) instanceof Reject r && r.key.equals("duplicate")) return false; throw new java.util.concurrent.CompletionException(OmnessSkyBlock.cause(e)); }));
    }

    // ------------------------------------------------------------------ mining cubes

    public void mined(UUID island, String cube, String item, long n) {
        Batch b = cubes.computeIfAbsent(island, k -> new Batch("cube:" + UUID.randomUUID()));
        line("C", b.op, island, cube, item, n);
        b.sums.merge(cube + ":" + item, n, Long::sum);
    }
    /** Products of a cube that are not in the published state yet. */
    public long pending(UUID island, String cube) {
        long n = 0;
        Batch b = cubes.get(island);
        if (b != null) for (var e : b.sums.entrySet()) if (e.getKey().startsWith(cube + ":")) n += e.getValue();
        return n + sending.getOrDefault(island, Map.of()).getOrDefault(cube, 0L);
    }

    private void cube(UUID island, Batch b) {
        Map<String, Map<String, Long>> by = new LinkedHashMap<>();
        b.sums.forEach((k, n) -> { String[] p = k.split(":"); by.computeIfAbsent(p[0], x -> new LinkedHashMap<>()).merge(p[1], n, Long::sum); });
        Map<String, Long> s = sending.computeIfAbsent(island, k -> new HashMap<>());
        by.forEach((k, m) -> s.merge(k, m.values().stream().mapToLong(Long::longValue).sum(), Long::sum));
        CompletableFuture<Boolean> f = pl.settle(island, b.op, "cube-mined", null, t -> by.forEach((k, m) -> PlayRules.store(t, pl.cfg, k, m)));
        f.whenComplete((v, e) -> pl.sync(() -> by.forEach((k, m) -> s.merge(k, -m.values().stream().mapToLong(Long::longValue).sum(), Long::sum))));
        watch(f, "Cube products " + b.op);
    }

    public void flush() {
        if (pl.store == null) return;
        for (var e : Map.copyOf(coins).entrySet()) { coins.remove(e.getKey()); long n = e.getValue().sums.get("coins"); watch(personal(e.getValue().op, "kills", w -> w.add(e.getKey(), n, "kills")), "MobCoins " + e.getValue().op); }
        for (var e : Map.copyOf(cubes).entrySet()) { cubes.remove(e.getKey()); if (pl.store.island(e.getKey()) != null) cube(e.getKey(), e.getValue()); }
    }
    public void second() { if (++ticks % Math.min(pl.cfg.play.saveSeconds, pl.cfg.play.cubeSave) == 0) flush(); }

    // ------------------------------------------------------------------ dungeon wins

    public CompletableFuture<Map<UUID, Long>> win(String run, UUID island, Play.Challenge ch, Play.Tier tier, List<String> species, List<UUID> players) {
        String op = "dungeon:" + run;
        line("W", op, island, ch.id(), String.join(",", species), String.join(",", players.stream().map(UUID::toString).toList()), tier.first(), tier.repeat());
        return book(op, island, ch, tier, species, players);
    }
    private CompletableFuture<Map<UUID, Long>> book(String op, UUID island, Play.Challenge ch, Play.Tier tier, List<String> species, List<UUID> players) {
        Map<UUID, Long> paid = new HashMap<>();
        CompletableFuture<Boolean> f = pl.settle(island, op, "dungeon-win", null, t -> { paid.clear(); paid.putAll(PlayRules.win(t, ch, tier, species, players)); });
        watch(f, "Dungeon win " + op);
        return f.thenApply(v -> paid);
    }

    // ------------------------------------------------------------------ spawner items

    /** Hands bought or taken spawners to the player. What does not fit keeps waiting. */
    public void deliver(Player p, boolean tell) {
        UUID u = p.getUniqueId();
        List<Delivery> l = pl.store.deliveries(u);
        if (l.isEmpty() || !p.isOnline() || p.isDead() || pl.dungeons.in(p) || !giving.add(u)) return;
        Delivery d = l.getFirst();
        ItemStack one = pl.spawners.item(p, d.species(), 1);
        int room = 0;
        for (ItemStack i : p.getInventory().getStorageContents()) room += i == null || i.getType().isAir() ? one.getMaxStackSize() : i.isSimilar(one) ? i.getMaxStackSize() - i.getAmount() : 0;
        int n = Math.min(room, d.amount());
        if (n <= 0) { giving.remove(u); if (tell) pl.say(p, "spawner.waiting", "command", "/is spawners"); return; }
        String op = "give:" + UUID.randomUUID();
        try { line("S", op, u, d.species(), n); } catch (Reject e) { giving.remove(u); pl.fail(p, e); return; }
        outstanding++;
        pl.store.personal(op, "spawner-give", u, w -> { w.take(d.id(), u); if (d.amount() > n) w.deliver(new Delivery("part:" + UUID.randomUUID(), u, d.species(), d.amount() - n, d.at())); return null; }).whenComplete((v, e) -> pl.sync(() -> {
            giving.remove(u);
            if (e != null) { if (OmnessSkyBlock.cause(e) instanceof Reject) release(); else lost(op, u, d.species(), n); return; }
            if (!p.isOnline()) { lost(op, u, d.species(), n); return; }
            int rest = give(p, d.species(), n);
            p.saveData();
            line("OK", op);
            if (rest > 0) back(op + ":rest", u, d.species(), rest);
            release();
            pl.say(p, "spawner.received", "amount", (long) (n - rest), "mob", mob(p, d.species()));
            if (!pl.store.deliveries(u).isEmpty()) deliver(p, true);
        }));
    }
    private net.omnessempire.skyblock.msg.Messages.Raw mob(Player p, String species) { return pl.spawners.name(pl.lang(p), species); }

    private int give(Player p, String species, int n) {
        ItemStack i = pl.spawners.item(p, species, 1);
        int rest = 0;
        for (int left = n; left > 0; ) { int k = Math.min(left, i.getMaxStackSize()); ItemStack c = i.clone(); c.setAmount(k); for (ItemStack x : p.getInventory().addItem(c).values()) rest += x.getAmount(); left -= k; }
        return rest;
    }

    /** The item never reached the player. It waits again only when the storage really let it go. */
    private void lost(String op, UUID player, String species, int n) {
        pl.insist(() -> pl.store.known(op)).whenComplete((k, e) -> pl.sync(() -> { if (Boolean.TRUE.equals(k)) back(op, player, species, n); release(); }));
    }
    private void back(String op, UUID player, String species, int n) { watch(personal("return:" + op, "spawner-return", w -> w.deliver(new Delivery("return:" + op, player, species, n, w.now))), "Spawner return " + op); }

    /** Takes spawner items from the hand before a change. The ticket gives them back when the change is refused. */
    public String taken(Player p, String species, int n, Runnable remove) {
        String op = "put:" + UUID.randomUUID();
        line("P", op, p.getUniqueId(), species, n);
        remove.run();
        p.saveData();
        line("OK", op);
        outstanding++;
        return op;
    }
    /** Ends a ticket of {@link #taken}: kept is null when nobody knows whether the change was stored. */
    public void settled(String op, UUID player, String species, int n, Boolean kept) {
        if (Boolean.TRUE.equals(kept)) { release(); return; }
        Runnable undo = () -> { back(op, player, species, n); line("END", op); release(); Bukkit.getScheduler().runTaskLater(pl, () -> { Player p = Bukkit.getPlayer(player); if (p != null) deliver(p, true); }, 10); };
        if (kept != null) { undo.run(); return; }
        pl.insist(() -> pl.store.known(op)).whenComplete((k, e) -> pl.sync(() -> { if (Boolean.TRUE.equals(k)) release(); else undo.run(); }));
    }

    // ------------------------------------------------------------------ recovery

    public void recover() {
        List<String> lines = leftovers;
        leftovers = List.of();
        Map<String, Long> kills = new LinkedHashMap<>();
        Map<String, UUID> who = new HashMap<>();
        Map<String, Batch> blocks = new LinkedHashMap<>();
        Map<String, UUID> where = new HashMap<>();
        Map<String, String[]> moves = new LinkedHashMap<>();
        Set<String> ok = new LinkedHashSet<>(), end = new LinkedHashSet<>();
        for (String l : lines) {
            String[] c = l.split("\\|", -1);
            switch (c[0]) {
                case "M" -> { kills.merge(c[1], Long.parseLong(c[3]), Long::sum); who.put(c[1], UUID.fromString(c[2])); }
                case "C" -> { blocks.computeIfAbsent(c[1], Batch::new).sums.merge(c[3] + ":" + c[4], Long.parseLong(c[5]), Long::sum); where.put(c[1], UUID.fromString(c[2])); }
                case "W", "S", "P" -> moves.put(c[1], c);
                case "OK" -> ok.add(c[1]);
                case "END" -> end.add(c[1]);
                default -> { }
            }
        }
        kills.forEach((op, n) -> watch(personal(op, "kills", w -> w.add(who.get(op), n, "kills")), "MobCoins " + op));
        blocks.forEach((op, b) -> { if (pl.store.island(where.get(op)) != null) cube(where.get(op), b); });
        for (String[] c : moves.values()) {
            if (c[0].equals("W")) {
                Play.Challenge ch = pl.cfg.play.challenges.get(c[3]);
                UUID island = UUID.fromString(c[2]);
                if (ch == null || pl.store.island(island) == null) { pl.getLogger().warning("Dungeon win " + c[1] + " of " + island + " cannot be stored, the challenge or the island is gone: " + c[3]); continue; }
                book(c[1], island, ch, new Play.Tier(0, 0, Long.parseLong(c[6]), Long.parseLong(c[7]), 0), split(c[4]), split(c[5]).stream().map(UUID::fromString).toList());
                continue;
            }
            UUID player = UUID.fromString(c[2]);
            int n = Integer.parseInt(c[4]);
            if (c[0].equals("S") && !ok.contains(c[1])) { outstanding++; lost(c[1], player, c[3], n); }
            if (c[0].equals("P") && ok.contains(c[1]) && !end.contains(c[1])) { outstanding++; pl.insist(() -> pl.store.known(c[1])).whenComplete((k, e) -> pl.sync(() -> { if (Boolean.FALSE.equals(k)) back(c[1], player, c[3], n); release(); })); }
        }
        recovered = true;
        tidy();
    }
    private static List<String> split(String s) { return s.isEmpty() ? List.of() : List.of(s.split(",")); }
}
