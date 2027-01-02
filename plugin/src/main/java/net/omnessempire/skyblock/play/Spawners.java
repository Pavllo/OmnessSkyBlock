package net.omnessempire.skyblock.play;

import com.destroystokyo.paper.event.entity.PreSpawnerSpawnEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.config.Play;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.IslandState.Spawner;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.data.Store;
import net.omnessempire.skyblock.data.Store.Tx;
import net.omnessempire.skyblock.game.Game;
import net.omnessempire.skyblock.game.Perm;
import net.omnessempire.skyblock.game.PlayRules;
import net.omnessempire.skyblock.msg.Messages.Raw;
import net.omnessempire.skyblock.world.Worlds;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.persistence.PersistentDataType;

/** Spawner blocks with an amount. The storage knows every block, the vanilla spawner inside only shows the species. */
public final class Spawners implements Listener {
    private record Due(UUID island, String spot) {}
    private final OmnessSkyBlock pl;
    private final NamespacedKey kind, code;
    private final Map<String, Long> timers = new HashMap<>();
    private final Map<String, String> states = new HashMap<>();
    private final Map<String, TextDisplay> labels = new HashMap<>();
    private final Deque<Due> queue = new ArrayDeque<>();
    /** Blocks with a change on its way to the storage. */
    private final Set<String> busy = new HashSet<>();

    public Spawners(OmnessSkyBlock pl) { this.pl = pl; kind = new NamespacedKey(pl, "spawner_species"); code = new NamespacedKey(pl, "spawner_code"); }

    private boolean on() { return pl.cfg.on("spawner-stacks"); }

    // ------------------------------------------------------------------ places and items

    public String spot(Block b) { Worlds.Kind k = pl.worlds.kind(b.getWorld()); return k == null || k == Worlds.Kind.GARDEN ? null : k + ":" + b.getX() + ":" + b.getY() + ":" + b.getZ(); }
    public Block block(String spot) {
        String[] p = spot.split(":");
        World w = switch (p[0]) { case "ISLAND" -> pl.worlds.islands; case "NETHER" -> pl.worlds.nether; default -> pl.worlds.end; };
        return w == null ? null : w.getBlockAt(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
    }

    public Raw name(String lang, String species) { Play.Species s = pl.cfg.play.species.get(species); return s != null ? new Raw(s.name().get(lang)) : pl.msg.label(lang, species); }

    public ItemStack item(Player p, String species, int n) {
        ItemStack i = new ItemStack(Material.SPAWNER, n);
        String lang = pl.cfg.defaultLang;
        i.editMeta(m -> {
            m.getPersistentDataContainer().set(kind, PersistentDataType.STRING, species);
            List<Component> l = new ArrayList<>(pl.msg.lines(lang, "spawner.item", "mob", name(lang, species)));
            m.displayName(l.removeFirst().decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            m.lore(l.stream().map(c -> c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE)).toList());
            m.addItemFlags(ItemFlag.values());
        });
        return i;
    }

    /** Species of a spawner item, also of one from another source. Null when it is empty or no spawner. */
    public String species(ItemStack i) {
        if (i == null || i.getType() != Material.SPAWNER) return null;
        String s = i.getPersistentDataContainer().get(kind, PersistentDataType.STRING);
        if (s != null) return s;
        return i.getItemMeta() instanceof BlockStateMeta m && m.hasBlockState() && m.getBlockState() instanceof CreatureSpawner c && c.getSpawnedType() != null ? c.getSpawnedType().name() : null;
    }

    private void write(Block b, Spawner s) {
        if (b.getType() != Material.SPAWNER) b.setType(Material.SPAWNER, false);
        if (!(b.getState() instanceof CreatureSpawner c)) return;
        try { c.setSpawnedType(EntityType.valueOf(s.species())); } catch (IllegalArgumentException e) { pl.getLogger().warning("Unknown spawner species " + s.species()); }
        c.getPersistentDataContainer().set(code, PersistentDataType.STRING, s.code());
        c.update(true, false);
    }

    // ------------------------------------------------------------------ changes

    public void buy(Player p, String op, String species, int n, Runnable then) {
        pl.act(p, op, "spawner-buy", t -> PlayRules.buySpawner(t, pl.cfg, species, n, "buy:" + UUID.randomUUID()), d -> {
            pl.report(p, "spawner.bought", pl.cfg.play.sale(species) == null ? 0 : pl.cfg.play.sale(species).price() * n, 0, Map.of(), 0, 0, Map.of(), "mob", name(pl.lang(p), species), "amount", (long) n);
            pl.sound(p, true);
            pl.payouts.deliver(p, true);
            then.run();
        });
    }

    /** Takes items from the hand, runs the change and gives the items back when it was refused. */
    private void put(Player p, IslandState s, String spot, String species, int n, EquipmentSlot hand, java.util.function.Consumer<Tx> f, Runnable done) {
        if (!busy.add(spot)) return;
        String op;
        try { op = pl.payouts.taken(p, species, n, () -> { ItemStack i = p.getInventory().getItem(hand); i.setAmount(i.getAmount() - n); p.getInventory().setItem(hand, i); }); }
        catch (Reject e) { busy.remove(spot); pl.fail(p, e); return; }
        pl.change(s.id, op, "spawner-put", p.getUniqueId(), t -> { f.accept(t); return null; }).whenComplete((v, e) -> pl.sync(() -> {
            busy.remove(spot);
            boolean unclear = e instanceof Store.Unavailable;
            pl.payouts.settled(op, p.getUniqueId(), species, n, e == null ? Boolean.TRUE : unclear ? null : Boolean.FALSE);
            if (e == null) done.run();
            else if (unclear) { pl.unsure(p); pl.insist(() -> pl.store.known(op)).thenAccept(k -> { if (k) pl.sync(done); }); }
            else pl.fail(p, e);
        }));
    }

    private void check(Player p, IslandState s, String species) {
        if (s == null || !s.members.containsKey(p.getUniqueId())) throw new Reject("not-here");
        if (!Perm.can(s, p.getUniqueId(), Perm.SPAWNERS)) throw new Reject("no-permission");
        if (species == null) throw new Reject("spawner-empty");
        PlayRules.unlocked(s, species);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onPlace(BlockPlaceEvent e) {
        Block b = e.getBlock();
        String spot = b.getType() == Material.SPAWNER ? spot(b) : null;
        if (spot == null || !on()) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        String species = species(e.getItemInHand());
        IslandState s = pl.worlds.zone(b);
        try {
            check(p, s, species);
            if (e.getItemInHand().getAmount() < 1) return;
            int n = p.isSneaking() ? Math.min(e.getItemInHand().getAmount(), pl.cfg.play.maxSpawnerStack) : 1;
            String c = UUID.randomUUID().toString().substring(0, 18);
            // The event is cancelled, so the item is taken right after it.
            EquipmentSlot hand = e.getHand();
            Bukkit.getScheduler().runTask(pl, () -> {
                if (!p.isOnline() || !species.equals(species(p.getInventory().getItem(hand))) || p.getInventory().getItem(hand).getAmount() < n || !b.isReplaceable() || pl.cubes.at(b) != null) return;
                put(p, s, spot, species, n, hand, t -> PlayRules.placeSpawner(t, pl.cfg, spot, species, n, c), () -> {
                    Material before = b.getType();
                    write(b, new Spawner(species, n, c));
                    pl.ranking.changed(s, b, before, Material.SPAWNER);
                    pl.say(p, "spawner.placed", "mob", name(pl.lang(p), species), "amount", (long) n);
                });
            });
        } catch (Reject x) { pl.fail(p, x); }
    }

    @EventHandler(priority = EventPriority.HIGH) public void onUse(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b == null || b.getType() != Material.SPAWNER || e.getAction() != Action.RIGHT_CLICK_BLOCK || !on()) return;
        String spot = spot(b);
        if (spot == null) return;
        ItemStack i = e.getItem();
        // The species of a block never changes, whatever item is used.
        if (i != null && i.getType().name().endsWith("_SPAWN_EGG")) e.setCancelled(true);
        if (e.useInteractedBlock() == Event.Result.DENY || e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        IslandState s = pl.worlds.zone(b);
        Spawner row = s == null ? null : s.spawners.get(spot);
        if (row == null || !s.members.containsKey(p.getUniqueId())) return;
        String species = species(i);
        if (species == null) { if (!p.isSneaking()) { e.setCancelled(true); pl.play.spawner(p, spot); } return; }
        e.setCancelled(true);
        if (!species.equals(row.species())) { if (!p.isSneaking()) pl.fail(p, new Reject("spawner-other")); return; }
        add(p, spot, p.isSneaking() ? i.getAmount() : 1, () -> { });
    }

    /** Adds units of the same species from the main hand. */
    public void add(Player p, String spot, int wish, Runnable then) {
        try {
            IslandState s = pl.own(p.getUniqueId());
            Spawner row = s.spawners.get(spot);
            ItemStack i = p.getInventory().getItemInMainHand();
            if (row == null) throw new Reject("changed");
            if (!row.species().equals(species(i))) throw new Reject("spawner-hand");
            check(p, s, row.species());
            int n = Math.min(Math.min(wish, i.getAmount()), pl.cfg.play.maxSpawnerStack - row.amount());
            if (n <= 0) throw new Reject("stack-full", "limit", pl.cfg.play.maxSpawnerStack);
            put(p, s, spot, row.species(), n, EquipmentSlot.HAND, t -> PlayRules.addSpawner(t, pl.cfg, spot, row.species(), n), () -> {
                IslandState now = pl.store.island(s.id);
                Spawner r = now == null ? null : now.spawners.get(spot);
                pl.bar(p, "spawner.count", "mob", name(pl.lang(p), row.species()), "amount", r == null ? 0L : r.amount());
                then.run();
            });
        } catch (Reject e) { pl.fail(p, e); }
    }

    public void take(Player p, String spot, int wish, Runnable then) {
        try {
            IslandState s = pl.own(p.getUniqueId());
            Spawner row = s.spawners.get(spot);
            if (row == null) throw new Reject("changed");
            if (!busy.add(spot)) return;
            int n = Math.min(wish, row.amount());
            String op = "lift:" + UUID.randomUUID();
            pl.change(s.id, op, "spawner-take", p.getUniqueId(), t -> PlayRules.takeSpawner(t, spot, n, "take:" + UUID.randomUUID())).whenComplete((left, e) -> pl.sync(() -> {
                busy.remove(spot);
                if (e != null) { if (e instanceof Store.Unavailable) pl.unsure(p); else pl.fail(p, e); return; }
                if (left == 0) gone(s, spot);
                pl.payouts.deliver(p, true);
                then.run();
            }));
        } catch (Reject e) { pl.fail(p, e); }
    }

    private void gone(IslandState s, String spot) {
        Block b = block(spot);
        timers.remove(spot); states.remove(spot);
        TextDisplay l = labels.remove(spot);
        if (l != null) l.remove();
        if (b != null && b.getChunk().isLoaded() && b.getType() == Material.SPAWNER) { b.setType(Material.AIR); pl.ranking.changed(s, b, Material.SPAWNER, Material.AIR); }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onBreak(BlockBreakEvent e) {
        if (e.getBlock().getType() != Material.SPAWNER) return;
        String spot = spot(e.getBlock());
        IslandState s = spot == null ? null : pl.worlds.zone(e.getBlock());
        if (s == null || !s.spawners.containsKey(spot)) return;
        e.setCancelled(true);
        if (!s.members.containsKey(e.getPlayer().getUniqueId())) { pl.fail(e.getPlayer(), new Reject("no-permission")); return; }
        take(e.getPlayer(), spot, Integer.MAX_VALUE, () -> { });
    }

    private void keep(List<Block> l) { l.removeIf(b -> { if (b.getType() != Material.SPAWNER) return false; String k = spot(b); IslandState s = k == null ? null : pl.worlds.zone(b); return s != null && s.spawners.containsKey(k); }); }
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true) public void onExplode(EntityExplodeEvent e) { keep(e.blockList()); }
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true) public void onBlockExplode(BlockExplodeEvent e) { keep(e.blockList()); }

    /** The vanilla spawner only shows its species. Until old blocks are recognised it keeps working as before. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onVanilla(PreSpawnerSpawnEvent e) {
        Block b = e.getSpawnerLocation().getBlock();
        if (!on() || spot(b) == null) return;
        IslandState s = pl.worlds.zone(b);
        if (s != null && !s.counters.containsKey(PlayRules.SCANNED)) return;
        e.setCancelled(true);
        e.setShouldAbortSpawn(true);
    }

    /** A crash can save a chunk earlier or later than the storage. The storage decides. */
    @EventHandler public void onLoad(ChunkLoadEvent e) { if (pl.ready && on() && pl.worlds.ours(e.getWorld()) && !e.getWorld().equals(pl.worlds.garden)) repair(e.getChunk()); }
    private void repair(Chunk c) {
        IslandState s = pl.worlds.cellOwner(c.getWorld(), c.getX() * 16 + 8, c.getZ() * 16 + 8);
        if (s == null || !s.status.equals("READY")) return;
        String w = pl.worlds.kind(c.getWorld()) + ":";
        for (BlockState b : c.getTileEntities(x -> x.getType() == Material.SPAWNER, false)) {
            if (!(b instanceof CreatureSpawner x) || !x.getPersistentDataContainer().has(code)) continue;
            String k = spot(b.getBlock());
            if (!s.spawners.containsKey(k) && !busy.contains(k)) { pl.getLogger().warning("Spawner " + k + " is not recorded any more and was removed"); b.getBlock().setType(Material.AIR, false); }
        }
        s.spawners.forEach((k, r) -> {
            if (!k.startsWith(w) || busy.contains(k)) return;
            Block b = block(k);
            if (b != null && b.getX() >> 4 == c.getX() && b.getZ() >> 4 == c.getZ() && b.getType() != Material.SPAWNER) { pl.getLogger().warning("Spawner " + k + " was missing and is back"); write(b, r); }
        });
    }
    public void repairLoaded() { if (on()) for (World w : Bukkit.getWorlds()) if (pl.worlds.ours(w) && !w.equals(pl.worlds.garden)) for (Chunk c : w.getLoadedChunks()) repair(c); }

    // ------------------------------------------------------------------ production

    public String state(String spot) { return states.getOrDefault(spot, "far"); }

    public void second() {
        scan();
        if (!on()) { labels.values().forEach(TextDisplay::remove); labels.clear(); return; }
        Map<UUID, List<Location>> near = new HashMap<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR || !pl.worlds.ours(p.getWorld()) || p.getWorld().equals(pl.worlds.garden)) continue;
            IslandState s = pl.worlds.zone(p.getLocation());
            if (s != null && !s.spawners.isEmpty()) near.computeIfAbsent(s.id, k -> new ArrayList<>()).add(p.getLocation());
        }
        long now = Bukkit.getCurrentTick();
        double range = (double) pl.cfg.play.playerRange * pl.cfg.play.playerRange;
        Set<String> seen = new HashSet<>();
        near.forEach((id, l) -> {
            IslandState s = pl.store.island(id);
            if (s == null || !s.status.equals("READY")) return;
            s.spawners.forEach((k, r) -> {
                Block b = block(k);
                if (b == null) return;
                Location at = b.getLocation().add(0.5, 0.5, 0.5);
                if (l.stream().noneMatch(x -> x.getWorld().equals(at.getWorld()) && x.distanceSquared(at) <= range) || !at.getWorld().isChunkLoaded(b.getX() >> 4, b.getZ() >> 4)) return;
                seen.add(k);
                label(k, at, r);
                Long due = timers.get(k);
                if (due == null) { timers.put(k, now + pl.cfg.play.interval * 20L); states.putIfAbsent(k, "ok"); }
                else if (due <= now) { timers.put(k, now + pl.cfg.play.interval * 20L); queue.add(new Due(id, k)); }
            });
        });
        // Nobody near: no production, and no time is saved up.
        timers.keySet().retainAll(seen); states.keySet().retainAll(seen);
        labels.entrySet().removeIf(x -> { if (seen.contains(x.getKey())) return false; x.getValue().remove(); return true; });
    }

    private void label(String k, Location at, Spawner r) {
        TextDisplay d = labels.get(k);
        if (d == null || !d.isValid()) {
            d = at.getWorld().spawn(at.clone().add(0, 0.9, 0), TextDisplay.class, x -> { x.setPersistent(false); x.setBillboard(org.bukkit.entity.Display.Billboard.VERTICAL); x.setViewRange(0.3f); });
            labels.put(k, d);
        }
        Component t = pl.msg.line(pl.cfg.defaultLang, "spawner.label", "mob", name(pl.cfg.defaultLang, r.species()), "amount", (long) r.amount());
        if (!t.equals(d.text())) d.text(t);
    }

    /** Every tick, a few spawners on the whole server. */
    public void tick() {
        for (int i = 0; i < pl.cfg.play.checksPerTick && !queue.isEmpty(); i++) {
            Due d = queue.poll();
            IslandState s = pl.store.island(d.island);
            Spawner r = s == null ? null : s.spawners.get(d.spot);
            if (r != null && on()) states.put(d.spot, produce(s, d.spot, r));
        }
    }

    private String produce(IslandState s, String spot, Spawner r) {
        Block b = block(spot);
        if (b == null || b.getType() != Material.SPAWNER) return "far";
        if (!s.unlocks.containsKey(r.species())) return "locked";
        Play.Species sp = pl.cfg.play.species.get(r.species());
        String env = sp == null ? "GROUND" : sp.environment();
        boolean stack = pl.cfg.on("mob-stacking");
        Location at = b.getLocation().add(0.5, 0, 0.5);
        int n = r.amount();
        if (stack) for (LivingEntity m; n > 0 && (m = pl.stacks.near(at, s.id, r.species(), "SPAWNER")) != null; ) { int k = pl.stacks.join(m, n); if (k == 0) break; n -= k; }
        while (n > 0) {
            int R = pl.cfg.play.mergeRadius;
            if (pl.stacks.entities(s.id) >= pl.cfg.play.islandMobs || b.getWorld().getNearbyEntities(at, R, R, R, x -> x.getType().name().equals(r.species()) && pl.stacks.managed(x)).size() >= pl.cfg.play.nearbyLimit) return "full";
            Block f = place(s, b, r.species(), env);
            if (f == null) return env.equals("WATER") ? "water" : env.equals("LAVA") ? "lava" : "space";
            int k = stack ? Math.min(n, pl.cfg.play.stackLimit(r.species())) : 1;
            if (!pl.stacks.create(f.getLocation().add(0.5, 0, 0.5), s.id, r.species(), "SPAWNER", k).isValid()) return "full";
            n -= k;
        }
        return "ok";
    }

    private Block place(IslandState s, Block b, String species, String env) {
        int r = pl.cfg.play.spawnRange;
        var dice = ThreadLocalRandom.current();
        for (int i = 0; i < 16; i++) {
            Block f = b.getRelative(dice.nextInt(-r, r + 1), dice.nextInt(-2, 3), dice.nextInt(-r, r + 1));
            if (pl.worlds.inside(s, f.getWorld(), f.getX(), f.getZ()) && f.getWorld().isChunkLoaded(f.getX() >> 4, f.getZ() >> 4) && Mobs.fits(f, species, env)) return f;
        }
        return null;
    }

    public void close() { labels.values().forEach(TextDisplay::remove); labels.clear(); }

    // ------------------------------------------------------------------ spawners from before

    private static final class Scan { UUID id; final Deque<int[]> todo = new ArrayDeque<>(); final Map<String, Spawner> found = new TreeMap<>(); boolean waiting; }
    private Scan scan;

    /** One chunk at a time, once for each island that existed before stacking. */
    private void scan() {
        if (!on() || !pl.store.available() || pl.frozen) return;
        if (scan == null) {
            IslandState s = pl.store.all().stream().filter(x -> x.status.equals("READY") && !x.counters.containsKey(PlayRules.SCANNED)).findFirst().orElse(null);
            if (s == null) return;
            scan = new Scan();
            scan.id = s.id;
            int r = Game.radius(s, pl.cfg), k = 0;
            for (World w : new World[]{pl.worlds.islands, pl.worlds.nether, pl.worlds.end}) {
                int i = k++;
                if (w == null) continue;
                int x = pl.worlds.centerX(w, s.grid), z = pl.worlds.centerZ(w, s.grid);
                for (int cx = x - r >> 4; cx <= x + r >> 4; cx++) for (int cz = z - r >> 4; cz <= z + r >> 4; cz++) if (w.isChunkGenerated(cx, cz)) scan.todo.add(new int[]{i, cx, cz});
            }
        }
        Scan c = scan;
        if (c.waiting) return;
        for (int i = 0; i < 8 && !c.todo.isEmpty(); i++) {
            int[] t = c.todo.poll();
            World w = t[0] == 0 ? pl.worlds.islands : t[0] == 1 ? pl.worlds.nether : pl.worlds.end;
            c.waiting = true;
            w.getChunkAtAsync(t[1], t[2], false).whenComplete((ch, e) -> pl.sync(() -> {
                IslandState s = pl.store.island(c.id);
                if (ch != null && s != null) for (BlockState b : ch.getTileEntities(x -> x.getType() == Material.SPAWNER, false))
                    if (b instanceof CreatureSpawner x && x.getSpawnedType() != null && !s.spawners.containsKey(spot(b.getBlock())) && pl.worlds.inside(s, w, b.getX(), b.getZ()))
                        c.found.put(spot(b.getBlock()), new Spawner(x.getSpawnedType().name(), 1, UUID.randomUUID().toString().substring(0, 18)));
                c.waiting = false;
            }));
            return;
        }
        c.waiting = true;
        IslandState s = pl.store.island(c.id);
        if (s == null) { scan = null; return; }
        pl.settle(c.id, "spawner-scan:" + c.id, "spawner-scan", null, t -> PlayRules.legacy(t, c.found)).whenComplete((v, e) -> pl.sync(() -> {
            scan = null;
            if (e != null) { pl.getLogger().severe("Old spawners of island " + c.id + " could not be recorded: " + e); return; }
            if (c.found.isEmpty()) return;
            pl.getLogger().info("Island " + c.id + ": " + c.found.size() + " older spawners were recorded, species " + new java.util.TreeSet<>(c.found.values().stream().map(Spawner::species).toList()));
            IslandState now = pl.store.island(c.id);
            if (now != null) now.spawners.forEach((k, r) -> { Block b = c.found.containsKey(k) ? block(k) : null; if (b != null && b.getWorld().isChunkLoaded(b.getX() >> 4, b.getZ() >> 4)) write(b, r); });
        }));
    }
}
