package com.akashiic.vitagenesis.structure;

/**
 * What the structures ask of the generator of an End. Neither may touch the world, or load chunks: both are asked for
 * places whose chunks do not exist yet.
 */
public interface EndTerrain {

    /**
     * The biome of the cell of 4 blocks a position is in ({@code getNoiseBiome}), by its name in 26.4 without
     * {@code minecraft:}, such as {@code end_highlands}.
     */
    String biome(int x, int y, int z);

    /** Y of the first free block above the bare terrain of a column ({@code getBaseHeight}), 0 in the void. */
    int height(int x, int z);
}
