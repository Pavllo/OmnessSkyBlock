package net.omnessempire.skyblock.play;

import java.util.function.Consumer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractCubeMob;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Hoglin;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.PiglinAbstract;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.inventory.ItemStack;

/** Uniform mobs for spawners and dungeons: adults without random variants, with the usual weapon of their species. */
final class Mobs {
    private Mobs() {}

    static LivingEntity spawn(Location l, String species, int size, CreatureSpawnEvent.SpawnReason reason, Consumer<LivingEntity> before) {
        Class<? extends org.bukkit.entity.Entity> c = EntityType.valueOf(species).getEntityClass();
        if (c == null || !LivingEntity.class.isAssignableFrom(c)) throw new IllegalArgumentException("Not a living species: " + species);
        return l.getWorld().spawn(l, c.asSubclass(LivingEntity.class), reason, false, e -> {
            if (e instanceof Ageable a) a.setAdult();
            if (e instanceof AbstractCubeMob s) s.setSize(size);
            if (e instanceof PiglinAbstract p) p.setImmuneToZombification(true);
            if (e instanceof Hoglin h) h.setImmuneToZombification(true);
            kit(e, species);
            e.setCanPickupItems(false);
            before.accept(e);
        });
    }

    private static void kit(LivingEntity e, String species) {
        Material m = switch (species) {
            case "SKELETON", "STRAY", "BOGGED", "PARCHED" -> Material.BOW;
            case "WITHER_SKELETON" -> Material.STONE_SWORD;
            case "PIGLIN", "ZOMBIFIED_PIGLIN" -> Material.GOLDEN_SWORD;
            case "PIGLIN_BRUTE" -> Material.GOLDEN_AXE;
            case "PILLAGER" -> Material.CROSSBOW;
            case "VINDICATOR" -> Material.IRON_AXE;
            default -> null;
        };
        if (m != null && e.getEquipment() != null) e.getEquipment().setItemInMainHand(new ItemStack(m));
    }

    static void health(LivingEntity e, double health) {
        var a = e.getAttribute(Attribute.MAX_HEALTH);
        if (a == null) return;
        a.setBaseValue(Math.clamp(health, 1, 1024));
        e.setHealth(a.getValue());
    }

    /** Free room around the feet: 0 for usual mobs, more for the big ones. */
    static int width(String species) { return switch (species) { case "GHAST" -> 2; case "RAVAGER", "ELDER_GUARDIAN", "SNIFFER", "IRON_GOLEM", "HOGLIN", "ZOGLIN", "CAMEL", "CAMEL_HUSK", "POLAR_BEAR", "PANDA", "TURTLE", "NAUTILUS", "ZOMBIE_NAUTILUS", "SULFUR_CUBE", "SLIME", "MAGMA_CUBE" -> 1; default -> 0; }; }
    static int height(String species) { return switch (species) { case "GHAST" -> 5; case "RAVAGER", "ENDERMAN", "IRON_GOLEM", "WITHER_SKELETON", "CAMEL", "CAMEL_HUSK" -> 3; case "COD", "SALMON", "TROPICAL_FISH", "PUFFERFISH", "SQUID", "GLOW_SQUID", "AXOLOTL" -> 1; default -> 2; }; }

    /** Whether this species can appear with its feet in this block. */
    static boolean fits(Block feet, String species, String environment) {
        int w = width(species), h = height(species);
        for (int y = 0; y < h; y++) for (int x = -w; x <= w; x++) for (int z = -w; z <= w; z++) {
            Block b = feet.getRelative(x, y, z);
            boolean ok = switch (environment) {
                case "WATER" -> b.getType() == Material.WATER;
                case "LAVA" -> y == 0 ? b.getType() == Material.LAVA : b.isPassable() && !b.isLiquid();
                default -> b.isPassable() && !b.isLiquid();
            };
            if (!ok) return false;
        }
        return !environment.equals("GROUND") || feet.getRelative(0, -1, 0).isSolid();
    }
}
