package com.akashiic.vitagenesis.surface;

import com.akashiic.vitagenesis.noise.Noises;
import com.akashiic.vitagenesis.noise.NormalNoise;

/**
 * Which ocean of newer versions lies where 1.7.10 has only an ocean and a deep ocean: the temperature noise of 1.18
 * and the bounds of its {@code OverworldBiomeBuilder}.
 */
final class OceanClimate {

    /** A sea of newer versions, with the numbers of the vegetation its biome has there. */
    enum Sea {

        NONE(0, 0.0F, 0),
        RIVER(48, 0.4F, 0),
        SWAMP(64, 0.6F, 0),
        COLD(32, 0.3F, 120),
        DEEP_COLD(40, 0.8F, 120),
        NORMAL(48, 0.3F, 120),
        DEEP(48, 0.8F, 120),
        LUKEWARM(80, 0.3F, 80),
        DEEP_LUKEWARM(80, 0.8F, 80),
        /** The only one with coral reefs; it has no deep variant. */
        WARM(80, 0.3F, 0);

        /** Tries of the seagrass patch. */
        final int seagrass;
        /** Share of tall seagrass. */
        final float tallSeagrass;
        /** Kelp tries per unit of noise. */
        final int kelp;

        Sea(int seagrass, float tallSeagrass, int kelp) {
            this.seagrass = seagrass;
            this.tallSeagrass = tallSeagrass;
            this.kelp = kelp;
        }

        /** The floor of the warmer oceans is sand, that of the others gravel. */
        boolean sandy() {
            return this == WARM || this == LUKEWARM || this == DEEP_LUKEWARM;
        }
    }

    private static final double COLD_BELOW = -0.15D;
    private static final double LUKEWARM_FROM = 0.2D;
    private static final double WARM_FROM = 0.55D;

    private final NormalNoise shift;
    private final NormalNoise temperature;

    OceanClimate(long seed) {
        Noises noises = new Noises(seed);
        this.shift = noises.create(Noises.SHIFT);
        this.temperature = noises.create(Noises.TEMPERATURE);
    }

    Sea ocean(int x, int z, boolean deep) {
        double sx = this.shift.getValue(x * 0.25D, 0.0D, z * 0.25D) * 4.0D;
        double sz = this.shift.getValue(z * 0.25D, x * 0.25D, 0.0D) * 4.0D;
        return ocean(this.temperature.getValue(x * 0.25D + sx, 0.0D, z * 0.25D + sz), deep);
    }

    /** The frozen oceans of 1.18 count as cold ones: here their water does not freeze. */
    static Sea ocean(double temperature, boolean deep) {
        if (temperature >= WARM_FROM) return Sea.WARM;
        if (temperature >= LUKEWARM_FROM) return deep ? Sea.DEEP_LUKEWARM : Sea.LUKEWARM;
        if (temperature >= COLD_BELOW) return deep ? Sea.DEEP : Sea.NORMAL;
        return deep ? Sea.DEEP_COLD : Sea.COLD;
    }
}
