package com.akashiic.vitagenesis.layer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Vein counts on floors other than the 1.18 one ({@code layer.scaleBottomAnchoredCounts}). */
class OresTest {

    private static final int CHUNKS = 20000;

    /** The defaults come from annotations, read by GTNHLib's config loader: absent here. */
    @BeforeEach
    void defaults() {
        LayerConfig.oreCountMultiplier = 1.0D;
        LayerConfig.scaleBottomAnchoredCounts = true;
    }

    private static double veins(Ores.Anchor min, Ores.Anchor max, double count, int minY) {
        Ores.Feature f = new Ores.Feature("test", false, null, 0, 4, 0.0F, min, max, false, count, count, 0, false);
        Random r = new Random(42L);
        long n = 0;
        for (int i = 0; i < CHUNKS; i++) n += f.attempts(r, minY);
        return (double) n / CHUNKS;
    }

    @Test
    void rangeAboveTheFloorKeepsItsCountOnEveryFloor() {
        for (int minY : new int[] { -16, -32, -64, -128, -256, -512 }) {
            assertEquals(3.0D, veins(Ores.bottom(0), Ores.bottom(16), 3.0D, minY), 0.001D, "floor " + minY);
        }
    }

    @Test
    void rangeUpToAFixedHeightKeepsItsDensity() {
        // 64 layers at the 1.18 floor
        assertEquals(8.0D, veins(Ores.bottom(0), Ores.abs(-1), 8.0D, -64), 0.001D);
        assertEquals(16.0D, veins(Ores.bottom(0), Ores.abs(-1), 8.0D, -128), 0.001D);
        assertEquals(4.0D, veins(Ores.bottom(0), Ores.abs(-1), 8.0D, -32), 0.001D);
    }
}
