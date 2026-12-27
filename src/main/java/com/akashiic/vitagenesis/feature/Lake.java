package com.akashiic.vitagenesis.feature;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockOre;
import net.minecraft.block.BlockRedstoneOre;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraftforge.common.IPlantable;

import com.akashiic.vitagenesis.overworld.OverworldBlocks;

/** {@code LakeFeature}: a box of 16 x 8 x 16 blocks, fluid in its lower half and air in the upper one. */
final class Lake {

    private final Block fluid;
    private final Block shore;
    /** A block that no lake touches, or null. */
    private final Block obstacle;
    /** Whether it keeps away from all that is not ground, water or a plant: villages and what other mods build. */
    private final boolean spares;

    Lake(Block fluid, Block shore, Block obstacle, boolean spares) {
        this.fluid = fluid;
        this.shore = shore;
        this.obstacle = obstacle;
        this.spares = spares;
    }

    private static boolean isTree(Block block) {
        return block.getMaterial() == Material.leaves || block.getMaterial() == Material.wood;
    }

    private static boolean isNature(Block block) {
        Material m = block.getMaterial();
        return m == Material.air || m.isLiquid()
            || m == Material.leaves
            || m == Material.vine
            || m == Material.snow
            || block instanceof BlockLog
            || block instanceof BlockOre
            || block instanceof BlockRedstoneOre
            || block instanceof IPlantable && !(block instanceof BlockCrops)
            || OverworldBlocks.isGround(block);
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

    /** @return false if there is no lake, because something is in its way */
    boolean place(Level lv, Random r, int x0, int y0, int z0) {
        if (y0 <= lv.minY + 4) return false;
        int ox = x0 - 8;
        int oy = y0 - 4;
        int oz = z0 - 8;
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
                    boolean border = border(lake, x, y, z);
                    if (!border && !(this.spares && lake[index(x, y, z)])) continue;
                    Block block = lv.block(ox + x, oy + y, oz + z);
                    if (this.spares && !isNature(block)) return false;
                    if (!border) continue;
                    Material m = block.getMaterial();
                    if (y >= 4 ? m.isLiquid() : !m.isSolid() && m != this.fluid.getMaterial()) return false;
                    if (block == this.obstacle) return false;
                }
            }
        }
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 8; y++) {
                    if (lake[index(x, y, z)]) lv.set(ox + x, oy + y, oz + z, y >= 4 ? Blocks.air : this.fluid, 0);
                }
            }
        }
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 8; y++) {
                    if (border(lake, x, y, z) && (y < 4 || r.nextInt(2) != 0)
                        && lv.solid(ox + x, oy + y, oz + z)
                        && !isTree(lv.block(ox + x, oy + y, oz + z))) lv.set(ox + x, oy + y, oz + z, this.shore, 0);
                }
            }
        }
        return true;
    }
}
