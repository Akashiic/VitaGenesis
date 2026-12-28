package com.akashiic.vitagenesis.structure;

import java.util.Map;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLog;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.ForgeDirection;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.CaveBlocks;

/** The 3 x 3 chunks around the one that is decorated on the ground of 26.4, at all heights. */
final class DecorationLevel extends WorldLevel {

    private final IDeepRegion region;
    private final Structures.Flow flow;
    private boolean waterlogging = true;
    /** Chests that were written: the game draws the seed of their loot from the random of the structure. */
    int containers;

    DecorationLevel(BlockWriter writer, IDeepRegion region, Structures.Flow flow) {
        this(
            writer,
            region,
            flow,
            region.centerChunkX() - 1,
            region.centerChunkZ() - 1,
            region.centerChunkX() + 1,
            region.centerChunkZ() + 1);
    }

    private DecorationLevel(BlockWriter writer, IDeepRegion region, Structures.Flow flow, int minChunkX, int minChunkZ,
        int maxChunkX, int maxChunkZ) {
        super(
            writer,
            new Box(
                minChunkX << 4,
                region.minY() + 1,
                minChunkZ << 4,
                (maxChunkX << 4) + 15,
                255,
                (maxChunkZ << 4) + 15),
            region.seed());
        this.region = region;
        this.flow = flow;
    }

    /** Only one of the chunks. */
    DecorationLevel only(int chunkX, int chunkZ) {
        return new DecorationLevel(this.writer, this.region, this.flow, chunkX, chunkZ, chunkX, chunkZ);
    }

    /** For the structures that are drawn: only those in files keep the water in whose place their blocks come. */
    DecorationLevel dry() {
        this.waterlogging = false;
        return this;
    }

    @Override
    boolean waterlogging() {
        return this.waterlogging;
    }

    World world() {
        return this.region.world();
    }

    @Override
    Chunk chunk(int x, int z) {
        return this.region.chunkAt(x, z);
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
        if (block == CaveBlocks.magma || block.getMaterial()
            .isLiquid()) this.flow.at(x, y, z);
        if (block.hasTileEntity(meta)) this.containers++;
    }

    @Override
    TileEntity tile(int x, int y, int z) {
        return this.region.getTileEntity(x, y, z);
    }

    boolean air(int x, int y, int z) {
        return this.contains(x, y, z) && this.block(x, y, z)
            .getMaterial() == Material.air;
    }

    /** Whether the block fills the side that looks somewhere. */
    boolean isFull(int x, int y, int z, Dir side) {
        return this.contains(x, y, z) && this.block(x, y, z)
            .isSideSolid(this.region.world(), x, y, z, ForgeDirection.getOrientation(side.ordinal()));
    }

    /** The first height above the ground and the water as they are now; what grows is not ground. */
    @Override
    public int surface(int x, int z) {
        return this.top(x, z, true);
    }

    /** The first height above the ground alone. */
    int floor(int x, int z) {
        return this.top(x, z, false);
    }

    private int top(int x, int z, boolean fluids) {
        int y = this.chunk(x, z)
            .getTopFilledSegment() + 15;
        while (y > this.area.minY) {
            Block block = this.block(x, y, z);
            Material material = block.getMaterial();
            if (fluids && material.isLiquid() || material.blocksMovement() && material != Material.leaves
                && material != Material.cactus
                && material != Material.gourd
                && !(block instanceof BlockLog)) break;
            y--;
        }
        return y + 1;
    }

    @Override
    public void entity(double x, double y, double z, Rotation rotation, Mirror mirror, Map<String, Object> nbt) {
        Entity entity = this.writer.entity(this.world(), x, y, z, 0.0F, nbt);
        if (entity != null) this.world()
            .spawnEntityInWorld(entity);
    }

    @Override
    public void itemFrame(int x, int y, int z, Dir facing, String item) {}

    @Override
    public void feature(String feature, int x, int y, int z, Random random) {}
}
