package com.akashiic.vitagenesis.nether.decor;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import com.akashiic.vitagenesis.nether.feature.FeatureArea;
import com.akashiic.vitagenesis.nether.terrain.NetherChunk;

/**
 * The chunks around one that are loaded: 3 x 3 for its features, one more on each side for their light. It never loads
 * one, and writes to the storage of the chunks: no neighbour is told, which saves the updates of thousands of blocks.
 */
final class LoadedChunks implements FeatureArea.Source {

    static final int RADIUS = 2;
    private static final int SIZE = 2 * RADIUS + 1;

    private final World world;
    private final Chunk[] chunks = new Chunk[SIZE * SIZE];
    private final ExtendedBlockStorage[][] sections = new ExtendedBlockStorage[SIZE * SIZE][];
    /** By chunk, the sections that a client that has the chunk needs again. */
    private final int[] changed = new int[SIZE * SIZE];
    private int minChunkX;
    private int minChunkZ;

    LoadedChunks(World world) {
        this.world = world;
    }

    void moveTo(int chunkX, int chunkZ) {
        this.minChunkX = chunkX - RADIUS;
        this.minChunkZ = chunkZ - RADIUS;
        IChunkProvider provider = this.world.getChunkProvider();
        for (int i = 0; i < this.chunks.length; i++) {
            int cx = this.minChunkX + i / SIZE;
            int cz = this.minChunkZ + i % SIZE;
            Chunk chunk = provider.chunkExists(cx, cz) ? provider.provideChunk(cx, cz) : null;
            this.chunks[i] = chunk;
            this.sections[i] = chunk == null ? null : chunk.getBlockStorageArray();
            this.changed[i] = 0;
        }
    }

    /** Forgets the chunks, so that they can be unloaded. */
    void release() {
        java.util.Arrays.fill(this.chunks, null);
        java.util.Arrays.fill(this.sections, null);
    }

    private int index(int x, int z) {
        return ((x >> 4) - this.minChunkX) * SIZE + (z >> 4) - this.minChunkZ;
    }

    /** @return null if the chunk is not loaded, or too far away */
    Chunk chunk(int x, int z) {
        int cx = (x >> 4) - this.minChunkX;
        int cz = (z >> 4) - this.minChunkZ;
        return cx < 0 || cz < 0 || cx >= SIZE || cz >= SIZE ? null : this.chunks[cx * SIZE + cz];
    }

    ExtendedBlockStorage section(int x, int y, int z) {
        ExtendedBlockStorage[] sections = this.sections[this.index(x, z)];
        return sections == null ? null : sections[y >> 4];
    }

    Block blockAt(int x, int y, int z) {
        ExtendedBlockStorage section = this.section(x, y, z);
        return section == null ? Blocks.air : section.getBlockByExtId(x & 15, y & 15, z & 15);
    }

    @Override
    public byte block(int x, int y, int z) {
        ExtendedBlockStorage section = this.section(x, y, z);
        if (section == null) return NetherChunk.AIR;
        Block block = section.getBlockByExtId(x & 15, y & 15, z & 15);
        if (block == Blocks.air) return NetherChunk.AIR;
        if (block == Blocks.netherrack) return NetherChunk.NETHERRACK;
        return DecorBlocks.code(block, section.getExtBlockMetadata(x & 15, y & 15, z & 15));
    }

    /** @return false if the block stays as it is: in a chunk that is older than the generator, or without the block */
    boolean set(int x, int y, int z, byte code) {
        Block block = DecorBlocks.block(code);
        int i = this.index(x, z);
        if (block == null || !ChunkMarks.isGenerated(this.chunks[i])) return false;
        ExtendedBlockStorage section = this.sections[i][y >> 4];
        if (section == null) {
            if (code == NetherChunk.AIR) return false;
            section = this.create(x, y, z);
        }
        section.func_150818_a(x & 15, y & 15, z & 15, block);
        section.setExtBlockMetadata(x & 15, y & 15, z & 15, DecorBlocks.meta(code));
        // only what grows on the roof can be the highest block of its column
        if (y >= NetherChunk.HEIGHT) this.chunks[i].precipitationHeightMap[(z & 15) << 4 | x & 15] = -999;
        this.changed(x, y, z);
        return true;
    }

    ExtendedBlockStorage create(int x, int y, int z) {
        return this.sections[this.index(x, z)][y >> 4] = new ExtendedBlockStorage(
            y >> 4 << 4,
            !this.world.provider.hasNoSky);
    }

    void changed(int x, int y, int z) {
        this.changed[this.index(x, z)] |= 1 << (y >> 4);
    }

    /** The chunks that changed, with their sections as bits. */
    void forEachChanged(Changed action) {
        for (int i = 0; i < this.chunks.length; i++) {
            if (this.changed[i] != 0) action.accept(this.chunks[i], this.changed[i]);
        }
    }

    interface Changed {

        void accept(Chunk chunk, int sections);
    }
}
