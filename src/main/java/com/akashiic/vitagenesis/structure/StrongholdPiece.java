package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraftforge.common.ChestGenHooks;

/** A part of a stronghold ({@code StrongholdPieces}), made of one of 1.7.10. No fluid keeps it from being built. */
final class StrongholdPiece extends LegacyPiece {

    private static final ModernState BRICKS = state("stone_bricks");
    private static final ModernState CRACKED = state("cracked_stone_bricks");
    private static final ModernState MOSSY = state("mossy_stone_bricks");
    private static final ModernState INFESTED = state("infested_stone_bricks");
    private static final ModernState SLAB = state("smooth_stone_slab");
    private static final ModernState BRICK_SLAB = state("stone_brick_slab");
    private static final ModernState PLANKS = state("oak_planks");
    private static final ModernState SHELF = state("bookshelf");
    private static final ModernState FENCE = state("oak_fence");
    private static final ModernState BARS = state("iron_bars");
    private static final ModernState COBBLESTONE = state("cobblestone");
    private static final ModernState LAVA = state("lava");
    private static final Map<String, Object> SILVERFISH = Collections.singletonMap(
        "SpawnData",
        Collections.singletonMap("entity", Collections.singletonMap("id", "minecraft:silverfish")));

    /** The name that 1.7.10 saves for the kind of the piece. */
    private final String kind;
    private final NBTTagCompound data;
    private final String door;
    /** Whether its chest or its spawner is there. */
    private boolean done;

    private StrongholdPiece(StructureComponent old, NBTTagCompound data) {
        super(old, data);
        this.data = data;
        this.kind = data.getString("id");
        this.door = data.getString("EntryDoor");
        this.done = data.getBoolean("Chest") || data.getBoolean("Mob");
    }

    static List<StrongholdPiece> of(List<?> pieces) {
        List<StrongholdPiece> all = new ArrayList<>();
        for (Object o : pieces) {
            StructureComponent piece = (StructureComponent) o;
            all.add(new StrongholdPiece(piece, piece.func_143010_b()));
        }
        return all;
    }

    /**
     * Builds what is in the chunk of a level.
     *
     * @return whether the piece remembers something new
     */
    boolean build(DecorationLevel level, Random random) {
        this.level = level;
        boolean before = this.done;
        try {
            this.draw(random);
            if (this.done != before) this.remember(this.kind.equals("SHPR") ? "Mob" : "Chest");
            return this.done != before;
        } finally {
            this.level = null;
        }
    }

    private void draw(Random random) {
        switch (this.kind) {
            case "SHCC":
                this.chestCorridor(random);
                break;
            case "SHFC":
                this.filler();
                break;
            case "SH5C":
                this.fiveWays(random);
                break;
            case "SHLT":
                this.turn(true, random);
                break;
            case "SHRT":
                this.turn(false, random);
                break;
            case "SHLi":
                this.library(this.data.getBoolean("Tall"), random);
                break;
            case "SHPR":
                this.portal(random);
                break;
            case "SHPH":
                this.prison(random);
                break;
            case "SHRC":
                this.crossing(random);
                break;
            case "SHSD":
            case "SHStart":
                this.spiral(random);
                break;
            case "SHS":
                this.straight(random);
                break;
            case "SHSSD":
                this.stairs(random);
                break;
            default:
                throw new IllegalStateException("Piece of a stronghold: " + this.kind);
        }
    }

    // drawing

    /**
     * Walls of all the kinds of bricks, with air inside.
     *
     * @param keepsAir whether what is open already stays open
     */
    private void walls(boolean keepsAir, Random random, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            if (keepsAir && this.isAir(x, y, z)) continue;
            boolean edge = y == y0 || y == y1 || x == x0 || x == x1 || z == z0 || z == z1;
            this.set(edge ? bricks(random) : AIR, x, y, z);
        }
    }

    private static ModernState bricks(Random random) {
        float selection = random.nextFloat();
        return selection < 0.2F ? CRACKED : selection < 0.5F ? MOSSY : selection < 0.55F ? INFESTED : BRICKS;
    }

    /** The door it is entered by, whose lowest corner is given. */
    private void door(int x, int y, int z) {
        this.door(this.door, x, y, z);
    }

    private void opening(int x, int y, int z) {
        this.fill(AIR, x, y, z, x + 2, y + 2, z);
    }

    private void door(String door, int x, int y, int z) {
        switch (door) {
            case "WOOD_DOOR":
                this.frame(BRICKS, x, y, z);
                this.door("oak_door", Dir.NORTH, x + 1, y, z);
                break;
            case "IRON_DOOR":
                this.frame(BRICKS, x, y, z);
                this.door("iron_door", Dir.NORTH, x + 1, y, z);
                this.set(this.facing("stone_button", Dir.NORTH), x + 2, y + 1, z + 1);
                this.set(this.facing("stone_button", Dir.SOUTH), x + 2, y + 1, z - 1);
                break;
            case "GRATES":
                this.fill(AIR, x + 1, y, z, x + 1, y + 1, z);
                this.frame(BARS, x, y, z);
                break;
            default:
                this.opening(x, y, z);
                break;
        }
    }

    private void frame(ModernState state, int x, int y, int z) {
        this.fill(state, x, y, z, x, y + 1, z);
        this.fill(state, x, y + 2, z, x + 2, y + 2, z);
        this.fill(state, x + 2, y, z, x + 2, y + 1, z);
    }

    private void door(String block, Dir facing, int x, int y, int z) {
        String look = "[facing=" + this.turned(facing).id + ",hinge=" + (this.isMirrored() ? "right" : "left");
        this.set(state(block + look + ",half=lower]"), x, y, z);
        this.set(state(block + look + ",half=upper]"), x, y + 1, z);
    }

    private void torch(Dir facing, int x, int y, int z) {
        this.set(this.facing("wall_torch", facing), x, y, z);
    }

    /** @return whether the chest is in the chunk that is being built */
    private boolean chest(String loot, Random random, int x, int y, int z) {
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

    // the pieces

    private void chestCorridor(Random random) {
        this.walls(true, random, 0, 0, 0, 4, 4, 6);
        this.door(1, 1, 0);
        this.opening(1, 1, 6);
        this.fill(BRICKS, 3, 1, 2, 3, 1, 4);
        this.set(BRICK_SLAB, 3, 1, 1);
        this.set(BRICK_SLAB, 3, 1, 5);
        this.set(BRICK_SLAB, 3, 2, 2);
        this.set(BRICK_SLAB, 3, 2, 4);
        this.fill(BRICK_SLAB, 2, 1, 2, 2, 1, 4);
        if (!this.done) this.done = this.chest(ChestGenHooks.STRONGHOLD_CORRIDOR, random, 3, 2, 3);
    }

    private void filler() {
        int last = this.data.getInteger("Steps") - 1;
        this.fill(BRICKS, 0, 0, 0, 4, 0, last);
        this.fill(BRICKS, 0, 1, 0, 0, 3, last);
        this.fill(AIR, 1, 1, 0, 3, 3, last);
        this.fill(BRICKS, 4, 1, 0, 4, 3, last);
        this.fill(BRICKS, 0, 4, 0, 4, 4, last);
    }

    private void fiveWays(Random random) {
        this.walls(true, random, 0, 0, 0, 9, 8, 10);
        this.door(4, 3, 0);
        if (this.data.getBoolean("leftLow")) this.fill(AIR, 0, 3, 1, 0, 5, 3);
        if (this.data.getBoolean("rightLow")) this.fill(AIR, 9, 3, 1, 9, 5, 3);
        if (this.data.getBoolean("leftHigh")) this.fill(AIR, 0, 5, 7, 0, 7, 9);
        if (this.data.getBoolean("rightHigh")) this.fill(AIR, 9, 5, 7, 9, 7, 9);
        this.fill(AIR, 5, 1, 10, 7, 3, 10);
        this.walls(false, random, 1, 2, 1, 8, 2, 6);
        this.walls(false, random, 4, 1, 5, 4, 4, 9);
        this.walls(false, random, 8, 1, 5, 8, 4, 9);
        this.walls(false, random, 1, 4, 7, 3, 4, 9);
        this.walls(false, random, 1, 3, 5, 3, 3, 6);
        this.fill(SLAB, 1, 3, 4, 3, 3, 4);
        this.fill(SLAB, 1, 4, 6, 3, 4, 6);
        this.walls(false, random, 5, 1, 7, 7, 1, 8);
        this.fill(SLAB, 5, 1, 9, 7, 1, 9);
        this.fill(SLAB, 5, 2, 7, 7, 2, 7);
        this.fill(SLAB, 4, 5, 7, 4, 5, 9);
        this.fill(SLAB, 8, 5, 7, 8, 5, 9);
        this.fill(state("smooth_stone_slab[type=double]"), 5, 5, 7, 7, 5, 9);
        this.torch(Dir.SOUTH, 6, 5, 6);
    }

    private void turn(boolean left, Random random) {
        this.walls(true, random, 0, 0, 0, 4, 4, 4);
        this.door(1, 1, 0);
        int x = left == (this.direction == Dir.NORTH || this.direction == Dir.EAST) ? 0 : 4;
        this.fill(AIR, x, 1, 1, x, 3, 3);
    }

    private void library(boolean tall, Random random) {
        this.walls(true, random, 0, 0, 0, 13, tall ? 10 : 5, 14);
        this.door(4, 1, 0);
        ModernState web = state("cobweb");
        for (int y = 1; y <= 4; y++) for (int x = 2; x <= 11; x++)
            for (int z = 1; z <= 13; z++) if (random.nextFloat() <= 0.07F) this.set(web, x, y, z);
        for (int z = 1; z <= 13; z++) {
            boolean post = (z - 1) % 4 == 0;
            for (int x = 1; x <= 12; x += 11) {
                this.fill(post ? PLANKS : SHELF, x, 1, z, x, 4, z);
                if (tall) this.fill(post ? PLANKS : SHELF, x, 6, z, x, 9, z);
            }
            if (!post) continue;
            this.torch(Dir.EAST, 2, 3, z);
            this.torch(Dir.WEST, 11, 3, z);
        }
        for (int z = 3; z < 12; z += 2) for (int x = 3; x <= 9; x += 3) this.fill(SHELF, x, 1, z, x + 1, 3, z);
        if (tall) this.gallery();
        this.chest(ChestGenHooks.STRONGHOLD_LIBRARY, random, 3, 3, 5);
        if (!tall) return;
        this.set(AIR, 12, 9, 1);
        this.chest(ChestGenHooks.STRONGHOLD_LIBRARY, random, 12, 8, 1);
    }

    /** The upper floor of a library, and its lamp. */
    private void gallery() {
        this.fill(PLANKS, 1, 5, 1, 3, 5, 13);
        this.fill(PLANKS, 10, 5, 1, 12, 5, 13);
        this.fill(PLANKS, 4, 5, 1, 9, 5, 2);
        this.fill(PLANKS, 4, 5, 12, 9, 5, 13);
        this.fill(PLANKS, 8, 5, 11, 9, 5, 11);
        this.set(PLANKS, 9, 5, 10);
        this.fill(FENCE, 3, 6, 2, 3, 6, 12);
        this.fill(FENCE, 10, 6, 2, 10, 6, 10);
        this.fill(FENCE, 4, 6, 2, 9, 6, 2);
        this.fill(FENCE, 4, 6, 12, 8, 6, 12);
        this.fill(FENCE, 8, 6, 11, 9, 6, 11);
        this.set(FENCE, 9, 6, 10);
        this.fill(this.facing("ladder", Dir.SOUTH), 10, 1, 13, 10, 7, 13);
        this.fill(FENCE, 6, 8, 7, 7, 9, 7);
        this.fill(FENCE, 5, 7, 7, 8, 7, 7);
        this.fill(FENCE, 6, 7, 6, 7, 7, 6);
        this.fill(FENCE, 6, 7, 8, 7, 7, 8);
        ModernState torch = state("torch");
        for (int x = 5; x <= 8; x += 3) this.set(torch, x, 8, 7);
        for (int z = 6; z <= 8; z += 2) this.fill(torch, 6, 8, z, 7, 8, z);
    }

    private void portal(Random random) {
        this.walls(false, random, 0, 0, 0, 10, 7, 15);
        this.door("GRATES", 4, 1, 0);
        this.walls(false, random, 1, 6, 1, 1, 6, 14);
        this.walls(false, random, 9, 6, 1, 9, 6, 14);
        this.walls(false, random, 2, 6, 1, 8, 6, 2);
        this.walls(false, random, 2, 6, 14, 8, 6, 14);
        this.walls(false, random, 1, 1, 1, 2, 1, 4);
        this.walls(false, random, 8, 1, 1, 9, 1, 4);
        this.fill(LAVA, 1, 1, 1, 1, 1, 3);
        this.fill(LAVA, 9, 1, 1, 9, 1, 3);
        this.walls(false, random, 3, 1, 8, 7, 1, 12);
        this.fill(LAVA, 4, 1, 9, 6, 1, 11);
        for (int z = 3; z < 14; z += 2) for (int x = 0; x <= 10; x += 10) this.fill(BARS, x, 3, z, x, 4, z);
        for (int x = 2; x < 9; x += 2) this.fill(BARS, x, 3, 15, x, 4, 15);
        this.walls(false, random, 4, 1, 5, 6, 1, 7);
        this.walls(false, random, 4, 2, 6, 6, 2, 7);
        this.walls(false, random, 4, 3, 7, 6, 3, 7);
        ModernState stairs = this.facing("stone_brick_stairs", Dir.NORTH);
        for (int i = 0; i < 3; i++) this.fill(stairs, 4, 1 + i, 4 + i, 6, 1 + i, 4 + i);
        boolean open = true;
        for (Dir side : new Dir[] { Dir.NORTH, Dir.SOUTH, Dir.EAST, Dir.WEST }) for (int i = 0; i < 3; i++) {
            boolean eye = random.nextFloat() > 0.9F;
            open &= eye;
            int x = side.dx == 0 ? 4 + i : 5 - 2 * side.dx;
            int z = side.dz == 0 ? 9 + i : 10 + 2 * side.dz;
            this.set(state("end_portal_frame[facing=" + this.turned(side).id + ",eye=" + eye + "]"), x, 3, z);
        }
        if (open) this.fill(state("end_portal"), 4, 3, 9, 6, 3, 11);
        if (this.done || !this.isHere(5, 3, 6)) return;
        this.done = true;
        this.level.set(this.x(5, 6), this.y(3), this.z(5, 6), state("spawner"), SILVERFISH);
    }

    private void prison(Random random) {
        this.walls(true, random, 0, 0, 0, 8, 4, 10);
        this.door(1, 1, 0);
        this.fill(AIR, 1, 1, 10, 3, 3, 10);
        for (int z : new int[] { 1, 3, 7, 9 }) this.walls(false, random, 4, 1, z, 4, 3, z);
        this.fill(BARS, 4, 1, 4, 4, 3, 6);
        this.fill(BARS, 5, 1, 5, 7, 3, 5);
        for (int z = 2; z <= 8; z += 6) {
            this.set(BARS, 4, 3, z);
            this.door("iron_door", Dir.WEST, 4, 1, z);
        }
    }

    private void crossing(Random random) {
        this.walls(true, random, 0, 0, 0, 10, 6, 10);
        this.door(4, 1, 0);
        this.fill(AIR, 4, 1, 10, 6, 3, 10);
        this.fill(AIR, 0, 1, 4, 0, 3, 6);
        this.fill(AIR, 10, 1, 4, 10, 3, 6);
        switch (this.data.getInteger("Type")) {
            case 0:
                this.fill(BRICKS, 5, 1, 5, 5, 3, 5);
                this.torch(Dir.WEST, 4, 3, 5);
                this.torch(Dir.EAST, 6, 3, 5);
                this.torch(Dir.SOUTH, 5, 3, 4);
                this.torch(Dir.NORTH, 5, 3, 6);
                this.fill(SLAB, 4, 1, 4, 6, 1, 4);
                this.fill(SLAB, 4, 1, 6, 6, 1, 6);
                this.set(SLAB, 4, 1, 5);
                this.set(SLAB, 6, 1, 5);
                break;
            case 1:
                for (int i = 3; i <= 7; i += 4) {
                    this.fill(BRICKS, i, 1, 3, i, 1, 7);
                    this.fill(BRICKS, 3, 1, i, 7, 1, i);
                }
                this.fill(BRICKS, 5, 1, 5, 5, 3, 5);
                this.set(state("water"), 5, 4, 5);
                break;
            case 2:
                this.store(random);
                break;
            default:
                break;
        }
    }

    /** The upper floor of a crossing, with its chest. */
    private void store(Random random) {
        for (int i = 1; i <= 9; i += 8) {
            this.fill(COBBLESTONE, i, 3, 1, i, 3, 9);
            this.fill(COBBLESTONE, 1, 3, i, 9, 3, i);
        }
        for (int y = 1; y <= 3; y += 2) for (int i = 4; i <= 6; i += 2) {
            this.set(COBBLESTONE, 5, y, i);
            this.set(COBBLESTONE, i, y, 5);
        }
        for (int x = 4; x <= 6; x += 2) for (int z = 4; z <= 6; z += 2) this.fill(COBBLESTONE, x, 1, z, x, 3, z);
        this.torch(Dir.NORTH, 5, 3, 5);
        this.fill(PLANKS, 2, 3, 2, 3, 3, 8);
        this.fill(PLANKS, 7, 3, 2, 8, 3, 8);
        this.fill(PLANKS, 4, 3, 2, 6, 3, 3);
        this.fill(PLANKS, 4, 3, 7, 6, 3, 8);
        this.fill(this.facing("ladder", Dir.WEST), 9, 1, 3, 9, 3, 3);
        this.chest(ChestGenHooks.STRONGHOLD_CROSSING, random, 3, 4, 8);
    }

    private void spiral(Random random) {
        this.walls(true, random, 0, 0, 0, 4, 10, 4);
        this.door(1, 7, 0);
        this.opening(1, 1, 4);
        int[][] bricks = { { 2, 6, 1 }, { 1, 5, 1 }, { 1, 5, 2 }, { 1, 4, 3 }, { 2, 4, 3 }, { 3, 3, 3 }, { 3, 3, 2 },
            { 3, 2, 1 }, { 2, 2, 1 }, { 1, 1, 1 }, { 1, 1, 2 } };
        for (int[] at : bricks) this.set(BRICKS, at[0], at[1], at[2]);
        int[][] slabs = { { 1, 6, 1 }, { 1, 5, 3 }, { 3, 4, 3 }, { 3, 3, 1 }, { 1, 2, 1 }, { 1, 1, 3 } };
        for (int[] at : slabs) this.set(SLAB, at[0], at[1], at[2]);
    }

    private void straight(Random random) {
        this.walls(true, random, 0, 0, 0, 4, 4, 6);
        this.door(1, 1, 0);
        this.opening(1, 1, 6);
        for (int z = 1; z <= 5; z += 4) {
            if (random.nextFloat() < 0.1F) this.torch(Dir.EAST, 1, 2, z);
            if (random.nextFloat() < 0.1F) this.torch(Dir.WEST, 3, 2, z);
        }
        if (this.data.getBoolean("Left")) this.fill(AIR, 0, 1, 2, 0, 3, 4);
        if (this.data.getBoolean("Right")) this.fill(AIR, 4, 1, 2, 4, 3, 4);
    }

    private void stairs(Random random) {
        this.walls(true, random, 0, 0, 0, 4, 10, 7);
        this.door(1, 7, 0);
        this.opening(1, 1, 7);
        ModernState stairs = this.facing("cobblestone_stairs", Dir.SOUTH);
        for (int i = 0; i < 6; i++) {
            this.fill(stairs, 1, 6 - i, 1 + i, 3, 6 - i, 1 + i);
            if (i < 5) this.fill(BRICKS, 1, 5 - i, 1 + i, 3, 5 - i, 1 + i);
        }
    }
}
