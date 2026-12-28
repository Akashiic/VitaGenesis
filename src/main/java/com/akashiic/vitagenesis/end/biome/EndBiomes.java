package com.akashiic.vitagenesis.end.biome;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLongArray;

import com.akashiic.vitagenesis.end.terrain.EndNoises;
import com.akashiic.vitagenesis.noise.BiomeZoom;

/**
 * The biomes of the End of 26.4 for one world seed: {@code TheEndBiomeSource}, which gives each chunk one, and
 * {@code BiomeManager}, which bends the borders. Equal to the game at every block ({@code tools/parity}). Any thread
 * can use it.
 */
public final class EndBiomes {

    /** The main island and the void round it. */
    public static final byte THE_END = 0;
    public static final byte END_HIGHLANDS = 1;
    public static final byte END_MIDLANDS = 2;
    public static final byte SMALL_END_ISLANDS = 3;
    public static final byte END_BARRENS = 4;
    public static final int COUNT = 5;
    private static final String[] NAMES = { "the_end", "end_highlands", "end_midlands", "small_end_islands",
        "end_barrens" };

    /**
     * The height at which the biome of a column is the one that 1.7.10 stores for the whole column. Only next to the
     * borders is it another one at other heights.
     */
    public static final int STORED_Y = 64;

    /** The chunks this near to the origin, squared, are those of the main island. */
    private static final long CENTRE = 4096L;
    private static final int CACHE = 1024;

    private final EndNoises noises;
    private final BiomeZoom zoom;
    /** Of chunks: 27 bits of x, 27 of z and 4 of the biome plus 1. */
    private final AtomicLongArray cache = new AtomicLongArray(CACHE);

    public EndBiomes(long seed, EndNoises noises) {
        this.noises = noises;
        this.zoom = new BiomeZoom(seed);
    }

    /** What 26.4 calls it, without its namespace. */
    public static String name(byte biome) {
        return NAMES[biome];
    }

    /** The biome of all the cells of a chunk. Only its blocks at the edges can have that of a chunk beside it. */
    public byte ofChunk(int chunkX, int chunkZ) {
        if ((long) chunkX * chunkX + (long) chunkZ * chunkZ <= CENTRE) return THE_END;
        int slot = (chunkZ & 31) << 5 | chunkX & 31;
        long key = (chunkX & 0x7FFFFFFL) << 31 | (chunkZ & 0x7FFFFFFL) << 4;
        long known = this.cache.get(slot);
        if ((known & ~15L) == key && (known & 15L) != 0L) return (byte) ((known & 15L) - 1L);
        byte biome = this.find(chunkX, chunkZ);
        this.cache.set(slot, key | biome + 1);
        return biome;
    }

    private byte find(int chunkX, int chunkZ) {
        float islands = this.noises.islands((chunkX * 2 + 1) * 8, (chunkZ * 2 + 1) * 8);
        if (islands > 0.25F) return END_HIGHLANDS;
        if (islands >= -0.0625F) return END_MIDLANDS;
        return islands < -0.21875F ? SMALL_END_ISLANDS : END_BARRENS;
    }

    /** {@code getNoiseBiome}: the biome of a cell of 4 x 4 blocks, the same at every height. */
    public byte cell(int cellX, int cellZ) {
        return this.ofChunk(cellX >> 2, cellZ >> 2);
    }

    /** {@code getBiome}: the biome of a block. */
    public byte at(int x, int y, int z) {
        int cellX = BiomeZoom.cell(x);
        int cellZ = BiomeZoom.cell(z);
        byte b00 = this.cell(cellX, cellZ);
        byte b01 = this.cell(cellX, cellZ + 1);
        byte b10 = this.cell(cellX + 1, cellZ);
        byte b11 = this.cell(cellX + 1, cellZ + 1);
        if (b00 == b01 && b00 == b10 && b00 == b11) return b00;
        int nearest = this.zoom.nearest(x, y, z);
        return (nearest & 4) == 0 ? (nearest & 1) == 0 ? b00 : b01 : (nearest & 1) == 0 ? b10 : b11;
    }

    /** The biomes of the columns of a chunk at {@link #STORED_Y}, in the order of a 1.7.10 chunk: z, then x. */
    public byte[] stored(int chunkX, int chunkZ) {
        byte[] biomes = new byte[256];
        byte own = this.ofChunk(chunkX, chunkZ);
        Arrays.fill(biomes, own);
        boolean uniform = true;
        for (int i = 0; i < 9; i++) uniform &= this.ofChunk(chunkX - 1 + i / 3, chunkZ - 1 + i % 3) == own;
        if (uniform) return biomes;
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                biomes[z << 4 | x] = this.at(chunkX << 4 | x, STORED_Y, chunkZ << 4 | z);
            }
        }
        return biomes;
    }
}
