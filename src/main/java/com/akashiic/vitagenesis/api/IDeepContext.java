package com.akashiic.vitagenesis.api;

/**
 * What VitaGenesis knows about the region a feature is placed in.
 *
 * @since API 1
 */
public interface IDeepContext {

    String CAVE_NORMAL = "normal";
    String CAVE_LUSH = "lush";
    String CAVE_DRIPSTONE = "dripstone";

    /** Highest Y caves and cave features may change: below it the solid seal under Y 0 begins. */
    int ceiling();

    /**
     * Cave biome of a column of the region ({@link #CAVE_NORMAL}, {@link #CAVE_LUSH}, {@link #CAVE_DRIPSTONE}), for
     * biome conditions; {@link #CAVE_NORMAL} outside the region.
     */
    String caveBiome(int x, int z);
}
