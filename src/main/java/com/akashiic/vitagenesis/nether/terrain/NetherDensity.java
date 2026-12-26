package com.akashiic.vitagenesis.nether.terrain;

import com.akashiic.vitagenesis.nether.noise.BlendedNoise;
import com.akashiic.vitagenesis.nether.noise.SampleGrid;

/**
 * The {@code final_density} of {@code noise_settings/nether}: the noise with the floor and the roof blended in, taken
 * at
 * the corners of cells of 4 x 8 x 4 blocks and interpolated between them. The order of the operations is that of the
 * game, any other rounds differently.
 */
final class NetherDensity {

    static final int CELL_Y = 8;
    /** Heights of the corners, from y = 0 to 128. */
    static final int CORNERS_Y = NetherChunk.HEIGHT / CELL_Y + 1;

    private static final float FLOOR = 2.5F;
    private static final float ROOF = 0.9375F;
    private static final float[] FLOOR_ALPHA = new float[CORNERS_Y];
    private static final float[] ROOF_ALPHA = new float[CORNERS_Y];

    static {
        for (int i = 0; i < CORNERS_Y; i++) {
            FLOOR_ALPHA[i] = gradient(i * CELL_Y, -8, 24, 0.0F, 1.0F);
            ROOF_ALPHA[i] = gradient(i * CELL_Y, 104, 128, 1.0F, 0.0F);
        }
    }

    private NetherDensity() {}

    private static float gradient(int y, int fromY, int toY, float from, float to) {
        float factor = (to - from) / (toY - fromY);
        return from + (Math.max(fromY, Math.min(y, toY)) - fromY) * factor;
    }

    private static float blend(float alpha, float first, float second) {
        return alpha == 0.0F ? first : alpha == 1.0F ? second : first + alpha * (second - first);
    }

    /**
     * The density at the corners of {@code countX} x {@code countZ} columns, 4 blocks apart from (x, z) on, ordered by
     * x, then z, then y.
     */
    static float[] corners(BlendedNoise noise, int x, int z, int countX, int countZ) {
        // The highest corners do not depend on the noise
        SampleGrid grid = new SampleGrid(x, 0, z, countX, CORNERS_Y - 1, countZ, 4, CELL_Y, 4);
        float[] samples = new float[grid.size()];
        noise.fill(samples, grid);
        float[] corners = new float[countX * countZ * CORNERS_Y];
        for (int column = 0; column < countX * countZ; column++) {
            for (int y = 0; y < CORNERS_Y; y++) {
                float sample = y == CORNERS_Y - 1 ? 0.0F : samples[column * (CORNERS_Y - 1) + y];
                float roofed = blend(ROOF_ALPHA[y], ROOF, sample);
                corners[column * CORNERS_Y + y] = blend(FLOOR_ALPHA[y], FLOOR, roofed) * 0.64F;
            }
        }
        return corners;
    }

    /** Interpolates two columns of corners; {@code step} is 0 to 3 blocks from the first one. */
    static void between(float[] from, int first, int second, int step, float[] to, int at) {
        float t = step / 4.0F;
        float s = 1.0F - t;
        for (int y = 0; y < CORNERS_Y; y++) to[at + y] = s * from[first + y] + t * from[second + y];
    }

    /** The density of the 128 blocks of a column. Its sign is that of {@link #squeeze}. */
    static void column(float[] corners, int at, float[] density) {
        int y = 0;
        for (int cell = 0; cell < CORNERS_Y - 1; cell++) {
            float low = corners[at + cell];
            float step = (corners[at + cell + 1] - low) * 0.125F;
            for (int i = 0; i < CELL_Y; i++) density[y++] = low + step * i;
        }
    }

    /** The last step, only needed to add to the density: solid where the result is above 0. */
    static float squeeze(float density) {
        float c = Math.max(-1.0F, Math.min(density, 1.0F));
        return c / 2.0F - c * c * c / 24.0F;
    }
}
