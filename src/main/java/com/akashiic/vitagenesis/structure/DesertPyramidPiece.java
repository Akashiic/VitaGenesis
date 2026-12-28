package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraftforge.common.ChestGenHooks;

import com.akashiic.vitagenesis.noise.Mth;
import com.akashiic.vitagenesis.noise.XoroshiroRandom;

/**
 * A desert pyramid ({@code DesertPyramidPiece}) and the buried room next to it, whose sand hides things for a brush.
 */
final class DesertPyramidPiece extends TemplePiece {

    /** A pyramid is up to 2 blocks in the ground. */
    static final int SUNK = 3;
    private static final int SIZE = 21;
    private static final ModernState SANDSTONE = state("sandstone");
    private static final ModernState CUT_SANDSTONE = state("cut_sandstone");
    private static final ModernState CHISELED_SANDSTONE = state("chiseled_sandstone");
    private static final ModernState SANDSTONE_SLAB = state("sandstone_slab");
    private static final ModernState ORANGE_TERRACOTTA = state("orange_terracotta");
    private static final ModernState BLUE_TERRACOTTA = state("blue_terracotta");
    private static final ModernState STONE_PRESSURE_PLATE = state("stone_pressure_plate");
    private static final ModernState TNT = state("tnt");
    private static final ModernState SAND = state("sand");
    /** In the order in which the game goes through them, with their numbers. */
    private static final Dir[] CHESTS = { Dir.NORTH, Dir.EAST, Dir.SOUTH, Dir.WEST };
    private static final int[] CHEST_NUMBERS = { 2, 3, 0, 1 };
    private static final float SANDSTONE_IN_ROOF = 0.33F;
    /** The middle of the floor of the buried room. */
    private static final int ROOM_X = 16;
    private static final int ROOM_Y = -4;
    private static final int ROOM_Z = 13;
    /** The order in which the game sorts the places before it draws from them. */
    private static final Comparator<ChunkPosition> ORDER = Comparator.<ChunkPosition>comparingInt(p -> p.chunkPosY)
        .thenComparingInt(p -> p.chunkPosZ)
        .thenComparingInt(p -> p.chunkPosX);

    DesertPyramidPiece(StructureComponent old, NBTTagCompound data) {
        super(old, data);
    }

    @Override
    void draw(Random random) {
        this.fill(SANDSTONE, 0, -4, 0, 20, 0, 20);
        for (int pos = 1; pos <= 9; pos++) {
            this.fill(SANDSTONE, pos, pos, pos, 20 - pos, pos, 20 - pos);
            this.fill(AIR, pos + 1, pos, pos + 1, 19 - pos, pos, 19 - pos);
        }
        for (int x = 0; x < 21; x++) {
            for (int z = 0; z < 21; z++) {
                this.column(SANDSTONE, x, -5, z);
            }
        }
        this.box(SANDSTONE, AIR, 0, 0, 0, 4, 9, 4);
        this.fill(SANDSTONE, 1, 10, 1, 3, 10, 3);
        this.set(this.facing("sandstone_stairs", Dir.NORTH), 2, 10, 0);
        this.set(this.facing("sandstone_stairs", Dir.SOUTH), 2, 10, 4);
        this.set(this.facing("sandstone_stairs", Dir.EAST), 0, 10, 2);
        this.set(this.facing("sandstone_stairs", Dir.WEST), 4, 10, 2);
        this.box(SANDSTONE, AIR, 16, 0, 0, 20, 9, 4);
        this.fill(SANDSTONE, 17, 10, 1, 19, 10, 3);
        this.set(this.facing("sandstone_stairs", Dir.NORTH), 18, 10, 0);
        this.set(this.facing("sandstone_stairs", Dir.SOUTH), 18, 10, 4);
        this.set(this.facing("sandstone_stairs", Dir.EAST), 16, 10, 2);
        this.set(this.facing("sandstone_stairs", Dir.WEST), 20, 10, 2);
        this.box(SANDSTONE, AIR, 8, 0, 0, 12, 4, 4);
        this.fill(AIR, 9, 1, 0, 11, 3, 4);
        this.set(CUT_SANDSTONE, 9, 1, 1);
        this.set(CUT_SANDSTONE, 9, 2, 1);
        this.set(CUT_SANDSTONE, 9, 3, 1);
        this.set(CUT_SANDSTONE, 10, 3, 1);
        this.set(CUT_SANDSTONE, 11, 3, 1);
        this.set(CUT_SANDSTONE, 11, 2, 1);
        this.set(CUT_SANDSTONE, 11, 1, 1);
        this.box(SANDSTONE, AIR, 4, 1, 1, 8, 3, 3);
        this.fill(AIR, 4, 1, 2, 8, 2, 2);
        this.box(SANDSTONE, AIR, 12, 1, 1, 16, 3, 3);
        this.fill(AIR, 12, 1, 2, 16, 2, 2);
        this.fill(SANDSTONE, 5, 4, 5, 15, 4, 15);
        this.fill(AIR, 9, 4, 9, 11, 4, 11);
        this.fill(CUT_SANDSTONE, 8, 1, 8, 8, 3, 8);
        this.fill(CUT_SANDSTONE, 12, 1, 8, 12, 3, 8);
        this.fill(CUT_SANDSTONE, 8, 1, 12, 8, 3, 12);
        this.fill(CUT_SANDSTONE, 12, 1, 12, 12, 3, 12);
        this.fill(SANDSTONE, 1, 1, 5, 4, 4, 11);
        this.fill(SANDSTONE, 16, 1, 5, 19, 4, 11);
        this.fill(SANDSTONE, 6, 7, 9, 6, 7, 11);
        this.fill(SANDSTONE, 14, 7, 9, 14, 7, 11);
        this.fill(CUT_SANDSTONE, 5, 5, 9, 5, 7, 11);
        this.fill(CUT_SANDSTONE, 15, 5, 9, 15, 7, 11);
        this.set(AIR, 5, 5, 10);
        this.set(AIR, 5, 6, 10);
        this.set(AIR, 6, 6, 10);
        this.set(AIR, 15, 5, 10);
        this.set(AIR, 15, 6, 10);
        this.set(AIR, 14, 6, 10);
        this.fill(AIR, 2, 4, 4, 2, 6, 4);
        this.fill(AIR, 18, 4, 4, 18, 6, 4);
        this.set(this.facing("sandstone_stairs", Dir.NORTH), 2, 4, 5);
        this.set(this.facing("sandstone_stairs", Dir.NORTH), 2, 3, 4);
        this.set(this.facing("sandstone_stairs", Dir.NORTH), 18, 4, 5);
        this.set(this.facing("sandstone_stairs", Dir.NORTH), 18, 3, 4);
        this.fill(SANDSTONE, 1, 1, 3, 2, 2, 3);
        this.fill(SANDSTONE, 18, 1, 3, 19, 2, 3);
        this.set(SANDSTONE, 1, 1, 2);
        this.set(SANDSTONE, 19, 1, 2);
        this.set(SANDSTONE_SLAB, 1, 2, 2);
        this.set(SANDSTONE_SLAB, 19, 2, 2);
        this.set(this.facing("sandstone_stairs", Dir.WEST), 2, 1, 2);
        this.set(this.facing("sandstone_stairs", Dir.EAST), 18, 1, 2);
        this.fill(SANDSTONE, 4, 3, 5, 4, 3, 17);
        this.fill(SANDSTONE, 16, 3, 5, 16, 3, 17);
        this.fill(AIR, 3, 1, 5, 4, 2, 16);
        this.fill(AIR, 15, 1, 5, 16, 2, 16);
        for (int z = 5; z <= 17; z += 2) {
            this.set(CUT_SANDSTONE, 4, 1, z);
            this.set(CHISELED_SANDSTONE, 4, 2, z);
            this.set(CUT_SANDSTONE, 16, 1, z);
            this.set(CHISELED_SANDSTONE, 16, 2, z);
        }
        this.set(ORANGE_TERRACOTTA, 10, 0, 7);
        this.set(ORANGE_TERRACOTTA, 10, 0, 8);
        this.set(ORANGE_TERRACOTTA, 9, 0, 9);
        this.set(ORANGE_TERRACOTTA, 11, 0, 9);
        this.set(ORANGE_TERRACOTTA, 8, 0, 10);
        this.set(ORANGE_TERRACOTTA, 12, 0, 10);
        this.set(ORANGE_TERRACOTTA, 7, 0, 10);
        this.set(ORANGE_TERRACOTTA, 13, 0, 10);
        this.set(ORANGE_TERRACOTTA, 9, 0, 11);
        this.set(ORANGE_TERRACOTTA, 11, 0, 11);
        this.set(ORANGE_TERRACOTTA, 10, 0, 12);
        this.set(ORANGE_TERRACOTTA, 10, 0, 13);
        this.set(BLUE_TERRACOTTA, 10, 0, 10);
        for (int x = 0; x <= 20; x += 20) {
            this.set(CUT_SANDSTONE, x, 2, 1);
            this.set(ORANGE_TERRACOTTA, x, 2, 2);
            this.set(CUT_SANDSTONE, x, 2, 3);
            this.set(CUT_SANDSTONE, x, 3, 1);
            this.set(ORANGE_TERRACOTTA, x, 3, 2);
            this.set(CUT_SANDSTONE, x, 3, 3);
            this.set(ORANGE_TERRACOTTA, x, 4, 1);
            this.set(CHISELED_SANDSTONE, x, 4, 2);
            this.set(ORANGE_TERRACOTTA, x, 4, 3);
            this.set(CUT_SANDSTONE, x, 5, 1);
            this.set(ORANGE_TERRACOTTA, x, 5, 2);
            this.set(CUT_SANDSTONE, x, 5, 3);
            this.set(ORANGE_TERRACOTTA, x, 6, 1);
            this.set(CHISELED_SANDSTONE, x, 6, 2);
            this.set(ORANGE_TERRACOTTA, x, 6, 3);
            this.set(ORANGE_TERRACOTTA, x, 7, 1);
            this.set(ORANGE_TERRACOTTA, x, 7, 2);
            this.set(ORANGE_TERRACOTTA, x, 7, 3);
            this.set(CUT_SANDSTONE, x, 8, 1);
            this.set(CUT_SANDSTONE, x, 8, 2);
            this.set(CUT_SANDSTONE, x, 8, 3);
        }
        for (int x = 2; x <= 18; x += 16) {
            this.set(CUT_SANDSTONE, x - 1, 2, 0);
            this.set(ORANGE_TERRACOTTA, x, 2, 0);
            this.set(CUT_SANDSTONE, x + 1, 2, 0);
            this.set(CUT_SANDSTONE, x - 1, 3, 0);
            this.set(ORANGE_TERRACOTTA, x, 3, 0);
            this.set(CUT_SANDSTONE, x + 1, 3, 0);
            this.set(ORANGE_TERRACOTTA, x - 1, 4, 0);
            this.set(CHISELED_SANDSTONE, x, 4, 0);
            this.set(ORANGE_TERRACOTTA, x + 1, 4, 0);
            this.set(CUT_SANDSTONE, x - 1, 5, 0);
            this.set(ORANGE_TERRACOTTA, x, 5, 0);
            this.set(CUT_SANDSTONE, x + 1, 5, 0);
            this.set(ORANGE_TERRACOTTA, x - 1, 6, 0);
            this.set(CHISELED_SANDSTONE, x, 6, 0);
            this.set(ORANGE_TERRACOTTA, x + 1, 6, 0);
            this.set(ORANGE_TERRACOTTA, x - 1, 7, 0);
            this.set(ORANGE_TERRACOTTA, x, 7, 0);
            this.set(ORANGE_TERRACOTTA, x + 1, 7, 0);
            this.set(CUT_SANDSTONE, x - 1, 8, 0);
            this.set(CUT_SANDSTONE, x, 8, 0);
            this.set(CUT_SANDSTONE, x + 1, 8, 0);
        }
        this.fill(CUT_SANDSTONE, 8, 4, 0, 12, 6, 0);
        this.set(AIR, 8, 6, 0);
        this.set(AIR, 12, 6, 0);
        this.set(ORANGE_TERRACOTTA, 9, 5, 0);
        this.set(CHISELED_SANDSTONE, 10, 5, 0);
        this.set(ORANGE_TERRACOTTA, 11, 5, 0);
        this.fill(CUT_SANDSTONE, 8, -14, 8, 12, -11, 12);
        this.fill(CHISELED_SANDSTONE, 8, -10, 8, 12, -10, 12);
        this.fill(CUT_SANDSTONE, 8, -9, 8, 12, -9, 12);
        this.fill(SANDSTONE, 8, -8, 8, 12, -1, 12);
        this.fill(AIR, 9, -11, 9, 11, -1, 11);
        this.set(STONE_PRESSURE_PLATE, 10, -11, 10);
        this.box(TNT, AIR, 9, -13, 9, 11, -13, 11);
        this.set(AIR, 8, -11, 10);
        this.set(AIR, 8, -10, 10);
        this.set(CHISELED_SANDSTONE, 7, -10, 10);
        this.set(CUT_SANDSTONE, 7, -11, 10);
        this.set(AIR, 12, -11, 10);
        this.set(AIR, 12, -10, 10);
        this.set(CHISELED_SANDSTONE, 13, -10, 10);
        this.set(CUT_SANDSTONE, 13, -11, 10);
        this.set(AIR, 10, -11, 8);
        this.set(AIR, 10, -10, 8);
        this.set(CHISELED_SANDSTONE, 10, -10, 7);
        this.set(CUT_SANDSTONE, 10, -11, 7);
        this.set(AIR, 10, -11, 12);
        this.set(AIR, 10, -10, 12);
        this.set(CHISELED_SANDSTONE, 10, -10, 13);
        this.set(CUT_SANDSTONE, 10, -11, 13);
        for (int i = 0; i < CHESTS.length; i++) {
            String key = "hasPlacedChest" + CHEST_NUMBERS[i];
            if (!this.has(key)) this.once(
                key,
                this.chest(
                    ChestGenHooks.PYRAMID_DESERT_CHEST,
                    random,
                    10 + 2 * CHESTS[i].dx,
                    -11,
                    10 + 2 * CHESTS[i].dz));
        }
        Box chunk = this.level.area;
        XoroshiroRandom region = new XoroshiroRandom(this.level.seed).forkPositional()
            .fromHashOf("minecraft:worldgen_region_random")
            .forkPositional()
            .at(chunk.minX, 0, chunk.minZ);
        this.addStairs(region);
        this.addRoom();
        this.addRoof(region);
        this.addSand();
    }

    /** What closes the way down to the room. */
    private void addStairs(XoroshiroRandom random) {
        int z = ROOM_Z + 4;
        for (int i = 0; i < 3; i++) this.set(this.facing("sandstone_stairs", Dir.WEST), 13 + i, -1 - i, z);
        boolean variant = random.nextBoolean();
        this.fill(SAND, ROOM_X - 4, 0, z, ROOM_X, 0, z);
        this.set(SAND, ROOM_X - 2, -1, z);
        this.set(variant ? SAND : SANDSTONE, ROOM_X - 1, -1, z);
        this.set(variant ? SANDSTONE : SAND, ROOM_X, -1, z);
        this.set(SAND, ROOM_X - 1, -2, z);
        this.set(SANDSTONE, ROOM_X, -2, z);
        this.set(SAND, ROOM_X, -3, z);
    }

    private void addRoom() {
        this.addWalls(CUT_SANDSTONE, ROOM_Y + 1);
        this.addWalls(CHISELED_SANDSTONE, ROOM_Y + 2);
        this.addWalls(CUT_SANDSTONE, ROOM_Y + 3);
        this.set(BLUE_TERRACOTTA, ROOM_X, ROOM_Y, ROOM_Z);
        for (int x = -1; x <= 1; x += 2)
            for (int z = -1; z <= 1; z += 2) this.set(ORANGE_TERRACOTTA, ROOM_X + x, ROOM_Y, ROOM_Z + z);
        for (int distance = 2; distance <= 3; distance++)
            for (int side = -distance; side <= distance; side += 2 * distance) {
                this.set(ORANGE_TERRACOTTA, ROOM_X + side, ROOM_Y, ROOM_Z);
                this.set(ORANGE_TERRACOTTA, ROOM_X, ROOM_Y, ROOM_Z + side);
            }
        // behind the niches in the walls
        for (int[] side : new int[][] { { 4, 0 }, { -4, 0 }, { 0, -4 } }) {
            this.set(CUT_SANDSTONE, ROOM_X + side[0], ROOM_Y + 1, ROOM_Z + side[1]);
            this.set(CHISELED_SANDSTONE, ROOM_X + side[0], ROOM_Y + 2, ROOM_Z + side[1]);
        }
    }

    /** One layer of the walls; the ground is only replaced, so that a cave stays open. */
    private void addWalls(ModernState state, int y) {
        this.wall(state, y, -3, -3, -3, 2);
        this.wall(state, y, 3, -3, 3, 2);
        this.wall(state, y, -3, -3, 3, -2);
        this.wall(state, y, -3, 3, 3, 3);
    }

    private void wall(ModernState state, int y, int x0, int z0, int x1, int z1) {
        for (int x = ROOM_X + x0; x <= ROOM_X + x1; x++)
            for (int z = ROOM_Z + z0; z <= ROOM_Z + z1; z++) if (!this.isAir(x, y, z)) this.set(state, x, y, z);
    }

    /** What is left of the roof of the room, with one more suspicious block in it. */
    private void addRoof(XoroshiroRandom random) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++)
            this.set(random.nextFloat() < SANDSTONE_IN_ROOF ? SANDSTONE : SAND, ROOM_X + x, 0, ROOM_Z + z);
        Random place = this.randomAt(this.inRoom(-2, 4, -2));
        int x = place.nextInt(5) - 2;
        this.sand(this.inRoom(x, 4, place.nextInt(5) - 2), true);
    }

    /** The sand that fills the room, 5 to 7 blocks of it suspicious ({@code DesertPyramidStructure.afterPlace}). */
    private void addSand() {
        List<ChunkPosition> places = new ArrayList<>();
        for (int y = 1; y <= 3; y++)
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) places.add(this.inRoom(x, y, z));
        for (int y = 1; y <= 2; y++) for (int side = -3; side <= 3; side += 6) {
            places.add(this.inRoom(side, y, 0));
            places.add(this.inRoom(0, y, side));
        }
        places.sort(ORDER);
        Random random = this.randomAt(
            new ChunkPosition(
                middle(this.box.minX, this.box.maxX),
                middle(this.box.minY, this.box.maxY),
                middle(this.box.minZ, this.box.maxZ)));
        Collections.shuffle(places, random);
        int suspicious = 5 + random.nextInt(3);
        for (int i = 0; i < places.size(); i++) this.sand(places.get(i), i < suspicious);
    }

    private static int middle(int min, int max) {
        return min + (max - min + 1) / 2;
    }

    private void sand(ChunkPosition at, boolean suspicious) {
        int x = at.chunkPosX;
        int y = at.chunkPosY;
        int z = at.chunkPosZ;
        if (!this.level.contains(x, y, z)) return;
        Block block = suspicious ? BuriedLoot.suspiciousSand() : null;
        this.level.put(x, y, z, block == null ? Blocks.sand : block, 0);
        if (block != null) BuriedLoot.bury(this.level.world(), x, y, z, BuriedLoot.DESERT_PYRAMID);
    }

    private ChunkPosition inRoom(int x, int y, int z) {
        int at = ROOM_X + x;
        int depth = ROOM_Z + z;
        return new ChunkPosition(this.x(at, depth), this.y(ROOM_Y + y), this.z(at, depth));
    }

    /** {@code RandomSource.create(seed).forkPositional().at(pos)}. */
    private Random randomAt(ChunkPosition at) {
        return new Random(
            Mth.getSeed(at.chunkPosX, at.chunkPosY, at.chunkPosZ) ^ new Random(this.level.seed).nextLong());
    }

    /** A hollow block. */
    private void box(ModernState edge, ModernState inside, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            boolean isEdge = y == y0 || y == y1 || x == x0 || x == x1 || z == z0 || z == z1;
            this.set(isEdge ? edge : inside, x, y, z);
        }
    }
}
