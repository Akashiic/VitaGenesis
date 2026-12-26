package com.akashiic.vitagenesis.nether.decor;

import java.util.Arrays;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import com.akashiic.vitagenesis.nether.feature.FeatureArea;
import com.akashiic.vitagenesis.nether.feature.FeatureBlocks;
import com.akashiic.vitagenesis.nether.terrain.NetherChunk;

/**
 * The light of the blocks round a chunk, all at once when its features are placed: that of its own lava, glowstone and
 * so on, and of what the features put into the chunks around it. The game would do it block by block, some of it only
 * while players are near.
 */
final class BlockLight {

    private static final int[] DX = { -1, 1, 0, 0, 0, 0 };
    private static final int[] DY = { 0, 0, -1, 1, 0, 0 };
    private static final int[] DZ = { 0, 0, 0, 0, -1, 1 };
    /** Positions are packed as x, z and y from the lowest chunk on, below the level of the light. */
    private static final int WIDTH = (2 * LoadedChunks.RADIUS + 1) * 16;
    private static final int LEVEL_SHIFT = 24;

    private final World world;
    private final LoadedChunks chunks;
    private final Queue darker = new Queue();
    private final Queue brighter = new Queue();
    private int minX;
    private int minZ;

    BlockLight(World world, LoadedChunks chunks) {
        this.world = world;
        this.chunks = chunks;
    }

    void light(int chunkX, int chunkZ, FeatureArea area) {
        this.minX = chunkX - LoadedChunks.RADIUS << 4;
        this.minZ = chunkZ - LoadedChunks.RADIUS << 4;
        this.darker.clear();
        this.brighter.clear();
        area.changes(this::take);
        this.removeAll();
        area.changes((x, y, z, code) -> this.source(x, y, z));
        for (int y = 0; y < 256; y += 16) {
            ExtendedBlockStorage section = this.chunks.section(chunkX << 4, y, chunkZ << 4);
            if (section != null) this.sources(section, chunkX << 4, y, chunkZ << 4);
        }
        this.spreadAll();
    }

    /** What stands now in the way of the light, or where a source was. Plants do neither. */
    private void take(int x, int y, int z, byte code) {
        if (FeatureBlocks.isPlant(code)) return;
        int level = this.level(x, y, z);
        if (level == 0 || level <= this.emission(this.chunks.blockAt(x, y, z), x, y, z)) return;
        this.set(x, y, z, 0);
        this.darker.add(this.pack(x, y, z, level));
    }

    private void removeAll() {
        while (!this.darker.isEmpty()) {
            int at = this.darker.next();
            int level = at >>> LEVEL_SHIFT;
            for (int i = 0; i < 6; i++) {
                int x = this.x(at) + DX[i];
                int y = (at & 255) + DY[i];
                int z = this.z(at) + DZ[i];
                if ((y & -256) != 0 || this.chunks.chunk(x, z) == null) continue;
                int other = this.level(x, y, z);
                if (other == 0) continue;
                if (other < level) {
                    this.set(x, y, z, 0);
                    this.darker.add(this.pack(x, y, z, other));
                    this.source(x, y, z);
                } else {
                    this.brighter.add(this.pack(x, y, z, other));
                }
            }
        }
    }

    private void sources(ExtendedBlockStorage section, int minX, int minY, int minZ) {
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    if (section.getBlockByExtId(x, y, z)
                        .getLightValue() > 0) this.source(minX + x, minY + y, minZ + z);
                }
            }
        }
    }

    private void source(int x, int y, int z) {
        int emission = this.emission(this.chunks.blockAt(x, y, z), x, y, z);
        if (emission <= this.level(x, y, z)) return;
        this.set(x, y, z, emission);
        this.brighter.add(this.pack(x, y, z, emission));
    }

    private void spreadAll() {
        while (!this.brighter.isEmpty()) {
            int at = this.brighter.next();
            int level = at >>> LEVEL_SHIFT;
            // it was dark or brighter when its turn came
            if (this.level(this.x(at), at & 255, this.z(at)) != level) continue;
            for (int i = 0; i < 6; i++) {
                int x = this.x(at) + DX[i];
                int y = (at & 255) + DY[i];
                int z = this.z(at) + DZ[i];
                if ((y & -256) != 0 || this.chunks.chunk(x, z) == null) continue;
                Block block = this.chunks.blockAt(x, y, z);
                int next = level - Math.max(1, block.getLightOpacity());
                // the lava of the chunks around is lit with them: it would only get the same light twice
                if (next <= 0 || next <= block.getLightValue() || next <= this.level(x, y, z)) continue;
                if (this.set(x, y, z, next) && next > 1) this.brighter.add(this.pack(x, y, z, next));
            }
        }
    }

    private int emission(Block block, int x, int y, int z) {
        // soul fire is a fire that gives less light
        return block == Blocks.fire ? block.getLightValue(this.world, x, y, z) : block.getLightValue();
    }

    private int level(int x, int y, int z) {
        ExtendedBlockStorage section = this.chunks.section(x, y, z);
        return section == null ? 0 : section.getExtBlocklightValue(x & 15, y & 15, z & 15);
    }

    private boolean set(int x, int y, int z, int level) {
        ExtendedBlockStorage section = this.chunks.section(x, y, z);
        if (section == null) {
            // nobody sees the light above the roof
            if (y >= NetherChunk.HEIGHT) return false;
            section = this.chunks.create(x, y, z);
        }
        section.setExtBlocklightValue(x & 15, y & 15, z & 15, level);
        this.chunks.changed(x, y, z);
        return true;
    }

    private int pack(int x, int y, int z, int level) {
        return level << LEVEL_SHIFT | ((x - this.minX) * WIDTH + z - this.minZ) << 8 | y;
    }

    private int x(int at) {
        return this.minX + (at >> 8 & 0xFFFF) / WIDTH;
    }

    private int z(int at) {
        return this.minZ + (at >> 8 & 0xFFFF) % WIDTH;
    }

    /** First in, first out: each block gets its light from the nearest source at once. */
    private static final class Queue {

        private int[] values = new int[1 << 14];
        private int head;
        private int tail;

        void clear() {
            this.head = this.tail = 0;
        }

        boolean isEmpty() {
            return this.head == this.tail;
        }

        void add(int value) {
            if (this.tail == this.values.length) this.values = Arrays.copyOf(this.values, this.tail * 2);
            this.values[this.tail++] = value;
        }

        int next() {
            return this.values[this.head++];
        }
    }
}
