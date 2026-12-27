package com.akashiic.vitagenesis.overworld.blend;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/**
 * The blocks at Y 0 to 255 and the biomes of a chunk as they are saved, by 1.7.10, EndlessIDs or NotEnoughIDs. Reading
 * them does not make a chunk.
 */
final class SavedChunk implements OldChunk.Terrain {

    private static final int BYTE_ARRAY = 7;

    private final Kinds blocks;
    private final Section[] sections = new Section[16];
    private final byte[] biomes;
    /** Where the high byte of a biome is, from its low one: 0 if there is none. */
    private final int highBiomes;
    private final int biomeStep;

    /** @param level the {@code Level} tag */
    SavedChunk(NBTTagCompound level, Kinds blocks) {
        this.blocks = blocks;
        NBTTagList list = level.getTagList("Sections", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            int y = tag.getByte("Y");
            if (y >= 0 && y < 16) this.sections[y] = Section.read(tag);
        }
        if (level.hasKey("Biomes16v2", BYTE_ARRAY)) {
            this.biomes = level.getByteArray("Biomes16v2");
            this.highBiomes = 1;
            this.biomeStep = 2;
        } else if (level.hasKey("Biomes16", BYTE_ARRAY)) {
            this.biomes = level.getByteArray("Biomes16");
            this.highBiomes = 256;
            this.biomeStep = 1;
        } else {
            this.biomes = level.getByteArray("Biomes");
            this.highBiomes = 0;
            this.biomeStep = 1;
        }
    }

    @Override
    public boolean isSurface(int x, int y, int z) {
        return (this.flags(x, y, z) & GroundBlocks.SURFACE) != 0;
    }

    @Override
    public boolean isGround(int x, int y, int z) {
        return (this.flags(x, y, z) & GroundBlocks.GROUND) != 0;
    }

    private int flags(int x, int y, int z) {
        Section section = this.sections[y >> 4];
        if (section == null) return 0;
        int at = (y & 15) << 8 | z << 4 | x;
        return this.blocks.of(section.id(at), nibble(section.meta, at));
    }

    @Override
    public int biome(int x, int z) {
        int at = (z << 4 | x) * this.biomeStep;
        if (at + this.highBiomes >= this.biomes.length) return -1;
        int low = this.biomes[at] & 255;
        int biome = this.highBiomes == 0 ? low : low | (this.biomes[at + this.highBiomes] & 255) << 8;
        // all bits set: not chosen yet
        return biome == (this.highBiomes == 0 ? 0xFF : 0xFFFF) ? -1 : biome;
    }

    private static int nibble(byte[] array, int at) {
        return at >> 1 >= array.length ? 0 : array[at >> 1] >> ((at & 1) << 2) & 15;
    }

    /** What a block is, by its id and metadata: the flags of {@link GroundBlocks}. */
    interface Kinds {

        int of(int id, int meta);
    }

    private static final class Section {

        private final byte[] low;
        private final byte[] add;
        private final byte[] high;
        private final byte[] highest;
        private final byte[] meta;
        /** Two bytes for each block, all of its id. */
        private final byte[] wide;

        private Section(byte[] low, byte[] add, byte[] high, byte[] highest, byte[] meta, byte[] wide) {
            this.low = low;
            this.add = add;
            this.high = high;
            this.highest = highest;
            this.meta = meta;
            this.wide = wide;
        }

        /** Null if there are no blocks in it. */
        static Section read(NBTTagCompound tag) {
            // an array that is not there is one of no length
            if (tag.hasKey("Blocks16", BYTE_ARRAY)) {
                byte[] wide = tag.getByteArray("Blocks16");
                byte[] meta = new byte[2048];
                byte[] wideMeta = tag.getByteArray("Data16");
                for (int i = 0; i < wideMeta.length / 2 && i < 4096; i++) {
                    meta[i >> 1] |= (wideMeta[i * 2 + 1] & 15) << ((i & 1) << 2);
                }
                return wide.length < 8192 ? null : new Section(null, null, null, null, meta, wide);
            }
            byte[] low = tag.getByteArray("Blocks");
            if (low.length < 4096) return null;
            return new Section(
                low,
                tag.getByteArray("Add"),
                tag.getByteArray("BlocksB2Hi"),
                tag.getByteArray("BlocksB3"),
                tag.getByteArray("Data"),
                null);
        }

        int id(int at) {
            if (this.wide != null) return (this.wide[at * 2] & 255) << 8 | this.wide[at * 2 + 1] & 255;
            int id = this.low[at] & 255 | nibble(this.add, at) << 8 | nibble(this.high, at) << 12;
            return at < this.highest.length ? id | (this.highest[at] & 255) << 16 : id;
        }
    }
}
