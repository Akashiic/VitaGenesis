package com.akashiic.vitagenesis.end;

import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.akashiic.vitagenesis.end.biome.EndBiomes;
import com.akashiic.vitagenesis.end.terrain.EndTerrainGenerator;
import com.akashiic.vitagenesis.terrain.CellChunkManager;

/** The biomes of the End: of each column the one at {@link EndBiomes#STORED_Y}. */
public final class EndChunkManager extends CellChunkManager {

    private final EndTerrainGenerator terrain;

    EndChunkManager(World world) {
        this.terrain = new EndTerrainGenerator(world.getSeed());
    }

    /** Shared with the generator of the same world. */
    EndTerrainGenerator terrain() {
        return this.terrain;
    }

    @Override
    protected BiomeGenBase cell(int cellX, int cellZ) {
        return EndGeneration.biome(
            this.terrain.biomes()
                .cell(cellX, cellZ));
    }

    @Override
    protected byte[] findChunk(int chunkX, int chunkZ) {
        return this.terrain.biomes()
            .stored(chunkX, chunkZ);
    }

    @Override
    protected BiomeGenBase biome(byte number) {
        return EndGeneration.biome(number);
    }
}
