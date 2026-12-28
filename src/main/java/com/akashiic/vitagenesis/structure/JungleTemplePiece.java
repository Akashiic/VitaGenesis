package com.akashiic.vitagenesis.structure;

import java.util.Random;

import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraftforge.common.ChestGenHooks;

/** A jungle temple ({@code JungleTemplePiece}), with its traps and its puzzle. */
final class JungleTemplePiece extends TemplePiece {

    private static final ModernState COBBLESTONE = state("cobblestone");
    private static final ModernState MOSSY_COBBLESTONE = state("mossy_cobblestone");
    private static final ModernState CHISELED_STONE_BRICKS = state("chiseled_stone_bricks");
    private static final ModernState WIRE = state("redstone_wire");
    private static final ModernState TRIPWIRE = state("tripwire[attached=true]");
    private static final float COBBLESTONE_SHARE = 0.4F;

    JungleTemplePiece(StructureComponent old, NBTTagCompound data) {
        super(old, data);
    }

    @Override
    void draw(Random random) {
        this.stones(random, 0, -4, 0, 11, 0, 14);
        this.stones(random, 2, 1, 2, 9, 2, 2);
        this.stones(random, 2, 1, 12, 9, 2, 12);
        this.stones(random, 2, 1, 3, 2, 2, 11);
        this.stones(random, 9, 1, 3, 9, 2, 11);
        this.stones(random, 1, 3, 1, 10, 6, 1);
        this.stones(random, 1, 3, 13, 10, 6, 13);
        this.stones(random, 1, 3, 2, 1, 6, 12);
        this.stones(random, 10, 3, 2, 10, 6, 12);
        this.stones(random, 2, 3, 2, 9, 3, 12);
        this.stones(random, 2, 6, 2, 9, 6, 12);
        this.stones(random, 3, 7, 3, 8, 7, 11);
        this.stones(random, 4, 8, 4, 7, 8, 10);
        this.fill(AIR, 3, 1, 3, 8, 2, 11);
        this.fill(AIR, 4, 3, 6, 7, 3, 9);
        this.fill(AIR, 2, 4, 2, 9, 5, 12);
        this.fill(AIR, 4, 6, 5, 7, 6, 9);
        this.fill(AIR, 5, 7, 6, 6, 7, 8);
        this.fill(AIR, 5, 1, 2, 6, 2, 2);
        this.fill(AIR, 5, 2, 12, 6, 2, 12);
        this.fill(AIR, 5, 5, 1, 6, 5, 1);
        this.fill(AIR, 5, 5, 13, 6, 5, 13);
        this.set(AIR, 1, 5, 5);
        this.set(AIR, 10, 5, 5);
        this.set(AIR, 1, 5, 9);
        this.set(AIR, 10, 5, 9);
        for (int z = 0; z <= 14; z += 14) {
            this.stones(random, 2, 4, z, 2, 5, z);
            this.stones(random, 4, 4, z, 4, 5, z);
            this.stones(random, 7, 4, z, 7, 5, z);
            this.stones(random, 9, 4, z, 9, 5, z);
        }
        this.stones(random, 5, 6, 0, 6, 6, 0);
        for (int x = 0; x <= 11; x += 11) {
            for (int z = 2; z <= 12; z += 2) {
                this.stones(random, x, 4, z, x, 5, z);
            }
            this.stones(random, x, 6, 5, x, 6, 5);
            this.stones(random, x, 6, 9, x, 6, 9);
        }
        this.stones(random, 2, 7, 2, 2, 9, 2);
        this.stones(random, 9, 7, 2, 9, 9, 2);
        this.stones(random, 2, 7, 12, 2, 9, 12);
        this.stones(random, 9, 7, 12, 9, 9, 12);
        this.stones(random, 4, 9, 4, 4, 9, 4);
        this.stones(random, 7, 9, 4, 7, 9, 4);
        this.stones(random, 4, 9, 10, 4, 9, 10);
        this.stones(random, 7, 9, 10, 7, 9, 10);
        this.stones(random, 5, 9, 7, 6, 9, 7);
        this.set(this.facing("cobblestone_stairs", Dir.NORTH), 5, 9, 6);
        this.set(this.facing("cobblestone_stairs", Dir.NORTH), 6, 9, 6);
        this.set(this.facing("cobblestone_stairs", Dir.SOUTH), 5, 9, 8);
        this.set(this.facing("cobblestone_stairs", Dir.SOUTH), 6, 9, 8);
        this.set(this.facing("cobblestone_stairs", Dir.NORTH), 4, 0, 0);
        this.set(this.facing("cobblestone_stairs", Dir.NORTH), 5, 0, 0);
        this.set(this.facing("cobblestone_stairs", Dir.NORTH), 6, 0, 0);
        this.set(this.facing("cobblestone_stairs", Dir.NORTH), 7, 0, 0);
        this.set(this.facing("cobblestone_stairs", Dir.NORTH), 4, 1, 8);
        this.set(this.facing("cobblestone_stairs", Dir.NORTH), 4, 2, 9);
        this.set(this.facing("cobblestone_stairs", Dir.NORTH), 4, 3, 10);
        this.set(this.facing("cobblestone_stairs", Dir.NORTH), 7, 1, 8);
        this.set(this.facing("cobblestone_stairs", Dir.NORTH), 7, 2, 9);
        this.set(this.facing("cobblestone_stairs", Dir.NORTH), 7, 3, 10);
        this.stones(random, 4, 1, 9, 4, 1, 9);
        this.stones(random, 7, 1, 9, 7, 1, 9);
        this.stones(random, 4, 1, 10, 7, 2, 10);
        this.stones(random, 5, 4, 5, 6, 4, 5);
        this.set(this.facing("cobblestone_stairs", Dir.EAST), 4, 4, 5);
        this.set(this.facing("cobblestone_stairs", Dir.WEST), 7, 4, 5);
        for (int i = 0; i < 4; i++) {
            this.set(this.facing("cobblestone_stairs", Dir.SOUTH), 5, -i, 6 + i);
            this.set(this.facing("cobblestone_stairs", Dir.SOUTH), 6, -i, 6 + i);
            this.fill(AIR, 5, -i, 7 + i, 6, -i, 9 + i);
        }
        this.fill(AIR, 1, -3, 12, 10, -1, 13);
        this.fill(AIR, 1, -3, 1, 3, -1, 13);
        this.fill(AIR, 1, -3, 1, 9, -1, 5);
        for (int z = 1; z <= 13; z += 2) {
            this.stones(random, 1, -3, z, 1, -2, z);
        }
        for (int z = 2; z <= 12; z += 2) {
            this.stones(random, 1, -1, z, 3, -1, z);
        }
        this.stones(random, 2, -2, 1, 5, -2, 1);
        this.stones(random, 7, -2, 1, 9, -2, 1);
        this.stones(random, 6, -3, 1, 6, -3, 1);
        this.stones(random, 6, -1, 1, 6, -1, 1);
        this.hook(Dir.EAST, 1, -3, 8);
        this.hook(Dir.WEST, 4, -3, 8);
        this.set(TRIPWIRE, 2, -3, 8);
        this.set(TRIPWIRE, 3, -3, 8);
        this.set(WIRE, 5, -3, 7);
        this.set(WIRE, 5, -3, 6);
        this.set(WIRE, 5, -3, 5);
        this.set(WIRE, 5, -3, 4);
        this.set(WIRE, 5, -3, 3);
        this.set(WIRE, 5, -3, 2);
        this.set(WIRE, 5, -3, 1);
        this.set(WIRE, 4, -3, 1);
        this.set(MOSSY_COBBLESTONE, 3, -3, 1);
        if (!this.has("placedTrap1")) this.once("placedTrap1", this.dispenser(random, Dir.NORTH, 3, -2, 1));
        this.vine(Dir.SOUTH, 3, -2, 2);
        this.hook(Dir.NORTH, 7, -3, 1);
        this.hook(Dir.SOUTH, 7, -3, 5);
        this.set(TRIPWIRE, 7, -3, 2);
        this.set(TRIPWIRE, 7, -3, 3);
        this.set(TRIPWIRE, 7, -3, 4);
        this.set(WIRE, 8, -3, 6);
        this.set(WIRE, 9, -3, 6);
        this.set(WIRE, 9, -3, 5);
        this.set(MOSSY_COBBLESTONE, 9, -3, 4);
        this.set(WIRE, 9, -2, 4);
        if (!this.has("placedTrap2")) this.once("placedTrap2", this.dispenser(random, Dir.WEST, 9, -2, 3));
        this.vine(Dir.EAST, 8, -1, 3);
        this.vine(Dir.EAST, 8, -2, 3);
        if (!this.has("placedMainChest"))
            this.once("placedMainChest", this.chest(ChestGenHooks.PYRAMID_JUNGLE_CHEST, random, 8, -3, 3));
        this.set(MOSSY_COBBLESTONE, 9, -3, 2);
        this.set(MOSSY_COBBLESTONE, 8, -3, 1);
        this.set(MOSSY_COBBLESTONE, 4, -3, 5);
        this.set(MOSSY_COBBLESTONE, 5, -2, 5);
        this.set(MOSSY_COBBLESTONE, 5, -1, 5);
        this.set(MOSSY_COBBLESTONE, 6, -3, 5);
        this.set(MOSSY_COBBLESTONE, 7, -2, 5);
        this.set(MOSSY_COBBLESTONE, 7, -1, 5);
        this.set(MOSSY_COBBLESTONE, 8, -3, 5);
        this.stones(random, 9, -1, 1, 9, -1, 5);
        this.fill(AIR, 8, -3, 8, 10, -1, 10);
        this.set(CHISELED_STONE_BRICKS, 8, -2, 11);
        this.set(CHISELED_STONE_BRICKS, 9, -2, 11);
        this.set(CHISELED_STONE_BRICKS, 10, -2, 11);
        this.set(this.facing("lever", Dir.NORTH), 8, -2, 12);
        this.set(this.facing("lever", Dir.NORTH), 9, -2, 12);
        this.set(this.facing("lever", Dir.NORTH), 10, -2, 12);
        this.stones(random, 8, -3, 8, 8, -3, 10);
        this.stones(random, 10, -3, 8, 10, -3, 10);
        this.set(MOSSY_COBBLESTONE, 10, -2, 9);
        this.set(WIRE, 8, -2, 9);
        this.set(WIRE, 8, -2, 10);
        this.set(WIRE, 10, -1, 9);
        this.set(this.facing("sticky_piston", Dir.UP), 9, -2, 8);
        this.set(this.facing("sticky_piston", Dir.WEST), 10, -2, 8);
        this.set(this.facing("sticky_piston", Dir.WEST), 10, -1, 8);
        this.set(this.facing("repeater", Dir.NORTH), 10, -2, 10);
        if (!this.has("placedHiddenChest"))
            this.once("placedHiddenChest", this.chest(ChestGenHooks.PYRAMID_JUNGLE_CHEST, random, 9, -3, 10));
    }

    private void stones(Random random, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++)
            this.set(random.nextFloat() < COBBLESTONE_SHARE ? COBBLESTONE : MOSSY_COBBLESTONE, x, y, z);
    }

    private void hook(Dir facing, int x, int y, int z) {
        this.set(state("tripwire_hook[facing=" + this.turned(facing).id + ",attached=true]"), x, y, z);
    }

    /** @param wall the side it hangs on */
    private void vine(Dir wall, int x, int y, int z) {
        this.set(state("vine[" + this.turned(wall).id + "=true]"), x, y, z);
    }

    /** @return whether it is in the chunk that is being built */
    private boolean dispenser(Random random, Dir facing, int x, int y, int z) {
        if (!this.isHere(x, y, z)) return false;
        int wx = this.x(x, z);
        int wy = this.y(y);
        int wz = this.z(x, z);
        if (this.level.block(wx, wy, wz) == Blocks.dispenser) return true;
        this.set(this.facing("dispenser", facing), x, y, z);
        TileEntity tile = this.level.tile(wx, wy, wz);
        if (tile instanceof IInventory) loot((IInventory) tile, ChestGenHooks.PYRAMID_JUNGLE_DISPENSER, random);
        return true;
    }
}
