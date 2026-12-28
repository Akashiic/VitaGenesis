package com.akashiic.vitagenesis.structure;

import java.util.Collections;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.structure.ComponentScatteredFeaturePieces;
import net.minecraft.world.gen.structure.MapGenScatteredFeature;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureStart;

/**
 * Desert pyramids, jungle temples and swamp huts at the places of 26.4, which has a grid for each. The pyramids there
 * are also those of 26.4, the others are the ones of 1.7.10.
 */
final class Temples extends MapGenScatteredFeature {

    static final StructureGrid PYRAMIDS = new StructureGrid(14357617, 32, 8, false);
    static final StructureGrid JUNGLE_TEMPLES = new StructureGrid(14357619, 32, 8, false);
    static final StructureGrid HUTS = new StructureGrid(14357620, 32, 8, false);
    /** Of the desert pyramid. */
    private static final int PYRAMID = 21;
    private static final int TEMPLE_WIDTH = 12;
    private static final int TEMPLE_DEPTH = 15;
    /** A pyramid is up to 2 blocks in the ground. */
    private static final int SUNK = 3;

    private final StartPlans plans;
    /** Null for the places of 1.7.10. */
    private GroundStructures ground;
    private boolean asked;

    Temples(World world) {
        this.worldObj = world;
        this.plans = new StartPlans(world, this::plan);
        Structures.old(world)
            .temples(this);
    }

    StructureStart at(int chunkX, int chunkZ) {
        return this.plans.at(chunkX, chunkZ);
    }

    private StructureStart plan(int chunkX, int chunkZ) {
        if (!this.asked) {
            this.asked = true;
            this.ground = Structures.onGround(this.worldObj);
        }
        if (this.ground != null) return plan(this.worldObj.getSeed(), chunkX, chunkZ, this.ground);
        if (!super.canSpawnStructureAtCoords(chunkX, chunkZ)) return null;
        this.plans.seed(this.rand, chunkX, chunkZ);
        return super.getStructureStart(chunkX, chunkZ);
    }

    static StructureStart plan(long seed, int chunkX, int chunkZ, GroundStructures ground) {
        int x = chunkX << 4;
        int z = chunkZ << 4;
        Random random = StructureGrid.random(seed, chunkX, chunkZ);
        if (PYRAMIDS.isStart(seed, chunkX, chunkZ) && ground.onGround("desert_pyramid", chunkX, chunkZ)
            && ground.lowest(x, z, PYRAMID, PYRAMID) >= GroundStructures.SEA_LEVEL) {
            StructureComponent pyramid = new DesertPyramid(random, x, z);
            StructureBoundingBox box = pyramid.getBoundingBox();
            // 1.7.10 has them all at the same height
            box.offset(0, lowest(ground, box) - random.nextInt(SUNK) - box.minY, 0);
            return start(chunkX, chunkZ, pyramid);
        }
        if (JUNGLE_TEMPLES.isStart(seed, chunkX, chunkZ) && ground.onGround("jungle_pyramid", chunkX, chunkZ)
            && ground.lowest(x, z, TEMPLE_WIDTH, TEMPLE_DEPTH) >= GroundStructures.SEA_LEVEL)
            return start(chunkX, chunkZ, new ComponentScatteredFeaturePieces.JunglePyramid(random, x, z));
        if (HUTS.isStart(seed, chunkX, chunkZ) && ground.onGround("swamp_hut", chunkX, chunkZ))
            return start(chunkX, chunkZ, new ComponentScatteredFeaturePieces.SwampHut(random, x, z));
        return null;
    }

    /** The first height above the lowest ground of an area. */
    private static int lowest(GroundStructures ground, StructureBoundingBox box) {
        int lowest = Integer.MAX_VALUE;
        for (int x = box.minX; x <= box.maxX; x++)
            for (int z = box.minZ; z <= box.maxZ; z++) lowest = Math.min(lowest, ground.ground.surface(x, z));
        return lowest;
    }

    private static StructureStart start(int chunkX, int chunkZ, StructureComponent piece) {
        return StartPlans.start(new Start(), chunkX, chunkZ, Collections.singletonList(piece));
    }

    @Override
    @SuppressWarnings("unchecked")
    public void func_151539_a(IChunkProvider provider, World world, int chunkX, int chunkZ, Block[] blocks) {
        super.hasStructureAt(0, 0, 0); // loads the saved ones
        this.plans.clean(this.structureMap, chunkX, chunkZ);
        super.func_151539_a(provider, world, chunkX, chunkZ, blocks);
    }

    @Override
    protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
        return this.plans.at(chunkX, chunkZ) != null;
    }

    @Override
    protected StructureStart getStructureStart(int chunkX, int chunkZ) {
        return this.plans.at(chunkX, chunkZ);
    }
}
