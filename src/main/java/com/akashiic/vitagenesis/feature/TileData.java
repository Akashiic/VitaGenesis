package com.akashiic.vitagenesis.feature;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

/** Writes to the tile entities of generated blocks. */
public final class TileData {

    private TileData() {}

    /**
     * Sets one integer of a tile entity through its NBT, so generation never calls code that sends updates or touches
     * the world (the tile entities of Et Futurum mark their block for update when their setters run).
     */
    public static void setInt(TileEntity te, String key, int value) {
        if (te == null) return;
        NBTTagCompound tag = new NBTTagCompound();
        te.writeToNBT(tag);
        tag.setInteger(key, value);
        te.readFromNBT(tag);
    }
}
