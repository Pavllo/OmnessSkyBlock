package net.omnessempire.skyblock.listener;

import net.omnessempire.skyblock.OmnessSkyBlock;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.inventory.EquipmentSlot;

/** The garden world refuses everything that is not a harvest, a permitted sowing or expected growth. */
public final class GardenListener implements Listener {
    private final OmnessSkyBlock pl;
    public GardenListener(OmnessSkyBlock pl) { this.pl = pl; }

    private boolean garden(Block b) { return b.getWorld().equals(pl.worlds.garden); }
    private boolean garden(Entity e) { return e.getWorld().equals(pl.worlds.garden); }
    private void deny(Block b, Cancellable e) { if (garden(b)) e.setCancelled(true); }

    // ------------------------------------------------------------------ harvest

    /** Runs before the general protection. The vanilla break never happens, so no vanilla drop can appear. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onBreak(BlockBreakEvent e) {
        if (!garden(e.getBlock())) return;
        e.setCancelled(true);
        e.setDropItems(false);
        if (!pl.harvest.harvest(e.getPlayer(), e.getBlock(), pl.cfg.on("omnitool") && pl.harvest.valid(e.getPlayer(), e.getPlayer().getInventory().getItemInMainHand()))) pl.bar(e.getPlayer(), "protected");
    }
    @EventHandler(priority = EventPriority.LOWEST) public void onDamage(BlockDamageEvent e) { if (garden(e.getBlock())) e.setInstaBreak(false); }

    @EventHandler(priority = EventPriority.HIGH) public void onUse(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        boolean tool = pl.harvest.isTool(e.getItem());
        Block b = e.getClickedBlock();
        boolean here = garden(p);
        if (tool) {
            // Outside the garden the tool is not a hoe and cannot be stored in shelves or pots.
            e.setUseItemInHand(Event.Result.DENY);
            if (b != null && (b.getType() == Material.DECORATED_POT || b.getType().name().endsWith("SHELF"))) e.setUseInteractedBlock(Event.Result.DENY);
            if (e.getHand() != EquipmentSlot.HAND) { e.setCancelled(true); return; }
            if (e.getAction().isRightClick() && p.isSneaking()) { e.setCancelled(true); if (pl.cfg.on("omnitool")) pl.menus.tool(p); return; }
            if (e.getAction() == Action.RIGHT_CLICK_AIR && pl.cfg.on("omnitool") && pl.harvest.valid(p, e.getItem())) { e.setCancelled(true); pl.harvest.nextMode(p); return; }
        }
        if (!here) return;
        if (b == null) return;
        if (e.getAction() == Action.PHYSICAL) { e.setCancelled(true); return; }
        boolean member = pl.worlds.zone(b) != null && pl.worlds.zone(b).members.containsKey(p.getUniqueId());
        if (e.useInteractedBlock() == Event.Result.DENY && !e.getAction().isRightClick()) return;
        boolean door = e.getAction() == Action.RIGHT_CLICK_BLOCK && member && (Tag.DOORS.isTagged(b.getType()) || Tag.FENCE_GATES.isTagged(b.getType())) && !p.isSneaking();
        if (door) { e.setUseItemInHand(Event.Result.DENY); return; }
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() == Action.LEFT_CLICK_BLOCK) {
            if (tool && pl.cfg.on("omnitool") && pl.harvest.valid(p, e.getItem())) pl.harvest.harvest(p, b, true);
            else if (!tool) {
                // Soft plants break on the first click and are picked here. Melons and other solid crops are mined normally.
                if (b.getType().getHardness() == 0) pl.harvest.harvest(p, b, false);
                else e.setCancelled(false);
            }
        } else if (e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            if (b.getType() == Material.SWEET_BERRY_BUSH || Tag.CAVE_VINES.isTagged(b.getType())) pl.harvest.harvest(p, b, tool && pl.cfg.on("omnitool") && pl.harvest.valid(p, e.getItem()));
            else pl.harvest.sow(p, b);
        }
    }

    // ------------------------------------------------------------------ gardeners

    @EventHandler(priority = EventPriority.LOWEST) public void onNpc(PlayerInteractEntityEvent e) {
        if (!garden(e.getRightClicked())) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        String id = pl.garden.role(e.getRightClicked());
        if (id == null || !pl.cfg.npcs.containsKey(id)) return;
        var s = pl.worlds.zone(e.getRightClicked().getLocation());
        if (s == null || !s.members.containsKey(e.getPlayer().getUniqueId())) return;
        switch (pl.cfg.npcs.get(id).role()) {
            case "ORDERS" -> pl.menus.orders(e.getPlayer());
            case "PROGRESS" -> pl.menus.xp(e.getPlayer(), 0);
            case "BUILDER" -> pl.menus.garden(e.getPlayer());
            default -> pl.menus.skins(e.getPlayer());
        }
    }
    @EventHandler(priority = EventPriority.LOWEST) public void onHurt(EntityDamageEvent e) { if (garden(e.getEntity()) && !(e.getEntity() instanceof Player)) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST) public void onTarget(EntityTargetEvent e) { if (garden(e.getEntity())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST) public void onTransform(EntityTransformEvent e) { if (garden(e.getEntity())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST) public void onSpawn(CreatureSpawnEvent e) { if (garden(e.getEntity()) && e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.CUSTOM) e.setCancelled(true); }
    @EventHandler public void onEntities(EntitiesLoadEvent e) { if (e.getWorld().equals(pl.worlds.garden)) pl.sync(() -> { if (e.getChunk().isLoaded()) pl.garden.entitiesLoaded(e.getChunk()); }); }

    // ------------------------------------------------------------------ nature

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onGrow(BlockGrowEvent e) { if (garden(e.getBlock()) && !(e instanceof BlockSpreadEvent) && !(e instanceof BlockFormEvent)) grow(e.getBlock(), e.getNewState().getType(), e); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onSpread(BlockSpreadEvent e) { if (garden(e.getBlock())) grow(e.getBlock(), e.getNewState().getType(), e); }
    private void grow(Block b, Material m, Cancellable e) { if (!pl.garden.growthAllowed(b, m.getKey().getKey())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.LOWEST) public void onForm(BlockFormEvent e) { if (!(e instanceof BlockSpreadEvent)) deny(e.getBlock(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onFade(BlockFadeEvent e) { deny(e.getBlock(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onPhysics(BlockPhysicsEvent e) { deny(e.getBlock(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onFlow(BlockFromToEvent e) { deny(e.getBlock(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onDecay(LeavesDecayEvent e) { deny(e.getBlock(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onBurn(BlockBurnEvent e) { deny(e.getBlock(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onIgnite(BlockIgniteEvent e) { deny(e.getBlock(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onFertilize(BlockFertilizeEvent e) { deny(e.getBlock(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onDispense(BlockDispenseEvent e) { deny(e.getBlock(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onPush(BlockPistonExtendEvent e) { deny(e.getBlock(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onPull(BlockPistonRetractEvent e) { deny(e.getBlock(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onPlace(BlockPlaceEvent e) { deny(e.getBlock(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onBlockExplode(BlockExplodeEvent e) { deny(e.getBlock(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onExplode(EntityExplodeEvent e) { if (garden(e.getEntity())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST) public void onPrime(ExplosionPrimeEvent e) { if (garden(e.getEntity())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST) public void onChange(EntityChangeBlockEvent e) { deny(e.getBlock(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onInteract(EntityInteractEvent e) { deny(e.getBlock(), e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onTree(StructureGrowEvent e) { if (e.getWorld().equals(pl.worlds.garden)) e.setCancelled(true); }
}
