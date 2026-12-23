package com.akashiic.vitagenesis.feature;

import java.util.Random;

import net.minecraft.block.material.Material;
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
        if (y <= lv.minY + 4 || !lake(lv, r, x - 8, y - 4, z - 8)) return;
        // environment_scan down: a solid block with a water source on it, at most 4 below
        for (int i = 0; i <= 4; i++) {
            if (lv.solid(x, y - i, z) && lv.block(x, y - i + 1, z) == Blocks.water) {
                lv.set(x, y - i, z, CaveBlocks.potentSulfur, WET);
                return;
            }
        }
    }

    private static int index(int x, int y, int z) {
        return (x * 16 + z) * 8 + y;
    }

    /** Whether a position is outside the lake but touches it. */
    private static boolean border(boolean[] lake, int x, int y, int z) {
        return !lake[index(x, y, z)] && (x < 15 && lake[index(x + 1, y, z)] || x > 0 && lake[index(x - 1, y, z)]
            || z < 15 && lake[index(x, y, z + 1)]
            || z > 0 && lake[index(x, y, z - 1)]
            || y < 7 && lake[index(x, y + 1, z)]
            || y > 0 && lake[index(x, y - 1, z)]);
    }

    /** {@code LakeFeature} in the 16 x 8 x 16 box from the given corner: the lower half water, the upper half air. */
    private static boolean lake(Level lv, Random r, int ox, int oy, int oz) {
        boolean[] lake = new boolean[2048];
        int spots = r.nextInt(4) + 4;
        for (int i = 0; i < spots; i++) {
            double dx = r.nextDouble() * 6.0D + 3.0D;
            double dy = r.nextDouble() * 4.0D + 2.0D;
            double dz = r.nextDouble() * 6.0D + 3.0D;
            double cx = r.nextDouble() * (16.0D - dx - 2.0D) + 1.0D + dx / 2.0D;
            double cy = r.nextDouble() * (8.0D - dy - 4.0D) + 2.0D + dy / 2.0D;
            double cz = r.nextDouble() * (16.0D - dz - 2.0D) + 1.0D + dz / 2.0D;
            for (int x = 1; x < 15; x++) {
                for (int z = 1; z < 15; z++) {
                    for (int y = 1; y < 7; y++) {
                        double a = (x - cx) / (dx / 2.0D);
                        double b = (y - cy) / (dy / 2.0D);
                        double c = (z - cz) / (dz / 2.0D);
                        if (a * a + b * b + c * c < 1.0D) lake[index(x, y, z)] = true;
                    }
                }
            }
        }
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 8; y++) {
                    if (!border(lake, x, y, z)) continue;
                    Material m = lv.block(ox + x, oy + y, oz + z)
                        .getMaterial();
                    if (y >= 4 ? m.isLiquid() : !m.isSolid() && !lv.water(ox + x, oy + y, oz + z)) return false;
                    if (lv.block(ox + x, oy + y, oz + z) == CaveBlocks.sulfurSpike) return false;
                }
            }
        }
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 8; y++) {
                    if (lake[index(x, y, z)])
                        lv.set(ox + x, oy + y, oz + z, y >= 4 ? Blocks.air : Blocks.water, 0);
                }
            }
        }
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 8; y++) {
                    if (border(lake, x, y, z) && (y < 4 || r.nextInt(2) != 0) && lv.solid(ox + x, oy + y, oz + z))
                        lv.set(ox + x, oy + y, oz + z, CaveBlocks.sulfur, 0);
                }
            }
        }
        return true;
    }
}
