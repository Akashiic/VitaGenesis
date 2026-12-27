package com.akashiic.vitagenesis.end.terrain;

import java.util.Arrays;

import com.akashiic.vitagenesis.noise.BlendedNoise;
import com.akashiic.vitagenesis.noise.FlatSimplex;
import com.akashiic.vitagenesis.noise.FloatPerlin;
import com.akashiic.vitagenesis.noise.LegacyRandom;

/**
 * The two noises of the End of 26.4 for one world seed: the shape of the terrain, and where the islands are. The values
 * are those of the game bit by bit ({@code tools/parity}). Immutable, so any thread can use it.
 */
public final class EndNoises {

    /** The outer islands begin 64 cells of 16 blocks from the origin. */
    private static final long CLEAR = 64L * 64L;
    private static final float ISLAND_THRESHOLD = -0.9F;
    private static final int STEP = 8;
    /** How far away, in cells of 16 blocks, an island still counts. */
    private static final int REACH = 12;

    /** {@code end/base_3d_noise}, sampled at the corners of cells of 8 x 4 x 8 blocks. */
    final BlendedNoise base;

    private final FlatSimplex islands;

    public EndNoises(long seed) {
        LegacyRandom terrain = new LegacyRandom(seed);
        this.base = new BlendedNoise(() -> new FloatPerlin(terrain), 0.25D, 0.25D, 80.0D, 160.0D, 4.0D);
        LegacyRandom random = new LegacyRandom(seed);
        random.skip(17292);
        this.islands = new FlatSimplex(random);
    }

    /** {@code end/islands}: how much of an island there is at a block, from -0.84375 to 0.5625. */
    public float islands(int blockX, int blockZ) {
        float[] value = new float[1];
        this.islands(blockX, blockZ, 1, value);
        return value[0];
    }

    /** The same for {@code count} x {@code count} blocks that are 8 apart, ordered by x, then z. */
    void islands(int fromX, int fromZ, int count, float[] out) {
        int last = (count - 1) * STEP;
        // An island 13 cells away or more gives -100 and so counts for nothing, as in the game, which stops at 12
        int minX = (fromX >> 4) - REACH;
        int minZ = (fromZ >> 4) - REACH;
        int maxX = (fromX + last >> 4) + REACH + 1;
        int maxZ = (fromZ + last >> 4) + REACH + 1;
        Arrays.fill(out, 0, count * count, -100.0F);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if ((long) x * x + (long) z * z <= CLEAR || this.islands.get(x, z) >= ISLAND_THRESHOLD) continue;
                float slope = (Math.abs((float) x) * 3439.0F + Math.abs((float) z) * 147.0F) % 13.0F + 9.0F;
                for (int i = 0; i < count * count; i++) {
                    // as in the game, which rounds towards 0
                    int halfX = (fromX + i / count * STEP) / STEP;
                    int halfZ = (fromZ + i % count * STEP) / STEP;
                    float distance = length(halfX - x * 2, halfZ - z * 2);
                    out[i] = Math.max(out[i], Math.min(100.0F - distance * slope, 80.0F));
                }
            }
        }
        for (int i = 0; i < count * count; i++) {
            float distance = length(fromX + i / count * STEP, fromZ + i % count * STEP);
            float centre = Math.max(-100.0F, Math.min(100.0F - distance, 80.0F));
            out[i] = Math.max((centre - 8.0F) * 0.0078125F, (out[i] - 8.0F) / 128.0F);
        }
    }

    private static float length(float x, float z) {
        return (float) Math.sqrt(x * x + z * z);
    }
}
