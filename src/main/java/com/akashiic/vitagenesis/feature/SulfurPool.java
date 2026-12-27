package com.akashiic.vitagenesis.feature;

import java.util.Random;

import net.minecraft.init.Blocks;

import com.akashiic.vitagenesis.CaveBlocks;

/**
 * {@code sulfur_pool} of 26.4: the old {@code LakeFeature} with water in a basin of sulfur, then potent sulfur (its
 * underwater state) on the floor below the origin.
 */
final class SulfurPool {

    private static final int WET = 1;

    private SulfurPool() {}

    static void place(Level lv, Random r, int x, int y, int z) {
        Lake pool = new Lake(Blocks.water, CaveBlocks.sulfur, CaveBlocks.sulfurSpike, false);
        if (!pool.place(lv, r, x, y, z)) return;
        // environment_scan down: a solid block with a water source on it, at most 4 below
        for (int i = 0; i <= 4; i++) {
            if (lv.solid(x, y - i, z) && lv.block(x, y - i + 1, z) == Blocks.water) {
                lv.set(x, y - i, z, CaveBlocks.potentSulfur, WET);
                return;
            }
        }
    }
}
