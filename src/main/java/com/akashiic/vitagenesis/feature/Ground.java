package com.akashiic.vitagenesis.feature;

import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;

/** What the features of 26.4 want to know of a chunk with the ground of 26.4 and the 8 around it. */
interface Ground {

    /** The first height that is above all solid blocks of a column ({@code OCEAN_FLOOR_WG}). */
    int oceanFloor(int x, int z);

    /** The first height that is above all blocks of a column, water too ({@code WORLD_SURFACE_WG}). */
    int surface(int x, int z);

    OverworldBiome biome(int x, int y, int z);

    /** Whether some block of the 3 x 3 chunks can have one of the biomes of a mask. */
    boolean hasAny(long biomes);

    /** Whether a feature may change a block. */
    boolean isWritable(int x, int y, int z);

    /** A fluid that has to move once everything around it is there, or magma that makes bubbles in the water above. */
    void flow(int x, int y, int z);
}
