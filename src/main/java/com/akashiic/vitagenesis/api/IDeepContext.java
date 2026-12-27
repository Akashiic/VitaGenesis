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
    /** @since API 2 */
    String CAVE_ICE = "ice";
    /** @since API 2 */
    String CAVE_SULFUR = "sulfur";
    /** @since API 3 */
    String CAVE_DEEP_DARK = "deep_dark";

    /** Highest Y caves and cave features may change: below it the solid seal under Y 0 begins. */
    int ceiling();

    /**
     * Cave biome of a column of the region ({@link #CAVE_NORMAL}, {@link #CAVE_LUSH}, {@link #CAVE_DRIPSTONE},
     * {@link #CAVE_ICE}, {@link #CAVE_SULFUR}, {@link #CAVE_DEEP_DARK}), for biome conditions; {@link #CAVE_NORMAL}
     * outside the region. More may come: treat an unknown one as {@link #CAVE_NORMAL}.
     */
    String caveBiome(int x, int z);

    /**
     * Cave biome of a block. Over the ground of 26.4 it changes with the height; elsewhere it is that of the column.
     *
     * @since API 4
     */
    default String caveBiome(int x, int y, int z) {
        return this.caveBiome(x, z);
    }
}
