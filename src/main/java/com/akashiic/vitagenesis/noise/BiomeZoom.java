package com.akashiic.vitagenesis.noise;

import com.google.common.hash.Hashing;

/**
 * {@code BiomeManager}: biomes are known for cells of 4 blocks, and each block takes the one of the nearest of the 8
 * cells around it, once each cell is moved by the random of its position. Immutable.
 */
public final class BiomeZoom {

    private final long seed;

    public BiomeZoom(long worldSeed) {
        this.seed = Hashing.sha256()
            .hashLong(worldSeed)
            .asLong();
    }

    /** The first of the two cells around a block along one axis. */
    public static int cell(int block) {
        return block - 2 >> 2;
    }

    /**
     * Which of the cells around a block is its: 4 for the higher x, plus 2 for the higher y, plus 1 for the higher z.
     */
    public int nearest(int x, int y, int z) {
        double inX = (x - 2 & 3) / 4.0D;
        double inY = (y - 2 & 3) / 4.0D;
        double inZ = (z - 2 & 3) / 4.0D;
        int nearest = 0;
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < 8; i++) {
            int cx = i >> 2;
            int cy = i >> 1 & 1;
            int cz = i & 1;
            double distance = this.distance(cell(x) + cx, cell(y) + cy, cell(z) + cz, inX - cx, inY - cy, inZ - cz);
            if (best > distance) {
                best = distance;
                nearest = i;
            }
        }
        return nearest;
    }

    private double distance(int cellX, int cellY, int cellZ, double dx, double dy, double dz) {
        long random = next(this.seed, cellX);
        random = next(random, cellY);
        random = next(random, cellZ);
        random = next(random, cellX);
        random = next(random, cellY);
        random = next(random, cellZ);
        double x = dx + shift(random);
        random = next(random, this.seed);
        double y = dy + shift(random);
        random = next(random, this.seed);
        double z = dz + shift(random);
        return z * z + y * y + x * x;
    }

    private static long next(long random, long salt) {
        return random * (random * 6364136223846793005L + 1442695040888963407L) + salt;
    }

    private static double shift(long random) {
        return ((random >> 24 & 1023L) / 1024.0D - 0.5D) * 0.9D;
    }
}
