package net.omnessempire.skyblock.play;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.config.Play;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.IslandState.Cube;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.game.Perm;
import net.omnessempire.skyblock.game.PlayRules;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;

/** Mining cubes of an island. The product goes into the storage of the cube and never falls on the ground. */
public final class Cubes implements Listener {
    private record Key(UUID island, String cube) {}
    private record Preview(String cube, int side, long until) {}
    private final OmnessSkyBlock pl;
    private final NamespacedKey mark;
    /** Empty cells of cubes near players, with the time of their return. */
    private final Map<Key, TreeMap<Integer, Long>> empty = new HashMap<>();
    private final Map<UUID, Preview> previews = new HashMap<>();

    public Cubes(OmnessSkyBlock pl) { this.pl = pl; mark = new NamespacedKey(pl, "cubes"); }

    private boolean on() { return pl.cfg.on("mining-cubes"); }

    // ------------------------------------------------------------------ geometry

    private static boolean inside(int[] c, int side, int x, int y, int z, int m) { return x >= c[0] - m && x < c[0] + side + m && y >= c[1] - m && y < c[1] + side + m && z >= c[2] - m && z < c[2] + side + m; }

    private Map.Entry<String, Cube> find(Block b, int margin) {
        if (pl.store == null || !pl.worlds.islands.equals(b.getWorld())) return null;
        IslandState s = pl.worlds.cellOwner(b.getWorld(), b.getX(), b.getZ());
        if (s != null) for (var e : s.cubes.entrySet()) if (e.getValue().placed() && inside(PlayRules.corner(e.getValue().spot()), e.getValue().side(), b.getX(), b.getY(), b.getZ(), margin)) return e;
        return null;
    }
    /** Cube that owns this block, or null. */
    public String at(Block b) { var e = find(b, 0); return e == null ? null : e.getKey(); }

    private static int cell(int[] c, int side, Block b) { return b.getX() - c[0] + side * (b.getZ() - c[2] + side * (b.getY() - c[1])); }
    private static Block block(World w, int[] c, int side, int i) { return w.getBlockAt(c[0] + i % side, c[1] + i / side / side, c[2] + i / side % side); }

    private Material roll(Cube c) {
        Map<String, Integer> w = pl.cfg.play.quality.get(Math.min(c.quality(), pl.cfg.play.quality.size() - 1));
        int r = ThreadLocalRandom.current().nextInt(100);
        for (var e : w.entrySet()) { r -= e.getValue(); if (r < 0) return Material.valueOf(e.getKey()); }
        return Material.STONE;
    }

    // ------------------------------------------------------------------ placing

    public void preview(Player p, String id) {
        try {
            IslandState s = pl.own(p.getUniqueId());
            Cube c = s.cubes.get(id);
            if (c == null || c.placed()) throw new Reject("changed");
            if (!Perm.can(s, p.getUniqueId(), Perm.CUBE_MANAGE) || !Perm.can(s, p.getUniqueId(), Perm.BUILD)) throw new Reject("no-permission");
            p.closeInventory();
            previews.put(p.getUniqueId(), new Preview(id, c.side(), System.currentTimeMillis() + 60_000));
            pl.say(p, "cube.preview", "seconds", 60L);
        } catch (Reject e) { pl.fail(p, e); }
    }

    /** Lowest corner for the block the player looks at. */
    private int[] target(Player p, int side) {
        Block b = p.getTargetBlockExact(12);
        return b == null ? null : new int[]{b.getX() - side / 2, b.getY() + 1, b.getZ() - side / 2};
    }

    /** Reason why a cube cannot stand here, or null. */
    private String problem(Player p, IslandState s, int[] c, int side) {
        World w = pl.worlds.islands;
        if (c == null || !p.getWorld().equals(w)) return "cube-look";
        int m = pl.cfg.play.cubeMargin;
        for (int[] q : new int[][]{{c[0] - m, c[2] - m}, {c[0] + side - 1 + m, c[2] + side - 1 + m}}) { IslandState z = pl.worlds.zone(w, q[0], q[1]); if (z == null || !z.id.equals(s.id)) return "cube-border"; }
        if (c[1] + side + m >= w.getMaxHeight()) return "cube-border";
        for (int x = c[0] - m; x < c[0] + side + m; x++) for (int z = c[2] - m; z < c[2] + side + m; z++) for (int y = c[1]; y < c[1] + side + m; y++) if (!w.isChunkLoaded(x >> 4, z >> 4) || !w.getBlockAt(x, y, z).getType().isAir()) return "cube-blocked";
        for (Cube o : s.cubes.values()) if (o.placed() && PlayRules.overlap(PlayRules.corner(o.spot()), o.side(), c, side, m)) return "cube-blocked";
        return w.getNearbyEntities(new org.bukkit.util.BoundingBox(c[0], c[1], c[2], c[0] + side, c[1] + side, c[2] + side), e -> e instanceof org.bukkit.entity.LivingEntity).isEmpty() ? null : "cube-entity";
    }

    private void draw() {
        long now = System.currentTimeMillis();
        previews.entrySet().removeIf(e -> {
            Player p = Bukkit.getPlayer(e.getKey());
            IslandState s = p == null ? null : pl.store.ofPlayer(e.getKey());
            Preview v = e.getValue();
            if (p == null || s == null || !s.cubes.containsKey(v.cube) || s.cubes.get(v.cube).placed()) return true;
            if (v.until < now) { pl.say(p, "cube.expired"); return true; }
            int[] c = target(p, v.side);
            String bad = problem(p, s, c, v.side);
            pl.bar(p, bad == null ? "cube.free" : "reject." + bad);
            if (c == null || !p.getWorld().equals(pl.worlds.islands)) return false;
            var dust = new Particle.DustOptions(bad == null ? Color.LIME : Color.RED, 1f);
            for (double t = 0; t <= v.side; t += 0.5) for (int a = 0; a <= 1; a++) for (int b = 0; b <= 1; b++) {
                double x = a * v.side, y = b * v.side;
                p.spawnParticle(Particle.DUST, c[0] + t, c[1] + x, c[2] + y, 1, 0, 0, 0, 0, dust);
                p.spawnParticle(Particle.DUST, c[0] + x, c[1] + t, c[2] + y, 1, 0, 0, 0, 0, dust);
                p.spawnParticle(Particle.DUST, c[0] + x, c[1] + y, c[2] + t, 1, 0, 0, 0, 0, dust);
            }
            return false;
        });
    }

    @EventHandler(priority = EventPriority.LOWEST) public void onConfirm(PlayerInteractEvent e) {
        Preview v = previews.get(e.getPlayer().getUniqueId());
        if (v == null || e.getAction() == Action.PHYSICAL) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (e.getAction().isRightClick()) { previews.remove(p.getUniqueId()); pl.say(p, "cube.cancelled"); return; }
        try {
            IslandState s = pl.own(p.getUniqueId());
            int[] c = target(p, v.side);
            String bad = problem(p, s, c, v.side);
            if (bad != null) throw new Reject(bad);
            previews.remove(p.getUniqueId());
            String spot = "ISLAND:" + c[0] + ":" + c[1] + ":" + c[2];
            pl.act(p, "cube-place", t -> PlayRules.placeCube(t, pl.cfg, v.cube, spot), n -> { build(s.id, v.cube, n); pl.say(p, "cube.placed", "side", n.side()); pl.sound(p, true); });
        } catch (Reject x) { pl.fail(p, x); }
    }

    private void build(UUID island, String id, Cube c) {
        int[] at = PlayRules.corner(c.spot());
        World w = pl.worlds.islands;
        for (int i = 0; i < c.side() * c.side() * c.side(); i++) { Block b = block(w, at, c.side(), i); if (b.getType().isAir()) b.setType(roll(c), false); }
        mark(at, c.side(), id + ":" + c.spot() + ":" + c.side(), true);
        empty.put(new Key(island, id), new TreeMap<>());
    }

    /** The chunk remembers its cubes, so blocks left by a crash can never be mined as ordinary ore. */
    private void mark(int[] c, int side, String text, boolean add) {
        for (int cx = c[0] >> 4; cx <= c[0] + side - 1 >> 4; cx++) for (int cz = c[2] >> 4; cz <= c[2] + side - 1 >> 4; cz++) {
            var d = pl.worlds.islands.getChunkAt(cx, cz).getPersistentDataContainer();
            java.util.Set<String> l = new java.util.TreeSet<>(List.of(d.getOrDefault(mark, PersistentDataType.STRING, "").split(";")));
            l.remove("");
            if (add) l.add(text); else l.remove(text);
            if (l.isEmpty()) d.remove(mark); else d.set(mark, PersistentDataType.STRING, String.join(";", l));
        }
    }

    public void lift(Player p, String op, String id, Runnable then) {
        IslandState s = pl.store.ofPlayer(p.getUniqueId());
        if (s == null) return;
        Cube old = s.cubes.get(id);
        if (old == null || !old.placed()) { pl.fail(p, new Reject("changed")); return; }
        pl.worlds.islands.getChunkAtAsync(PlayRules.corner(old.spot())[0] >> 4, PlayRules.corner(old.spot())[2] >> 4).thenAccept(x -> pl.sync(() ->
                pl.act(p, op, "cube-lift", t -> PlayRules.liftCube(t, id), c -> {
                    int[] at = PlayRules.corner(c.spot());
                    for (int i = 0; i < c.side() * c.side() * c.side(); i++) block(pl.worlds.islands, at, c.side(), i).setType(Material.AIR, false);
                    mark(at, c.side(), id + ":" + c.spot() + ":" + c.side(), false);
                    empty.remove(new Key(s.id, id));
                    pl.say(p, "cube.lifted");
                    then.run();
                })));
    }

    @EventHandler public void onLoad(ChunkLoadEvent e) { if (pl.ready && pl.worlds.islands.equals(e.getWorld())) repair(e.getChunk()); }
    private void repair(Chunk c) {
        String l = c.getPersistentDataContainer().get(mark, PersistentDataType.STRING);
        if (l == null) return;
        IslandState s = pl.worlds.cellOwner(c.getWorld(), c.getX() * 16 + 8, c.getZ() * 16 + 8);
        for (String t : l.split(";")) {
            String[] p = t.split(":");
            if (p.length != 6) continue;
            String spot = String.join(":", p[1], p[2], p[3], p[4]);
            Cube x = s == null ? null : s.cubes.get(p[0]);
            if (x != null && x.placed() && x.spot().equals(spot)) continue;
            int side = Integer.parseInt(p[5]);
            int[] at = PlayRules.corner(spot);
            for (int i = 0; i < side * side * side; i++) { Block b = block(c.getWorld(), at, side, i); if (b.getX() >> 4 == c.getX() && b.getZ() >> 4 == c.getZ() && pl.cfg.play.ores.containsKey(b.getType().name())) b.setType(Material.AIR, false); }
            java.util.Set<String> left = new java.util.TreeSet<>(List.of(l.split(";")));
            left.remove(t);
            if (left.isEmpty()) c.getPersistentDataContainer().remove(mark); else c.getPersistentDataContainer().set(mark, PersistentDataType.STRING, String.join(";", left));
            pl.getLogger().warning("Blocks of a mining cube that is not placed any more were removed at " + spot);
        }
    }
    public void repairLoaded() { for (Chunk c : pl.worlds.islands.getLoadedChunks()) repair(c); }

    // ------------------------------------------------------------------ mining

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onBreak(BlockBreakEvent e) {
        var f = find(e.getBlock(), 0);
        if (f == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        Block b = e.getBlock();
        Cube c = f.getValue();
        IslandState s = pl.worlds.zone(b);
        Play.Ore ore = pl.cfg.play.ores.get(b.getType().name());
        if (s == null || ore == null) return;
        ItemStack tool = p.getInventory().getItemInMainHand();
        try {
            if (!on()) throw new Reject("feature-off");
            if (p.getGameMode() != GameMode.SURVIVAL) return;
            if (!Perm.can(s, p.getUniqueId(), Perm.CUBE_MINE)) throw new Reject("no-permission");
            if (pl.frozen) throw new Reject("maintenance");
            if (!b.isPreferredTool(tool)) { pl.bar(p, "reject.cube-tool"); return; }
            long room = pl.cfg.play.sides.get(c.side()).storage() - c.stored() - pl.payouts.pending(s.id, f.getKey());
            if (room <= 0) { pl.bar(p, "reject.cube-full"); return; }
            long n = 1 + (ThreadLocalRandom.current().nextInt(100) < pl.gear.value(tool, "rudarska_sreca") ? 1 : 0);
            pl.payouts.mined(s.id, f.getKey(), ore.item(), Math.min(room, n));
            b.getWorld().playSound(b.getLocation(), b.getBlockSoundGroup().getBreakSound(), 0.8f, 0.9f);
            b.setType(Material.AIR, false);
            empty.computeIfAbsent(new Key(s.id, f.getKey()), k -> new TreeMap<>()).put(cell(PlayRules.corner(c.spot()), c.side(), b), System.currentTimeMillis() + delay(c));
            p.damageItemStack(EquipmentSlot.HAND, 1);
            if (ore.xp() > 0) p.giveExp(ore.xp(), false);
            pl.bar(p, "cube.mined", "amount", Math.min(room, n), "item", new net.omnessempire.skyblock.msg.Messages.Unit(ore.item(), Math.min(room, n)), "room", room - Math.min(room, n));
        } catch (Reject x) { pl.fail(p, x); }
    }
    private long delay(Cube c) { long[] t = pl.cfg.play.tempoSeconds; return t[Math.min(c.tempo(), t.length - 1)] * 1000L; }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onHit(BlockDamageEvent e) {
        long haste = pl.gear.value(e.getItemInHand(), "zurba");
        if (haste > 0 && find(e.getBlock(), 0) != null) Gear.better(e.getPlayer(), PotionEffectType.HASTE, pl.cfg.play.enchants.get("zurba").seconds() * 20, (int) haste - 1);
    }

    // ------------------------------------------------------------------ nothing else touches a cube

    private void guard(Block b, int margin, Cancellable e) { if (find(b, margin) != null) e.setCancelled(true); }
    private int margin() { return pl.cfg.play.cubeMargin; }
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true) public void onPlace(BlockPlaceEvent e) { if (find(e.getBlock(), margin()) != null) { e.setCancelled(true); pl.bar(e.getPlayer(), "reject.cube-edge"); } }
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true) public void onEmpty(PlayerBucketEmptyEvent e) { guard(e.getBlock(), margin(), e); }
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true) public void onFlow(BlockFromToEvent e) { guard(e.getToBlock(), 0, e); }
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true) public void onForm(BlockFormEvent e) { guard(e.getBlock(), 0, e); }
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true) public void onSpread(BlockSpreadEvent e) { guard(e.getBlock(), 0, e); }
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true) public void onGrow(BlockGrowEvent e) { guard(e.getBlock(), 0, e); }
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true) public void onEntity(EntityChangeBlockEvent e) { guard(e.getBlock(), 0, e); }
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true) public void onTree(StructureGrowEvent e) { e.getBlocks().removeIf((BlockState b) -> find(b.getBlock(), 0) != null); }
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true) public void onExplode(EntityExplodeEvent e) { e.blockList().removeIf(b -> find(b, 0) != null); }
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true) public void onBlockExplode(BlockExplodeEvent e) { e.blockList().removeIf(b -> find(b, 0) != null); }
    private void piston(BlockPistonEvent e, List<Block> l) { if (find(e.getBlock().getRelative(e.getDirection()), 0) != null) e.setCancelled(true); for (Block b : l) if (find(b, 0) != null || find(b.getRelative(e.getDirection()), 0) != null) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true) public void onPush(BlockPistonExtendEvent e) { piston(e, e.getBlocks()); }
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true) public void onPull(BlockPistonRetractEvent e) { piston(e, e.getBlocks()); }

    // ------------------------------------------------------------------ return of mined blocks

    public void second() {
        if (!on()) return;
        Map<Key, Cube> near = new HashMap<>();
        double r = (double) pl.cfg.play.cubeRange * pl.cfg.play.cubeRange;
        for (Player p : pl.worlds.islands.getPlayers()) {
            IslandState s = pl.worlds.zone(p.getLocation());
            if (s == null || s.cubes.isEmpty() || p.getGameMode() == GameMode.SPECTATOR) continue;
            s.cubes.forEach((id, c) -> { if (c.placed()) { int[] a = PlayRules.corner(c.spot()); if (p.getLocation().toVector().distanceSquared(new org.bukkit.util.Vector(a[0], a[1], a[2])) <= r) near.put(new Key(s.id, id), c); } });
        }
        empty.keySet().retainAll(near.keySet());
        long now = System.currentTimeMillis();
        // A cube seen for the first time is looked through once, its holes start their waiting time now.
        near.forEach((k, c) -> { if (!empty.containsKey(k)) { int[] a = PlayRules.corner(c.spot()); if (!loaded(a, c.side())) return; TreeMap<Integer, Long> m = new TreeMap<>(); for (int i = 0; i < c.side() * c.side() * c.side(); i++) if (block(pl.worlds.islands, a, c.side(), i).getType().isAir()) m.put(i, now + delay(c)); empty.put(k, m); } });
    }
    private boolean loaded(int[] a, int side) { World w = pl.worlds.islands; return w.isChunkLoaded(a[0] >> 4, a[2] >> 4) && w.isChunkLoaded(a[0] + side - 1 >> 4, a[2] + side - 1 >> 4) && w.isChunkLoaded(a[0] >> 4, a[2] + side - 1 >> 4) && w.isChunkLoaded(a[0] + side - 1 >> 4, a[2] >> 4); }

    public void tick() {
        if (!pl.ready || !on()) return;
        int t = Bukkit.getCurrentTick();
        if (!previews.isEmpty() && t % 5 == 0) draw();
        if (empty.isEmpty() || t % 4 != 0) return;
        int budget = pl.cfg.play.cubeBlocks * 4;
        long now = System.currentTimeMillis();
        for (var e : empty.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            IslandState s = pl.store.island(e.getKey().island);
            Cube c = s == null ? null : s.cubes.get(e.getKey().cube);
            if (c == null || !c.placed()) continue;
            int[] a = PlayRules.corner(c.spot());
            if (!loaded(a, c.side())) continue;
            for (var it = e.getValue().entrySet().iterator(); it.hasNext() && budget > 0; ) {
                var x = it.next();
                if (x.getValue() > now) continue;
                Block b = block(pl.worlds.islands, a, c.side(), x.getKey());
                // Nobody is buried: the cell waits until it is free.
                if (!b.getWorld().getNearbyEntities(org.bukkit.util.BoundingBox.of(b), y -> y instanceof org.bukkit.entity.LivingEntity).isEmpty()) continue;
                if (b.getType().isAir() || b.isLiquid()) b.setType(roll(c), false);
                it.remove();
                budget--;
            }
            if (budget <= 0) return;
        }
    }

    public void quit(UUID u) { previews.remove(u); }

    // ------------------------------------------------------------------ storage

    public void withdraw(Player p, String cube, String item, long n, Runnable then) {
        pl.payouts.flush();
        String id = "take:" + UUID.randomUUID();
        pl.act(p, "cube-withdraw", t -> PlayRules.withdrawCube(t, cube, item, n, id), k -> pl.transfers.mail(p, id, then));
    }
    public void sell(Player p, String op, String cube, String item, Runnable then) {
        pl.payouts.flush();
        pl.act(p, op, "cube-sell", t -> PlayRules.sellCube(t, pl.cfg, cube, item), coins -> { pl.report(p, "stock.sold", 0, 0, Map.of(), coins, 0, Map.of()); pl.sound(p, true); then.run(); });
    }
}
