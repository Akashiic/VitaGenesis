package com.akashiic.vitagenesis.nether.noise;

import java.util.Arrays;

/**
 * 26.4 {@code BlendedNoise} with the settings of {@code nether/base_3d_noise}: the shape of the Nether. Two noises of
 * 16
 * octaves, and a third of 8 that chooses between them. Immutable, so any thread can sample it.
 */
public final class BlendedNoise {

    private static final double SCALE_XZ = 684.412D * 0.25D;
    private static final double SCALE_Y = 684.412D * 0.375D;
    private static final double SELECTOR_FACTOR_XZ = 80.0D;
    private static final double SELECTOR_FACTOR_Y = 60.0D;
    private static final double SMEAR = SCALE_Y * 8.0D;

    private final Octaves low;
    private final Octaves high;
    private final Octaves selector;

    /** The random is that of the world seed itself; the three noises are drawn from it one after the other. */
    BlendedNoise(LegacyRandom random) {
        this.low = new Octaves(random, 16, SCALE_XZ, SCALE_Y, SMEAR, 0.99998474F);
        this.high = new Octaves(random, 16, SCALE_XZ, SCALE_Y, SMEAR, 0.99998474F);
        this.selector = new Octaves(
            random,
            8,
            SCALE_XZ / SELECTOR_FACTOR_XZ,
            SCALE_Y / SELECTOR_FACTOR_Y,
            SMEAR / SELECTOR_FACTOR_Y,
            12.75D);
    }

    /** Writes the noise at every position of the grid to {@code out}, in the order of {@link SampleGrid#index}. */
    public void fill(float[] out, SampleGrid grid) {
        int size = grid.size();
        FloatPerlin.Heights heights = new FloatPerlin.Heights(grid.sizeY);
        float[] choice = new float[size];
        this.selector.add(choice, grid, null, 0.0F, heights);
        for (int i = 0; i < size; i++) choice[i] = Math.max(0.0F, Math.min(choice[i] + 0.5F, 1.0F));
        // Where the choice is one of the ends, the other noise does not count: its 16 octaves are left out
        Arrays.fill(out, 0, size, 0.0F);
        this.low.add(out, grid, choice, 1.0F, heights);
        float[] other = new float[size];
        this.high.add(other, grid, choice, 0.0F, heights);
        for (int i = 0; i < size; i++) {
            float t = choice[i];
            if (t == 1.0F) out[i] = other[i];
            else if (t != 0.0F) out[i] = FloatPerlin.lerp(t, out[i], other[i]);
        }
    }

    /** From the highest frequency, which weighs the least, to the lowest. */
    private static final class Octaves {

        private final FloatPerlin[] noises;
        private final double scaleXZ;
        private final double scaleY;
        private final double smear;
        private final double amplitude;

        Octaves(LegacyRandom random, int count, double scaleXZ, double scaleY, double smear, double amplitude) {
            this.noises = new FloatPerlin[count];
            for (int i = 0; i < count; i++) this.noises[i] = new FloatPerlin(random);
            this.scaleXZ = scaleXZ;
            this.scaleY = scaleY;
            this.smear = smear;
            this.amplitude = amplitude / (Math.pow(2.0D, count) - 1.0D);
        }

        void add(float[] out, SampleGrid grid, float[] selector, float skipped, FloatPerlin.Heights heights) {
            double frequency = 1.0D;
            double amplitude = this.amplitude;
            for (FloatPerlin noise : this.noises) {
                noise.addSmeared(
                    out,
                    grid,
                    this.scaleXZ * frequency,
                    this.scaleY * frequency,
                    this.smear * frequency,
                    (float) amplitude,
                    selector,
                    skipped,
                    heights);
                frequency /= 2.0D;
                amplitude *= 2.0D;
            }
        }
    }
}
