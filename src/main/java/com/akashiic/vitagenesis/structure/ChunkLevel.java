package com.akashiic.vitagenesis.structure;

import java.util.Map;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/**
 * A chunk that was generated just now and is not populated yet. Writes go straight into its sections: the light is
 * calculated once afterwards ({@link #finish}).
 */
final class ChunkLevel extends WorldLevel {

    private final World world;
    private final Chunk chunk;
    private final int[] surface = new int[256];

    ChunkLevel(BlockWriter writer, World world, Chunk chunk) {
        super(
            writer,
            Box.chunk(chunk.xPosition, chunk.zPosition, 0, world.provider.hasNoSky ? 127 : 255),
            world.getSeed());
        this.world = world;
        this.chunk = chunk;
    }

    /** Remembers the ground as it is now for the pieces that follow it. */
    void measure() {
        for (int i = 0; i < 256; i++) this.surface[i] = ground(this.chunk, i & 15, i >> 4);
    }

    /** Y of the first free block above the highest one that is not air. */
    static int ground(Chunk chunk, int lx, int lz) {
        ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
        for (int s = sections.length - 1; s >= 0; s--) {
            if (sections[s] == null) continue;
            for (int y = 15; y >= 0; y--) if (sections[s].getBlockByExtId(lx, y, lz)
                .getMaterial() != Material.air) return (s << 4) + y + 1;
        }
        return 0;
    }

    @Override
    Block block(int x, int y, int z) {
        if (y < 0 || y > 255) return Blocks.air;
        ExtendedBlockStorage section = this.chunk.getBlockStorageArray()[y >> 4];
        return section == null ? Blocks.air : section.getBlockByExtId(x & 15, y & 15, z & 15);
    }

    @Override
    int meta(int x, int y, int z) {
        ExtendedBlockStorage section = this.chunk.getBlockStorageArray()[y >> 4];
        return section == null ? 0 : section.getExtBlockMetadata(x & 15, y & 15, z & 15);
    }

    @Override
    void put(int x, int y, int z, Block block, int meta) {
        ExtendedBlockStorage[] sections = this.chunk.getBlockStorageArray();
        ExtendedBlockStorage section = sections[y >> 4];
        if (section == null) {
            if (block == Blocks.air) return;
            section = sections[y >> 4] = new ExtendedBlockStorage(y & ~15, !this.world.provider.hasNoSky);
        }
        Block old = section.getBlockByExtId(x & 15, y & 15, z & 15);
        if (old.hasTileEntity(section.getExtBlockMetadata(x & 15, y & 15, z & 15)))
            this.chunk.removeTileEntity(x & 15, y, z & 15);
        section.func_150818_a(x & 15, y & 15, z & 15, block);
        section.setExtBlockMetadata(x & 15, y & 15, z & 15, meta);
        if (!block.hasTileEntity(meta)) return;
        TileEntity te = block.createTileEntity(this.world, meta);
        if (te == null) return;
        te.xCoord = x;
        te.yCoord = y;
        te.zCoord = z;
        this.chunk.addTileEntity(te);
    }

    @Override
    TileEntity tile(int x, int y, int z) {
        return this.chunk.getTileEntityUnsafe(x & 15, y, z & 15);
    }

    @Override
    public int surface(int x, int z) {
        return this.surface[(z & 15) << 4 | x & 15];
    }

    @Override
    public void entity(double x, double y, double z, Rotation rotation, Mirror mirror, Map<String, Object> nbt) {
        Entity entity = this.writer.entity(this.world, x, y, z, 90.0F * rotation.ordinal(), nbt);
        if (entity != null) this.world.spawnEntityInWorld(entity);
    }

    @Override
    public void feature(String feature, int x, int y, int z, Random random) {}

    /**
     * Raises or lowers the ground of a column so that it is at most so many blocks away from a height, with the blocks
     * it already has.
     */
    void slope(int x, int z, int height, int tolerance) {
        int ground = this.surface(x, z);
        while (ground > 1 && !this.block(x, ground - 1, z)
            .getMaterial()
            .blocksMovement()) ground--;
        if (ground < 2) return;
        Block top = this.block(x, ground - 1, z);
        int topMeta = this.meta(x, ground - 1, z);
        Block below = this.block(x, ground - 2, z);
        int belowMeta = this.meta(x, ground - 2, z);
        if (ground > height + tolerance) {
            for (int y = height + tolerance; y < this.surface(x, z); y++) this.put(x, y, z, Blocks.air, 0);
            if (height + tolerance > 0) this.put(x, height + tolerance - 1, z, top, topMeta);
        } else if (ground < height - tolerance) {
            for (int y = ground - 1; y < height - tolerance - 1; y++) this.put(x, y, z, below, belowMeta);
            this.put(x, height - tolerance - 1, z, top, topMeta);
        }
    }

    /** Light and heights of the chunk as it is now. */
    void finish() {
        this.chunk.generateSkylightMap(); // only the heights where there is no sky
        this.chunk.resetRelightChecks();
        this.chunk.setChunkModified();
    }
}
