package com.akashiic.vitagenesis.nether;

import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.akashiic.vitagenesis.nether.biome.NetherBiomes;
import com.akashiic.vitagenesis.nether.terrain.NetherTerrainGenerator;
import com.akashiic.vitagenesis.terrain.CellChunkManager;

/** The biomes of the Nether: of each column the one at {@link NetherBiomes#STORED_Y}. */
public final class NetherChunkManager extends CellChunkManager {

    private final NetherTerrainGenerator terrain;

    NetherChunkManager(World world) {
        this.terrain = new NetherTerrainGenerator(world.getSeed());
    }

    /** Shared with the generator of the same world. */
    NetherTerrainGenerator terrain() {
        return this.terrain;
    }

    @Override
    protected BiomeGenBase cell(int cellX, int cellZ) {
        return NetherGeneration.biome(
            this.terrain.biomes()
                .cell(cellX, cellZ));
    }

    @Override
    protected byte[] findChunk(int chunkX, int chunkZ) {
        return this.terrain.biomes()
            .chunk(chunkX, chunkZ)
            .stored();
    }

    @Override
    protected BiomeGenBase biome(byte number) {
        return NetherGeneration.biome(number);
    }
}
