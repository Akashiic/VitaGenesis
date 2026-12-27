package com.akashiic.vitagenesis.end.terrain;

import com.akashiic.vitagenesis.end.biome.EndBiomes;

/**
 * The terrain of the End of 26.4 for one world seed ({@code NoiseBasedChunkGenerator}): end stone and nothing else,
 * equal to the game block by block ({@code tools/parity}). It does not know the world, and is immutable, so any thread
 * can use it.
 */
public final class EndTerrainGenerator {

    /** The height of a chunk of the End, in 26.4 and in 1.7.10. */
    public static final int HEIGHT = 128;
    public static final int SIZE = 16 * HEIGHT * 16;
    /** From this height on there is only air. */
    public static final int TOP = EndDensity.TOP;

    private final EndNoises noises;
    private final EndBiomes biomes;

    public EndTerrainGenerator(long seed) {
        this.noises = new EndNoises(seed);
        this.biomes = new EndBiomes(seed, this.noises);
    }

    public EndBiomes biomes() {
        return this.biomes;
    }

    /** The order of the block arrays of 1.7.10 chunks; x and z are 0 to 15. */
    public static int index(int x, int y, int z) {
        return (x << 4 | z) << 7 | y;
    }

    /** Whether each block of a chunk is end stone, in the order of {@link #index}. */
    public boolean[] generate(int chunkX, int chunkZ) {
        boolean[] solid = new boolean[SIZE];
        this.density(chunkX, chunkZ, (index, density) -> solid[index] = density > 0.0F);
        return solid;
    }

    /** {@code getFirstFreeHeight}: the lowest height above all the blocks of a column, 0 where there are none. */
    public int height(int x, int z) {
        int n = EndDensity.CORNERS_Y;
        float[] corners = EndDensity.corners(this.noises, x & ~7, z & ~7, 2);
        float[] columns = new float[3 * n];
        float[] density = new float[TOP];
        EndDensity.between(corners, 0, 2 * n, x & 7, columns, 0);
        EndDensity.between(corners, n, 3 * n, x & 7, columns, n);
        EndDensity.between(columns, 0, n, z & 7, columns, 2 * n);
        EndDensity.column(columns, 2 * n, density);
        int y = TOP;
        while (y > 0 && !(density[y - 1] > 0.0F)) y--;
        return y;
    }

    /** The {@code final_density} of a chunk below {@link #TOP}, for the parity test. */
    float[] finalDensity(int chunkX, int chunkZ) {
        float[] out = new float[SIZE];
        this.density(chunkX, chunkZ, (index, density) -> out[index] = EndDensity.squeeze(density));
        return out;
    }

    private void density(int chunkX, int chunkZ, Sink sink) {
        int n = EndDensity.CORNERS_Y;
        float[] corners = EndDensity.corners(this.noises, chunkX << 4, chunkZ << 4, 3);
        float[] row = new float[3 * n];
        float[] line = new float[n];
        float[] density = new float[TOP];
        for (int x = 0; x < 16; x++) {
            for (int cz = 0; cz < 3; cz++) {
                int first = ((x >> 3) * 3 + cz) * n;
                EndDensity.between(corners, first, first + 3 * n, x & 7, row, cz * n);
            }
            for (int z = 0; z < 16; z++) {
                int first = (z >> 3) * n;
                EndDensity.between(row, first, first + n, z & 7, line, 0);
                EndDensity.column(line, 0, density);
                for (int y = 0; y < TOP; y++) sink.set(index(x, y, z), density[y]);
            }
        }
    }

    private interface Sink {

        void set(int index, float density);
    }
}
