package com.akashiic.vitagenesis.structure;

import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;

/** The structures of a dimension that a map already leads to: the next map leads to another one. */
public final class MappedStructures extends WorldSavedData {

    private static final String NAME = "vitagenesis_maps";
    private static final int STRING = 8;

    private final Set<String> places = new LinkedHashSet<>();

    /** Called by the game when it loads the data. */
    public MappedStructures(String name) {
        super(name);
    }

    static MappedStructures of(World world) {
        MappedStructures data = (MappedStructures) world.perWorldStorage.loadData(MappedStructures.class, NAME);
        if (data == null) {
            data = new MappedStructures(NAME);
            world.perWorldStorage.setData(NAME, data);
        }
        return data;
    }

    private static String key(String structure, int chunkX, int chunkZ) {
        return structure + " " + chunkX + " " + chunkZ;
    }

    boolean contains(String structure, int chunkX, int chunkZ) {
        return this.places.contains(key(structure, chunkX, chunkZ));
    }

    void add(String structure, int chunkX, int chunkZ) {
        if (this.places.add(key(structure, chunkX, chunkZ))) this.markDirty();
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        this.places.clear();
        NBTTagList list = tag.getTagList("Places", STRING);
        for (int i = 0; i < list.tagCount(); i++) this.places.add(list.getStringTagAt(i));
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        for (String place : this.places) list.appendTag(new NBTTagString(place));
        tag.setTag("Places", list);
    }
}
