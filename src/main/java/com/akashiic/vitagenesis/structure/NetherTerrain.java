package com.akashiic.vitagenesis.structure;

import net.minecraft.world.biome.BiomeGenBase;

/**
 * What the structures ask of the generator of a Nether. None of it may touch the world, or load chunks. {@link #biome}
 * and {@link #column} are asked while a chunk is being made, by {@link NetherStructures#beard} and the fortresses;
 * {@link #blocks} never is.
 */
public interface NetherTerrain {

    /**
     * The biome of the cell of 4 blocks a position is in ({@code getNoiseBiome}): not the one of the block, whose
     * borders
     * are blurred ({@code BiomeManager}).
     */
    BiomeGenBase biome(int x, int y, int z);

    /**
     * The bare terrain of a column ({@code getBaseColumn}): the noise without the surface, caves and structures.
     *
     * @param solid gets, by y, whether the terrain is solid there. What is open below y 32 is lava.
     */
    void column(int x, int z, boolean[] solid);

    /**
     * A whole chunk with its surface and caves, bent by the fossils, but without fortresses.
     *
     * @param out 32768 codes, at {@code (x << 4 | z) << 7 | y}: the constants here, anything else is solid
     */
    void blocks(int chunkX, int chunkZ, byte[] out);

    byte AIR = 0;
    byte LAVA = 1;
    byte BEDROCK = 2;
    byte NETHERRACK = 3;
}
