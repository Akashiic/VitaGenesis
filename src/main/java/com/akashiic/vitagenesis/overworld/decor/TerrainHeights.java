package com.akashiic.vitagenesis.overworld.decor;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.vitagenesis.VitaGenesis;

/**
 * The heights of the terrain of a chunk before anything is placed on it, which most features start from. Saved with the
 * chunk until the features of all of the 3 x 3 around are placed, since those reach into it and what is placed already,
 * such as the ice on the sea, is no ground; for each column, by x and then z, one number with both heights.
 */
public final class TerrainHeights {

    private static final String KEY = "H";
    /** The same, once the chunk itself has its features. */
    private static final String PLACED = "HP";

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

    /** The features of the chunk are placed, or about to be. */
    static void setPlaced(NBTTagCompound data) {
        data.setIntArray(PLACED, data.getIntArray(KEY));
        data.removeTag(KEY);
    }

    /** Whether the heights are kept only for the features of the chunks around. */
    static boolean isPlaced(NBTTagCompound data) {
        return data.hasKey(PLACED);
    }

    static void forget(NBTTagCompound data) {
        data.removeTag(PLACED);
    }

    /** Whether the features of the chunk are still to be placed. */
    static boolean has(NBTTagCompound data) {
        return data.hasKey(KEY);
    }

    /** Null if the features of all chunks around are placed, or if it is not of the new terrain. */
    static int[] of(Chunk chunk) {
        NBTTagCompound data = BellowAPI.getGeneratorData(chunk, VitaGenesis.GENERATOR_ID);
        return has(data) ? data.getIntArray(KEY) : isPlaced(data) ? data.getIntArray(PLACED) : null;
    }

    static int get(int[] heights, boolean floor, int x, int z) {
        int both = heights[x << 4 | z];
        return floor ? (short) both : both >> 16;
    }
}
