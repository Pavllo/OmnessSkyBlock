package net.omnessempire.skyblock.world;

import java.util.function.Supplier;
import net.omnessempire.skyblock.config.Settings;
import net.omnessempire.skyblock.data.IslandState;
import net.omnessempire.skyblock.data.Store;
import net.omnessempire.skyblock.game.Game;
import net.omnessempire.skyblock.rules.GardenGrid;
import net.omnessempire.skyblock.rules.SpiralGrid;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;

/** The plugin's own worlds and the constant time answer to "whose place is this". */
public final class Worlds {
    public enum Kind { ISLAND, GARDEN, NETHER, END }

    private final Supplier<Settings> cfg;
    private final Supplier<Store> store;
    public final World islands, garden, nether, end;
    /** Dungeon arenas. Not part of any island, guarded by its own listener. Null while dungeons are off at the start. */
    public final World dungeons;
    private final int spacing;
    /** Soil level of the garden and the optional dimensions. */
    public final int ground;
    /** Soil level of islands, one block below the arrival height. */
    public final int islandGround;

    public Worlds(Supplier<Settings> cfg, Supplier<Store> store) {
        this.cfg = cfg; this.store = store;
        Settings c = cfg.get();
        spacing = c.spacing; ground = c.groundY; islandGround = c.islandSpawnY - 1;
        islands = create(c.islandWorld, World.Environment.NORMAL, Biome.PLAINS);
        garden = create(c.gardenWorld, World.Environment.NORMAL, Biome.PLAINS);
        nether = c.netherEnabled ? create(c.netherWorld, World.Environment.NETHER, Biome.NETHER_WASTES) : null;
        end = c.endEnabled ? create(c.endWorld, World.Environment.THE_END, Biome.THE_END) : null;
        dungeons = c.on("dungeons") ? create(c.play.world, World.Environment.NORMAL, Biome.PLAINS) : null;
        if (dungeons != null) {
            dungeons.setDifficulty(Difficulty.NORMAL);
            for (var r : java.util.List.of(GameRules.SPAWN_MOBS, GameRules.SPAWN_MONSTERS, GameRules.SPAWN_WANDERING_TRADERS, GameRules.SPAWN_PATROLS, GameRules.MOB_GRIEFING, GameRules.ADVANCE_WEATHER, GameRules.ADVANCE_TIME, GameRules.MOB_DROPS, GameRules.SPREAD_VINES, GameRules.WATER_SOURCE_CONVERSION)) dungeons.setGameRule(r, false);
            dungeons.setGameRule(GameRules.KEEP_INVENTORY, true);
            dungeons.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
            dungeons.setStorm(false);
            dungeons.setThundering(false);
            dungeons.setTime(18000);
        }
        islands.setDifficulty(Difficulty.NORMAL);
        islands.setGameRule(GameRules.SPAWN_WANDERING_TRADERS, false);
        islands.setGameRule(GameRules.SPAWN_PATROLS, false);
        garden.setDifficulty(Difficulty.PEACEFUL);
        garden.setGameRule(GameRules.SPAWN_MOBS, false);
        garden.setGameRule(GameRules.SPAWN_MONSTERS, false);
        garden.setGameRule(GameRules.SPAWN_WANDERING_TRADERS, false);
        garden.setGameRule(GameRules.SPAWN_PATROLS, false);
        garden.setGameRule(GameRules.MOB_GRIEFING, false);
        garden.setGameRule(GameRules.ADVANCE_WEATHER, false);
        garden.setGameRule(GameRules.ADVANCE_TIME, false);
        garden.setGameRule(GameRules.SPREAD_VINES, false);
        garden.setGameRule(GameRules.WATER_SOURCE_CONVERSION, false);
        garden.setStorm(false);
        garden.setThundering(false);
        garden.setTime(6000);
        apply(c);
    }

    public void apply(Settings c) { garden.setGameRule(GameRules.RANDOM_TICK_SPEED, c.gardenTickSpeed); }

    private World create(String name, World.Environment env, Biome biome) {
        World w = new WorldCreator(name).environment(env).type(env == World.Environment.NORMAL ? org.bukkit.WorldType.FLAT : org.bukkit.WorldType.NORMAL).generator(new VoidGenerator(biome))
                .generatorSettings("{\"layers\":[{\"block\":\"minecraft:air\",\"height\":1}],\"biome\":\"minecraft:the_void\",\"lakes\":false,\"features\":false}").generateStructures(false).createWorld();
        if (w == null) throw new IllegalStateException("World " + name + " could not be created");
        w.setPVP(false);
        w.setSpawnLocation(0, (name.equals(cfg.get().islandWorld) ? islandGround : ground) + 1, 0);
        return w;
    }

    public int ground(World w) { return w.equals(islands) ? islandGround : ground; }
    public Kind kind(World w) { return w == null ? null : w.equals(islands) ? Kind.ISLAND : w.equals(garden) ? Kind.GARDEN : w.equals(nether) ? Kind.NETHER : w.equals(end) ? Kind.END : null; }
    public boolean ours(World w) { return kind(w) != null; }

    /** The first End cell stays empty because the server places its dragon arena there. */
    private int cell(Kind k, int grid) { return k == Kind.END ? grid + 1 : grid; }
    public int centerX(World w, int grid) { return SpiralGrid.centerX(cell(kind(w), grid), spacing); }
    public int centerZ(World w, int grid) { return SpiralGrid.centerZ(cell(kind(w), grid), spacing); }

    /** Island whose cell contains this column, also outside its border. */
    public IslandState cellOwner(World w, int x, int z) {
        Kind k = kind(w);
        if (k == null || store.get() == null) return null;
        int n = SpiralGrid.at(x, z, spacing);
        return k == Kind.END ? n == 0 ? null : store.get().atGrid(n - 1) : store.get().atGrid(n);
    }

    public boolean inside(IslandState s, World w, int x, int z) {
        int dx = x - centerX(w, s.grid), dz = z - centerZ(w, s.grid);
        if (w.equals(garden)) return GardenGrid.inside(dx, dz);
        int r = Game.radius(s, cfg.get());
        return Math.abs(dx) <= r && Math.abs(dz) <= r;
    }

    /** Island whose own area contains this column, or null for foreign and unknown places. */
    public IslandState zone(World w, int x, int z) {
        IslandState s = cellOwner(w, x, z);
        return s != null && inside(s, w, x, z) ? s : null;
    }
    public IslandState zone(Location l) { return zone(l.getWorld(), l.getBlockX(), l.getBlockZ()); }
    public IslandState zone(Block b) { return zone(b.getWorld(), b.getX(), b.getZ()); }

    public Location at(World w, IslandState s, double x, double y, double z, float yaw) { return new Location(w, centerX(w, s.grid) + x, ground(w) + y, centerZ(w, s.grid) + z, yaw, 0); }

    // ------------------------------------------------------------------ safe arrival

    private static final java.util.Set<Material> HARMFUL = java.util.Set.of(Material.MAGMA_BLOCK, Material.CACTUS, Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.FIRE, Material.SOUL_FIRE, Material.LAVA,
            Material.SWEET_BERRY_BUSH, Material.WITHER_ROSE, Material.POWDER_SNOW, Material.POINTED_DRIPSTONE, Material.NETHER_PORTAL, Material.END_PORTAL, Material.COBWEB);

    private static boolean free(Block b) { return b.isPassable() && !b.isLiquid() && !HARMFUL.contains(b.getType()); }

    /** Whether a player can stand with the feet in this block. */
    public static boolean standable(Block feet) {
        Block floor = feet.getRelative(0, -1, 0);
        return free(feet) && free(feet.getRelative(0, 1, 0)) && !floor.isPassable() && !HARMFUL.contains(floor.getType()) && floor.getBoundingBox().getHeight() <= 1.0;
    }

    /** Nearest safe place in loaded chunks around a wish, or null. */
    public Location safe(Location wish, IslandState owner) {
        World w = wish.getWorld();
        int x = wish.getBlockX(), y = wish.getBlockY(), z = wish.getBlockZ();
        Location best = null;
        double score = Double.MAX_VALUE;
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
            if (!w.isChunkLoaded(x + dx >> 4, z + dz >> 4) || owner != null && !inside(owner, w, x + dx, z + dz)) continue;
            for (int dy = -6; dy <= 6; dy++) {
                double d = dx * dx + dz * dz + dy * dy * 1.5;
                if (d >= score || y + dy <= w.getMinHeight() || y + dy >= w.getMaxHeight() - 2 || !standable(w.getBlockAt(x + dx, y + dy, z + dz))) continue;
                score = d;
                best = d == 0 ? wish.clone() : new Location(w, x + dx + 0.5, y + dy, z + dz + 0.5, wish.getYaw(), wish.getPitch());
            }
        }
        return best;
    }
}
