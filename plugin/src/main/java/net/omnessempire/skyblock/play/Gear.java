package net.omnessempire.skyblock.play;

import java.util.ArrayList;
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
import net.omnessempire.skyblock.data.Reject;
import net.omnessempire.skyblock.data.Store.Weapon;
import net.omnessempire.skyblock.game.PlayRules;
import net.omnessempire.skyblock.msg.Messages.Raw;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Weapons bought with MobCoins and enchants bought with vanilla XP. The storage owns a weapon, the item only points
 * to it, so a copied or old item has no effect. The shown text never decides anything.
 */
public final class Gear implements Listener {
    private static final int VERSION = 1;
    private final OmnessSkyBlock pl;
    private final NamespacedKey weapon, owner, serial, version, enchants, loreLines;
    private final Map<String, Long> cooldown = new HashMap<>();

    public Gear(OmnessSkyBlock pl) {
        this.pl = pl;
        weapon = new NamespacedKey(pl, "weapon"); owner = new NamespacedKey(pl, "weapon_owner"); serial = new NamespacedKey(pl, "weapon_serial"); version = new NamespacedKey(pl, "weapon_version");
        enchants = new NamespacedKey(pl, "xp_enchants"); loreLines = new NamespacedKey(pl, "xp_lore");
    }

    // ------------------------------------------------------------------ item

    public boolean isWeapon(ItemStack i) { return i != null && !i.getType().isAir() && i.getPersistentDataContainer().has(weapon); }

    /** Definition of a real weapon of this player, otherwise null. */
    public Play.Weapon weapon(Player p, ItemStack i) {
        if (!isWeapon(i) || !pl.ready || !pl.cfg.on("weapons")) return null;
        var d = i.getPersistentDataContainer();
        String id = d.get(weapon, PersistentDataType.STRING);
        Weapon row = pl.store.weapon(p.getUniqueId(), id);
        if (row == null || !p.getUniqueId().toString().equals(d.get(owner, PersistentDataType.STRING)) || row.serial() != d.getOrDefault(serial, PersistentDataType.INTEGER, -1)) return null;
        return pl.cfg.play.weapons.get(id);
    }
    private int grade(Player p, Play.Weapon w) { Weapon r = pl.store.weapon(p.getUniqueId(), w.id()); return r == null ? 1 : Math.clamp(r.grade(), 1, w.max()); }

    private static Component plain(Component c) { return c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE); }

    private ItemStack build(Player p, Play.Weapon w, Weapon row) {
        ItemStack i = new ItemStack(Material.valueOf(w.item()));
        i.editMeta(m -> {
            m.setUnbreakable(true);
            m.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
            PersistentDataContainer d = m.getPersistentDataContainer();
            d.set(weapon, PersistentDataType.STRING, w.id()); d.set(owner, PersistentDataType.STRING, p.getUniqueId().toString());
            d.set(serial, PersistentDataType.INTEGER, row.serial()); d.set(version, PersistentDataType.INTEGER, VERSION);
            if (!row.enchants().isEmpty()) d.set(enchants, PersistentDataType.STRING, row.enchants());
            if (w.item().equals("TRIDENT")) m.addEnchant(org.bukkit.enchantments.Enchantment.LOYALTY, 3, true);
        });
        dress(p, i);
        return i;
    }

    /** Writes the visible text from the real data. Foreign lore of ordinary items stays below ours. */
    public void dress(Player p, ItemStack i) {
        String lang = pl.lang(p);
        List<Component> ours = new ArrayList<>();
        Play.Weapon w = isWeapon(i) ? pl.cfg.play.weapons.get(i.getPersistentDataContainer().get(weapon, PersistentDataType.STRING)) : null;
        if (w != null) {
            int g = grade(p, w);
            ours.addAll(pl.msg.lines(lang, "weapon.lore", "target", "target-" + w.target().toLowerCase(java.util.Locale.ROOT), "percent", w.bonus()[g - 1], "level", g, "max", w.max()));
            ours.add(pl.msg.line(lang, "weapon.ability." + w.ability().toLowerCase(java.util.Locale.ROOT), "value", w.power()[g - 1]));
        }
        Map<String, Integer> e = enchants(i);
        if (!e.isEmpty()) {
            if (w != null) ours.add(Component.empty());
            ours.add(pl.msg.line(lang, "enchant.heading"));
            e.forEach((k, n) -> { Play.Enchant x = pl.cfg.play.enchants.get(k); if (x != null) ours.add(pl.msg.line(lang, "enchant.line", "enchant", new Raw(x.name().get(lang)), "level", n)); });
        }
        i.editMeta(m -> {
            PersistentDataContainer d = m.getPersistentDataContainer();
            int old = d.getOrDefault(loreLines, PersistentDataType.INTEGER, 0);
            List<Component> lore = new ArrayList<>(ours.stream().map(Gear::plain).toList()), had = m.lore();
            if (had != null && had.size() > old) lore.addAll(had.subList(old, had.size()));
            m.lore(lore.isEmpty() ? null : lore);
            if (ours.isEmpty()) d.remove(loreLines); else d.set(loreLines, PersistentDataType.INTEGER, ours.size());
            if (w != null) m.displayName(plain(pl.msg.line(lang, "weapon.name", "weapon", new Raw(w.name().get(lang)))).decorate(TextDecoration.BOLD));
        });
    }

    // ------------------------------------------------------------------ ownership

    /** Removes old and foreign copies and refreshes the real ones. */
    public void check(Player p) {
        if (!pl.ready) return;
        Set<String> seen = new HashSet<>();
        var inv = p.getInventory();
        for (int k = 0; k < inv.getSize(); k++) {
            ItemStack i = inv.getItem(k);
            if (!isWeapon(i)) continue;
            var d = i.getPersistentDataContainer();
            String id = d.get(weapon, PersistentDataType.STRING);
            Weapon row = pl.store.weapon(p.getUniqueId(), id);
            if (row == null || !p.getUniqueId().toString().equals(d.get(owner, PersistentDataType.STRING)) || row.serial() != d.getOrDefault(serial, PersistentDataType.INTEGER, -1) || !seen.add(id)) { inv.setItem(k, null); continue; }
            // An enchant paid just before a crash is on the item but not in the storage yet.
            Map<String, Integer> both = new TreeMap<>(decode(row.enchants()));
            enchants(i).forEach((e, n) -> both.merge(e, n, Math::max));
            i.editMeta(m -> { if (!both.isEmpty()) m.getPersistentDataContainer().set(enchants, PersistentDataType.STRING, encode(both)); });
            dress(p, i);
            inv.setItem(k, i);
            if (!encode(both).equals(row.enchants())) mirror(p, id, encode(both));
        }
    }

    public boolean has(Player p, String id) { for (ItemStack i : p.getInventory().getContents()) if (isWeapon(i) && id.equals(i.getPersistentDataContainer().get(weapon, PersistentDataType.STRING)) && weapon(p, i) != null) return true; return false; }

    private void mirror(Player p, String id, String text) {
        pl.insist(() -> pl.store.personal("gear:" + UUID.randomUUID(), "weapon-enchant", p.getUniqueId(), w -> { Weapon r = w.weapon(p.getUniqueId(), id); if (r != null) w.weapon(p.getUniqueId(), id, new Weapon(r.grade(), r.serial(), text)); return null; }));
    }

    public void buy(Player p, String op, String id, int have, Runnable then) {
        Play.Weapon w = pl.cfg.play.weapons.get(id);
        try {
            if (w == null || !pl.cfg.on("weapons")) throw new Reject("feature-off");
            if (!pl.ready || !pl.store.available()) throw new Reject("storage");
            if (pl.frozen) throw new Reject("maintenance");
        } catch (Reject e) { pl.fail(p, e); return; }
        pl.payouts.flush();
        pl.store.personal(op, "weapon", p.getUniqueId(), x -> PlayRules.buyWeapon(x, p.getUniqueId(), w, have)).whenComplete((g, e) -> pl.sync(() -> {
            if (e != null) { if (OmnessSkyBlock.cause(e) instanceof net.omnessempire.skyblock.data.Store.Unavailable) pl.unsure(p); else pl.fail(p, e); return; }
            pl.say(p, g == 1 ? "weapon.bought" : "weapon.upgraded", "weapon", new Raw(w.name().get(pl.lang(p))), "level", g, "coins", w.coins()[g - 1]);
            pl.sound(p, true);
            if (g == 1) issue(p, id, then); else { check(p); then.run(); }
        }));
    }

    /** Hands out the weapon again. The new serial makes every earlier copy worthless. */
    public void issue(Player p, String id, Runnable then) {
        Play.Weapon w = pl.cfg.play.weapons.get(id);
        if (w == null || !p.isOnline()) return;
        if (pl.dungeons.in(p)) { pl.fail(p, new Reject("dungeon-running")); return; }
        if (p.getInventory().firstEmpty() < 0) { pl.fail(p, new Reject("inventory-full")); return; }
        pl.store.personal("issue:" + UUID.randomUUID(), "weapon-issue", p.getUniqueId(), x -> {
            Weapon r = x.weapon(p.getUniqueId(), id);
            if (r == null) throw new Reject("changed");
            Weapon n = new Weapon(r.grade(), r.serial() + 1, r.enchants());
            x.weapon(p.getUniqueId(), id, n);
            return n;
        }).whenComplete((r, e) -> pl.sync(() -> {
            if (e != null) { pl.fail(p, e); return; }
            if (!p.isOnline()) return;
            check(p);
            if (p.getInventory().addItem(build(p, w, r)).isEmpty()) pl.say(p, "weapon.issued", "weapon", new Raw(w.name().get(pl.lang(p)))); else pl.fail(p, new Reject("inventory-full"));
            then.run();
        }));
    }

    // ------------------------------------------------------------------ enchants

    public static Map<String, Integer> decode(String s) {
        Map<String, Integer> m = new TreeMap<>();
        if (s != null) for (String e : s.split(";")) { String[] p = e.split(":"); if (p.length == 2 && p[1].matches("\\d{1,2}")) m.put(p[0], Integer.parseInt(p[1])); }
        return m;
    }
    public static String encode(Map<String, Integer> m) { return String.join(";", new TreeMap<>(m).entrySet().stream().map(e -> e.getKey() + ":" + e.getValue()).toList()); }

    public Map<String, Integer> enchants(ItemStack i) { return i == null || i.getType().isAir() ? Map.of() : decode(i.getPersistentDataContainer().get(enchants, PersistentDataType.STRING)); }

    /** Level with the limits of the current configuration, zero when switched off. */
    public long value(ItemStack i, String id) {
        if (!pl.cfg.on("xp-enchants")) return 0;
        Play.Enchant x = pl.cfg.play.enchants.get(id);
        return x == null ? 0 : x.value(enchants(i).getOrDefault(id, 0));
    }

    public static String group(ItemStack i) {
        if (i == null) return "";
        String n = i.getType().name();
        for (String t : List.of("PICKAXE", "SWORD", "SPEAR", "AXE")) if (n.endsWith("_" + t)) return t;
        return List.of("TRIDENT", "MACE", "BOW", "CROSSBOW").contains(n) ? n : "";
    }

    /** Price, item and storage are changed in one step on the main thread, a failed check changes nothing. */
    public void enchant(Player p, int slot, ItemStack seen, String id, int have, Runnable then) {
        try {
            Play.Enchant x = pl.cfg.play.enchants.get(id);
            if (x == null || !pl.cfg.on("xp-enchants")) throw new Reject("feature-off");
            if (pl.frozen) throw new Reject("maintenance");
            if (pl.dungeons.in(p)) throw new Reject("dungeon-running");
            ItemStack i = p.getInventory().getItem(slot);
            if (i == null || i.getAmount() != 1 || !i.equals(seen)) throw new Reject("item-changed");
            if (!x.on().contains(group(i))) throw new Reject("enchant-wrong");
            if (isWeapon(i) && weapon(p, i) == null) throw new Reject("item-changed");
            Map<String, Integer> m = new TreeMap<>(enchants(i));
            int now = m.getOrDefault(id, 0);
            if (now != have) throw new Reject("changed");
            if (now >= x.max()) throw new Reject("max-level");
            long price = x.xp()[now];
            int total = p.calculateTotalExperiencePoints();
            if (total < price) throw new Reject("missing", "quantity", price - total, "unit", "points");
            m.put(id, now + 1);
            String text = encode(m);
            i.editMeta(t -> t.getPersistentDataContainer().set(enchants, PersistentDataType.STRING, text));
            dress(p, i);
            p.getInventory().setItem(slot, i);
            p.setExperienceLevelAndProgress((int) (total - price));
            p.saveData();
            if (isWeapon(i)) mirror(p, i.getPersistentDataContainer().get(weapon, PersistentDataType.STRING), text);
            pl.say(p, "enchant.bought", "enchant", new Raw(x.name().get(pl.lang(p))), "level", now + 1, "points", price);
            pl.sound(p, true);
            then.run();
        } catch (Reject e) { pl.fail(p, e); }
    }

    /** Crafting and the grindstone would silently drop or copy paid enchants. */
    @EventHandler public void onCraft(PrepareItemCraftEvent e) { for (ItemStack i : e.getInventory().getMatrix()) if (isWeapon(i) || !enchants(i).isEmpty()) { e.getInventory().setResult(null); return; } }
    @EventHandler public void onGrind(PrepareGrindstoneEvent e) { for (ItemStack i : e.getInventory().getStorageContents()) if (isWeapon(i) || !enchants(i).isEmpty()) { e.setResult(null); return; } }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onCreative(InventoryCreativeEvent e) {
        if (!isWeapon(e.getCursor()) || !(e.getWhoClicked() instanceof Player p)) return;
        String id = e.getCursor().getPersistentDataContainer().get(weapon, PersistentDataType.STRING);
        // Moving the only copy is fine, a second one is not.
        org.bukkit.Bukkit.getScheduler().runTask(pl, () -> { if (p.isOnline() && id != null) check(p); });
    }

    // ------------------------------------------------------------------ fighting

    /** Weapon that really caused this damage: the hand for a hit, the shooting item for a projectile. */
    public static ItemStack used(Player p, Entity direct) {
        if (direct instanceof Trident t) return t.getItemStack();
        if (direct instanceof AbstractArrow a) return a.getWeapon();
        return direct.equals(p) ? p.getInventory().getItemInMainHand() : null;
    }

    private boolean ready(Player p, String what, int seconds) {
        long now = System.currentTimeMillis();
        String k = p.getUniqueId() + what;
        if (cooldown.getOrDefault(k, 0L) > now) return false;
        cooldown.put(k, now + seconds * 1000L);
        return true;
    }

    private static boolean matches(String target, LivingEntity e) {
        return switch (target) {
            case "ALL" -> true;
            case "UNDEAD" -> Tag.ENTITY_TYPES_UNDEAD.isTagged(e.getType());
            case "AQUATIC" -> Tag.ENTITY_TYPES_AQUATIC.isTagged(e.getType()) || e.getType() == EntityType.DROWNED || e.getType() == EntityType.ZOMBIE_NAUTILUS;
            case "FLYING" -> Set.of(EntityType.GHAST, EntityType.PHANTOM, EntityType.BLAZE, EntityType.VEX, EntityType.BREEZE, EntityType.BEE, EntityType.BAT, EntityType.ALLAY, EntityType.PARROT).contains(e.getType());
            default -> Set.of(EntityType.BLAZE, EntityType.GHAST, EntityType.MAGMA_CUBE, EntityType.PIGLIN, EntityType.PIGLIN_BRUTE, EntityType.HOGLIN, EntityType.ZOGLIN, EntityType.ZOMBIFIED_PIGLIN, EntityType.WITHER_SKELETON, EntityType.STRIDER).contains(e.getType());
        };
    }

    private boolean place(Player p) {
        if (p.getWorld().equals(pl.worlds.dungeons)) return true;
        IslandState s = pl.worlds.ours(p.getWorld()) && !p.getWorld().equals(pl.worlds.garden) ? pl.worlds.zone(p.getLocation()) : null;
        return s != null && s.members.containsKey(p.getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof LivingEntity mob) || mob instanceof Player || mob instanceof org.bukkit.entity.ArmorStand || e.getDamage() <= 0) return;
        var c = e.getCause();
        // Thorns, explosions and fire never carry a bonus, and nothing here deals damage again.
        if (c != EntityDamageEvent.DamageCause.ENTITY_ATTACK && c != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK && c != EntityDamageEvent.DamageCause.PROJECTILE) return;
        Player p = e.getDamager() instanceof Player x ? x : e.getDamager() instanceof Projectile j && j.getShooter() instanceof Player x ? x : null;
        if (p == null || !place(p)) return;
        ItemStack i = used(p, e.getDamager());
        if (i == null) return;
        long percent = value(i, "ostrina_lova");
        Play.Weapon w = weapon(p, i);
        if (w != null && matches(w.target(), mob)) {
            int g = grade(p, w);
            percent += w.bonus()[g - 1];
            long power = w.power()[g - 1];
            percent += switch (w.ability()) {
                case "SMITE", "EMPEROR" -> c != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK && p.getAttackCooldown() > 0.9f && ready(p, w.id(), w.cooldown()) ? power : 0;
                case "SNIPER" -> p.getLocation().distanceSquared(mob.getLocation()) >= 144 ? power : 0;
                case "TIDE" -> p.isInWater() || mob.isInWater() ? power : 0;
                default -> 0;
            };
        }
        percent = Math.min(percent, pl.cfg.play.maxBonus);
        if (percent > 0) e.setDamage(e.getDamage() * (100 + percent) / 100.0);
        long slow = value(i, "usporavanje");
        if (slow > 0 && c != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK && ThreadLocalRandom.current().nextInt(100) < slow) mob.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, pl.cfg.play.enchants.get("usporavanje").seconds() * 20, 0));
    }

    /** Runs before a stack turns the death into one member less. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void onKill(EntityDeathEvent e) {
        if (e.getEntity() instanceof Player) return;
        Player p = active(e);
        if (p == null || !place(p) || p.isDead()) return;
        ItemStack i = used(p, e.getDamageSource().getDirectEntity());
        if (i == null) return;
        long heal = value(i, "krvopija");
        var max = p.getAttribute(Attribute.MAX_HEALTH);
        if (heal > 0 && max != null && p.getHealth() < max.getValue() && ready(p, "krvopija", pl.cfg.play.enchants.get("krvopija").cooldown())) p.heal(Math.min(heal, max.getValue() - p.getHealth()));
        Play.Weapon w = weapon(p, i);
        if (w == null || !matches(w.target(), e.getEntity())) return;
        long power = w.power()[grade(p, w) - 1];
        if (w.ability().equals("SHIELD") && ready(p, w.id(), w.cooldown())) better(p, PotionEffectType.RESISTANCE, 80, (int) power - 1);
        if (w.ability().equals("FIRE") && ready(p, w.id(), w.cooldown())) better(p, PotionEffectType.FIRE_RESISTANCE, (int) power * 20, 0);
    }

    /** Gives an effect only when it does not shorten or weaken what the player already has. */
    public static void better(Player p, PotionEffectType t, int ticks, int level) {
        PotionEffect old = p.getPotionEffect(t);
        if (old != null && (old.getAmplifier() > level || old.getAmplifier() == level && (old.isInfinite() || old.getDuration() >= ticks))) return;
        p.addPotionEffect(new PotionEffect(t, ticks, level, true, false, true));
    }

    /** The player whose own hit or shot killed this mob. Traps, pets, thorns, fire and potions count for nobody. */
    public static Player active(EntityDeathEvent e) {
        var s = e.getDamageSource();
        if (!(s.getCausingEntity() instanceof Player p) || s.getDirectEntity() == null) return null;
        var t = s.getDamageType();
        if (t == org.bukkit.damage.DamageType.THORNS || t == org.bukkit.damage.DamageType.EXPLOSION || t == org.bukkit.damage.DamageType.PLAYER_EXPLOSION) return null;
        return s.getDirectEntity().equals(p) || s.getDirectEntity() instanceof AbstractArrow ? p : null;
    }

    public void quit(UUID u) { cooldown.keySet().removeIf(k -> k.startsWith(u.toString())); }
}
