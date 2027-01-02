package net.omnessempire.skyblock.play;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import io.papermc.paper.event.player.PlayerNameEntityEvent;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.omnessempire.skyblock.OmnessSkyBlock;
import net.omnessempire.skyblock.config.Play;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.msg.Messages.Raw;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerBucketEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** One entity stands for many equal farm mobs. Dungeon mobs never carry the tags used here. */
public final class Stacks implements Listener {
    private final OmnessSkyBlock pl;
    /** amount of members, island id, NATURAL or SPAWNER, and the mark of a mob that became an individual. */
    private final NamespacedKey amount, farm, source, solo;
    private final Map<UUID, Set<UUID>> loaded = new HashMap<>();

    public Stacks(OmnessSkyBlock pl) {
        this.pl = pl;
        amount = new NamespacedKey(pl, "stack"); farm = new NamespacedKey(pl, "farm"); source = new NamespacedKey(pl, "stack_source"); solo = new NamespacedKey(pl, "solo");
    }

    public boolean managed(Entity e) { return e.getPersistentDataContainer().has(farm); }
    public int amount(Entity e) { return Math.max(1, e.getPersistentDataContainer().getOrDefault(amount, PersistentDataType.INTEGER, 1)); }
    private UUID island(Entity e) { String s = e.getPersistentDataContainer().get(farm, PersistentDataType.STRING); return s == null ? null : UUID.fromString(s); }
    public int entities(UUID island) { return loaded.getOrDefault(island, Set.of()).size(); }

    /** After a start the mobs of chunks that are already loaded are counted once. */
    public void rescan() { for (World w : Bukkit.getWorlds()) if (pl.worlds.ours(w)) for (Entity e : w.getLivingEntities()) track(e); }
    private void track(Entity e) { UUID u = island(e); if (u != null) loaded.computeIfAbsent(u, k -> new HashSet<>()).add(e.getUniqueId()); }
    @EventHandler public void onAdd(EntityAddToWorldEvent e) { if (e.getEntity() instanceof LivingEntity && managed(e.getEntity())) track(e.getEntity()); }
    @EventHandler public void onRemove(EntityRemoveFromWorldEvent e) {
        UUID u = island(e.getEntity());
        if (u == null) return;
        Set<UUID> s = loaded.get(u);
        if (s != null) { s.remove(e.getEntity().getUniqueId()); if (s.isEmpty()) loaded.remove(u); }
    }

    private void set(LivingEntity e, int n) {
        var d = e.getPersistentDataContainer();
        d.set(amount, PersistentDataType.INTEGER, n);
        if (n > 1) { e.customName(pl.msg.line(pl.cfg.defaultLang, "spawner.stack-name", "mob", pl.spawners.name(pl.cfg.defaultLang, e.getType().name()), "amount", (long) n)); e.setCustomNameVisible(true); }
        else { e.customName(null); e.setCustomNameVisible(false); }
    }

    // ------------------------------------------------------------------ joining

    private boolean joins(LivingEntity e) {
        var d = e.getPersistentDataContainer();
        if (!e.isValid() || e.isDead() || d.has(solo) || e.isInsideVehicle() || !e.getPassengers().isEmpty() || e.isLeashed() || !e.getScoreboardTags().isEmpty()) return false;
        // Data of another plugin could not be kept for every member.
        for (NamespacedKey k : d.getKeys()) if (!k.getNamespace().equals(amount.getNamespace())) return false;
        if (e.customName() != null && amount(e) == 1) return false;
        if (e instanceof Ageable a && !a.isAdult() || e instanceof Tameable t && t.isTamed() || e instanceof Animals n && n.isLoveMode()) return false;
        if (e instanceof Creeper c && (c.isPowered() || c.isIgnited()) || e instanceof Bee b && (b.hasNectar() || b.hasStung())) return false;
        return !(e instanceof Sheep s && (s.isSheared() || s.getColor() != org.bukkit.DyeColor.WHITE)) && !(e instanceof SulfurCube q && !q.getEquipped().isEmpty());
    }

    /** Stack of the same island and species near a place that still has room. */
    LivingEntity near(Location l, UUID island, String species, String src) {
        int r = pl.cfg.play.mergeRadius, max = pl.cfg.play.stackLimit(species);
        for (Entity e : l.getWorld().getNearbyEntities(l, r, r, r, x -> x.getType().name().equals(species)))
            if (e instanceof LivingEntity m && island.equals(island(m)) && src.equals(m.getPersistentDataContainer().get(source, PersistentDataType.STRING)) && amount(m) < max && joins(m)) return m;
        return null;
    }
    /** Returns how many members found a place. */
    int join(LivingEntity m, int n) {
        int k = Math.min(n, pl.cfg.play.stackLimit(m.getType().name()) - amount(m));
        if (k > 0) set(m, amount(m) + k);
        return Math.max(0, k);
    }

    LivingEntity create(Location l, UUID island, String species, String src, int n) {
        Play.Species sp = pl.cfg.play.species.get(species);
        return Mobs.spawn(l, species, sp == null ? 1 : sp.size(), CreatureSpawnEvent.SpawnReason.SPAWNER, e -> {
            var d = e.getPersistentDataContainer();
            d.set(farm, PersistentDataType.STRING, island.toString());
            d.set(source, PersistentDataType.STRING, src);
            set(e, n);
            e.setRemoveWhenFarAway(false);
            if (!pl.cfg.play.ai && e instanceof org.bukkit.entity.Mob q) q.setAware(false);
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true) public void onNatural(CreatureSpawnEvent e) {
        if (!pl.cfg.on("mob-stacking") || !pl.cfg.play.natural || e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL || !pl.worlds.islands.equals(e.getLocation().getWorld())) return;
        String id = e.getEntityType().name();
        IslandState s = pl.worlds.zone(e.getLocation());
        if (s == null || pl.cfg.play.sale(id) == null || e.getEntity() instanceof Ageable a && !a.isAdult() || e.getEntity().isInsideVehicle()) return;
        LivingEntity m = near(e.getLocation(), s.id, id, "NATURAL");
        if (m != null) { join(m, 1); e.setCancelled(true); return; }
        var d = e.getEntity().getPersistentDataContainer();
        d.set(farm, PersistentDataType.STRING, s.id.toString()); d.set(source, PersistentDataType.STRING, "NATURAL"); d.set(amount, PersistentDataType.INTEGER, 1);
    }

    /** The clicked mob becomes an individual and the others continue as a stack beside it. */
    private boolean single(LivingEntity e) {
        int n = amount(e);
        var d = e.getPersistentDataContainer();
        if (n > 1) {
            if (entities(island(e)) >= pl.cfg.play.islandMobs * 2) return false;
            create(e.getLocation(), island(e), e.getType().name(), d.getOrDefault(source, PersistentDataType.STRING, "SPAWNER"), n - 1);
            set(e, 1);
        }
        d.set(solo, PersistentDataType.BYTE, (byte) 1);
        return true;
    }

    // ------------------------------------------------------------------ interactions with one member

    private static boolean individual(ItemStack i, LivingEntity e) {
        Material m = i.getType();
        String n = m.name();
        if (e instanceof Animals a && a.isBreedItem(i)) return true;
        if (Set.of("NAME_TAG", "LEAD", "SHEARS", "WATER_BUCKET", "SADDLE", "BRUSH", "FLINT_AND_STEEL", "FIRE_CHARGE", "HONEYCOMB", "IRON_INGOT", "GOLD_INGOT", "GOLDEN_APPLE", "CHEST", "WOLF_ARMOR", "STICK").contains(n)
                || n.endsWith("_DYE") || n.endsWith("_CARPET") || n.endsWith("_HARNESS") || n.endsWith("_HORSE_ARMOR") || n.endsWith("_NAUTILUS_ARMOR") || n.endsWith("_SPAWN_EGG")) return true;
        // Empty hand mounts horses and takes things from golems and allays; food tames pets; blocks are swallowed.
        return e instanceof AbstractHorse || e instanceof Tameable || e instanceof CopperGolem || e instanceof Allay || e instanceof SulfurCube && m.isBlock() && !m.isAir();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onUse(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof LivingEntity m) || !managed(m) || m.getPersistentDataContainer().has(solo) || !individual(e.getPlayer().getInventory().getItem(e.getHand()), m)) return;
        if (e.getHand() == EquipmentSlot.OFF_HAND && e.getPlayer().getInventory().getItemInOffHand().isEmpty()) return;
        if (!single(m)) { e.setCancelled(true); pl.bar(e.getPlayer(), "spawner.crowded"); }
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onName(PlayerNameEntityEvent e) { if (managed(e.getEntity()) && !single(e.getEntity())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onShear(PlayerShearEntityEvent e) { if (e.getEntity() instanceof LivingEntity m && managed(m) && !single(m)) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onLeash(PlayerLeashEntityEvent e) { if (e.getEntity() instanceof LivingEntity m && managed(m) && !single(m)) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onBucket(PlayerBucketEntityEvent e) { if (e.getEntity() instanceof LivingEntity m && managed(m) && amount(m) > 1 && !single(m)) e.setCancelled(true); }

    // ------------------------------------------------------------------ things that would change or copy a whole stack

    private boolean whole(Entity e) { return managed(e) && !e.getPersistentDataContainer().has(solo); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onTransform(EntityTransformEvent e) { if (whole(e.getEntity())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onSplit(SlimeSplitEvent e) { if (whole(e.getEntity())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onPrime(ExplosionPrimeEvent e) { if (whole(e.getEntity())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onDuplicate(io.papermc.paper.event.entity.ShulkerDuplicateEvent e) { if (whole(e.getParent())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onLove(EntityEnterLoveModeEvent e) { if (whole(e.getEntity()) && amount(e.getEntity()) > 1) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onRide(EntityMountEvent e) { if (whole(e.getEntity()) && !(e.getMount() instanceof Player) || whole(e.getMount()) && amount(e.getMount()) > 1) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onChange(EntityChangeBlockEvent e) { if (whole(e.getEntity()) && !(e.getEntity() instanceof Sheep)) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onSwallow(io.papermc.paper.event.entity.SulfurCubeSwallowItemEvent e) { if (whole(e.getEntity()) && amount(e.getEntity()) > 1) e.setCancelled(true); }
    /** Evokers and other summoners of a farm do not bring helpers. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onHelp(EntitySpellCastEvent e) { if (managed(e.getEntity()) && e.getSpell() == Spellcaster.Spell.SUMMON_VEX) e.setCancelled(true); }
    /** The fatigue of a farmed elder guardian would reach every island around. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true) public void onFatigue(EntityPotionEffectEvent e) {
        if (e.getCause() != EntityPotionEffectEvent.Cause.ATTACK || !(e.getEntity() instanceof Player p) || e.getNewEffect() == null || e.getNewEffect().getType() != org.bukkit.potion.PotionEffectType.MINING_FATIGUE || !pl.worlds.ours(p.getWorld())) return;
        if (p.getWorld().getNearbyEntities(p.getLocation(), 52, 52, 52, x -> x instanceof ElderGuardian && managed(x)).size() > 0) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ death of one member

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true) public void onDeath(EntityDeathEvent e) {
        LivingEntity m = e.getEntity();
        if (!managed(m)) return;
        int n = amount(m);
        Player p = Gear.active(e);
        if (p == null && !pl.cfg.play.environmentDrops) { e.getDrops().clear(); e.setDroppedExp(0); }
        if (p != null) reward(p, m, Gear.used(p, e.getDamageSource().getDirectEntity()));
        if (n <= 1) return;
        var type = e.getDamageSource().getDamageType();
        if (type == org.bukkit.damage.DamageType.OUT_OF_WORLD || type == org.bukkit.damage.DamageType.GENERIC_KILL) return;
        // One member dies, the entity stays for the others.
        Location l = m.getLocation();
        List<ItemStack> drops = List.copyOf(e.getDrops());
        int xp = e.getDroppedExp();
        var max = m.getAttribute(Attribute.MAX_HEALTH);
        e.setReviveHealth(max == null ? 1 : max.getValue());
        e.setCancelled(true);
        set(m, n - 1);
        m.setFireTicks(0);
        for (var fx : List.copyOf(m.getActivePotionEffects())) m.removePotionEffect(fx.getType());
        for (ItemStack i : drops) if (i != null && !i.isEmpty()) l.getWorld().dropItemNaturally(l, i);
        if (xp > 0) l.getWorld().spawn(l, ExperienceOrb.class, o -> o.setExperience(xp));
        if (m.getDeathSound() != null) l.getWorld().playSound(l, m.getDeathSound(), 0.8f, 1f);
        Player k = m.getKiller() != null ? m.getKiller() : p;
        if (k != null) { IslandState s = pl.worlds.zone(k.getLocation()); if (s != null && s.members.containsKey(k.getUniqueId())) pl.harvest.event(k, "KILL", m.getType().name(), 1); }
    }

    private void reward(Player p, LivingEntity m, ItemStack with) {
        if (!pl.cfg.on("mobcoins") || !pl.ready || p.getGameMode() != GameMode.SURVIVAL || !"SPAWNER".equals(m.getPersistentDataContainer().get(source, PersistentDataType.STRING))) return;
        IslandState s = pl.worlds.zone(m.getLocation());
        Play.Species sp = pl.cfg.play.species.get(m.getType().name());
        if (s == null || sp == null || sp.mobcoins() <= 0 || !s.id.equals(island(m)) || !s.members.containsKey(p.getUniqueId()) || Gear.group(with).isEmpty() || Gear.group(with).equals("PICKAXE")) return;
        long percent = sp.mobcoins() * pl.gear.value(with, "lovac"), n = sp.mobcoins() + percent / 100 + (ThreadLocalRandom.current().nextInt(100) < percent % 100 ? 1 : 0);
        pl.payouts.kill(p.getUniqueId(), n);
        pl.bar(p, "mobcoins.kill", "amount", n, "mob", new Raw(sp.name().get(pl.lang(p))), "balance", pl.store.wallet(p.getUniqueId()) + pl.payouts.pending(p.getUniqueId()));
    }
}
