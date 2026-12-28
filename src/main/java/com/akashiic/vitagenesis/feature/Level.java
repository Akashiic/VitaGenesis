package com.akashiic.vitagenesis.feature;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.HeldWater;
import com.akashiic.vitagenesis.overworld.terrain.OverworldChunk;

/**
 * What a cave feature sees: the 3x3 region of Below Core's decoration stage. Positions outside the region read as
 * bedrock (solid, never replaced), so a feature behaves at the region edge as it would against unbreakable rock.
 * Writes stop at the ceiling of the caves, so features never cut the seal below Y 0. Over the ground of 26.4 there is
 * no
 * seal: the ceiling is the top of the world.
 */
final class Level {

    private static final int HEIGHT = 256;

    final IDeepRegion region;
    final WorldServer world;
    final int minY;
    final int ceiling;
    /** The highest block that can be read; those above 255 are air. */
    final int top;
    /** Set where the features have to be those of 26.4 draw for draw: over its ground. Null elsewhere. */
    final Ground ground;

    Level(IDeepRegion region, int ceiling) {
        this(region, ceiling, HEIGHT - 1, null);
    }

    /** The whole height of a chunk with the ground of 26.4. */
    Level(IDeepRegion region, Ground ground) {
        this(region, HEIGHT - 1, OverworldChunk.TOP - 1, ground);
    }

    private Level(IDeepRegion region, int ceiling, int top, Ground ground) {
        this.region = region;
        this.world = region.world();
        this.minY = region.minY();
        this.ceiling = ceiling;
        this.top = top;
        this.ground = ground;
    }

    boolean exact() {
        return this.ground != null;
    }

    Block block(int x, int y, int z) {
        if (y >= HEIGHT && y <= this.top) return Blocks.air;
        Block b = this.region.getBlock(x, y, z);
        return b == null ? Blocks.bedrock : b;
    }

    int meta(int x, int y, int z) {
        return this.region.getMeta(x, y, z);
    }

    boolean inside(int x, int y, int z) {
        return this.region.getBlock(x, y, z) != null;
    }

    boolean air(int x, int y, int z) {
        return this.block(x, y, z)
            .getMaterial() == Material.air;
    }

    boolean water(int x, int y, int z) {
        return this.block(x, y, z)
            .getMaterial() == Material.water;
    }

    /** A block of water that a block could keep when it takes its place. */
    private boolean source(int x, int y, int z) {
        return this.water(x, y, z) && this.meta(x, y, z) == 0;
    }

    /** Whether there is room for a block that can hold water: air, or a source if it really can. */
    boolean open(int x, int y, int z, Block block) {
        return this.air(x, y, z) || this.source(x, y, z) && HeldWater.canHold(block);
    }

    boolean lava(int x, int y, int z) {
        return this.block(x, y, z)
            .getMaterial() == Material.lava;
    }

    boolean airOrWater(int x, int y, int z) {
        Material m = this.block(x, y, z)
            .getMaterial();
        return m == Material.air || m == Material.water;
    }

    boolean airOrFluid(int x, int y, int z) {
        Material m = this.block(x, y, z)
            .getMaterial();
        return m == Material.air || m.isLiquid();
    }

    /** 1.18 {@code Material.isSolid}. */
    boolean solid(int x, int y, int z) {
        return this.block(x, y, z)
            .getMaterial()
            .isSolid();
    }

    boolean baseStone(int x, int y, int z) {
        return CaveBlocks.isBaseStone(this.block(x, y, z), this.meta(x, y, z));
    }

    /** 1.18 {@code isFaceSturdy}: the face of the block at the position that points to {@code side}. */
    boolean sturdy(int x, int y, int z, ForgeDirection side) {
        Block b = this.region.getBlock(x, y, z);
        return b != null && b.getMaterial() != Material.air && b.isSideSolid(this.world, x, y, z, side);
    }

    boolean writable(int x, int y, int z) {
        return y <= this.ceiling && y > this.minY
            && this.inside(x, y, z)
            && (this.ground == null || this.ground.isWritable(x, y, z));
    }

    /**
     * Whether a tile entity can come or go here. The world tells its neighbours, up to two blocks away, and that would
     * load the chunk beyond the region in the middle of the decoration.
     */
    private boolean tileSafe(int x, int z) {
        return this.region.chunkAt(x - 2, z) != null && this.region.chunkAt(x + 2, z) != null
            && this.region.chunkAt(x, z - 2) != null
            && this.region.chunkAt(x, z + 2) != null;
    }

    /** Replaces the block unless it is bedrock, has a tile entity, or is out of reach. */
    boolean set(int x, int y, int z, Block block, int meta) {
        if (!this.writable(x, y, z)) return false;
        Block old = this.region.getBlock(x, y, z);
        if (old == Blocks.bedrock || old == CaveBlocks.reinforcedDeepslate
            || old == Blocks.end_portal_frame
            || old.hasTileEntity(this.region.getMeta(x, y, z))) return false;
        if (block.hasTileEntity(meta) && !this.tileSafe(x, z)) return false;
        if (HeldWater.isFull(this.region.chunkAt(x, z), x, y, z))
            HeldWater.set(this.region.chunkAt(x, z), x, y, z, false);
        return this.region.setBlock(x, y, z, block, meta);
    }

    /** As {@link #set}, but the block keeps the water that is there. Nothing changes if it cannot. */
    boolean setInWater(int x, int y, int z, Block block, int meta) {
        boolean water = this.water(x, y, z);
        if (water && !this.open(x, y, z, block) || !this.set(x, y, z, block, meta)) return false;
        if (water) HeldWater.set(this.region.chunkAt(x, z), x, y, z, true);
        return true;
    }

    /** Takes a block with a tile entity away; the water that it held stays. */
    void clear(int x, int y, int z) {
        if (!this.writable(x, y, z) || !this.tileSafe(x, z)) return;
        boolean water = HeldWater.isFull(this.region.chunkAt(x, z), x, y, z);
        if (water) HeldWater.set(this.region.chunkAt(x, z), x, y, z, false);
        this.region.setBlock(x, y, z, water ? Blocks.water : Blocks.air, 0);
    }

    TileEntity tile(int x, int y, int z) {
        return this.region.getTileEntity(x, y, z);
    }
}
