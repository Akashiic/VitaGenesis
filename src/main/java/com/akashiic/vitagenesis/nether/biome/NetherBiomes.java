package com.akashiic.vitagenesis.nether.biome;

import java.util.Arrays;

import com.akashiic.vitagenesis.nether.noise.NetherNoises;
import com.google.common.hash.Hashing;

/**
 * The biomes of the Nether of 26.4 for one world seed: {@code MultiNoiseBiomeSource} with the preset of the Nether, and
 * {@code BiomeManager}, which bends the borders of its cells of 4 blocks. Equal to the game at every block
 * ({@code tools/parity}). Immutable, so any thread can use it.
 */
public final class NetherBiomes {

    public static final byte NETHER_WASTES = 0;
    public static final byte SOUL_SAND_VALLEY = 1;
    public static final byte CRIMSON_FOREST = 2;
    public static final byte WARPED_FOREST = 3;
    public static final byte BASALT_DELTAS = 4;
    public static final int COUNT = 5;

    /**
     * The height at which the biome of a column is the one that 1.7.10 stores for the whole column. Only next to the
     * borders is it another one at other heights.
     */
    public static final int STORED_Y = 64;

    /** Temperature, humidity and offset of each biome. */
    private static final float[][] CLIMATES = { { 0.0F, 0.0F, 0.0F }, { 0.0F, -0.5F, 0.0F }, { 0.4F, 0.0F, 0.0F },
        { 0.0F, 0.5F, 0.375F }, { -0.5F, 0.0F, 0.175F } };
    private static final long[] TEMPERATURE = new long[COUNT];
    private static final long[] HUMIDITY = new long[COUNT];
    private static final long[] OFFSET = new long[COUNT];

    static {
        for (int i = 0; i < COUNT; i++) {
            TEMPERATURE[i] = quantize(CLIMATES[i][0]);
            HUMIDITY[i] = quantize(CLIMATES[i][1]);
            long offset = distance(quantize(CLIMATES[i][2]), 0L);
            OFFSET[i] = offset * offset;
        }
    }

    private final NetherNoises noises;
    private final long zoomSeed;

    public NetherBiomes(long seed, NetherNoises noises) {
        this.noises = noises;
        this.zoomSeed = Hashing.sha256()
            .hashLong(seed)
            .asLong();
    }

    /** {@code getNoiseBiome}: the biome of a cell of 4 x 4 blocks, the same at every height. */
    public byte cell(int cellX, int cellZ) {
        long temperature = quantize(this.noises.temperature(cellX << 2, cellZ << 2));
        long humidity = quantize(this.noises.humidity(cellX << 2, cellZ << 2));
        int nearest = 0;
        long best = Long.MAX_VALUE;
        for (int i = 0; i < COUNT; i++) {
            long dt = distance(TEMPERATURE[i], temperature);
            long dh = distance(HUMIDITY[i], humidity);
            long fitness = dt * dt + dh * dh + OFFSET[i];
            if (fitness < best) {
                best = fitness;
                nearest = i;
            }
        }
        return (byte) nearest;
    }

    /** {@code getBiome}: the biome of a block. For many blocks of a chunk, {@link #chunk} is faster. */
    public byte at(int x, int y, int z) {
        int cellX = x - 2 >> 2;
        int cellZ = z - 2 >> 2;
        byte b00 = this.cell(cellX, cellZ);
        byte b01 = this.cell(cellX, cellZ + 1);
        byte b10 = this.cell(cellX + 1, cellZ);
        byte b11 = this.cell(cellX + 1, cellZ + 1);
        if (b00 == b01 && b00 == b10 && b00 == b11) return b00;
        int corner = this.nearestCorner(x, y, z);
        return corner == 0 ? b00 : corner == 1 ? b01 : corner == 2 ? b10 : b11;
    }

    public Area chunk(int chunkX, int chunkZ) {
        return new Area(chunkX, chunkZ);
    }

    private static long quantize(float value) {
        return (long) (value * 10000.0F);
    }

    /** {@code Climate.Parameter.distance}, which counts a target that is met exactly as 1 away. */
    private static long distance(long point, long target) {
        long above = target - point + 1L;
        return above > 0L ? above : Math.max(point - target, 0L);
    }

    /**
     * Which of the cells around a block is the nearest to it once each one is moved by the random of its position: 2
     * for
     * the higher x plus 1 for the higher z. The height counts, but the cells above each other have the same biome.
     */
    private int nearestCorner(int x, int y, int z) {
        int cellX = x - 2 >> 2;
        int cellY = y - 2 >> 2;
        int cellZ = z - 2 >> 2;
        double inX = (x - 2 & 3) / 4.0D;
        double inY = (y - 2 & 3) / 4.0D;
        double inZ = (z - 2 & 3) / 4.0D;
        int nearest = 0;
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < 8; i++) {
            int cx = i >> 2;
            int cy = i >> 1 & 1;
            int cz = i & 1;
            double distance = this.distance(cellX + cx, cellY + cy, cellZ + cz, inX - cx, inY - cy, inZ - cz);
            if (best > distance) {
                best = distance;
                nearest = cx << 1 | cz;
            }
        }
        return nearest;
    }

    private double distance(int cellX, int cellY, int cellZ, double dx, double dy, double dz) {
        long random = next(this.zoomSeed, cellX);
        random = next(random, cellY);
        random = next(random, cellZ);
        random = next(random, cellX);
        random = next(random, cellY);
        random = next(random, cellZ);
        double x = dx + shift(random);
        random = next(random, this.zoomSeed);
        double y = dy + shift(random);
        random = next(random, this.zoomSeed);
        double z = dz + shift(random);
        return z * z + y * y + x * x;
    }

    private static long next(long random, long salt) {
        return random * (random * 6364136223846793005L + 1442695040888963407L) + salt;
    }

    private static double shift(long random) {
        return ((random >> 24 & 1023L) / 1024.0D - 0.5D) * 0.9D;
    }

    /** The biomes of the blocks of one chunk. */
    public final class Area {

        private static final int SIZE = 6;

        private final int minX;
        private final int minZ;
        /** The cells the chunk touches, from the one before its lowest corner on. */
        private final byte[] cells = new byte[SIZE * SIZE];

        private Area(int chunkX, int chunkZ) {
            this.minX = chunkX << 4;
            this.minZ = chunkZ << 4;
            for (int x = 0; x < SIZE; x++) {
                for (int z = 0; z < SIZE; z++) {
                    this.cells[x * SIZE + z] = NetherBiomes.this
                        .cell((this.minX >> 2) + x - 1, (this.minZ >> 2) + z - 1);
                }
            }
        }

        /** The biome of all the blocks of a column, or -1 if it depends on the height. */
        public byte column(int x, int z) {
            int i = ((x - 2 >> 2) + 1) * SIZE + (z - 2 >> 2) + 1;
            byte biome = this.cells[i];
            return biome == this.cells[i + 1] && biome == this.cells[i + SIZE] && biome == this.cells[i + SIZE + 1]
                ? biome
                : -1;
        }

        /** The biome of a block; x and z are 0 to 15. */
        public byte at(int x, int y, int z) {
            byte column = this.column(x, z);
            if (column >= 0) return column;
            int corner = NetherBiomes.this.nearestCorner(this.minX + x, y, this.minZ + z);
            return this.cells[((x - 2 >> 2) + 1 + (corner >> 1)) * SIZE + (z - 2 >> 2) + 1 + (corner & 1)];
        }

        /** The biomes of the cells of the chunk as bits, by their constants: each biome of its blocks is among them. */
        public int all() {
            int all = 0;
            for (byte cell : this.cells) all |= 1 << cell;
            return all;
        }

        /** The biomes at {@link #STORED_Y}, in the order of the biomes of a 1.7.10 chunk: z, then x. */
        public byte[] stored() {
            byte[] biomes = new byte[256];
            if (this.isUniform()) {
                Arrays.fill(biomes, this.cells[0]);
                return biomes;
            }
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) biomes[z << 4 | x] = this.at(x, STORED_Y, z);
            }
            return biomes;
        }

        private boolean isUniform() {
            for (byte cell : this.cells) if (cell != this.cells[0]) return false;
            return true;
        }
    }
}
