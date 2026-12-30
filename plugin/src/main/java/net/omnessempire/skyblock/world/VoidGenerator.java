package net.omnessempire.skyblock.world;

import java.util.List;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

/** Completely empty chunks with one biome. */
public final class VoidGenerator extends ChunkGenerator {
    private final Biome biome;
    public VoidGenerator(Biome biome) { this.biome = biome; }
    @Override public BiomeProvider getDefaultBiomeProvider(WorldInfo w) {
        return new BiomeProvider() {
            @Override public Biome getBiome(WorldInfo i, int x, int y, int z) { return biome; }
            @Override public List<Biome> getBiomes(WorldInfo i) { return List.of(biome); }
        };
    }
}
