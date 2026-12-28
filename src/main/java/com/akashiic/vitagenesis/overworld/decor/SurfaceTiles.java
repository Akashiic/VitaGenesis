package com.akashiic.vitagenesis.overworld.decor;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.akashiic.vitagenesis.structure.BuriedLoot;

/** The data of the blocks that grow or lie on the surface. */
final class SurfaceTiles {

    private SurfaceTiles() {}

    /** Bees for a nest, what tells a creaking heart that it grew here, and what is in the sand of a well. */
    static void fill(World world, int x, int y, int z, Random random) {
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile == null) return;
        Block block = world.getBlock(x, y, z);
        if (block == SurfaceBlocks.suspiciousSand) {
            BuriedLoot.bury(world, x, y, z, BuriedLoot.DESERT_WELL);
            return;
        }
        NBTTagCompound saved = new NBTTagCompound();
        tile.writeToNBT(saved);
        if (block == SurfaceBlocks.beeNest) {
            NBTTagList bees = new NBTTagList();
            for (int i = 2 + random.nextInt(2); i > 0; i--) {
                NBTTagCompound entity = new NBTTagCompound();
                entity.setString("id", "etfuturum.bee");
                NBTTagCompound bee = new NBTTagCompound();
                bee.setTag("EntityData", entity);
                bee.setInteger("TicksInHive", random.nextInt(599));
                bee.setInteger("MinOccupationTicks", 600);
                bees.appendTag(bee);
            }
            saved.setTag("Bees", bees);
        } else if (block == SurfaceBlocks.creakingHeart) {
            saved.setBoolean("natural", true);
        } else {
            return;
        }
        tile.readFromNBT(saved);
    }
}
