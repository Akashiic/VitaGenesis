package com.akashiic.vitagenesis.noise;

/**
 * 26.4 {@code NormalNoise} in three dimensions: two Perlin noises per octave, at slightly different frequencies.
 * Immutable, so any thread can sample it.
 */
public final class FloatNoise {

    public static final double SECOND_FREQUENCY = 1.0181268882175227D;
    /** The standard deviation of one Perlin noise. */
    private static final double PERLIN_DEVIATION = 0.2702247831245211D;
    private static final double TARGET_DEVIATION = 0.3333333333333333D;

    private final FloatPerlin[] noises;
    private final double[] frequencies;
    private final float[] amplitudes;

    /**
     * The noise with the numbers of its file in {@code worldgen/noise}. {@code modifiers} has one entry per octave, and
     * those that are 0 are left out.
     */
    public FloatNoise(XoroshiroRandom random, int baseOctave, double baseAmplitude, double... modifiers) {
        XoroshiroRandom.Positional first = random.forkPositional();
        XoroshiroRandom.Positional second = random.forkPositional();
        double normalization = normalization(baseAmplitude, modifiers);
        int octaves = 0;
        for (double modifier : modifiers) if (modifier != 0.0D) octaves++;
        this.noises = new FloatPerlin[octaves * 2];
        this.frequencies = new double[octaves * 2];
        this.amplitudes = new float[octaves * 2];
        int at = 0;
        for (int i = 0; i < modifiers.length; i++) {
            if (modifiers[i] == 0.0D) continue;
            String name = "octave_" + (baseOctave + i);
            double frequency = Math.pow(2.0D, baseOctave + i);
            float amplitude = (float) (normalization * octaveAmplitude(baseAmplitude, modifiers, i));
            for (int stack = 0; stack < 2; stack++, at++) {
                this.noises[at] = new FloatPerlin((stack == 0 ? first : second).fromHashOf(name));
                this.frequencies[at] = stack == 0 ? frequency : frequency * SECOND_FREQUENCY;
                this.amplitudes[at] = amplitude;
            }
        }
    }

    /** The noise that geodes make for themselves: one octave, from the random of old versions. */
    public static FloatNoise geode(long seed) {
        return new FloatNoise(new LegacyRandom(seed), "octave_-4", 0.0625D, 5.0F / 6.0F);
    }

    private FloatNoise(LegacyRandom random, String name, double frequency, float amplitude) {
        LegacyRandom.Positional first = random.forkPositional();
        LegacyRandom.Positional second = random.forkPositional();
        this.noises = new FloatPerlin[] { new FloatPerlin(first.fromHashOf(name)),
            new FloatPerlin(second.fromHashOf(name)) };
        this.frequencies = new double[] { frequency, frequency * SECOND_FREQUENCY };
        this.amplitudes = new float[] { amplitude, amplitude };
    }

    public float get(double x, double y, double z) {
        float total = 0.0F;
        for (int i = 0; i < this.noises.length; i++) {
            double frequency = this.frequencies[i];
            total += this.amplitudes[i] * this.noises[i].get(x * frequency, y * frequency, z * frequency);
        }
        return total;
    }

    /**
     * At a block, as {@code addToVolume}, which multiplies the scale by the frequency first: far from the origin the
     * order changes the last bit.
     */
    public float at(int x, int y, int z, double scaleXZ, double scaleY) {
        float total = 0.0F;
        for (int i = 0; i < this.noises.length; i++) {
            double xz = scaleXZ * this.frequencies[i];
            double height = scaleY * this.frequencies[i];
            total += this.amplitudes[i] * this.noises[i].get(x * xz, y * height, z * xz);
        }
        return total;
    }

    /** At y = 0. */
    public float get(double x, double z) {
        float total = 0.0F;
        for (int i = 0; i < this.noises.length; i++) {
            double frequency = this.frequencies[i];
            total += this.amplitudes[i] * this.noises[i].get(x * frequency, z * frequency);
        }
        return total;
    }

    public static double octaveAmplitude(double baseAmplitude, double[] modifiers, int octave) {
        int n = modifiers.length;
        double first = baseAmplitude * (Math.pow(2.0D, n - 1) / (Math.pow(2.0D, n) - 1.0D));
        return first * Math.pow(0.5D, octave) * modifiers[octave];
    }

    /** What makes the deviation of the sum a third of its amplitude. */
    public static double normalization(double baseAmplitude, double[] modifiers) {
        double sum = 0.0D;
        double variance = 0.0D;
        for (int i = 0; i < modifiers.length; i++) {
            double amplitude = octaveAmplitude(baseAmplitude, modifiers, i);
            double deviation = PERLIN_DEVIATION * amplitude;
            sum += amplitude;
            variance += deviation * deviation;
        }
        return sum * TARGET_DEVIATION / (Math.sqrt(variance) * Math.sqrt(2.0D));
    }
}
