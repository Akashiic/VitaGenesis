package com.akashiic.vitagenesis.surface;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.surface.OceanClimate.Sea;

class OceanClimateTest {

    @Test
    void boundsAreThoseOfTheOverworldBiomeBuilder() {
        assertEquals(Sea.COLD, OceanClimate.ocean(-0.9D, false));
        assertEquals(Sea.DEEP_COLD, OceanClimate.ocean(-0.16D, true));
        assertEquals(Sea.NORMAL, OceanClimate.ocean(-0.15D, false));
        assertEquals(Sea.DEEP, OceanClimate.ocean(0.19D, true));
        assertEquals(Sea.LUKEWARM, OceanClimate.ocean(0.2D, false));
        assertEquals(Sea.DEEP_LUKEWARM, OceanClimate.ocean(0.54D, true));
        assertEquals(Sea.WARM, OceanClimate.ocean(0.55D, false));
        assertEquals(Sea.WARM, OceanClimate.ocean(0.9D, true));
    }

    /** Every kind of ocean exists in reach, and neighbouring columns are mostly in the same one. */
    @Test
    void oceansAreLargeAndAllExist() {
        int[] n = new int[Sea.values().length];
        int borders = 0;
        int total = 0;
        for (long seed = 1; seed <= 8; seed++) {
            OceanClimate climate = new OceanClimate(seed * 7919L);
            Random r = new Random(seed);
            for (int i = 0; i < 5000; i++) {
                int x = r.nextInt(100000) - 50000;
                int z = r.nextInt(100000) - 50000;
                Sea sea = climate.ocean(x, z, false);
                n[sea.ordinal()]++;
                if (climate.ocean(x + 16, z, false) != sea) borders++;
                total++;
            }
        }
        for (Sea sea : new Sea[] { Sea.COLD, Sea.NORMAL, Sea.LUKEWARM, Sea.WARM }) {
            double share = n[sea.ordinal()] / (double) total;
            assertTrue(share > 0.03D && share < 0.5D, sea + " " + share);
        }
        assertTrue(borders < total / 10, "borders " + borders + " of " + total);
    }
}
