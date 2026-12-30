package net.omnessempire.skyblock.listener;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.game.Perm;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.*;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.vehicle.*;
import org.bukkit.event.world.PortalCreateEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.projectiles.BlockProjectileSource;

/** Keeps every change inside the zone of its own island. Unknown places in own worlds are closed for everybody. */
public final class ProtectionListener implements Listener {
    private final OmnessSkyBlock pl;
    private final Map<UUID, Long> bypass = new HashMap<>();
    private final Map<UUID, Long> told = new HashMap<>();

    public ProtectionListener(OmnessSkyBlock pl) { this.pl = pl; }

    // ------------------------------------------------------------------ decisions

    public boolean bypass(Player p) { return bypass.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis(); }
    public boolean toggleBypass(Player p) {
        if (bypass(p)) { bypass.remove(p.getUniqueId()); return false; }
        bypass.put(p.getUniqueId(), System.currentTimeMillis() + 600_000);
        return true;
    }

    public boolean allowed(Player p, Location l, Perm perm) {
        World w = l.getWorld();
        if (!pl.worlds.ours(w)) return true;
        if (w.equals(pl.worlds.garden)) return false;
        if (bypass(p)) return true;
        if (!pl.ready || pl.frozen) return false;
        IslandState s = pl.worlds.zone(l);
        return s != null && s.status.equals("READY") && Perm.can(s, p.getUniqueId(), perm);
    }

    private void check(Player p, Location l, Perm perm, Cancellable e) {
        if (allowed(p, l, perm)) return;
        e.setCancelled(true);
        long now = System.currentTimeMillis();
        if (now - told.getOrDefault(p.getUniqueId(), 0L) > 1500) { told.put(p.getUniqueId(), now); pl.bar(p, "protected"); }
    }

    private boolean ours(Block b) { return pl.worlds.ours(b.getWorld()); }

    /** Zone id used to compare both ends of a movement. Null means outside of every island. */
    private UUID zone(World w, int x, int z) { IslandState s = pl.store == null ? null : pl.worlds.zone(w, x, z); return s == null ? null : s.id; }
    private UUID zone(Location l) { return zone(l.getWorld(), l.getBlockX(), l.getBlockZ()); }
    private UUID zone(Block b) { return zone(b.getWorld(), b.getX(), b.getZ()); }

    /** False when a change would start or end outside the same island. */
    private boolean together(Block a, Block b) {
        if (!ours(a) && !ours(b)) return true;
        UUID x = zone(a);
        return x != null && x.equals(zone(b));
    }

    private static Player source(Entity e) {
        if (e instanceof Player p) return p;
        if (e instanceof Projectile j && j.getShooter() instanceof Player p) return p;
        if (e instanceof TNTPrimed t && t.getSource() != null) return source(t.getSource());
        if (e instanceof org.bukkit.entity.AreaEffectCloud c && c.getSource() instanceof Player p) return p;
        return null;
    }

    // ------------------------------------------------------------------ players and blocks

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onBreak(BlockBreakEvent e) { check(e.getPlayer(), e.getBlock().getLocation(), Perm.BUILD, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onPlace(BlockPlaceEvent e) {
        check(e.getPlayer(), e.getBlock().getLocation(), Perm.BUILD, e);
        if (!e.isCancelled() && e instanceof BlockMultiPlaceEvent m) for (BlockState s : m.getReplacedBlockStates()) if (!allowed(e.getPlayer(), s.getLocation(), Perm.BUILD)) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onEmpty(PlayerBucketEmptyEvent e) { check(e.getPlayer(), e.getBlock().getLocation(), Perm.BUILD, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onFill(PlayerBucketFillEvent e) { check(e.getPlayer(), e.getBlock().getLocation(), Perm.BUILD, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onBucketMob(PlayerBucketEntityEvent e) { check(e.getPlayer(), e.getEntity().getLocation(), Perm.BUILD, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onSign(SignChangeEvent e) { check(e.getPlayer(), e.getBlock().getLocation(), Perm.BUILD, e); }

    @EventHandler(priority = EventPriority.LOW) public void onUse(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b == null || !ours(b) || b.getWorld().equals(pl.worlds.garden)) return;
        Perm need = b.getState(false) instanceof Container ? Perm.CONTAINERS : Perm.INTERACT;
        if (allowed(e.getPlayer(), b.getLocation(), need)) return;
        if (e.getAction() == Action.LEFT_CLICK_BLOCK) return;
        e.setUseInteractedBlock(Event.Result.DENY);
        // Food may still be eaten, everything else that touches the world is refused.
        if (e.getItem() == null || !e.getItem().getType().isEdible() || e.getItem().getType() == Material.SWEET_BERRIES || e.getItem().getType() == Material.GLOW_BERRIES) e.setUseItemInHand(Event.Result.DENY);
        if (e.getAction() == Action.PHYSICAL) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onUseEntity(PlayerInteractEntityEvent e) {
        if (e.getRightClicked() instanceof Player) return;
        check(e.getPlayer(), e.getRightClicked().getLocation(), e.getRightClicked() instanceof org.bukkit.inventory.InventoryHolder ? Perm.CONTAINERS : Perm.INTERACT, e);
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onStand(PlayerArmorStandManipulateEvent e) { check(e.getPlayer(), e.getRightClicked().getLocation(), Perm.BUILD, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onLeash(PlayerLeashEntityEvent e) { check(e.getPlayer(), e.getEntity().getLocation(), Perm.INTERACT, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onUnleash(PlayerUnleashEntityEvent e) { check(e.getPlayer(), e.getEntity().getLocation(), Perm.INTERACT, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onShear(PlayerShearEntityEvent e) { check(e.getPlayer(), e.getEntity().getLocation(), Perm.INTERACT, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onBook(PlayerTakeLecternBookEvent e) { check(e.getPlayer(), e.getLectern().getLocation(), Perm.CONTAINERS, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onHarvest(PlayerHarvestBlockEvent e) { check(e.getPlayer(), e.getHarvestedBlock().getLocation(), Perm.INTERACT, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onDrop(PlayerDropItemEvent e) { check(e.getPlayer(), e.getPlayer().getLocation(), Perm.INTERACT, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onPickup(EntityPickupItemEvent e) { if (e.getEntity() instanceof Player p && !allowed(p, e.getItem().getLocation(), Perm.INTERACT)) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onArrow(PlayerPickupArrowEvent e) { if (!allowed(e.getPlayer(), e.getArrow().getLocation(), Perm.INTERACT)) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onBed(PlayerBedEnterEvent e) { check(e.getPlayer(), e.getBed().getLocation(), Perm.INTERACT, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onFish(PlayerFishEvent e) {
        Entity c = e.getCaught();
        if (c != null && !(c instanceof org.bukkit.entity.Item) && !allowed(e.getPlayer(), c.getLocation(), Perm.INTERACT)) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ entities

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onDamage(EntityDamageByEntityEvent e) {
        World w = e.getEntity().getWorld();
        if (!pl.worlds.ours(w)) return;
        Player p = source(e.getDamager());
        if (e.getEntity() instanceof Player victim) {
            if (p != null && !p.equals(victim)) { e.setCancelled(true); return; }
            IslandState s = pl.worlds.zone(victim.getLocation());
            // Visitors are guests: nothing on the island hurts them.
            if (s != null && !s.members.containsKey(victim.getUniqueId())) e.setCancelled(true);
            return;
        }
        if (p != null) { if (!(e.getEntity() instanceof Monster) || pl.worlds.zone(e.getEntity().getLocation()) == null) check(p, e.getEntity().getLocation(), Perm.INTERACT, e); }
        else if (e.getDamager() instanceof Projectile j && j.getShooter() instanceof BlockProjectileSource b && !together(b.getBlock(), e.getEntity().getLocation().getBlock())) e.setCancelled(true);
        else if (e.getDamager() instanceof TNTPrimed t && t.getOrigin() != null && !same(t.getOrigin(), e.getEntity().getLocation())) e.setCancelled(true);
    }
    private boolean same(Location a, Location b) { UUID x = zone(a); return x != null && x.equals(zone(b)); }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onVisitorDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !pl.worlds.ours(p.getWorld())) return;
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID && pl.cfg.on("void-rescue")) { e.setCancelled(true); pl.islands.rescue(p); return; }
        IslandState s = pl.worlds.zone(p.getLocation());
        if (p.getWorld().equals(pl.worlds.garden) || s != null && !s.members.containsKey(p.getUniqueId()) && e.getCause() != EntityDamageEvent.DamageCause.VOID) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onHangBreak(HangingBreakByEntityEvent e) { Player p = source(e.getRemover()); if (p != null) check(p, e.getEntity().getLocation(), Perm.BUILD, e); else if (pl.worlds.ours(e.getEntity().getWorld())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onHangPlace(HangingPlaceEvent e) { if (e.getPlayer() != null) check(e.getPlayer(), e.getEntity().getLocation(), Perm.BUILD, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onEntityPlace(EntityPlaceEvent e) { if (e.getPlayer() != null) check(e.getPlayer(), e.getEntity().getLocation(), Perm.BUILD, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onVehicleHit(VehicleDamageEvent e) { Player p = source(e.getAttacker()); if (p != null) check(p, e.getVehicle().getLocation(), Perm.BUILD, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onVehicleBreak(VehicleDestroyEvent e) { Player p = source(e.getAttacker()); if (p != null) check(p, e.getVehicle().getLocation(), Perm.BUILD, e); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onVehicleEnter(VehicleEnterEvent e) { if (e.getEntered() instanceof Player p) check(p, e.getVehicle().getLocation(), Perm.INTERACT, e); }
    @EventHandler public void onVehicleMove(VehicleMoveEvent e) {
        if (!pl.worlds.ours(e.getTo().getWorld()) || e.getFrom().getBlockX() == e.getTo().getBlockX() && e.getFrom().getBlockZ() == e.getTo().getBlockZ()) return;
        UUID a = zone(e.getFrom());
        if (a != null && !a.equals(zone(e.getTo()))) { e.getVehicle().eject(); e.getVehicle().setVelocity(new org.bukkit.util.Vector()); e.getVehicle().teleport(e.getFrom()); }
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onProjectile(ProjectileHitEvent e) {
        if (e.getHitBlock() == null || !ours(e.getHitBlock())) return;
        Player p = source(e.getEntity());
        if (p != null && !allowed(p, e.getHitBlock().getLocation(), Perm.INTERACT) || e.getEntity().getShooter() instanceof BlockProjectileSource b && !together(b.getBlock(), e.getHitBlock())) { e.setCancelled(true); e.getEntity().remove(); }
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onEgg(PlayerEggThrowEvent e) { if (!allowed(e.getPlayer(), e.getEgg().getLocation(), Perm.INTERACT)) e.setHatching(false); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onEntityBlock(EntityChangeBlockEvent e) {
        if (!ours(e.getBlock())) return;
        Player p = source(e.getEntity());
        Location o = e.getEntity().getOrigin();
        if (p != null ? !allowed(p, e.getBlock().getLocation(), Perm.BUILD) : zone(e.getBlock()) == null || o != null && !same(o, e.getBlock().getLocation())) {
            e.setCancelled(true);
            if (e.getEntity() instanceof org.bukkit.entity.FallingBlock f) f.remove();
        }
    }

    // ------------------------------------------------------------------ mechanics that cross a border

    private void explosion(List<Block> l, Location at, Location origin) {
        if (!pl.worlds.ours(at.getWorld())) return;
        UUID z = zone(origin == null ? at : origin);
        l.removeIf(b -> z == null || !z.equals(zone(b)));
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onExplode(EntityExplodeEvent e) { explosion(e.blockList(), e.getLocation(), e.getEntity().getOrigin()); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onBlockExplode(BlockExplodeEvent e) { explosion(e.blockList(), e.getBlock().getLocation(), null); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onFlow(BlockFromToEvent e) { if (!together(e.getBlock(), e.getToBlock())) e.setCancelled(true); }

    private void piston(BlockPistonEvent e, List<Block> l) {
        if (!ours(e.getBlock())) return;
        var d = e instanceof BlockPistonRetractEvent ? e.getDirection().getOppositeFace() : e.getDirection();
        if (!together(e.getBlock(), e.getBlock().getRelative(e.getDirection()))) { e.setCancelled(true); return; }
        for (Block b : l) if (!together(e.getBlock(), b) || !together(e.getBlock(), b.getRelative(e.getDirection())) || !together(e.getBlock(), b.getRelative(d))) { e.setCancelled(true); return; }
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onPush(BlockPistonExtendEvent e) { piston(e, e.getBlocks()); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onPull(BlockPistonRetractEvent e) { piston(e, e.getBlocks()); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onDispense(BlockDispenseEvent e) {
        if (ours(e.getBlock()) && e.getBlock().getBlockData() instanceof Directional d && !together(e.getBlock(), e.getBlock().getRelative(d.getFacing()))) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onSpread(BlockSpreadEvent e) { if (!together(e.getSource(), e.getBlock())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onGrow(BlockGrowEvent e) { if (ours(e.getBlock()) && zone(e.getBlock()) == null) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onTree(StructureGrowEvent e) {
        if (!pl.worlds.ours(e.getWorld())) return;
        UUID z = zone(e.getLocation());
        if (z == null) e.setCancelled(true); else e.getBlocks().removeIf(b -> !z.equals(zone(b.getLocation())));
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onFertilize(BlockFertilizeEvent e) {
        if (!ours(e.getBlock())) return;
        UUID z = zone(e.getBlock());
        if (z == null || e.getPlayer() != null && !allowed(e.getPlayer(), e.getBlock().getLocation(), Perm.BUILD)) e.setCancelled(true); else e.getBlocks().removeIf(b -> !z.equals(zone(b.getLocation())));
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onSponge(SpongeAbsorbEvent e) { if (ours(e.getBlock())) e.getBlocks().removeIf(b -> !together(e.getBlock(), b.getBlock())); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onIgnite(BlockIgniteEvent e) {
        if (!ours(e.getBlock())) return;
        if (e.getPlayer() != null) check(e.getPlayer(), e.getBlock().getLocation(), Perm.BUILD, e);
        else if (e.getIgnitingBlock() != null ? !together(e.getIgnitingBlock(), e.getBlock()) : zone(e.getBlock()) == null) e.setCancelled(true);
    }

    private static Location place(org.bukkit.inventory.Inventory i) { return i.getLocation(); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onHopper(InventoryMoveItemEvent e) {
        Location a = place(e.getSource()), b = place(e.getDestination());
        if (a == null || b == null || !pl.worlds.ours(a.getWorld())) return;
        // Neighbouring containers inside one zone are the normal case and cost only two divisions.
        if (!same(a, b)) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onHopperPick(InventoryPickupItemEvent e) {
        Location a = place(e.getInventory());
        if (a != null && pl.worlds.ours(a.getWorld()) && !same(a, e.getItem().getLocation())) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ movement

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onMove(PlayerMoveEvent e) {
        Location a = e.getFrom(), b = e.getTo();
        if (a.getBlockX() == b.getBlockX() && a.getBlockZ() == b.getBlockZ() && a.getBlockY() == b.getBlockY() || !pl.worlds.ours(b.getWorld())) return;
        Player p = e.getPlayer();
        if (pl.cfg.on("void-rescue") && b.getY() < Math.max(b.getWorld().getMinHeight(), pl.worlds.ground(b.getWorld()) - 110)) { pl.islands.rescue(p); return; }
        if (a.getBlockX() == b.getBlockX() && a.getBlockZ() == b.getBlockZ()) return;
        if (b.getWorld().equals(pl.worlds.garden)) {
            IslandState s = pl.worlds.zone(b);
            if (s == null) return;
            int x = b.getBlockX() - pl.garden.ox(s), z = b.getBlockZ() - pl.garden.oz(s);
            String plot = net.omnessempire.skyblock.rules.GardenGrid.plotAt(x, z);
            boolean building = plot != null && s.plot(plot).state() == IslandState.PlotState.BUILDING && b.getY() > pl.worlds.ground - 2;
            if (building || !pl.garden.open(s, x, z)) { e.setCancelled(true); pl.bar(p, "garden.closed-part"); }
            return;
        }
        IslandState n = pl.worlds.zone(b), o = pl.worlds.zone(a);
        if (n != null && (o == null || !o.id.equals(n.id)) && !pl.islands.mayVisit(p, n) && !bypass(p)) { e.setCancelled(true); pl.bar(p, "reject.island-locked"); return; }
        if (n != o) pl.islands.border(p, b);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onTeleport(PlayerTeleportEvent e) {
        Location b = e.getTo();
        Player p = e.getPlayer();
        switch (e.getCause()) {
            case ENDER_PEARL, CONSUMABLE_EFFECT -> {
                if (!pl.worlds.ours(b.getWorld()) && !pl.worlds.ours(e.getFrom().getWorld())) return;
                if (b.getWorld().equals(pl.worlds.garden) || !same(e.getFrom(), b) || !allowed(p, b, Perm.INTERACT)) e.setCancelled(true);
            }
            case NETHER_PORTAL, END_PORTAL, END_GATEWAY -> { if (pl.worlds.ours(e.getFrom().getWorld()) || pl.worlds.ours(b.getWorld())) e.setCancelled(true); }
            default -> {
                if (!pl.worlds.ours(b.getWorld()) || bypass(p)) return;
                IslandState s = pl.worlds.zone(b);
                if (b.getWorld().equals(pl.worlds.garden) ? s == null || !s.members.containsKey(p.getUniqueId()) || !Perm.can(s, p.getUniqueId(), Perm.GARDEN_ENTER) : s != null && !pl.islands.mayVisit(p, s)) {
                    e.setCancelled(true);
                    pl.say(p, "reject.island-locked");
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW) public void onPortal(PlayerPortalEvent e) {
        World w = e.getFrom().getWorld();
        if (!pl.worlds.ours(w)) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        boolean end = e.getCause() == PlayerTeleportEvent.TeleportCause.END_PORTAL;
        World target = end ? pl.worlds.end : pl.worlds.nether;
        pl.sync(() -> { if (!w.equals(pl.worlds.islands)) pl.islands.home(p); else if (target != null) pl.islands.dimension(p, target); else pl.bar(p, "reject.feature-off"); });
    }
    @EventHandler(priority = EventPriority.LOW) public void onEntityPortal(EntityPortalEvent e) { if (pl.worlds.ours(e.getFrom().getWorld())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onPortalCreate(PortalCreateEvent e) {
        if (!pl.worlds.ours(e.getWorld())) return;
        if (pl.worlds.nether == null || e.getReason() != PortalCreateEvent.CreateReason.FIRE || e.getBlocks().stream().anyMatch(b -> zone(b.getLocation()) == null)) e.setCancelled(true);
    }
    @EventHandler public void onDragon(CreatureSpawnEvent e) { if (e.getEntity() instanceof org.bukkit.entity.EnderDragon && pl.worlds.ours(e.getLocation().getWorld())) e.setCancelled(true); }

    public void second() { long now = System.currentTimeMillis(); bypass.values().removeIf(t -> t < now); }
}
