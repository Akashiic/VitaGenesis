package com.akashiic.vitagenesis.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.noise.Noises;
import com.akashiic.vitagenesis.noise.NormalNoise;

class CaveBandsTest {

    /** Share of the noise in a range, over blocks of a few worlds. */
    private static double share(Noises.Params params, double min, double max) {
        int hits = 0;
        int total = 0;
        for (long seed = 1; seed <= 6; seed++) {
            NormalNoise noise = new Noises(seed * 104729L).create(params);
            for (int x = 0; x < 600; x += 7) {
                for (int z = 0; z < 600; z += 7) {
                    double v = noise.getValue(x, -(x * 31 + z * 17 & 63), z);
                    if (v >= min && v <= max) hits++;
                    total++;
                }
            }
        }
        return hits / (double) total;
    }

    /** The bands of 26.4 make an ice cave mostly packed ice, and a sulfur cave of both rocks. */
    @Test
    void bandShares() {
        assertEquals(0.72D, share(Noises.ICE_CAVE_GRADIENT, -0.5D, 0.2D), 0.05D);
        assertEquals(0.42D, share(Noises.SULFUR_CAVE_GRADIENT, 0.0D, 0.4D), 0.06D);
        assertEquals(0.27D, share(Noises.SULFUR_CAVE_GRADIENT, -0.4D, -0.1D), 0.07D);
    }
}
