package com.akashiic.vitagenesis.feature;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraftforge.common.util.ForgeDirection;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.CaveBlocks;

/** Sculk patches and veins of the deep dark, and those of ancient cities. */
public final class SculkPatches {

    /** Metadata of a shrieker that summons wardens. */
    private static final int CAN_SUMMON = 2;
    /** Metadata of chiseled deepslate in the block of the deepslate bricks. */
    private static final int CHISELED = 4;
    private static final float CATALYST_CHANCE = 0.5F;
    private static final int VEIN_SEARCH_RANGE = 20;

    private SculkPatches() {}

    private static final class Area implements SculkSpread.Grid {

        private final Level lv;

        Area(Level lv) {
            this.lv = lv;
        }

        @Override
        public int kind(int x, int y, int z) {
            Block b = this.lv.block(x, y, z);
            if (this.lv.open(x, y, z, CaveBlocks.sculkVein)) return this.lv.writable(x, y, z) ? AIR : OTHER;
            if (b == CaveBlocks.sculkVein) return VEIN;
            if (b == CaveBlocks.sculk) return SCULK;
            if (b == CaveBlocks.sculkCatalyst) return CATALYST;
            if (b == CaveBlocks.sculkSensor || b == CaveBlocks.sculkShrieker) return GROWTH;
            if (!this.lv.writable(x, y, z)) return OTHER;
            if (CaveBlocks.isBaseStone(b, this.lv.meta(x, y, z)) || b == CaveBlocks.calcite
                || b == CaveBlocks.smoothBasalt
                || b == CaveBlocks.dripstoneBlock
                || b == Blocks.dirt
                || b == Blocks.gravel
                || b == Blocks.sand
                || b == Blocks.clay
                || b == Blocks.grass
                || b == Blocks.mycelium
                || b == Blocks.hardened_clay
                || b == Blocks.stained_hardened_clay
                || b == Blocks.sandstone && this.lv.meta(x, y, z) == 0
                || b == CaveBlocks.rootedDirt
                || b == CaveBlocks.mud
                || b == CaveBlocks.sulfur && this.lv.meta(x, y, z) == 0
                || b == CaveBlocks.cinnabar && this.lv.meta(x, y, z) == 0
                || b == CaveBlocks.mossBlock) return ROCK;
            // chiseled deepslate is not in sculk_replaceable_world_gen
            return b == CaveBlocks.deepslateBricks && this.lv.meta(x, y, z) != CHISELED
                || b == CaveBlocks.cobbledDeepslate
                || b == CaveBlocks.polishedDeepslate ? BRICK : OTHER;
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
            if (faces == 0) {
                this.lv.clear(x, y, z);
                return;
            }
            boolean there = this.lv.block(x, y, z) == CaveBlocks.sculkVein;
            if (there || this.lv.setInWater(x, y, z, CaveBlocks.sculkVein, 0))
                TileData.setInt(this.lv.tile(x, y, z), "State", faces);
        }

        @Override
        public void sculk(int x, int y, int z) {
            this.lv.set(x, y, z, CaveBlocks.sculk, 0);
        }

        @Override
        public void sensor(int x, int y, int z) {
            this.lv.setInWater(x, y, z, CaveBlocks.sculkSensor, 0);
        }

        @Override
        public void shrieker(int x, int y, int z) {
            this.lv.setInWater(x, y, z, CaveBlocks.sculkShrieker, CAN_SUMMON);
        }
    }

    private static boolean patch(Level lv, Random r, int x, int y, int z) {
        if (!SculkSpread.patch(new Area(lv), r, x, y, z)) return false;
        if (r.nextFloat() < CATALYST_CHANCE && lv.sturdy(x, y - 1, z, ForgeDirection.UP)) {
            if (lv.block(x, y, z) == CaveBlocks.sculkVein) lv.clear(x, y, z);
            lv.set(x, y, z, CaveBlocks.sculkCatalyst, 0);
        }
        return true;
    }

    /** {@code sculk_patch_ancient_city}: a patch and up to three shriekers around it. */
    public static void ancientCity(IDeepRegion region, int ceiling, Random r, int x, int y, int z) {
        Level lv = new Level(region, ceiling);
        if (!CaveBlocks.deepDark || !patch(lv, r, x, y, z)) return;
        int count = Placement.uniform(r, 1, 3);
        for (int i = 0; i < count; i++) {
            int sx = x + Placement.uniform(r, -2, 2);
            int sy = y + Placement.uniform(r, -2, 2);
            int sz = z + Placement.uniform(r, -2, 2);
            if (lv.air(sx, sy, sz) && lv.sturdy(sx, sy - 1, sz, ForgeDirection.UP))
                lv.set(sx, sy, sz, CaveBlocks.sculkShrieker, CAN_SUMMON);
        }
    }

    /** One try of {@code sculk_patch_deep_dark}. */
    static void deepDark(Level lv, Random r, int x, int y, int z) {
        patch(lv, r, x, y, z);
    }

    /** One try of the {@code sculk_vein} feature: a vein on a wall of rock near the origin. */
    static void vein(Level lv, Random r, int x, int y, int z) {
        if (lv.exact()) {
            FaceGrowth.sculk(lv, r, x, y, z, new Area(lv));
            return;
        }
        if (!lv.air(x, y, z)) return;
        int[] order = { 0, 1, 2, 3, 4, 5 };
        shuffle(order, r);
        if (veinAt(lv, r, x, y, z, order)) return;
        for (int d : order) {
            for (int i = 1; i <= VEIN_SEARCH_RANGE; i++) {
                int vx = x + Geode.DX[d] * i;
                int vy = y + Geode.DY[d] * i;
                int vz = z + Geode.DZ[d] * i;
                if (!lv.air(vx, vy, vz) && lv.block(vx, vy, vz) != CaveBlocks.sculkVein) break;
                int[] sides = order.clone();
                shuffle(sides, r);
                if (veinAt(lv, r, vx, vy, vz, sides)) return;
            }
        }
    }

    private static boolean veinAt(Level lv, Random r, int x, int y, int z, int[] sides) {
        if (!lv.air(x, y, z) || !lv.writable(x, y, z)) return false;
        for (int d : sides) {
            int wx = x + Geode.DX[d];
            int wy = y + Geode.DY[d];
            int wz = z + Geode.DZ[d];
            Block wall = lv.block(wx, wy, wz);
            if (!lv.baseStone(wx, wy, wz) && wall != CaveBlocks.calcite && wall != CaveBlocks.dripstoneBlock) continue;
            Area area = new Area(lv);
            area.vein(x, y, z, 1 << d);
            SculkSpread.spreadOnce(area, r, x, y, z, d);
            return true;
        }
        return false;
    }

    private static void shuffle(int[] v, Random r) {
        for (int i = v.length - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            int t = v[i];
            v[i] = v[j];
            v[j] = t;
        }
    }
}
