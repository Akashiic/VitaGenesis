package com.akashiic.vitagenesis.feature;

import java.util.Random;

import com.akashiic.vitagenesis.CaveBlocks;

/**
 * 1.18 {@code UnderwaterMagmaFeature} ({@code underwater_magma}: floor search 5, radius 1, probability 0.5): magma
 * blocks in the floor under the water of aquifers, where they are enclosed on every side.
 */
final class UnderwaterMagma {

    private UnderwaterMagma() {}

    static void place(Level lv, Random r, int x, int y, int z) {
        Placement.Column col = Placement.Column
            .scan(x, y, z, 5, (a, b, c) -> lv.water(a, b, c), (a, b, c) -> !lv.water(a, b, c));
        if (col == null || !col.hasFloor()) return;
        int floor = col.floor;
        for (int i = -1; i <= 1; i++) {
            for (int py = floor - 1; py <= floor + 1; py++) {
                for (int k = -1; k <= 1; k++) {
                    int px = x + (lv.exact() ? k : i);
                    int pz = z + (lv.exact() ? i : k);
                    if (r.nextFloat() < 0.5F && valid(lv, px, py, pz)
                        && lv.set(px, py, pz, CaveBlocks.magma, 0)
                        && lv.exact()
                        && lv.water(px, py + 1, pz)) lv.ground.flow(px, py, pz);
                }
            }
        }
    }

    private static boolean valid(Level lv, int x, int y, int z) {
        if (lv.airOrWater(x, y, z) || lv.airOrWater(x, y - 1, z)) return false;
        return !lv.airOrWater(x, y, z - 1) && !lv.airOrWater(x + 1, y, z)
            && !lv.airOrWater(x, y, z + 1)
            && !lv.airOrWater(x - 1, y, z);
    }
}
