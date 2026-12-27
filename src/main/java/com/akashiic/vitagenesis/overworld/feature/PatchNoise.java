package com.akashiic.vitagenesis.overworld.feature;

import com.akashiic.vitagenesis.noise.FlatSimplex;
import com.akashiic.vitagenesis.noise.FloatNoise;
import com.akashiic.vitagenesis.noise.FloatPerlin;
import com.akashiic.vitagenesis.noise.LegacyRandom;

/** The noises that the features ask, which are the same in every world: a {@code NormalNoise} of one octave. */
final class PatchNoise {

    /** {@code Biome.BIOME_INFO_NOISE}. */
    static final FlatSimplex BIOME_INFO = new FlatSimplex(new LegacyRandom(2345L));
    private static final double AMPLITUDE = 0.955388882960065D;

    private final FloatPerlin first;
    private final FloatPerlin second;
    private final double frequency;
    private final float amplitude;

    PatchNoise(long seed, int octave) {
        LegacyRandom random = new LegacyRandom(seed);
        LegacyRandom.Positional first = random.forkPositional();
        LegacyRandom.Positional second = random.forkPositional();
        String name = "octave_" + octave;
        this.first = new FloatPerlin(first.fromHashOf(name));
        this.second = new FloatPerlin(second.fromHashOf(name));
        this.frequency = Math.pow(2.0D, octave);
        double[] modifiers = { 1.0D };
        this.amplitude = (float) (FloatNoise.normalization(AMPLITUDE, modifiers)
            * FloatNoise.octaveAmplitude(AMPLITUDE, modifiers, 0));
    }

    float get(Pos pos, double scale) {
        double x = pos.x * scale;
        double y = pos.y * scale;
        double z = pos.z * scale;
        double other = this.frequency * FloatNoise.SECOND_FREQUENCY;
        return this.amplitude * this.first.get(x * this.frequency, y * this.frequency, z * this.frequency)
            + this.amplitude * this.second.get(x * other, y * other, z * other);
    }
}
