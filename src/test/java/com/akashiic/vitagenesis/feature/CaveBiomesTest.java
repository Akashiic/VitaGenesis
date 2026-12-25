package com.akashiic.vitagenesis.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.noise.Noises;

class CaveBiomesTest {

    private static final float PLAINS = 0.8F;
    private static final float ICE_PLAINS = 0.0F;
    private static final float JUNGLE = 0.95F;

    private static CaveBiomes.Selection selection(boolean newCaves) {
        CaveBiomes.Selection s = new CaveBiomes.Selection();
        s.lushBias = 1.0D;
        s.lushMin = 0.7D;
        s.dripstoneMin = 0.8D;
        s.ice = newCaves;
        s.iceReach = 0.25D;
        s.iceBias = 1.0D;
        s.sulfur = newCaves;
        s.sulfurReach = 0.25D;
        return s;
    }

    /** Share of each cave biome over random columns of a few worlds with one land biome. */
    private static double[] shares(float rainfall, float temperature, CaveBiomes.Selection s) {
        int[] n = new int[6];
        int total = 0;
        for (long seed = 1; seed <= 8; seed++) {
            CaveBiomes biomes = new CaveBiomes(new Noises(seed * 7919L));
            Random r = new Random(seed);
            for (int i = 0; i < 10000; i++) {
                n[biomes.at(r.nextInt(200000) - 100000, r.nextInt(200000) - 100000, rainfall, temperature, s)]++;
                total++;
            }
        }
        double[] out = new double[6];
        for (int i = 0; i < 6; i++) out[i] = n[i] / (double) total;
        return out;
    }

    @Test
    void newCavesOnlyTakeNormalColumns() {
        for (long seed = 1; seed <= 4; seed++) {
            CaveBiomes biomes = new CaveBiomes(new Noises(seed));
            Random r = new Random(seed);
            for (int i = 0; i < 20000; i++) {
                int x = r.nextInt(100000) - 50000;
                int z = r.nextInt(100000) - 50000;
                int before = biomes.at(x, z, 0.8F, ICE_PLAINS, selection(false));
                int after = biomes.at(x, z, 0.8F, ICE_PLAINS, selection(true));
                assertTrue(before <= CaveBiomes.DRIPSTONE, "26.4 biome while switched off");
                if (before != CaveBiomes.NORMAL) assertEquals(before, after, "column " + x + "," + z);
            }
        }
    }

    @Test
    void iceCavesLieUnderFrozenLand() {
        double[] frozen = shares(0.5F, ICE_PLAINS, selection(true));
        double[] temperate = shares(0.4F, PLAINS, selection(true));
        double[] jungle = shares(0.9F, JUNGLE, selection(true));
        assertTrue(frozen[CaveBiomes.ICE] > 0.02D && frozen[CaveBiomes.ICE] < 0.08D, "ice " + frozen[CaveBiomes.ICE]);
        assertTrue(temperate[CaveBiomes.ICE] < 0.002D, "ice under plains " + temperate[CaveBiomes.ICE]);
        assertTrue(jungle[CaveBiomes.ICE] < 0.001D, "ice under jungle " + jungle[CaveBiomes.ICE]);
    }

    @Test
    void deepDarkIsRareAndLeavesTheOtherCavesAlone() {
        CaveBiomes.Selection with = selection(true);
        with.deepDark = true;
        with.deepDarkErosion = -0.225D;
        double[] shares = shares(0.4F, PLAINS, with);
        double[] without = shares(0.4F, PLAINS, selection(true));
        assertTrue(
            shares[CaveBiomes.DEEP_DARK] > 0.05D && shares[CaveBiomes.DEEP_DARK] < 0.30D,
            "deep dark " + shares[CaveBiomes.DEEP_DARK]);
        assertEquals(0.0D, without[CaveBiomes.DEEP_DARK]);
        assertEquals(without[CaveBiomes.LUSH], shares[CaveBiomes.LUSH]);
        assertEquals(without[CaveBiomes.DRIPSTONE], shares[CaveBiomes.DRIPSTONE]);
    }

    @Test
    void sulfurCavesAreRare() {
        double share = shares(0.4F, PLAINS, selection(true))[CaveBiomes.SULFUR];
        assertTrue(share > 0.003D && share < 0.015D, "sulfur " + share);
    }

    @Test
    void outsideIsTheDistanceToTheRange() {
        assertEquals(0.0D, CaveBiomes.outside(0.5D, 0.0D, 1.0D));
        assertEquals(0.25D, CaveBiomes.outside(-0.25D, 0.0D, 1.0D));
        assertEquals(0.5D, CaveBiomes.outside(1.5D, 0.0D, 1.0D));
    }
}
