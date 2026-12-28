package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.ComponentScatteredFeaturePieces.DesertPyramid;
import net.minecraft.world.gen.structure.ComponentScatteredFeaturePieces.JunglePyramid;
import net.minecraft.world.gen.structure.ComponentScatteredFeaturePieces.SwampHut;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureStart;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.api.IDeepRegion;

/**
 * The generators of structures of 1.7.10 of a world with the ground of 26.4, for what the game does not ask of them.
 */
final class OldStructures {

    /** A generator whose structures reach below 0, where nothing may be written while a chunk is populated. */
    interface Deep {

        void build(StructureBoundingBox area, Random random);
    }

    /** What {@link #locate} finds. */
    static final String STRONGHOLD = "stronghold";
    static final String MINESHAFT = "mineshaft";
    static final String MESA_MINESHAFT = "mineshaft_mesa";
    static final String PYRAMID = "desert_pyramid";
    static final String JUNGLE_TEMPLE = "jungle_pyramid";
    static final String HUT = "swamp_hut";
    static final String OLD_VILLAGE = "old_village";
    /** Cells of a grid, and chunks for the mineshafts, in each direction. */
    private static final int CELLS = 12;
    private static final int CHUNKS = 160;

    private final List<Deep> deep = new ArrayList<>();
    private Strongholds strongholds;
    private Mineshafts mineshafts;
    private Temples temples;
    private GroundVillages villages;

    void add(Deep generator) {
        this.deep.add(generator);
    }

    void strongholds(Strongholds generator) {
        this.strongholds = generator;
        this.add(generator);
    }

    void mineshafts(Mineshafts generator) {
        this.mineshafts = generator;
        this.add(generator);
    }

    void temples(Temples generator) {
        this.temples = generator;
    }

    void villages(GroundVillages generator) {
        this.villages = generator;
    }

    /**
     * The nearest structure, also where no chunk was made yet.
     *
     * @return {x, y, z} of its first piece, or null
     */
    int[] locate(World world, String id, int x, int z) {
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        switch (id) {
            case STRONGHOLD:
                ChunkPosition at = this.strongholds == null ? null : this.strongholds.func_151545_a(world, x, 0, z);
                return at == null ? null : new int[] { at.chunkPosX, at.chunkPosY, at.chunkPosZ };
            case MINESHAFT:
            case MESA_MINESHAFT:
                return this.mineshafts == null ? null : this.mineshaft(id.equals(MESA_MINESHAFT), chunkX, chunkZ);
            case PYRAMID:
                return this.temple(world, Temples.PYRAMIDS, DesertPyramid.class, x, z);
            case JUNGLE_TEMPLE:
                return this.temple(world, Temples.JUNGLE_TEMPLES, JunglePyramid.class, x, z);
            case HUT:
                return this.temple(world, Temples.HUTS, SwampHut.class, x, z);
            case OLD_VILLAGE:
                return this.villages == null ? null
                    : nearest(world, GroundStructures.grid(StructureKind.VILLAGE), x, z, this.villages::at);
            default:
                return null;
        }
    }

    /** The space of the one of the mineshafts in a chunk that is not in the badlands, or null. */
    Box mineshaft(int chunkX, int chunkZ) {
        StructureStart start = this.mineshafts == null ? null : this.mineshafts.at(chunkX, chunkZ);
        if (start == null || Mineshafts.isInBadlands(start)) return null;
        StructureBoundingBox box = start.getBoundingBox();
        return new Box(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
    }

    /** @return null if no temple with such a piece starts in a chunk */
    StructureStart temple(Class<?> piece, int chunkX, int chunkZ) {
        StructureStart start = this.temples == null ? null : this.temples.at(chunkX, chunkZ);
        return start == null || !piece.isInstance(
            start.getComponents()
                .get(0)) ? null : start;
    }

    /** Whether a village of 1.7.10 in a chunk would have enough houses to be built, where its biome allows one. */
    boolean villageHasHouses(int chunkX, int chunkZ) {
        return this.villages == null || this.villages.hasHouses(chunkX, chunkZ);
    }

    /** @return null if no village of 1.7.10 starts in a chunk */
    StructureStart village(int chunkX, int chunkZ) {
        return this.villages == null ? null : this.villages.at(chunkX, chunkZ);
    }

    private int[] mineshaft(boolean mesa, int chunkX, int chunkZ) {
        for (int r = 0; r <= CHUNKS; r++) for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz += Math.abs(dx) == r ? 1 : Math.max(1, 2 * r)) {
                StructureStart start = this.mineshafts.at(chunkX + dx, chunkZ + dz);
                if (start != null && Mineshafts.isInBadlands(start) == mesa) return first(start);
            }
        return null;
    }

    private int[] temple(World world, StructureGrid grid, Class<?> piece, int x, int z) {
        return nearest(world, grid, x, z, (cx, cz) -> this.temple(piece, cx, cz));
    }

    private static int[] nearest(World world, StructureGrid grid, int x, int z, StartPlans.Planner plans) {
        int[][] best = new int[1][];
        grid.near(world.getSeed(), x >> 4, z >> 4, CELLS * grid.spacing, (cx, cz) -> {
            // only what is nearer costs a plan
            if (best[0] != null && distance(best[0][0], best[0][2], x, z) <= distance(cx << 4, cz << 4, x, z)) return;
            StructureStart start = plans.plan(cx, cz);
            if (start != null) best[0] = first(start);
        });
        return best[0];
    }

    private static double distance(int x, int z, int toX, int toZ) {
        return Math.pow(x - toX, 2) + Math.pow(z - toZ, 2);
    }

    private static int[] first(StructureStart start) {
        StructureBoundingBox box = ((StructureComponent) start.getComponents()
            .get(0)).getBoundingBox();
        return new int[] { box.getCenterX(), box.minY, box.getCenterZ() };
    }

    void shape(GroundBeard beard, int chunkX, int chunkZ) {
        if (this.strongholds != null) this.strongholds.shape(beard, chunkX, chunkZ);
    }

    /** Builds the mineshafts of a chunk with its features, on the ground of 26.4. */
    void mineshafts(IDeepRegion region, Structures.Flow flow, BlockWriter writer, long seed) {
        if (this.mineshafts != null) this.mineshafts.decorate(region, flow, writer, seed);
    }

    /** The same for the strongholds. */
    void strongholds(IDeepRegion region, Structures.Flow flow, BlockWriter writer, long seed) {
        if (this.strongholds != null) this.strongholds.decorate(region, flow, writer, seed);
    }

    /** The same for what stands on the ground alone. */
    void temples(Temples.Kind kind, IDeepRegion region, Structures.Flow flow, BlockWriter writer, long seed) {
        if (this.temples != null) this.temples.decorate(kind, region, flow, writer, seed);
    }

    void below(World world, int chunkX, int chunkZ) {
        int x = chunkX << 4;
        int z = chunkZ << 4;
        // the bedrock stays
        int minY = Math.max(GroundStructures.MIN_Y, BellowAPI.getMinY(world)) + 1;
        StructureBoundingBox area = new StructureBoundingBox(x, minY, z, x + 15, -1, z + 15);
        Random random = StructureGrid.random(world.getSeed() ^ 0x5DEECE66DL, chunkX, chunkZ);
        for (Deep generator : this.deep) generator.build(area, random);
    }
}
