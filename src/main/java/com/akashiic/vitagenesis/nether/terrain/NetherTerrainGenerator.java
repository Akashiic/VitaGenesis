package com.akashiic.vitagenesis.nether.terrain;

import com.akashiic.vitagenesis.nether.biome.NetherBiomes;
import com.akashiic.vitagenesis.nether.noise.NetherNoises;

/**
 * The terrain of the Nether of 26.4 for one world seed ({@code NoiseBasedChunkGenerator} and
 * {@code ChunkTerrainBuilder}): shape, lava sea, bedrock, surface and caves, equal to the game block by block
 * ({@code tools/parity}). It does not know the world, and is immutable, so any thread can use it.
 */
public final class NetherTerrainGenerator {

    /** What structures add to the density of a chunk, at block coordinates. */
    public interface Shaper {

        float density(int x, int y, int z);
    }

    private final long seed;
    private final NetherNoises noises;
    private final NetherBiomes biomes;

    public NetherTerrainGenerator(long seed) {
        this.seed = seed;
        this.noises = new NetherNoises(seed);
        this.biomes = new NetherBiomes(seed, this.noises);
    }

    public NetherBiomes biomes() {
        return this.biomes;
    }

    /**
     * Fills {@code out}, in the order of {@link NetherChunk#index}, with the constants of {@link NetherChunk}.
     *
     * @param shaper null if no structure changes the terrain here
     */
    public void generate(int chunkX, int chunkZ, Shaper shaper, byte[] out) {
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        NetherCaves caves = NetherCaves.carve(this.seed, chunkX, chunkZ);
        NetherSurface surface = new NetherSurface(this.noises, this.biomes.chunk(chunkX, chunkZ), chunkX, chunkZ);
        ChunkDensity density = new ChunkDensity(minX, minZ);
        float[] column = new float[NetherChunk.HEIGHT];
        for (int x = 0; x < 16; x++) {
            density.row(x);
            for (int z = 0; z < 16; z++) {
                density.column(z, column);
                if (shaper != null) shape(shaper, minX + x, minZ + z, column);
                fill(column, surface, caves, x, z, out);
            }
        }
    }

    /**
     * {@code getBaseColumn}: whether each of the 128 blocks of a column is solid, without structures, surface and
     * caves.
     */
    public void column(int x, int z, boolean[] solid) {
        float[] density = new float[NetherChunk.HEIGHT];
        this.density(x, z, density);
        for (int y = 0; y < NetherChunk.HEIGHT; y++) solid[y] = density[y] > 0.0F;
    }

    private void density(int x, int z, float[] density) {
        int n = NetherDensity.CORNERS_Y;
        float[] corners = NetherDensity.corners(this.noises.base, x & ~3, z & ~3, 2, 2);
        float[] columns = new float[3 * n];
        NetherDensity.between(corners, 0, 2 * n, x & 3, columns, 0);
        NetherDensity.between(corners, n, 3 * n, x & 3, columns, n);
        NetherDensity.between(columns, 0, n, z & 3, columns, 2 * n);
        NetherDensity.column(columns, 2 * n, density);
    }

    /** The whole {@code final_density} of a chunk without structures, for the parity test. */
    float[] finalDensity(int chunkX, int chunkZ) {
        float[] out = new float[NetherChunk.SIZE];
        ChunkDensity density = new ChunkDensity(chunkX << 4, chunkZ << 4);
        float[] column = new float[NetherChunk.HEIGHT];
        for (int x = 0; x < 16; x++) {
            density.row(x);
            for (int z = 0; z < 16; z++) {
                density.column(z, column);
                for (int y = 0; y < column.length; y++) {
                    out[NetherChunk.index(x, y, z)] = NetherDensity.squeeze(column[y]);
                }
            }
        }
        return out;
    }

    private static void shape(Shaper shaper, int x, int z, float[] column) {
        for (int y = 0; y < column.length; y++) {
            column[y] = NetherDensity.squeeze(column[y]) + shaper.density(x, y, z);
        }
    }

    /** {@code ChunkTerrainBuilder.fillColumn}. */
    private static void fill(float[] density, NetherSurface surface, NetherCaves caves, int x, int z, byte[] out) {
        surface.column(x, z);
        int start = NetherChunk.index(x, 0, z);
        int above = 0;
        int bottom = Integer.MAX_VALUE;
        for (int y = NetherChunk.HEIGHT - 1; y >= 0; y--) {
            byte open = y < NetherChunk.SEA_LEVEL ? NetherChunk.LAVA : NetherChunk.AIR;
            if (!(density[y] > 0.0F)) {
                if (open == NetherChunk.AIR) above = 0;
                out[start + y] = open;
                continue;
            }
            if (y <= bottom) {
                // the lowest block of the rock that starts here
                bottom = y;
                while (bottom > 0 && density[bottom - 1] > 0.0F) bottom--;
                if (bottom == 0) bottom = Short.MIN_VALUE;
            }
            above++;
            byte block = surface.block(y, above, y - bottom + 1);
            out[start + y] = block != NetherChunk.BEDROCK && caves.isCarved(x, y, z) ? open : block;
        }
    }

    /** The density of a chunk, interpolated along x once per row. */
    private final class ChunkDensity {

        private final int n = NetherDensity.CORNERS_Y;
        private final float[] corners;
        private final float[] row = new float[5 * this.n];
        private final float[] line = new float[this.n];

        ChunkDensity(int minX, int minZ) {
            this.corners = NetherDensity.corners(NetherTerrainGenerator.this.noises.base, minX, minZ, 5, 5);
        }

        void row(int x) {
            for (int cz = 0; cz < 5; cz++) {
                int first = ((x >> 2) * 5 + cz) * this.n;
                NetherDensity.between(this.corners, first, first + 5 * this.n, x & 3, this.row, cz * this.n);
            }
        }

        void column(int z, float[] density) {
            int first = (z >> 2) * this.n;
            NetherDensity.between(this.row, first, first + this.n, z & 3, this.line, 0);
            NetherDensity.column(this.line, 0, density);
        }
    }
}
