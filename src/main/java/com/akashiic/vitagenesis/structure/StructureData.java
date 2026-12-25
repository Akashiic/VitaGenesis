package com.akashiic.vitagenesis.structure;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;

/**
 * What was decided about the places of structures above 0 in one dimension: which were built, with their box, and which
 * were not. A decision never changes, or a structure could begin beside chunks that were made without it.
 */
public final class StructureData extends WorldSavedData {

    private static final String NAME = "vitagenesis_structures";
    private static final int COMPOUND = 10;

    /** A structure that was refused has no box. */
    private final Map<String, Box> places = new HashMap<>();

    /** Called by the game when it loads the data. */
    public StructureData(String name) {
        super(name);
    }

    static StructureData of(World world) {
        StructureData data = (StructureData) world.perWorldStorage.loadData(StructureData.class, NAME);
        if (data == null) {
            data = new StructureData(NAME);
            world.perWorldStorage.setData(NAME, data);
        }
        return data;
    }

    private static String key(StructureKind kind, int chunkX, int chunkZ) {
        return kind.id + " " + chunkX + " " + chunkZ;
    }

    boolean decided(StructureKind kind, int chunkX, int chunkZ) {
        return this.places.containsKey(key(kind, chunkX, chunkZ));
    }

    /** @return null if there is none */
    Box box(StructureKind kind, int chunkX, int chunkZ) {
        return this.places.get(key(kind, chunkX, chunkZ));
    }

    /** @param box null: no structure starts there */
    void decide(StructureKind kind, int chunkX, int chunkZ, Box box) {
        this.places.put(key(kind, chunkX, chunkZ), box);
        this.markDirty();
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        this.places.clear();
        NBTTagList list = tag.getTagList("Places", COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound place = list.getCompoundTagAt(i);
            int[] box = place.getIntArray("Box");
            this.places.put(place.getString("Id"), box.length == 6 ? Box.of(box) : null);
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        for (Map.Entry<String, Box> e : this.places.entrySet()) {
            NBTTagCompound place = new NBTTagCompound();
            place.setString("Id", e.getKey());
            if (e.getValue() != null) place.setIntArray(
                "Box",
                e.getValue()
                    .toArray());
            list.appendTag(place);
        }
        tag.setTag("Places", list);
    }
}
