package net.omnessempire.skyblock.play;

import com.destroystokyo.paper.event.player.PlayerStartSpectatingEntityEvent;
import io.papermc.paper.event.entity.SulfurCubeSwallowItemEvent;
import java.util.Locale;
import java.util.UUID;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.play.Dungeons.Fighter;
import net.omnessempire.skyblock.play.Dungeons.Phase;
import net.omnessempire.skyblock.play.Dungeons.Run;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Rules inside the dungeon world: only the chosen players take part and nothing goes in or out. */
public final class DungeonGuard implements Listener {
    private final OmnessSkyBlock pl;
    private final Dungeons d;
    public DungeonGuard(OmnessSkyBlock pl) { this.pl = pl; d = pl.dungeons; }

    private boolean here(Entity e) { return d.here(e.getWorld()); }
    private boolean admin(Player p) { return d.run(p.getUniqueId()) == null && pl.protection.bypass(p); }
    /** Run of a player who stands and may act, or null. */
    private Run fighting(Player p) { Run r = d.run(p.getUniqueId()); Fighter f = r == null ? null : r.fighters.get(p.getUniqueId()); return f != null && f.standing() && r.phase != Phase.LOCKED ? r : null; }

    // ------------------------------------------------------------------ blocks and things

    private void block(Block b, Cancellable e, Player p) { if (d.here(b.getWorld()) && (p == null || !admin(p))) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onBreak(BlockBreakEvent e) { block(e.getBlock(), e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onPlace(BlockPlaceEvent e) { block(e.getBlock(), e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onEmpty(PlayerBucketEmptyEvent e) { block(e.getBlock(), e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onFill(PlayerBucketFillEvent e) { block(e.getBlock(), e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onBurn(BlockBurnEvent e) { block(e.getBlock(), e, null); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onIgnite(BlockIgniteEvent e) { block(e.getBlock(), e, null); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onForm(BlockFormEvent e) { block(e.getBlock(), e, null); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onFade(BlockFadeEvent e) { block(e.getBlock(), e, null); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onFlow(BlockFromToEvent e) { block(e.getBlock(), e, null); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onChange(EntityChangeBlockEvent e) { block(e.getBlock(), e, null); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onHang(HangingPlaceEvent e) { block(e.getBlock(), e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onThing(EntityPlaceEvent e) { block(e.getBlock(), e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onUse(PlayerInteractEvent e) {
        if (!here(e.getPlayer()) || admin(e.getPlayer()) || e.getClickedBlock() == null) return;
        // Bows, shields and food still work, only the blocks of the arena do not react.
        e.setUseInteractedBlock(Event.Result.DENY);
        if (e.getAction() == Action.PHYSICAL) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onEntity(PlayerInteractEntityEvent e) { if (here(e.getRightClicked()) && !admin(e.getPlayer())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onDrop(PlayerDropItemEvent e) { if (here(e.getPlayer()) && !admin(e.getPlayer())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onMount(EntityMountEvent e) { if (here(e.getMount()) && !d.mounting) e.setCancelled(true); }

    // ------------------------------------------------------------------ mobs

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onSpawn(CreatureSpawnEvent e) {
        if (!here(e.getEntity()) || d.mobs.containsKey(e.getEntity().getUniqueId())) return;
        Run r = null;
        if (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.SPELL) for (Run x : d.active()) if (x.arena.holds(e.getLocation())) r = x;
        if (r == null || !d.helper(r, e.getEntity())) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onTransform(EntityTransformEvent e) {
        if (!here(e.getEntity())) return;
        Run r = d.mobs.get(e.getEntity().getUniqueId());
        if (e.getTransformReason() != EntityTransformEvent.TransformReason.SPLIT || r == null || r.phase != Phase.WAVE) { e.setCancelled(true); return; }
        for (Entity x : e.getTransformedEntities()) if (x instanceof LivingEntity l) d.split(r, l);
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onSwallow(SulfurCubeSwallowItemEvent e) { if (here(e.getEntity())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onMove(EntityTeleportEvent e) {
        if (!here(e.getEntity()) || e.getTo() == null) return;
        Run r = d.mobs.get(e.getEntity().getUniqueId());
        if (r != null && !r.arena.holds(e.getTo())) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onExplode(EntityExplodeEvent e) {
        if (!here(e.getEntity())) return;
        e.blockList().clear();
        if (e.getEntity() instanceof Creeper) d.exploded(e.getEntity());
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onBlockExplode(BlockExplodeEvent e) { if (d.here(e.getBlock().getWorld())) e.blockList().clear(); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true) public void onDeath(EntityDeathEvent e) {
        if (!here(e.getEntity()) || e.getEntity() instanceof Player) return;
        e.getDrops().clear();
        e.setDroppedExp(0);
        Run r = d.mobs.get(e.getEntity().getUniqueId());
        if (r == null) return;
        Player k = e.getEntity().getKiller();
        Fighter f = k == null || !r.targets.containsKey(e.getEntity().getUniqueId()) ? null : r.fighters.get(k.getUniqueId());
        if (f != null) f.score += 5;
        d.died(r, e.getEntity());
    }

    // ------------------------------------------------------------------ damage

    private static Entity source(Entity e) { return e instanceof Projectile p && p.getShooter() instanceof Entity s ? s : e instanceof org.bukkit.entity.AreaEffectCloud c && c.getSource() instanceof Entity s ? s : e; }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onDamage(EntityDamageEvent e) {
        if (!here(e.getEntity()) || !(e.getEntity() instanceof LivingEntity v)) return;
        Entity by = e instanceof EntityDamageByEntityEvent x ? source(x.getDamager()) : e.getDamageSource().getCausingEntity();
        Run r = v instanceof Player p ? d.run(p.getUniqueId()) : d.mobs.get(v.getUniqueId());
        if (e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        if (r == null || r.phase == Phase.END) { e.setCancelled(true); return; }
        boolean friend = r.friends.contains(v);
        if (v instanceof Player) { if (by instanceof Player && by != v || r.phase != Phase.WAVE) e.setCancelled(true); return; }
        // Animals to defend are only in danger from the enemies, enemies never hurt each other.
        if (friend) { if (by == null || by instanceof Player || r.friends.contains(by)) e.setCancelled(true); return; }
        if (by instanceof Player p ? fighting(p) != r : by != null && !r.friends.contains(by)) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onScore(EntityDamageByEntityEvent e) {
        if (!here(e.getEntity()) || !(e.getEntity() instanceof LivingEntity v)) return;
        double n = Math.min(e.getFinalDamage(), v.getHealth());
        if (v instanceof Player p) { Run r = fighting(p); if (r != null) r.fighters.get(p.getUniqueId()).score += n; }
        else if (source(e.getDamager()) instanceof Player p) { Run r = fighting(p); if (r != null) r.fighters.get(p.getUniqueId()).score += n; }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onHeal(PotionSplashEvent e) {
        if (!here(e.getEntity()) || !(e.getPotion().getShooter() instanceof Player p)) return;
        Run r = fighting(p);
        if (r == null) return;
        for (PotionEffect x : e.getPotion().getEffects()) if (x.getType().equals(PotionEffectType.INSTANT_HEALTH) || x.getType().equals(PotionEffectType.REGENERATION))
            for (LivingEntity v : e.getAffectedEntities()) { var a = v.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH); if (v != p && a != null && (v instanceof Player o && fighting(o) == r || r.friends.contains(v))) r.fighters.get(p.getUniqueId()).score += Math.min(4 << x.getAmplifier(), a.getValue() - v.getHealth()); }
    }

    /** A fallen player keeps everything and watches the rest. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onFall(PlayerDeathEvent e) {
        Player p = e.getPlayer();
        Run r = d.run(p.getUniqueId());
        if (r == null || !here(p)) return;
        e.setCancelled(true);
        e.setReviveHealth(p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue());
        d.fell(p);
    }

    // ------------------------------------------------------------------ ways in and out

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onTeleport(PlayerTeleportEvent e) {
        Player p = e.getPlayer();
        UUID u = p.getUniqueId();
        if (d.moving.contains(u)) return;
        Location to = e.getTo();
        Run r = d.run(u);
        if (r != null && r.phase != Phase.LOCKED) {
            if (r.arena.holds(to) && d.here(to.getWorld()) && switch (e.getCause()) { case ENDER_PEARL, CONSUMABLE_EFFECT, SPECTATE, UNKNOWN, DISMOUNT -> true; default -> false; }) return;
            e.setCancelled(true);
            pl.fail(p, new Reject("dungeon-inside"));
        } else if (d.here(to.getWorld()) && !d.here(e.getFrom().getWorld()) && !p.hasPermission("omnessskyblock.admin.dungeon")) { e.setCancelled(true); pl.fail(p, new Reject("dungeon-closed")); }
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onPortal(PlayerPortalEvent e) { if (here(e.getPlayer())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onSpectate(PlayerStartSpectatingEntityEvent e) { if (here(e.getPlayer()) && d.run(e.getPlayer().getUniqueId()) != null) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true) public void onCommand(PlayerCommandPreprocessEvent e) {
        Run r = d.run(e.getPlayer().getUniqueId());
        if (r == null || r.phase == Phase.LOCKED) return;
        String t = e.getMessage().substring(1).trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").replaceFirst("^[a-z0-9_.-]+:", "");
        for (String c : pl.cfg.play.commands) if (t.equals(c) || t.startsWith(c + " ")) return;
        e.setCancelled(true);
        pl.fail(e.getPlayer(), new Reject("dungeon-inside"));
    }
}
