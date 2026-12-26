package com.akashiic.vitagenesis.nether.noise;

import java.util.ArrayList;
import java.util.List;

/**
 * 26.4 {@code NormalNoise}, for the noises of the Nether that are one value per column (y = 0): two Perlin noises per
 * octave, at slightly different frequencies. Immutable, so any thread can sample it.
 */
public final class ColumnNoise {

    private static final double SECOND_FREQUENCY = 1.0181268882175227D;
    /** The standard deviation of one Perlin noise. */
    private static final double PERLIN_DEVIATION = 0.2702247831245211D;
    private static final double TARGET_DEVIATION = 0.3333333333333333D;

    private final FloatPerlin[] noises;
    private final double[] frequencies;
    private final float[] amplitudes;

    private ColumnNoise(List<FloatPerlin> noises, List<Double> frequencies, List<Float> amplitudes) {
        int n = noises.size();
        this.noises = noises.toArray(new FloatPerlin[0]);
        this.frequencies = new double[n];
        this.amplitudes = new float[n];
        for (int i = 0; i < n; i++) {
            this.frequencies[i] = frequencies.get(i);
            this.amplitudes[i] = amplitudes.get(i);
        }
    }

    public float get(double x, double z) {
        float total = 0.0F;
        for (int i = 0; i < this.noises.length; i++) {
            double frequency = this.frequencies[i];
            total += this.amplitudes[i] * this.noises[i].get(x * frequency, z * frequency);
        }
        return total;
    }

    /**
     * The noise with the numbers of its file in {@code worldgen/noise}. {@code modifiers} has one entry per octave, and
     * those that are 0 are left out.
     */
    static ColumnNoise create(LegacyRandom random, int baseOctave, double baseAmplitude, double... modifiers) {
        LegacyRandom.Positional first = random.forkPositional();
        LegacyRandom.Positional second = random.forkPositional();
        double normalization = normalization(baseAmplitude, modifiers);
        List<FloatPerlin> noises = new ArrayList<>();
        List<Double> frequencies = new ArrayList<>();
        List<Float> amplitudes = new ArrayList<>();
        for (int i = 0; i < modifiers.length; i++) {
            if (modifiers[i] == 0.0D) continue;
            String name = "octave_" + (baseOctave + i);
            double frequency = Math.pow(2.0D, baseOctave + i);
            float amplitude = (float) (normalization * octaveAmplitude(baseAmplitude, modifiers, i));
            noises.add(new FloatPerlin(first.fromHashOf(name)));
            frequencies.add(frequency);
            amplitudes.add(amplitude);
            noises.add(new FloatPerlin(second.fromHashOf(name)));
            frequencies.add(frequency * SECOND_FREQUENCY);
            amplitudes.add(amplitude);
        }
        return new ColumnNoise(noises, frequencies, amplitudes);
    }

    /**
     * {@code createForLegacyNetherBiome}, for temperature and humidity: the octaves are drawn one after the other from
     * the
     * same random, down from octave 0, which these noises do not have.
     */
    static ColumnNoise createClimate(LegacyRandom random, int baseOctave, double baseAmplitude, int octaves) {
        double[] modifiers = new double[octaves];
        for (int i = 0; i < octaves; i++) modifiers[i] = 1.0D;
        float scale = (float) (normalization(baseAmplitude, modifiers) * baseAmplitude);
        List<FloatPerlin> noises = new ArrayList<>();
        List<Double> frequencies = new ArrayList<>();
        List<Float> amplitudes = new ArrayList<>();
        for (double stack : new double[] { 1.0D, SECOND_FREQUENCY }) {
            FloatPerlin[] levels = new FloatPerlin[octaves];
            new FloatPerlin(random);
            for (int i = -baseOctave - 1; i >= 0; i--) {
                if (i < octaves) levels[i] = new FloatPerlin(random);
                else random.skip(262);
            }
            for (int i = 0; i < octaves; i++) {
                noises.add(levels[i]);
                frequencies.add(Math.pow(2.0D, baseOctave + i) * stack);
                amplitudes.add((float) octaveAmplitude(1.0D, modifiers, i) * scale);
            }
        }
        return new ColumnNoise(noises, frequencies, amplitudes);
    }

    private static double octaveAmplitude(double baseAmplitude, double[] modifiers, int octave) {
        int n = modifiers.length;
        double first = baseAmplitude * (Math.pow(2.0D, n - 1) / (Math.pow(2.0D, n) - 1.0D));
        return first * Math.pow(0.5D, octave) * modifiers[octave];
    }

    /** What makes the deviation of the sum a third of its amplitude. */
    private static double normalization(double baseAmplitude, double[] modifiers) {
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
