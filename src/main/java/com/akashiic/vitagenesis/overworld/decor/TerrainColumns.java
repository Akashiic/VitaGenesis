package com.akashiic.vitagenesis.overworld.decor;

import net.minecraft.world.chunk.Chunk;

/** The heights of the terrain of one chunk before anything was placed on it, for the structures. */
public final class TerrainColumns {

    private final int[] heights;

    private TerrainColumns(int[] heights) {
        this.heights = heights;
    }

    /** Null once the features of the chunk are placed, or if it is not of the new terrain. */
    public static TerrainColumns of(Chunk chunk) {
        int[] heights = TerrainHeights.of(chunk);
        return heights == null ? null : new TerrainColumns(heights);
    }

    /** The first height above the terrain and its water. */
    public int surface(int x, int z) {
        return TerrainHeights.get(this.heights, false, x & 15, z & 15);
    }

    /** The first height above the terrain alone. */
    public int floor(int x, int z) {
        return TerrainHeights.get(this.heights, true, x & 15, z & 15);
    }
}
