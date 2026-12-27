package com.akashiic.vitagenesis.feature;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraftforge.common.util.ForgeDirection;

import com.akashiic.vitagenesis.CaveBlocks;

/** {@code MultifaceGrowthFeature} of 26.4, draw for draw: glow lichen and the sculk veins of the deep dark. */
final class FaceGrowth {

    // ceiling, floor and walls, in the order of the game
    private static final int[] ALL = { 1, 0, 2, 5, 3, 4 };
    private static final int[] NO_FLOOR = { 1, 2, 5, 3, 4 };
    private static final float LICHEN_SPREAD = 0.5F;

    private final Level lv;
    private final Random random;
    private final SculkSpread.Grid grid;
    private final boolean lichen;

    private FaceGrowth(Level lv, Random random, SculkSpread.Grid grid, boolean lichen) {
        this.lv = lv;
        this.random = random;
        this.grid = grid;
        this.lichen = lichen;
    }

    static void lichen(Level lv, Random random, int x, int y, int z) {
        new FaceGrowth(lv, random, new Lichen(lv), true).place(x, y, z, NO_FLOOR);
    }

    static void sculk(Level lv, Random random, int x, int y, int z, SculkSpread.Grid grid) {
        new FaceGrowth(lv, random, grid, false).place(x, y, z, ALL);
    }

    private void place(int x, int y, int z, int[] directions) {
        if (!this.lv.airOrWater(x, y, z)) return;
        int[] order = shuffled(this.random, directions, -1);
        if (this.grow(x, y, z, order)) return;
        for (int d : order) {
            int[] others = shuffled(this.random, directions, d ^ 1);
            // the game means to go on for 20 blocks, but looks at this one 20 times
            int nx = x + Geode.DX[d];
            int ny = y + Geode.DY[d];
            int nz = z + Geode.DZ[d];
            if ((this.lv.airOrWater(nx, ny, nz) || this.grid.kind(nx, ny, nz) == SculkSpread.Grid.VEIN)
                && this.grow(nx, ny, nz, others)) return;
        }
    }

    private boolean grow(int x, int y, int z, int[] directions) {
        for (int d : directions) {
            int wx = x + Geode.DX[d];
            int wy = y + Geode.DY[d];
            int wz = z + Geode.DZ[d];
            if (!this.holds(this.lv.block(wx, wy, wz))) continue;
            int faces = this.grid.kind(x, y, z) == SculkSpread.Grid.VEIN ? this.grid.faces(x, y, z) : 0;
            if ((faces & 1 << d) != 0 || !this.grid.sturdy(wx, wy, wz, d ^ 1)) return false;
            faces |= 1 << d;
            // these blocks of 1.7.10 cannot stand in water
            if (!this.lv.water(x, y, z)) this.grid.vein(x, y, z, faces);
            if (this.random.nextFloat() < (this.lichen ? LICHEN_SPREAD : 1.0F)) {
                for (int to : shuffled(this.random, new int[] { 0, 1, 2, 3, 4, 5 }, -1)) {
                    if (to >> 1 != d >> 1 && (faces & 1 << to) == 0
                        && SculkSpread.spreadTo(this.grid, this.random, x, y, z, d, to)) break;
                }
            }
            return true;
        }
        return false;
    }

    private boolean holds(Block wall) {
        return CaveBlocks.isBaseStone(wall) || wall == CaveBlocks.calcite
            || wall == CaveBlocks.dripstoneBlock
            || this.lichen && (wall == CaveBlocks.sulfur || wall == CaveBlocks.cinnabar);
    }

    private static int[] shuffled(Random random, int[] directions, int except) {
        int[] out = new int[directions.length];
        int size = 0;
        for (int d : directions) if (d != except) out[size++] = d;
        for (int i = size - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int t = out[i];
            out[i] = out[j];
            out[j] = t;
        }
        return size == out.length ? out : java.util.Arrays.copyOf(out, size);
    }

    /** Glow lichen for what spreads sculk veins: both are blocks with faces. */
    private static final class Lichen implements SculkSpread.Grid {

        private final Level lv;

        Lichen(Level lv) {
            this.lv = lv;
        }

        @Override
        public boolean isSculk() {
            return false;
        }

        @Override
        public int kind(int x, int y, int z) {
            Block block = this.lv.block(x, y, z);
            if (block == CaveBlocks.glowLichen) return VEIN;
            return block.getMaterial() == Material.air && this.lv.writable(x, y, z) ? AIR : OTHER;
        }

        @Override
        public boolean sturdy(int x, int y, int z, int direction) {
            return this.lv.sturdy(x, y, z, ForgeDirection.getOrientation(direction));
        }

        @Override
        public int faces(int x, int y, int z) {
            return TileData.getInt(this.lv.tile(x, y, z), "State");
        }

        @Override
        public void vein(int x, int y, int z, int faces) {
            int side = Integer.numberOfTrailingZeros(faces);
            if (this.lv.block(x, y, z) == CaveBlocks.glowLichen || this.lv.set(x, y, z, CaveBlocks.glowLichen, side))
                TileData.setInt(this.lv.tile(x, y, z), "State", faces);
        }

        @Override
        public void sculk(int x, int y, int z) {}

        @Override
        public void sensor(int x, int y, int z) {}

        @Override
        public void shrieker(int x, int y, int z) {}
    }
}
