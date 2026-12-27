package com.akashiic.vitagenesis.overworld.decor;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.vitagenesis.VitaGenesis;

/**
 * The heights of the terrain of a chunk before anything is placed on it, which most features start from. Saved with the
 * chunk until its features are placed; for each column, by x and then z, one number with both heights.
 */
public final class TerrainHeights {

    private static final String KEY = "H";

    private TerrainHeights() {}

    /**
     * @param surface the first height above the terrain
     * @param floor   the same without water and lava
     */
    public static int pack(int surface, int floor) {
        return surface << 16 | floor & 0xFFFF;
    }

    public static void save(NBTTagCompound data, int[] heights) {
        data.setIntArray(KEY, heights);
    }

    static void forget(NBTTagCompound data) {
        data.removeTag(KEY);
    }

    /** Whether the features of the chunk are still to be placed. */
    static boolean has(NBTTagCompound data) {
        return data.hasKey(KEY);
    }

    /** Null if its features are placed, or if it is not of the new terrain. */
    static int[] of(Chunk chunk) {
        NBTTagCompound data = BellowAPI.getGeneratorData(chunk, VitaGenesis.GENERATOR_ID);
        return has(data) ? data.getIntArray(KEY) : null;
    }

    static int get(int[] heights, boolean floor, int x, int z) {
        int both = heights[x << 4 | z];
        return floor ? (short) both : both >> 16;
    }
}
