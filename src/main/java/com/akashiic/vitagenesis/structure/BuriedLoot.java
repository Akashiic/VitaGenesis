package com.akashiic.vitagenesis.structure;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/** What a brush finds in the suspicious blocks of Et Futurum Chrono, from the loot that it has for them. */
public final class BuriedLoot {

    public static final String DESERT_PYRAMID = "desert_pyramid";
    public static final String DESERT_WELL = "desert_well";
    private static final String CATEGORY = "etfuturum:archaeology/";

    private BuriedLoot() {}

    /** @return null without Et Futurum Chrono, or with these blocks switched off */
    public static Block suspiciousSand() {
        return Block.getBlockFromName("etfuturum:suspicious_sand");
    }

    /** Decides what the tile entity of a suspicious block will give; the position decides it, as in 26.4. */
    public static void bury(World world, int x, int y, int z, String table) {
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile == null) return;
        NBTTagCompound saved = new NBTTagCompound();
        tile.writeToNBT(saved);
        saved.setString("LootTable", CATEGORY + table);
        // BlockPos.asLong
        saved.setLong("LootTableSeed", (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL);
        tile.readFromNBT(saved);
    }
}
