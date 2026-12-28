package com.akashiic.vitagenesis.structure;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockLeavesBase;
import net.minecraft.block.BlockLog;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.ForgeDirection;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.overworld.WorldBiomes;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.decor.StructureFeatures;
import com.akashiic.vitagenesis.overworld.decor.TerrainColumns;

/** The 3 x 3 chunks around the one that is decorated on the ground of 26.4, at all heights. */
final class DecorationLevel extends WorldLevel {

    private final IDeepRegion region;
    private final Structures.Flow flow;
    private boolean waterlogging = true;
    private boolean still;
    /** By chunk, the terrain as it was before its features, or null if that is not known any more. */
    private final Map<Chunk, TerrainColumns> terrain = new IdentityHashMap<>(4);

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

    /** For the pieces of a pool, whose fluids stay as in their files until something beside them changes. */
    DecorationLevel still() {
        this.still = true;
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
        if (this.still) return;
        if (block == CaveBlocks.magma || block.getMaterial()
            .isLiquid()) this.flow.at(x, y, z);
        else if (this.waterlogging && block.getMaterial() == Material.air) this.opened(x, y, z);
    }

    /** The game updates what is beside the blocks of a file, so water and lava go into the room that it brings. */
    private void opened(int x, int y, int z) {
        for (Dir dir : Dir.values()) {
            if (dir == Dir.DOWN) continue;
            int nx = x + dir.dx;
            int ny = y + dir.dy;
            int nz = z + dir.dz;
            if (this.region.getBlock(nx, ny, nz)
                .getMaterial()
                .isLiquid()) this.flow.at(nx, ny, nz);
        }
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

    /** The first height above the terrain and its water, before anything was placed on it. */
    @Override
    public int surface(int x, int z) {
        TerrainColumns columns = this.columns(x, z);
        return columns == null ? this.top(x, z, true) : columns.surface(x, z);
    }

    /** The first height above the terrain alone. */
    int floor(int x, int z) {
        TerrainColumns columns = this.columns(x, z);
        return columns == null ? this.top(x, z, false) : columns.floor(x, z);
    }

    private TerrainColumns columns(int x, int z) {
        return this.terrain.computeIfAbsent(this.chunk(x, z), TerrainColumns::of);
    }

    /** What grows is not ground. */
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
    String biome(int x, int z) {
        OverworldBiome biome = WorldBiomes.official(
            this.world()
                .getBiomeGenForCoords(x, z).biomeID);
        return biome == null ? null : biome.id;
    }

    /** Trees and plants of other mods, which may come before the structures, do not stay in the rooms. */
    @Override
    public void leave(int x, int y, int z) {
        if (!this.contains(x, y, z)) return;
        Block block = this.block(x, y, z);
        if ((block instanceof BlockLog || block instanceof BlockLeavesBase || block instanceof BlockBush)
            && StructureFeatures.isForeign(block, this.meta(x, y, z))) this.put(x, y, z, Blocks.air, 0);
    }

    @Override
    public void entity(double x, double y, double z, Rotation rotation, Mirror mirror, Map<String, Object> nbt) {
        Entity entity = this.writer.entity(this.world(), x, y, z, 90.0F * rotation.ordinal(), nbt);
        if (entity != null) this.world()
            .spawnEntityInWorld(entity);
    }

    @Override
    public void itemFrame(int x, int y, int z, Dir facing, String item) {
        Entity frame = this.writer.itemFrame(this.world(), x, y, z, facing, item);
        if (frame != null) this.world()
            .spawnEntityInWorld(frame);
    }

    @Override
    public void feature(String feature, int x, int y, int z, Random random) {
        StructureFeatures.place(this.region, ModernState.plain(feature), x, y, z, random);
    }
}
