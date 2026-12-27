package com.akashiic.vitagenesis.feature;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraftforge.common.util.ForgeDirection;

import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.structure.FeatureTemplate;
import com.akashiic.vitagenesis.structure.Structures;

/**
 * {@code RootSystemFeature} of 26.4: from the ceiling of a cave up to the first place where something can stand, which
 * is then marked with an azalea tree or a sulfur spring, with a column of roots down to the cave.
 */
abstract class RootSystem {

    private static final int[][] HORIZONTAL = { { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 } };
    private static final int ROOT_ATTEMPTS = 20;
    private static final int ROOT_RADIUS = 3;

    static final RootSystem AZALEA = new Azalea();
    static final RootSystem SULFUR = new SulfurSpring();

    private final int maxHeight;

    private RootSystem(int maxHeight) {
        this.maxHeight = maxHeight;
    }

    static boolean hasAzaleas() {
        return CaveBlocks.azaleaLeaves != null && CaveBlocks.rootedDirt != null && CaveBlocks.hangingRoots != null;
    }

    abstract Block root();

    abstract boolean hasSpace(Level lv, int x, int y, int z);

    /** @return whether anything was placed */
    abstract boolean placeMarker(Level lv, Random r, int x, int y, int z);

    abstract void hang(Level lv, Random r, int x, int y, int z);

    void place(Level lv, Random r, int x, int y, int z) {
        if (!lv.air(x, y, z)) return;
        int surface = lv.ground.surface(x, z);
        for (int height = 0; height < this.maxHeight; height++) {
            int at = y + 1 + height;
            if (at > surface) return;
            if (!this.hasSpace(lv, x, at, z)) continue;
            if (!lv.solid(x, at - 1, z)) return;
            if (!this.placeMarker(lv, r, x, at, z)) continue;
            for (int i = 0; i < height; i++) this.placeRoots(lv, r, x, y + i, z);
            this.hang(lv, r, x, y, z);
            return;
        }
    }

    private void placeRoots(Level lv, Random r, int x, int y, int z) {
        for (int i = 0; i < ROOT_ATTEMPTS; i++) {
            int rx = x + around(r, ROOT_RADIUS);
            int rz = z + around(r, ROOT_RADIUS);
            Block block = lv.block(rx, y, rz);
            if (isSoil(block) || lv.baseStone(rx, y, rz) || block == Blocks.clay || block == Blocks.gravel)
                lv.set(rx, y, rz, this.root(), 0);
        }
    }

    private static int around(Random r, int radius) {
        return r.nextInt(radius) - r.nextInt(radius);
    }

    /** {@code #azalea_grows_on}, in which powder snow does not hold anything up. */
    private static boolean isSoil(Block b) {
        return b == Blocks.dirt || b == Blocks.grass
            || b == Blocks.mycelium
            || b == Blocks.sand
            || b == Blocks.hardened_clay
            || b == Blocks.stained_hardened_clay
            || b == Blocks.snow
            || b == CaveBlocks.mossBlock
            || b == CaveBlocks.rootedDirt
            || b == CaveBlocks.mud
            || b == CaveBlocks.powderSnow
            || b == CaveBlocks.coarseDirt;
    }

    private static final class Azalea extends RootSystem {

        private static final int SPACE = 3;
        private static final int MAX_WATER = 2;
        private static final int LEAF_ATTEMPTS = 50;
        private static final int LEAF_RADIUS = 3;
        private static final int LEAF_HEIGHT = 2;
        private static final int LEAVES_FROM = 3;
        private static final int HANGING_ATTEMPTS = 20;

        Azalea() {
            super(100);
        }

        @Override
        Block root() {
            return CaveBlocks.rootedDirt;
        }

        /** What a tree grows through. */
        private static boolean isFree(Level lv, int x, int y, int z) {
            Block block = lv.block(x, y, z);
            Material m = block.getMaterial();
            return m == Material.air || m == Material.leaves
                || m == Material.water
                || m == Material.plants
                || m == Material.vine
                || block == CaveBlocks.glowLichen
                || block == CaveBlocks.hangingRoots;
        }

        @Override
        boolean hasSpace(Level lv, int x, int y, int z) {
            if (!isFree(lv, x, y, z) || !isSoil(lv.block(x, y - 1, z))) return false;
            for (int i = 1; i <= SPACE; i++) {
                if (!lv.air(x, y + i, z) && !(i + 1 <= MAX_WATER && lv.water(x, y + i, z))) return false;
            }
            return true;
        }

        @Override
        boolean placeMarker(Level lv, Random r, int x, int y, int z) {
            int height = 4 + r.nextInt(3) + r.nextInt(1);
            if (y + height + 1 > lv.top + 1) return false;
            for (int dy = 0; dy <= height + 1; dy++) {
                int radius = dy < 1 ? 0 : 1;
                for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                    Block block = lv.block(x + dx, y + dy, z + dz);
                    if (block == Blocks.vine
                        || !isFree(lv, x + dx, y + dy, z + dz) && !block.isWood(lv.world, x + dx, y + dy, z + dz))
                        return false;
                }
            }
            int[] bend = HORIZONTAL[r.nextInt(4)];
            lv.set(x, y - 1, z, CaveBlocks.rootedDirt, 0);
            List<int[]> tips = new ArrayList<>();
            int logs = height - 1;
            int ty = y;
            for (int i = 0; i <= logs; i++, ty++) {
                if (i + 1 >= logs + r.nextInt(2)) {
                    x += bend[0];
                    z += bend[1];
                }
                placeLog(lv, x, ty, z);
                if (i >= LEAVES_FROM) tips.add(new int[] { x, ty, z });
            }
            for (int left = 1 + r.nextInt(2); left >= 0; left--) {
                placeLog(lv, x, ty, z);
                tips.add(new int[] { x, ty, z });
                x += bend[0];
                z += bend[1];
            }
            for (int[] tip : tips) placeLeaves(lv, r, tip[0], tip[1], tip[2]);
            return true;
        }

        private static void placeLog(Level lv, int x, int y, int z) {
            if (isFree(lv, x, y, z)) lv.set(x, y, z, Blocks.log, 0);
        }

        private static void placeLeaves(Level lv, Random r, int x, int y, int z) {
            for (int i = 0; i < LEAF_ATTEMPTS; i++) {
                int lx = x + around(r, LEAF_RADIUS);
                int ly = y + around(r, LEAF_HEIGHT);
                int lz = z + around(r, LEAF_RADIUS);
                if (isFree(lv, lx, ly, lz)) lv.set(lx, ly, lz, CaveBlocks.azaleaLeaves, r.nextInt(4) < 3 ? 0 : 1);
            }
        }

        @Override
        void hang(Level lv, Random r, int x, int y, int z) {
            for (int i = 0; i < HANGING_ATTEMPTS; i++) {
                int hx = x + around(r, 3);
                int hy = y + around(r, 2);
                int hz = z + around(r, 3);
                if (lv.air(hx, hy, hz) && lv.sturdy(hx, hy + 1, hz, ForgeDirection.DOWN))
                    lv.set(hx, hy, hz, CaveBlocks.hangingRoots, 0);
            }
        }
    }

    private static final class SulfurSpring extends RootSystem {

        private static final int SPACE = 5;
        private static final int LEVEL_DISTANCE = 8;
        private static final int MAX_DEVIATION = 2;
        private static final int DEPTH = 7;

        SulfurSpring() {
            super(184);
        }

        @Override
        Block root() {
            return CaveBlocks.sulfur;
        }

        /** Room above, and about the same height all around. */
        @Override
        boolean hasSpace(Level lv, int x, int y, int z) {
            for (int i = 0; i <= SPACE; i++) if (!lv.air(x, y + i, z)) return false;
            for (int[] d : HORIZONTAL) {
                int cx = x + d[0] * LEVEL_DISTANCE;
                int cz = z + d[1] * LEVEL_DISTANCE;
                if (lv.air(cx, y - MAX_DEVIATION, cz) || !lv.air(cx, y + MAX_DEVIATION, cz)) return false;
            }
            return true;
        }

        @Override
        boolean placeMarker(Level lv, Random r, int x, int y, int z) {
            int kind = r.nextInt(315);
            if (kind < 200) return placeSpring(lv, r, x, y, z, 64, 7, "small", 4);
            if (kind < 290) return placeSpring(lv, r, x, y, z, 80, 8, "medium", 3);
            if (kind < 310) return placeSpring(lv, r, x, y, z, 96, 9, "large", 2);
            return placeSpring(lv, r, x, y, z, 128, 10, "extra_large", 1);
        }

        private static boolean placeSpring(Level lv, Random r, int x, int y, int z, int tuffs, int radius, String size,
            int files) {
            boolean isAnyPlaced = false;
            for (int i = 0; i < tuffs; i++) {
                int tx = x + Placement.trapezoid(r, radius);
                int ty = y + Placement.trapezoid(r, 3);
                int tz = z + Placement.trapezoid(r, radius);
                int hit = Placement.scan(lv, tx, ty, tz, -1, lv::solid, (a, b, c) -> true, 4);
                if (hit == Integer.MIN_VALUE) continue;
                if (CaveBlocks.tuff != null) lv.set(tx, hit, tz, CaveBlocks.tuff, 0);
                isAnyPlaced = true;
            }
            if (!isAnyPlaced) return false;
            String name = "spring/sulfur_spring_" + size + "_" + (1 + r.nextInt(files));
            int rotation = r.nextInt(FeatureTemplate.ROTATIONS);
            Structures.template(name)
                .placeAround(x, y - DEPTH, z, rotation, r, lv::set);
            return true;
        }

        /** Under the ceiling of the cave. */
        @Override
        void hang(Level lv, Random r, int x, int y, int z) {
            if (lv.air(x, y, z) && lv.sturdy(x, y + 1, z, ForgeDirection.DOWN)) lv.set(x, y, z, CaveBlocks.sulfur, 0);
        }
    }
}
