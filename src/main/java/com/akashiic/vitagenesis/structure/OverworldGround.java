package com.akashiic.vitagenesis.structure;

import net.minecraft.world.biome.BiomeGenBase;

import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;

/**
 * What the structures ask of the generator of the overworld of 26.4. None of it touches the world or makes chunks, so
 * all of it can be asked while a chunk is being made.
 */
public interface OverworldGround {

    /**
     * The biome of the cell of 4 blocks a position is in ({@code getNoiseBiome}): not the one of the block, whose
     * borders are bent ({@code BiomeManager}).
     */
    default OverworldBiome biome(int x, int y, int z) {
        return this.biome(x, y, z, null);
    }

    /** @param last what the search before gave, or null: 26.4 stays with it where two biomes are as near */
    OverworldBiome biome(int x, int y, int z, OverworldBiome last);

    /** The biome of another mod that a column has in place of one of 26.4, or null. */
    BiomeGenBase other(int x, int z, OverworldBiome biome);

    /** The first height above the ground and the water, before the surface, the caves and the structures. */
    int surface(int x, int z);

    /** The first height above the ground alone. */
    int floor(int x, int z);

    /**
     * The blocks of a column before the surface, the caves and the structures: air, water, lava or stone of
     * {@link com.akashiic.vitagenesis.overworld.terrain.OverworldChunk}.
     *
     * @param out gets the 384 of them from -64 up
     */
    void column(int x, int z, byte[] out);

    /** Whether a chunk is older than this generator. The answer never changes. */
    boolean isOld(int chunkX, int chunkZ);
}
