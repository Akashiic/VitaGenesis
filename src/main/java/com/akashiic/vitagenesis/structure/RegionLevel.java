package com.akashiic.vitagenesis.structure;

import java.util.Map;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.feature.SculkPatches;

/** The chunk that Below Core has decorated: structures write their part of it, below the seal under Y 0. */
final class RegionLevel extends WorldLevel {

    private static final String SCULK_PATCH = "sculk_patch_ancient_city";

    private final IDeepRegion region;
    private final boolean waterlogging;

    RegionLevel(BlockWriter writer, IDeepRegion region, int ceiling, boolean waterlogging) {
        super(
            writer,
            Box.chunk(region.centerChunkX(), region.centerChunkZ(), region.minY() + 1, ceiling),
            region.seed());
        this.region = region;
        this.waterlogging = waterlogging;
    }

    @Override
    Chunk chunk(int x, int z) {
        return this.region.chunkAt(x, z);
    }

    @Override
    boolean waterlogging() {
        return this.waterlogging;
    }

    @Override
    Block block(int x, int y, int z) {
        return this.region.getBlock(x, y, z);
    }

    @Override
    int meta(int x, int y, int z) {
        return this.region.getMeta(x, y, z);
    }

    @Override
    void put(int x, int y, int z, Block block, int meta) {
        this.region.setBlock(x, y, z, block, meta);
    }

    @Override
    TileEntity tile(int x, int y, int z) {
        return this.region.getTileEntity(x, y, z);
    }

    @Override
    public int surface(int x, int z) {
        throw new UnsupportedOperationException("no surface below 0");
    }

    /** Structures below 0 have none, and the decoration stage may not spawn any. */
    @Override
    public void entity(double x, double y, double z, Rotation rotation, Mirror mirror, Map<String, Object> nbt) {}

    @Override
    public void itemFrame(int x, int y, int z, Dir facing, String item) {}

    @Override
    public void feature(String feature, int x, int y, int z, Random random) {
        if (ModernState.plain(feature)
            .equals(SCULK_PATCH)) SculkPatches.ancientCity(this.region, this.area.maxY, random, x, y, z);
    }
}
