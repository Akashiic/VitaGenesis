package com.akashiic.vitagenesis.end.terrain;

import com.akashiic.vitagenesis.noise.SampleGrid;

/**
 * The {@code final_density} of {@code noise_settings/end}: the islands and the noise with the void above and below
 * blended in, taken at the corners of cells of 8 x 4 x 8 blocks and interpolated between them. The order of the
 * operations is that of the game, any other rounds differently.
 */
final class EndDensity {

    static final int CELL_XZ = 8;
    static final int CELL_Y = 4;
    /**
     * Above this there is never a block: the noise is below 2 and the islands below 0.6, which the void outweighs from
     * y = 82 on.
     */
    static final int TOP = 84;
    /** Heights of the corners, from y = 0 to {@link #TOP}. */
    static final int CORNERS_Y = TOP / CELL_Y + 1;

    private static final float VOID_BELOW = -0.234375F;
    private static final float VOID_ABOVE = -23.4375F;
    private static final float[] BELOW_ALPHA = new float[CORNERS_Y];
    private static final float[] ABOVE_ALPHA = new float[CORNERS_Y];
    /** The first height where the noise counts. */
    private static final int FIRST_NOISE;

    static {
        int first = 0;
        for (int i = 0; i < CORNERS_Y; i++) {
            BELOW_ALPHA[i] = gradient(i * CELL_Y, 4, 32, 0.0F, 1.0F);
            ABOVE_ALPHA[i] = gradient(i * CELL_Y, 56, 312, 1.0F, 0.0F);
            if (BELOW_ALPHA[i] == 0.0F) first = i + 1;
        }
        FIRST_NOISE = first;
    }

    private EndDensity() {}

    private static float gradient(int y, int fromY, int toY, float from, float to) {
        float factor = (to - from) / (toY - fromY);
        return from + (Math.max(fromY, Math.min(y, toY)) - fromY) * factor;
    }

    private static float blend(float alpha, float first, float second) {
        return alpha == 0.0F ? first : alpha == 1.0F ? second : first + alpha * (second - first);
    }

    /**
     * The density at the corners of {@code count} x {@code count} columns, 8 blocks apart from (x, z) on, ordered by x,
     * then z, then y.
     */
    static float[] corners(EndNoises noises, int x, int z, int count) {
        float[] islands = new float[count * count];
        noises.islands(x, z, count, islands);
        int heights = CORNERS_Y - FIRST_NOISE;
        SampleGrid grid = new SampleGrid(x, FIRST_NOISE * CELL_Y, z, count, heights, count, CELL_XZ, CELL_Y, CELL_XZ);
        float[] samples = new float[grid.size()];
        noises.base.fill(samples, grid);
        float[] corners = new float[count * count * CORNERS_Y];
        for (int column = 0; column < count * count; column++) {
            for (int y = 0; y < CORNERS_Y; y++) {
                float sample = y < FIRST_NOISE ? 0.0F : islands[column] + samples[column * heights + y - FIRST_NOISE];
                float above = blend(ABOVE_ALPHA[y], VOID_ABOVE, sample);
                corners[column * CORNERS_Y + y] = blend(BELOW_ALPHA[y], VOID_BELOW, above) * 0.64F;
            }
        }
        return corners;
    }

    /** Interpolates two columns of corners; {@code step} is 0 to 7 blocks from the first one. */
    static void between(float[] from, int first, int second, int step, float[] to, int at) {
        float t = step / 8.0F;
        float s = 1.0F - t;
        for (int y = 0; y < CORNERS_Y; y++) to[at + y] = s * from[first + y] + t * from[second + y];
    }

    /** The density of a column below {@link #TOP}. Its sign is that of {@link #squeeze}. */
    static void column(float[] corners, int at, float[] density) {
        int y = 0;
        for (int cell = 0; cell < CORNERS_Y - 1; cell++) {
            float low = corners[at + cell];
            float step = (corners[at + cell + 1] - low) * 0.25F;
            for (int i = 0; i < CELL_Y; i++) density[y++] = low + step * i;
        }
    }

    /** The last step, which the blocks do not need: solid where the result is above 0. */
    static float squeeze(float density) {
        float c = Math.max(-1.0F, Math.min(density, 1.0F));
        return c / 2.0F - c * c * c / 24.0F;
    }
}
