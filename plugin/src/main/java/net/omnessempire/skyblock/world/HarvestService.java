package net.omnessempire.skyblock.world;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntUnaryOperator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.api.CropHarvestEvent;
import net.omnessempire.skyblock.config.Settings;
import net.omnessempire.skyblock.config.Settings.Crop;
import net.omnessempire.skyblock.data.HarvestJournal;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.IslandState.PlotState;
import net.omnessempire.skyblock.data.IslandState.Tool;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.data.Store;
import net.omnessempire.skyblock.game.Game;
import net.omnessempire.skyblock.game.Game.Batch;
import net.omnessempire.skyblock.game.Perm;
import net.omnessempire.skyblock.msg.Messages.Unit;
import net.omnessempire.skyblock.rules.FarmLayout;
import net.omnessempire.skyblock.rules.FarmLayout.Edit;
import net.omnessempire.skyblock.rules.FarmLayout.Harvest;
import net.omnessempire.skyblock.rules.FarmLayout.Pos;
import net.omnessempire.skyblock.rules.GardenGrid;
import net.omnessempire.skyblock.world.GardenService.Spot;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * The one path for every harvest, by tool or by hand. World changes happen at once on the main thread, payouts are
 * collected for about a second, written to the journal immediately and stored as one operation.
 */
public final class HarvestService {
    private static final class Pending {
        final String id = "harvest:" + UUID.randomUUID();
        final UUID island, player;
        final Map<String, Long> plants = new LinkedHashMap<>(), products = new LinkedHashMap<>();
        long tool;
        boolean sent;
        Pending(UUID island, UUID player) { this.island = island; this.player = player; }
        void add(Map<String, Long> p, Map<String, Long> q, long t) { p.forEach((k, v) -> plants.merge(k, v, Long::sum)); q.forEach((k, v) -> products.merge(k, v, Long::sum)); tool += t; }
        Batch batch() { return new Batch(id, player, Map.copyOf(plants), new LinkedHashMap<>(products), tool); }
    }

    private final OmnessSkyBlock pl;
    private final Path file;
    public final HarvestJournal journal;
    private final Map<String, Pending> open = new LinkedHashMap<>();
    private final List<Pending> failed = new ArrayList<>();
    private final Map<UUID, Map<String, Long>> events = new HashMap<>();
    private final Map<UUID, Integer> lastSwing = new HashMap<>(), lastEvent = new HashMap<>(), lastMessage = new HashMap<>();
    private final Set<UUID> recovering = new HashSet<>();
    private int outstanding;
    private boolean recovered;
    private final NamespacedKey owner, island, serial;
    /** Replaced in tests. Returns 0..99 when asked for 100. */
    public IntUnaryOperator dice = n -> java.util.concurrent.ThreadLocalRandom.current().nextInt(n);

    public HarvestService(OmnessSkyBlock pl) throws IOException {
        this.pl = pl;
        file = pl.dataPath("data/journal.log");
        leftovers = HarvestJournal.leftovers(file);
        journal = new HarvestJournal(file);
        owner = new NamespacedKey(pl, "tool_owner"); island = new NamespacedKey(pl, "tool_island"); serial = new NamespacedKey(pl, "tool_serial");
    }
    private List<String> leftovers;

    // ------------------------------------------------------------------ journal

    /** Applies everything that was journaled but maybe not stored. Stored operations refuse the second payout. */
    public void recover() {
        List<String> lines = leftovers;
        leftovers = List.of();
        Map<String, Pending> m = new LinkedHashMap<>();
        Map<String, String[]> moves = new LinkedHashMap<>();
        Set<String> confirmed = new HashSet<>();
        for (String l : lines) {
            String[] c = l.split("\\|", -1);
            if (c[0].equals("H")) {
                Pending p = m.computeIfAbsent(c[1], k -> new Pending(UUID.fromString(c[2]), UUID.fromString(c[3])));
                p.add(Game.decode(c[4]), Game.decode(c[5]), Long.parseLong(c[6]));
            } else if (c[0].equals("OK")) confirmed.add(c[1]);
            else if (c[0].equals("D") || c[0].equals("G")) moves.put(c[1], c);
        }
        for (var e : m.entrySet()) {
            if (pl.store.island(e.getValue().island) == null) continue;
            outstanding++;
            Batch b = new Batch(e.getKey(), e.getValue().player, e.getValue().plants, e.getValue().products, e.getValue().tool);
            pl.settle(e.getValue().island, e.getKey(), "harvest", null, t -> Game.harvest(t, pl.cfg, b)).whenComplete((v, x) -> pl.sync(() -> {
                if (x != null) pl.getLogger().severe("Harvest " + e.getKey() + " could not be recovered: " + x);
                else if (v) pl.getLogger().info("Recovered harvest " + e.getKey());
                release();
            }));
        }
        pl.transfers.recover(moves, confirmed);
        recovered = true;
        tidy();
    }

    void hold() { outstanding++; }
    void release() { outstanding--; tidy(); }

    private void tidy() {
        if (!recovered || outstanding > 0 || !failed.isEmpty() || !open.isEmpty()) return;
        try { if (journal.size() > 0) journal.clear(); } catch (IOException e) { pl.getLogger().warning("Journal: " + e.getMessage()); }
    }

    // ------------------------------------------------------------------ harvest

    private boolean once(Player p) { return !Integer.valueOf(Bukkit.getCurrentTick()).equals(lastEvent.put(p.getUniqueId(), Bukkit.getCurrentTick())); }

    /** Returns true when the block belongs to a crop, whether or not something was picked. */
    public boolean harvest(Player p, Block b, boolean withTool) {
        Spot a = pl.garden.spot(b);
        if (a == null || a.layout() == null) return false;
        Pos root = a.layout().plant(a.x(), a.y(), a.z());
        if (root == null) return false;
        if (!once(p)) return true;
        try { swing(p, b, a, root, withTool); } catch (Reject e) { pl.fail(p, e); }
        return true;
    }

    private void swing(Player p, Block b, Spot a, Pos root, boolean withTool) {
        Settings c = pl.cfg;
        IslandState s = a.s();
        UUID u = p.getUniqueId();
        if (!pl.ready || !pl.store.available()) throw new Reject("storage");
        if (pl.frozen) throw new Reject("maintenance");
        if (!s.members.containsKey(u) || !Perm.can(s, u, Perm.HARVEST)) throw new Reject("no-permission");
        if (p.getGameMode() != GameMode.SURVIVAL) return;
        Crop crop = c.crops.get(a.layout().id);
        if (!crop.enabled()) throw new Reject("crop-off");
        Tool tool = s.tool(u);
        int now = Bukkit.getCurrentTick();
        if (withTool) {
            if (now - lastSwing.getOrDefault(u, -1000) < c.toolTicks) return;
        }
        int ox = pl.garden.ox(s) + GardenGrid.minX(a.plot()), oz = pl.garden.oz(s) + GardenGrid.minZ(a.plot());
        FarmLayout.Blocks blocks = pl.garden.blocks(ox, oz);
        if (!a.layout().harvest(blocks, root).mature()) { pl.bar(p, "not-ripe", "crop", crop.id()); return; }
        int mode = withTool && c.coverage.enabled() ? Math.min(tool.mode(), tool.coverage()) : 0;
        List<Pos> hit = new ArrayList<>();
        List<Harvest> result = new ArrayList<>();
        long amount = 0;
        for (Pos r : a.layout().targets(root, mode)) {
            if (!b.getWorld().isChunkLoaded(ox + r.x() >> 4, oz + r.z() >> 4)) continue;
            Harvest h = a.layout().harvest(blocks, r);
            if (!h.mature()) continue;
            hit.add(r); result.add(h);
            amount += (long) h.units() * crop.yield();
        }
        int chance = withTool && c.bounty.enabled() ? (int) c.bounty.values()[Math.min(tool.bounty(), c.bounty.values().length - 1)] : 0;
        if (chance > 0) for (int i = 0; i < hit.size(); i++) if (dice.applyAsInt(100) < chance) amount++;
        long waiting = open.values().stream().filter(x -> x.island.equals(s.id)).mapToLong(x -> x.products.getOrDefault(crop.product(), 0L)).sum() + inFlight.getOrDefault(s.id + crop.product(), 0L);
        if (s.stock(crop.product()) + waiting + amount > Game.capacity(s, c)) throw new Reject("stock-full");
        CropHarvestEvent ev = new CropHarvestEvent(p, b, crop.id(), hit.size());
        Bukkit.getPluginManager().callEvent(ev);
        if (ev.isCancelled()) return;
        Pending q = open.computeIfAbsent(s.id + ":" + u, k -> new Pending(s.id, u));
        Map<String, Long> plants = Map.of(crop.id(), (long) hit.size()), products = Map.of(crop.product(), amount);
        long byTool = withTool ? hit.size() : 0;
        try { journal.append(String.join("|", "H", q.id, s.id.toString(), u.toString(), Game.encode(plants), Game.encode(products), "" + byTool)); }
        catch (IOException e) { pl.getLogger().severe("Journal cannot be written: " + e.getMessage()); throw new Reject("storage"); }
        for (int i = 0; i < hit.size(); i++) {
            List<Edit> edits = result.get(i).edits(), bare = c.on("garden-auto-replant") ? null : a.layout().bare(hit.get(i));
            pl.garden.apply(ox, oz, bare != null ? bare : edits);
            if (c.on("particles")) b.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, ox + hit.get(i).x() + 0.5, pl.worlds.ground + hit.get(i).y() + 0.6, oz + hit.get(i).z() + 0.5, 2, 0.2, 0.2, 0.2);
        }
        q.add(plants, products, byTool);
        if (withTool) lastSwing.put(u, now);
        if (c.on("sounds")) p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_CROP_BREAK, 0.5f, 1.1f);
        // The first swing answers at once, later ones are summed.
        if (now - lastMessage.getOrDefault(u, -1000) >= c.toolActionbar) flush(s.id + ":" + u);
    }

    /** Plants an empty cell of an active farm when manual sowing is on. */
    public boolean sow(Player p, Block soil) {
        Spot a = pl.garden.spot(soil);
        if (a == null || a.layout() == null || !pl.cfg.on("garden-manual-sowing") || pl.frozen || !pl.ready) return false;
        Pos r = a.layout().plant(a.x(), a.y() + 1, a.z());
        if (r == null || r.y() != a.y() + 1 || a.layout().bare(r) == null || !soil.getRelative(0, 1, 0).getType().isAir()) return false;
        if (!Perm.can(a.s(), p.getUniqueId(), Perm.HARVEST) || p.getGameMode() != GameMode.SURVIVAL) return false;
        if (!pl.cfg.crops.get(a.layout().id).enabled()) return false;
        pl.garden.apply(pl.garden.ox(a.s()) + GardenGrid.minX(a.plot()), pl.garden.oz(a.s()) + GardenGrid.minZ(a.plot()), a.layout().young(r));
        return true;
    }

    // ------------------------------------------------------------------ mission events

    /** Successful action outside the garden, collected like a harvest. */
    public void event(Player p, String type, String key, long n) {
        IslandState s = pl.store == null ? null : pl.store.ofPlayer(p.getUniqueId());
        if (s == null || n <= 0 || !pl.cfg.on("mission-system") || p.getGameMode() != GameMode.SURVIVAL) return;
        events.computeIfAbsent(p.getUniqueId(), k -> new LinkedHashMap<>()).merge(type + "|" + key, n, Long::sum);
    }

    // ------------------------------------------------------------------ flush

    private final Map<String, Long> inFlight = new HashMap<>();

    public void flush() { for (String k : List.copyOf(open.keySet())) flush(k); sendEvents(); }

    private void flush(String key) {
        Pending q = open.remove(key);
        if (q != null) send(q);
    }

    private void send(Pending q) {
        outstanding++;
        if (!q.sent) { q.sent = true; q.products.forEach((k, v) -> inFlight.merge(q.island + k, v, Long::sum)); }
        Batch b = q.batch();
        lastMessage.put(q.player, Bukkit.getCurrentTick());
        pl.store.change(q.island, q.id, "harvest", q.player, t -> Game.harvest(t, pl.cfg, b)).whenComplete((v, e) -> pl.sync(() -> {
            outstanding--;
            if (e instanceof Store.Unavailable) { failed.add(q); return; }
            if (e != null && !(e instanceof Reject)) pl.getLogger().severe("Harvest " + q.id + " of " + q.player + " could not be stored: " + q.products);
            q.products.forEach((k, n) -> inFlight.computeIfPresent(q.island + k, (x, o) -> o - n <= 0 ? null : o - n));
            tidy();
            Player p = Bukkit.getPlayer(q.player);
            if (e != null || p == null) return;
            String lang = pl.lang(p);
            if (b.products().size() == 1 && v.xp() == 0) { b.products().forEach((k, n) -> pl.bar(p, "harvest", "amount", n, "product", k)); return; }
            List<Component> l = new ArrayList<>();
            b.products().forEach((k, n) -> l.add(pl.msg.line(lang, "harvest-part", "amount", n, "product", k)));
            Component c = Component.textOfChildren(pl.msg.line(lang, "harvest-start"), pl.msg.join(lang, l));
            if (v.xp() > 0) c = Component.textOfChildren(c, pl.msg.line(lang, "harvest-xp", "amount", v.xp(), "xp", "xp"));
            p.sendActionBar(c);
        }));
    }

    public void second() {
        if (pl.store.available() && !pl.frozen) { List<Pending> l = List.copyOf(failed); failed.clear(); l.forEach(this::send); }
        int now = Bukkit.getCurrentTick();
        for (var e : List.copyOf(open.entrySet())) if (now - lastMessage.getOrDefault(e.getValue().player, -1000) >= pl.cfg.toolActionbar) flush(e.getKey());
        sendEvents();
    }

    private void sendEvents() {
        if (pl.frozen || !pl.store.available()) return;
        for (var e : List.copyOf(events.entrySet())) {
            events.remove(e.getKey());
            IslandState s = pl.store.ofPlayer(e.getKey());
            if (s != null) pl.settle(s.id, UUID.randomUUID().toString(), "progress", e.getKey(), t -> e.getValue().forEach((k, n) -> Game.event(t, pl.cfg, e.getKey(), k.split("\\|")[0], k.split("\\|")[1], n)));
        }
    }

    public void shutdown() {
        sendEvents();
        failed.addAll(open.values());
        open.clear();
        // Anything still open stays in the journal. The next start repeats it, stored operations refuse a second payout.
        // After a move to another storage that start already uses the new one, so nothing more is written here.
        boolean ok = outstanding <= 0 && (!pl.frozen || failed.isEmpty());
        List<java.util.concurrent.CompletableFuture<?>> l = new ArrayList<>();
        if (!pl.frozen) for (Pending q : failed) { Batch b = q.batch(); l.add(pl.store.change(q.island, q.id, "harvest", q.player, t -> Game.harvest(t, pl.cfg, b))); }
        for (var f : l) try { f.get(20, java.util.concurrent.TimeUnit.SECONDS); } catch (Exception e) { ok &= e.getCause() instanceof Reject; }
        pl.store.flush();
        try { if (ok) journal.clear(); journal.close(); } catch (IOException e) { pl.getLogger().warning("Journal: " + e.getMessage()); }
    }

    // ------------------------------------------------------------------ OmniTool item

    public boolean isTool(ItemStack i) { return i != null && i.getType() == Material.DIAMOND_HOE && i.getPersistentDataContainer().has(owner); }

    /** Identity comes from the hidden fields and the stored serial number, never from name or description. */
    public boolean valid(Player p, ItemStack i) {
        if (!isTool(i) || !pl.ready) return false;
        IslandState s = pl.store.ofPlayer(p.getUniqueId());
        if (s == null) return false;
        var d = i.getPersistentDataContainer();
        Tool t = s.tool(p.getUniqueId());
        return p.getUniqueId().toString().equals(d.get(owner, PersistentDataType.STRING)) && s.id.toString().equals(d.get(island, PersistentDataType.STRING)) && t.issued() && Integer.valueOf(t.serial()).equals(d.get(serial, PersistentDataType.INTEGER));
    }

    public ItemStack item(Player p, IslandState s) {
        Tool t = s.tool(p.getUniqueId());
        String lang = pl.lang(p);
        ItemStack i = new ItemStack(Material.DIAMOND_HOE);
        i.editMeta(m -> {
            m.displayName(pl.msg.line(lang, "tool.name").decoration(TextDecoration.ITALIC, false));
            m.lore(pl.msg.lines(lang, "tool.lore", "mode", mode(t.mode()), "harvests", t.harvests()).stream().map(c -> c.decoration(TextDecoration.ITALIC, false)).toList());
            m.setUnbreakable(true);
            m.setEnchantmentGlintOverride(true);
            m.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE);
            m.getPersistentDataContainer().set(owner, PersistentDataType.STRING, p.getUniqueId().toString());
            m.getPersistentDataContainer().set(island, PersistentDataType.STRING, s.id.toString());
            m.getPersistentDataContainer().set(serial, PersistentDataType.INTEGER, t.serial());
        });
        return i;
    }

    public static String mode(int m) { return m == 0 ? "mode-single" : m == 1 ? "mode-row" : "mode-square"; }

    /** Issues a new serial number, so every older copy stops working. */
    public void issue(Player p, String op) {
        if (p.getInventory().firstEmpty() < 0) { pl.fail(p, new Reject("inventory-full")); return; }
        pl.act(p, op, "tool", t -> { Game.issueTool(t, pl.cfg); return t.s; }, s -> { removeTools(p); give(p, s); pl.say(p, "tool.issued"); pl.sound(p, true); });
    }

    private void give(Player p, IslandState s) { if (!p.getInventory().addItem(item(p, s)).isEmpty()) pl.say(p, "tool.waiting", "command", "/omnitool"); }

    public void removeTools(Player p) {
        for (int k = 0; k < p.getInventory().getSize(); k++) if (isTool(p.getInventory().getItem(k))) p.getInventory().setItem(k, null);
        if (isTool(p.getItemOnCursor())) p.setItemOnCursor(null);
    }

    public boolean hasTool(Player p) { for (ItemStack i : p.getInventory().getContents()) if (valid(p, i)) return true; return valid(p, p.getItemOnCursor()); }

    /** Removes outdated and extra copies and refreshes the description of the valid one. */
    public void checkTools(Player p) {
        if (!pl.ready) return;
        IslandState s = pl.store.ofPlayer(p.getUniqueId());
        boolean found = false;
        for (int k = 0; k < p.getInventory().getSize(); k++) {
            ItemStack i = p.getInventory().getItem(k);
            if (!isTool(i)) continue;
            if (found || !valid(p, i)) p.getInventory().setItem(k, null);
            else { found = true; ItemStack n = item(p, s); if (!n.equals(i)) p.getInventory().setItem(k, n); }
        }
    }

    /** After death the same serial comes back, no second copy is possible. */
    public void respawned(Player p) {
        IslandState s = pl.ready ? pl.store.ofPlayer(p.getUniqueId()) : null;
        if (s == null || !pl.cfg.on("omnitool") || !s.tool(p.getUniqueId()).issued() || hasTool(p) || !lostOnDeath.remove(p.getUniqueId())) return;
        give(p, s);
    }
    public final Set<UUID> lostOnDeath = new HashSet<>();

    public void nextMode(Player p) {
        pl.act(p, "tool-mode", t -> { int m = Game.toolMode(t, pl.cfg); return Map.entry(m, t.s); }, r -> {
            checkTools(p);
            pl.bar(p, r.getKey() == 1 ? "tool.switch-row" : "switch", "tool", "omnitool", "mode", mode(r.getKey()), "size", r.getKey() == 0 ? 1 : 3);
        });
    }

    public void quit(UUID u) { lastSwing.remove(u); lastEvent.remove(u); lastMessage.remove(u); }

    public static Unit unit(String k, long n) { return new Unit(k, n); }
    public boolean idle() { return open.isEmpty() && failed.isEmpty() && outstanding == 0; }
}
