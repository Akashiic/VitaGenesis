package com.akashiic.vitagenesis.structure;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.WeightedRandomChestContent;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraftforge.common.ChestGenHooks;

import com.akashiic.vitagenesis.CaveBlocks;

/**
 * The blocks that 26.4 gives a part of a structure ({@code StructurePiece}), whose place and shape a piece of 1.7.10
 * has: they are drawn alike in both. A chunk builds its part of all the pieces, each of which draws its random numbers
 * for all of itself.
 */
abstract class LegacyPiece {

    static final ModernState AIR = ModernState.AIR;
    private static final Map<String, ModernState> STATES = new HashMap<>();
    /** Order of the directions of 1.7.10. */
    private static final Dir[] DIRECTIONS = { Dir.SOUTH, Dir.WEST, Dir.NORTH, Dir.EAST };

    private final StructureComponent old;
    final Box box;
    /** Null for the pieces that look nowhere, which are drawn in the coordinates of the world. */
    final Dir direction;
    /** Of the chunk that is being built. */
    DecorationLevel level;

    /** @param data what the piece saves: the only way to all that it knows */
    LegacyPiece(StructureComponent old, NBTTagCompound data) {
        this.old = old;
        this.box = box(data.getIntArray("BB"));
        int direction = this.looks(data) ? data.getInteger("O") : -1;
        this.direction = direction < 0 ? null : DIRECTIONS[direction];
    }

    /** Whether the piece is turned; some of 1.7.10 have a direction that means nothing. */
    boolean looks(NBTTagCompound data) {
        return true;
    }

    static Box box(int[] b) {
        return new Box(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    /** Saves something the piece has done. */
    final void remember(String key) {
        NBTTagCompound data = this.old.func_143010_b();
        data.setBoolean(key, true);
        this.old.func_143009_a(this.level.world(), data);
    }

    // the coordinates of a piece: x to the right or the left, z forward

    final int x(int x, int z) {
        if (this.direction == null) return x;
        return this.direction == Dir.WEST ? this.box.maxX - z : this.box.minX + (this.direction == Dir.EAST ? z : x);
    }

    final int y(int y) {
        return this.direction == null ? y : this.box.minY + y;
    }

    final int z(int x, int z) {
        if (this.direction == null) return z;
        return this.direction == Dir.NORTH ? this.box.maxZ - z : this.box.minZ + (this.direction == Dir.SOUTH ? z : x);
    }

    /** Where a side of the unturned piece, which looks north, really is. */
    final Dir turned(Dir side) {
        if (this.direction == null || !side.horizontal()) return side;
        if (side.dz != 0) return side == Dir.NORTH ? this.direction : this.direction.opposite();
        Dir right = this.direction.dz != 0 ? Dir.EAST : Dir.SOUTH;
        return side == Dir.EAST ? right : right.opposite();
    }

    /** Whether the game mirrors the blocks of the piece. */
    final boolean isMirrored() {
        return this.direction == Dir.SOUTH || this.direction == Dir.WEST;
    }

    static ModernState state(String text) {
        return STATES.computeIfAbsent(text, ModernState::parse);
    }

    /** @param side where the block looks in the unturned piece */
    final ModernState facing(String block, Dir side) {
        return state(block + "[facing=" + this.turned(side).id + "]");
    }

    // drawing

    /** Whether the piece may replace what is there. */
    boolean replaces(int x, int y, int z) {
        return true;
    }

    final void set(ModernState state, int x, int y, int z) {
        int wx = this.x(x, z);
        int wy = this.y(y);
        int wz = this.z(x, z);
        if (this.level.contains(wx, wy, wz) && this.replaces(wx, wy, wz)) this.level.set(wx, wy, wz, state, null);
    }

    final void fill(ModernState state, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) this.set(state, x, y, z);
    }

    /** Whether the piece has a place in the chunk that is being built. */
    final boolean isHere(int x, int y, int z) {
        return this.level.contains(this.x(x, z), this.y(y), this.z(x, z));
    }

    /** Outside of the chunk everything is air to a piece. */
    final boolean isAir(int x, int y, int z) {
        return !this.isHere(x, y, z) || this.level.air(this.x(x, z), this.y(y), this.z(x, z));
    }

    /** Whether a post or a chain goes through a block. */
    static boolean isFree(Block block) {
        Material material = block.getMaterial();
        return material == Material.air || material.isLiquid() || block == CaveBlocks.glowLichen;
    }

    /** @return whether the chest is in the chunk that is being built */
    final boolean chest(String loot, Random random, int x, int y, int z) {
        if (!this.isHere(x, y, z)) return false;
        int wx = this.x(x, z);
        int wy = this.y(y);
        int wz = this.z(x, z);
        if (this.level.block(wx, wy, wz) == Blocks.chest) return true;
        this.level.set(wx, wy, wz, state("chest[facing=" + this.free(wx, wy, wz).id + "]"), null);
        TileEntity tile = this.level.tile(wx, wy, wz);
        if (tile instanceof IInventory) loot((IInventory) tile, loot, random);
        return true;
    }

    /** Away from the only wall beside a chest, or else to the first side without one. */
    private Dir free(int x, int y, int z) {
        Dir wall = null;
        for (Dir d : Dir.HORIZONTAL) {
            if (!this.isWall(x, y, z, d)) continue;
            if (wall != null) {
                wall = null;
                break;
            }
            wall = d;
        }
        if (wall != null) return wall.opposite();
        for (Dir d : new Dir[] { Dir.NORTH, Dir.SOUTH, Dir.WEST }) if (!this.isWall(x, y, z, d)) return d;
        return Dir.EAST;
    }

    private boolean isWall(int x, int y, int z, Dir side) {
        return this.level.block(x + side.dx, y, z + side.dz)
            .isOpaqueCube();
    }

    /**
     * Loot of {@code ChestGenHooks}, where other mods add theirs.
     *
     * @param random of the structure, from which the game draws the seed of the loot
     */
    static void loot(IInventory chest, String kind, Random random) {
        Random loot = new Random(random.nextLong());
        ChestGenHooks info = ChestGenHooks.getInfo(kind);
        WeightedRandomChestContent.generateChestContents(loot, info.getItems(loot), chest, info.getCount(loot));
    }

    final void spawn(Entity entity) {
        this.level.world()
            .spawnEntityInWorld(entity);
    }
}
