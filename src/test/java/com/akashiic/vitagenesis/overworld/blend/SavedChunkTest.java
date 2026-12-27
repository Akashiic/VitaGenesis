package com.akashiic.vitagenesis.overworld.blend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import org.junit.jupiter.api.Test;

/** The ways in which 1.7.10 and the mods with more ids save a chunk. */
class SavedChunkTest {

    /** x = 3, y = 5, z = 2 in the section: an odd index, the upper half of a byte. */
    private static final int AT = 5 << 8 | 2 << 4 | 3;

    private static NBTTagCompound level(NBTTagCompound section) {
        section.setByte("Y", (byte) 4);
        NBTTagList sections = new NBTTagList();
        sections.appendTag(section);
        NBTTagCompound level = new NBTTagCompound();
        level.setTag("Sections", sections);
        return level;
    }

    private static byte[] with(int size, int at, int value) {
        byte[] array = new byte[size];
        array[at] = (byte) value;
        return array;
    }

    private static void find(NBTTagCompound level, int id, int meta) {
        SavedChunk chunk = new SavedChunk(level, (i, m) -> i == id && m == meta ? GroundBlocks.GROUND : 0);
        assertTrue(chunk.isGround(3, 64 + 5, 2));
        assertFalse(chunk.isSurface(3, 64 + 5, 2));
        assertFalse(chunk.isGround(2, 64 + 5, 2));
        assertFalse(chunk.isGround(3, 5, 2));
    }

    @Test
    void blocksOfVanilla() {
        NBTTagCompound section = new NBTTagCompound();
        section.setByteArray("Blocks", with(4096, AT, 0xC8));
        section.setByteArray("Data", with(2048, AT >> 1, 0x90));
        find(level(section), 0xC8, 9);
        section.setByteArray("Add", with(2048, AT >> 1, 0xF0));
        find(level(section), 0xFC8, 9);
    }

    @Test
    void blocksOfEndlessIds() {
        NBTTagCompound section = new NBTTagCompound();
        section.setByteArray("Blocks", with(4096, AT, 0xC8));
        section.setByteArray("Data", with(2048, AT >> 1, 0x90));
        section.setByteArray("Add", with(2048, AT >> 1, 0x10));
        section.setByteArray("BlocksB2Hi", with(2048, AT >> 1, 0xA0));
        find(level(section), 0xA1C8, 9);
        section.setByteArray("BlocksB3", with(4096, AT, 0x81));
        find(level(section), 0x81A1C8, 9);
    }

    @Test
    void blocksOfNotEnoughIds() {
        NBTTagCompound section = new NBTTagCompound();
        byte[] blocks = with(8192, AT * 2, 0xA1);
        blocks[AT * 2 + 1] = (byte) 0xC8;
        section.setByteArray("Blocks16", blocks);
        section.setByteArray("Data16", with(8192, AT * 2 + 1, 9));
        find(level(section), 0xA1C8, 9);
    }

    @Test
    void biomes() {
        int at = 6 << 4 | 14;
        NBTTagCompound level = new NBTTagCompound();
        assertEquals(-1, new SavedChunk(level, null).biome(14, 6));
        byte[] biomes = with(256, at, 200);
        biomes[at + 1] = -1;
        level.setByteArray("Biomes", biomes);
        assertEquals(200, new SavedChunk(level, null).biome(14, 6));
        assertEquals(-1, new SavedChunk(level, null).biome(15, 6));

        byte[] wide = with(512, at * 2, 0x67);
        wide[at * 2 + 1] = 0x0C;
        Arrays.fill(wide, at * 2 + 2, at * 2 + 4, (byte) -1);
        level.setByteArray("Biomes16v2", wide);
        assertEquals(0xC67, new SavedChunk(level, null).biome(14, 6));
        assertEquals(-1, new SavedChunk(level, null).biome(15, 6));
    }
}
