package com.akashiic.vitagenesis.noise;

import java.util.Arrays;
import java.util.function.Supplier;

/**
 * 26.4 {@code BlendedNoise} ({@code base_3d_noise}), the shape of the terrain: two noises of 16 octaves, and a third of
 * 8 that chooses between them. Immutable, so any thread can sample it.
 */
public final class BlendedNoise {

    private static final double BASE_SCALE = 684.412D;

    private final Octaves low;
    private final Octaves high;
    private final Octaves selector;

    /**
     * With the numbers of the {@code base_3d_noise} of a dimension. {@code noises} gives the Perlin noises one after
     * the other, all drawn from the same random.
     */
    public BlendedNoise(Supplier<FloatPerlin> noises, double scaleXZ, double scaleY, double selectorFactorXZ,
        double selectorFactorY, double smearFactor) {
        double xz = BASE_SCALE * scaleXZ;
        double y = BASE_SCALE * scaleY;
        double smear = y * smearFactor;
        this.low = new Octaves(noises, 16, xz, y, smear, 0.99998474F);
        this.high = new Octaves(noises, 16, xz, y, smear, 0.99998474F);
        this.selector = new Octaves(
            noises,
            8,
            xz / selectorFactorXZ,
            y / selectorFactorY,
            smear / selectorFactorY,
            12.75D);
    }

    /** Writes the noise at every position of the grid to {@code out}, in the order of {@link SampleGrid#index}. */
    public void fill(float[] out, SampleGrid grid) {
        this.fill(out, grid, new Buffers());
    }

    public void fill(float[] out, SampleGrid grid, Buffers buffers) {
        int size = grid.size();
        buffers.prepare(size, grid.sizeY);
        FloatPerlin.Heights heights = buffers.heights;
        float[] choice = buffers.choice;
        this.selector.add(choice, grid, null, 0.0F, heights);
        for (int i = 0; i < size; i++) choice[i] = Math.max(0.0F, Math.min(choice[i] + 0.5F, 1.0F));
        // Where the choice is one of the ends, the other noise does not count: its 16 octaves are left out
        Arrays.fill(out, 0, size, 0.0F);
        this.low.add(out, grid, choice, 1.0F, heights);
        float[] other = buffers.other;
        this.high.add(other, grid, choice, 0.0F, heights);
        for (int i = 0; i < size; i++) {
            float t = choice[i];
            if (t == 1.0F) out[i] = other[i];
            else if (t != 0.0F) out[i] = FloatPerlin.lerp(t, out[i], other[i]);
        }
    }

    /** Working memory of {@link #fill}, to keep between calls. For one thread. */
    public static final class Buffers {

        private float[] choice = new float[0];
        private float[] other = new float[0];
        private FloatPerlin.Heights heights = new FloatPerlin.Heights(0);
        private int sizeY;

        private void prepare(int size, int sizeY) {
            if (this.choice.length < size) {
                this.choice = new float[size];
                this.other = new float[size];
            } else {
                Arrays.fill(this.choice, 0, size, 0.0F);
                Arrays.fill(this.other, 0, size, 0.0F);
            }
            if (this.sizeY < sizeY) {
                this.heights = new FloatPerlin.Heights(sizeY);
                this.sizeY = sizeY;
            }
        }
    }

    /** From the highest frequency, which weighs the least, to the lowest. */
    private static final class Octaves {

        private final FloatPerlin[] noises;
        private final double scaleXZ;
        private final double scaleY;
        private final double smear;
        private final double amplitude;

        Octaves(Supplier<FloatPerlin> noises, int count, double scaleXZ, double scaleY, double smear,
            double amplitude) {
            this.noises = new FloatPerlin[count];
            for (int i = 0; i < count; i++) this.noises[i] = noises.get();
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
