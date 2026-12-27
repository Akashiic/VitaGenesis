package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.ComponentScatteredFeaturePieces;
import net.minecraft.world.gen.structure.MapGenStructureIO;
import net.minecraft.world.gen.structure.StructureBoundingBox;

import com.akashiic.vitagenesis.noise.Mth;

/**
 * The desert pyramid of 26.4: that of 1.7.10, with terracotta in place of the wool, and a buried room next to it whose
 * sand hides things for a brush. It is still one of 1.7.10 for other mods, with the loot that they add to its chests.
 */
public final class DesertPyramid extends ComponentScatteredFeaturePieces.DesertPyramid {

    private static final int SIZE = 21;
    private static final int TOP = 9;
    private static final int ORANGE = 1;
    private static final int BLUE = 11;
    private static final int CHISELED = 1;
    private static final int CUT = 2;
    private static final int WEST_STAIRS = 1;
    private static final float SANDSTONE_IN_ROOF = 0.33F;
    /** The middle of the floor of the buried room. */
    private static final int ROOM_X = 16;
    private static final int ROOM_Y = -4;
    private static final int ROOM_Z = 13;
    /** From the numbers of the directions of 26.4 (north, east, south, west) to those of 1.7.10. */
    private static final int[] MODES = { 2, 3, 0, 1 };
    /** The order in which the game sorts the places before it draws from them. */
    private static final Comparator<ChunkPosition> ORDER = Comparator.<ChunkPosition>comparingInt(p -> p.chunkPosY)
        .thenComparingInt(p -> p.chunkPosZ)
        .thenComparingInt(p -> p.chunkPosX);

    /** For {@link MapGenStructureIO}. */
    public DesertPyramid() {}

    DesertPyramid(Random random, int x, int z) {
        super(random, x, z);
        this.coordBaseMode = MODES[this.coordBaseMode];
    }

    /** Before a world is loaded that may have one saved. */
    public static void register() {
        MapGenStructureIO.func_143031_a(DesertPyramid.class, "VitaGenesisDesertPyramid");
    }

    @Override
    public boolean addComponentParts(World world, Random random, StructureBoundingBox area) {
        super.addComponentParts(world, random, area);
        for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) for (int y = 0; y < TOP; y++) {
            if (this.getBlockAtCurrentPosition(world, x, y, z, area) != Blocks.wool) continue;
            int color = world.getBlockMetadata(
                this.getXWithOffset(x, z),
                this.getYWithOffset(y),
                this.getZWithOffset(x, z));
            this.placeBlockAtCurrentPosition(world, Blocks.stained_hardened_clay, color, x, y, z, area);
        }
        // the parts in other chunks have to draw the same
        Random own = this.randomAt(world, this.position(ROOM_X, ROOM_Y, ROOM_Z));
        this.addRoom(world, area);
        this.addSand(world, area);
        this.addStairs(world, area, own);
        this.addRoof(world, area, own);
        return true;
    }

    private void addRoom(World world, StructureBoundingBox area) {
        this.addWalls(world, area, ROOM_Y + 1, CUT);
        this.addWalls(world, area, ROOM_Y + 2, CHISELED);
        this.addWalls(world, area, ROOM_Y + 3, CUT);
        this.clay(world, area, BLUE, 0, 0);
        for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) this.clay(world, area, ORANGE, x, z);
        for (int distance = 2; distance <= 3; distance++) for (int side = -distance; side <= distance; side += 2
            * distance) {
                this.clay(world, area, ORANGE, side, 0);
                this.clay(world, area, ORANGE, 0, side);
            }
        // behind the niches in the walls
        for (int[] side : new int[][] { { 4, 0 }, { -4, 0 }, { 0, -4 } }) {
            this.sandstone(world, area, CUT, ROOM_X + side[0], ROOM_Y + 1, ROOM_Z + side[1]);
            this.sandstone(world, area, CHISELED, ROOM_X + side[0], ROOM_Y + 2, ROOM_Z + side[1]);
        }
    }

    /** One layer of the walls; the ground is only replaced, so that a cave stays open. */
    private void addWalls(World world, StructureBoundingBox area, int y, int meta) {
        this.wall(world, area, y, meta, -3, -3, -3, 2);
        this.wall(world, area, y, meta, 3, -3, 3, 2);
        this.wall(world, area, y, meta, -3, -3, 3, -2);
        this.wall(world, area, y, meta, -3, 3, 3, 3);
    }

    private void wall(World world, StructureBoundingBox area, int y, int meta, int x0, int z0, int x1, int z1) {
        this.fillWithMetadataBlocks(
            world,
            area,
            ROOM_X + x0,
            y,
            ROOM_Z + z0,
            ROOM_X + x1,
            y,
            ROOM_Z + z1,
            Blocks.sandstone,
            meta,
            Blocks.sandstone,
            meta,
            true);
    }

    private void sandstone(World world, StructureBoundingBox area, int meta, int x, int y, int z) {
        this.placeBlockAtCurrentPosition(world, Blocks.sandstone, meta, x, y, z, area);
    }

    private void clay(World world, StructureBoundingBox area, int color, int x, int z) {
        this.placeBlockAtCurrentPosition(
            world,
            Blocks.stained_hardened_clay,
            color,
            ROOM_X + x,
            ROOM_Y,
            ROOM_Z + z,
            area);
    }

    /** The sand that fills the room, 5 to 7 blocks of it suspicious ({@code DesertPyramidStructure.afterPlace}). */
    private void addSand(World world, StructureBoundingBox area) {
        List<ChunkPosition> places = new ArrayList<>();
        for (int y = 1; y <= 3; y++)
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) places.add(this.inRoom(x, y, z));
        for (int y = 1; y <= 2; y++) for (int side = -3; side <= 3; side += 6) {
            places.add(this.inRoom(side, y, 0));
            places.add(this.inRoom(0, y, side));
        }
        places.sort(ORDER);
        StructureBoundingBox box = this.getBoundingBox();
        Random random = this
            .randomAt(world, new ChunkPosition(box.getCenterX(), box.getCenterY(), box.getCenterZ()));
        Collections.shuffle(places, random);
        int suspicious = 5 + random.nextInt(3);
        for (int i = 0; i < places.size(); i++) sand(world, area, places.get(i), i < suspicious);
    }

    private void addStairs(World world, StructureBoundingBox area, Random random) {
        int z = ROOM_Z + 4;
        int stairs = this.getMetadataWithOffset(Blocks.sandstone_stairs, WEST_STAIRS);
        for (int i = 0; i < 3; i++)
            this.placeBlockAtCurrentPosition(world, Blocks.sandstone_stairs, stairs, 13 + i, -1 - i, z, area);
        boolean variant = random.nextBoolean();
        this.fall(world, area, false, ROOM_X, -3, z);
        this.fall(world, area, false, ROOM_X - 1, -2, z);
        this.fall(world, area, true, ROOM_X, -2, z);
        this.fall(world, area, false, ROOM_X - 2, -1, z);
        this.fall(world, area, !variant, ROOM_X - 1, -1, z);
        this.fall(world, area, variant, ROOM_X, -1, z);
        for (int x = ROOM_X - 4; x <= ROOM_X; x++) this.fall(world, area, false, x, 0, z);
    }

    /** What is left of the roof, with one more suspicious block in it. */
    private void addRoof(World world, StructureBoundingBox area, Random random) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++)
            this.fall(world, area, random.nextFloat() < SANDSTONE_IN_ROOF, ROOM_X + x, 0, ROOM_Z + z);
        Random place = this.randomAt(world, this.inRoom(-2, 4, -2));
        int x = place.nextInt(5) - 2;
        sand(world, area, this.inRoom(x, 4, place.nextInt(5) - 2), true);
    }

    private void fall(World world, StructureBoundingBox area, boolean stone, int x, int y, int z) {
        this.placeBlockAtCurrentPosition(world, stone ? Blocks.sandstone : Blocks.sand, 0, x, y, z, area);
    }

    private static void sand(World world, StructureBoundingBox area, ChunkPosition at, boolean suspicious) {
        int x = at.chunkPosX;
        int y = at.chunkPosY;
        int z = at.chunkPosZ;
        if (!area.isVecInside(x, y, z)) return;
        Block block = suspicious ? BuriedLoot.suspiciousSand() : null;
        world.setBlock(x, y, z, block == null ? Blocks.sand : block, 0, 2);
        if (block != null) BuriedLoot.bury(world, x, y, z, BuriedLoot.DESERT_PYRAMID);
    }

    private ChunkPosition inRoom(int x, int y, int z) {
        return this.position(ROOM_X + x, ROOM_Y + y, ROOM_Z + z);
    }

    private ChunkPosition position(int x, int y, int z) {
        return new ChunkPosition(this.getXWithOffset(x, z), this.getYWithOffset(y), this.getZWithOffset(x, z));
    }

    /** {@code RandomSource.create(seed).forkPositional().at(pos)}. */
    private Random randomAt(World world, ChunkPosition at) {
        return new Random(
            Mth.getSeed(at.chunkPosX, at.chunkPosY, at.chunkPosZ) ^ new Random(world.getSeed()).nextLong());
    }
}
