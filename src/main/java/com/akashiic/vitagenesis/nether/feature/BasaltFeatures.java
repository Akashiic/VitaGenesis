package com.akashiic.vitagenesis.nether.feature;

import com.akashiic.vitagenesis.nether.noise.FeatureRandom;
import com.akashiic.vitagenesis.nether.terrain.NetherChunk;

/** What shapes the basalt deltas, and the pillars of the soul sand valley. */
final class BasaltFeatures {

    private static final int[] SIDE_X = { 1, -1, 0, 0 };
    private static final int[] SIDE_Z = { 0, 0, 1, -1 };

    private BasaltFeatures() {}

    /** {@code DeltaFeature}: a pool of lava in the ground with a rim of magma beside it. */
    static void delta(FeatureArea area, FeatureRandom random, int x, int y, int z) {
        boolean rim = random.nextDouble() < 0.9D;
        int rimX = rim ? random.nextInt(3) : 0;
        int rimZ = rim ? random.nextInt(3) : 0;
        rim = rimX != 0 && rimZ != 0;
        int radiusX = 3 + random.nextInt(5);
        int radiusZ = 3 + random.nextInt(5);
        // from the middle outwards: whether a block is clear depends on those before it
        int limit = Math.max(radiusX, radiusZ);
        for (int distance = 0; distance <= limit; distance++) {
            int reachX = Math.min(radiusX, distance);
            for (int dx = -reachX; dx <= reachX; dx++) {
                int dz = distance - Math.abs(dx);
                if (dz > radiusZ) continue;
                deltaBlock(area, x + dx, y, z + dz, rim, rimX, rimZ);
                if (dz != 0) deltaBlock(area, x + dx, y, z - dz, rim, rimX, rimZ);
            }
        }
    }

    private static void deltaBlock(FeatureArea area, int x, int y, int z, boolean rim, int rimX, int rimZ) {
        if (!isClear(area, x, y, z)) return;
        if (rim) area.set(x, y, z, FeatureBlocks.MAGMA);
        if (isClear(area, x + rimX, y, z + rimZ)) area.set(x + rimX, y, z + rimZ, NetherChunk.LAVA);
    }

    private static boolean isClear(FeatureArea area, int x, int y, int z) {
        byte block = area.get(x, y, z);
        return block != NetherChunk.LAVA && !FeatureBlocks.in(FeatureBlocks.NOT_FOR_DELTAS, block)
            && area.isAir(x, y + 1, z)
            && !area.isAir(x, y - 1, z)
            && !area.isAir(x, y, z - 1)
            && !area.isAir(x, y, z + 1)
            && !area.isAir(x - 1, y, z)
            && !area.isAir(x + 1, y, z);
    }

    /** {@code SteppedColumnClusterFeature}: columns that get lower away from the middle. */
    static void columns(FeatureArea area, FeatureRandom random, int x, int y, int z, boolean large) {
        boolean dense = random.nextInt(10) < 9;
        if (!canStand(area, x, y, z)) return;
        int height = large ? 5 + random.nextInt(6) : 1 + random.nextInt(4);
        int reach = Math.min(height, dense ? 5 : 8);
        int count = dense ? 50 : 15;
        for (int i = 0; i < count; i++) {
            int dx = random.nextInt(2 * reach + 1) - reach;
            random.nextInt(1); // the height of the box
            int dz = random.nextInt(2 * reach + 1) - reach;
            int here = height - Math.abs(dx) - Math.abs(dz);
            if (here >= 0) column(area, x + dx, y, z + dz, here, large ? 2 + random.nextInt(2) : 1);
        }
    }

    private static void column(FeatureArea area, int x, int y, int z, int height, int reach) {
        for (int dz = -reach; dz <= reach; dz++) {
            for (int dx = -reach; dx <= reach; dx++) {
                int distance = Math.abs(dx) + Math.abs(dz);
                int bx = x + dx;
                int bz = z + dz;
                int by = isOpen(area, bx, y, bz) ? findSurface(area, bx, y, bz, distance)
                    : findAir(area, bx, y, bz, distance);
                if (by < 0) continue;
                for (int left = height - distance / 2; left >= 0; left--, by++) {
                    if (isOpen(area, bx, by, bz)) area.set(bx, by, bz, NetherChunk.BASALT);
                    else if (area.get(bx, by, bz) != NetherChunk.BASALT) break;
                }
            }
        }
    }

    private static int findSurface(FeatureArea area, int x, int y, int z, int limit) {
        for (; y > 1 && limit > 0; limit--, y--) if (canStand(area, x, y, z)) return y;
        return -1;
    }

    private static int findAir(FeatureArea area, int x, int y, int z, int limit) {
        for (; y < 256 && limit > 0; limit--, y++) {
            byte block = area.get(x, y, z);
            if (FeatureBlocks.in(FeatureBlocks.NO_COLUMN_ON, block)) return -1;
            if (block == NetherChunk.AIR) return y;
        }
        return -1;
    }

    private static boolean canStand(FeatureArea area, int x, int y, int z) {
        if (!isOpen(area, x, y, z)) return false;
        byte below = area.get(x, y - 1, z);
        return below != NetherChunk.AIR && !FeatureBlocks.in(FeatureBlocks.NO_COLUMN_ON, below);
    }

    /** Air, or the lava of the sea. */
    private static boolean isOpen(FeatureArea area, int x, int y, int z) {
        byte block = area.get(x, y, z);
        return block == NetherChunk.AIR || block == NetherChunk.LAVA && y >= 0 && y <= NetherChunk.SEA_LEVEL;
    }

    /** {@code ReplaceBlobsFeature}: a blob of another stone in the first netherrack below a position. */
    static void blob(FeatureArea area, FeatureRandom random, int x, int y, int z, byte stone) {
        y = Math.max(y, 1);
        while (y > 1 && area.get(x, y, z) != NetherChunk.NETHERRACK) y--;
        if (y <= 1) return;
        int radiusX = 3 + random.nextInt(5);
        int radiusY = 3 + random.nextInt(5);
        int radiusZ = 3 + random.nextInt(5);
        int limit = Math.max(radiusX, Math.max(radiusY, radiusZ));
        for (int dx = -radiusX; dx <= radiusX; dx++) {
            for (int dz = -radiusZ; dz <= radiusZ; dz++) {
                int reach = Math.min(radiusY, limit - Math.abs(dx) - Math.abs(dz));
                for (int dy = -reach; dy <= reach; dy++) {
                    if (area.get(x + dx, y + dy, z + dz) == NetherChunk.NETHERRACK) {
                        area.set(x + dx, y + dy, z + dz, stone);
                    }
                }
            }
        }
    }

    /** {@code basalt_pillar}: hangs from a ceiling down to the ground, with a foot. */
    static void pillar(FeatureArea area, FeatureRandom random, int x, int y, int z) {
        int bottom = hang(area, random, x, y, z, 1.0F) + 1;
        foot(area, random, x, bottom - 1, z);
        for (int i = 0; i < 4; i++) {
            if (random.nextFloat() < 0.5F) area.set(x + SIDE_X[i], bottom, z + SIDE_Z[i], NetherChunk.BASALT);
        }
        for (int i = 0; i < 4; i++) hang(area, random, x + SIDE_X[i], y, z + SIDE_Z[i], 0.9F);
    }

    /** @return the height of the block below the last one placed */
    private static int hang(FeatureArea area, FeatureRandom random, int x, int y, int z, float chance) {
        while (area.isAir(x, y, z) && random.nextFloat() < chance && y >= 0) {
            area.set(x, y, z, NetherChunk.BASALT);
            y--;
        }
        return y;
    }

    /** {@code ProjectedRandomPatchySquare}. */
    private static void foot(FeatureArea area, FeatureRandom random, int x, int y, int z) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (random.nextInt(10) >= 10 - Math.abs(dx) * Math.abs(dz)) continue;
                int by = y;
                for (int drop = 3; drop > 0 && area.isAir(x + dx, by - 1, z + dz); drop--) by--;
                if (!area.isAir(x + dx, by - 1, z + dz)) area.set(x + dx, by, z + dz, NetherChunk.BASALT);
            }
        }
    }
}
