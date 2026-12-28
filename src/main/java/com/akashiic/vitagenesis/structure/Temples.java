package com.akashiic.vitagenesis.structure;

import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.BiFunction;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.structure.ComponentScatteredFeaturePieces;
import net.minecraft.world.gen.structure.MapGenScatteredFeature;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureStart;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.nether.noise.FeatureRandom;

/**
 * Desert pyramids, jungle temples and swamp huts at the places of 26.4, which has a grid for each. There they
 * are planned with pieces of 1.7.10, which {@link TemplePiece} builds with the blocks of 26.4.
 */
final class Temples extends MapGenScatteredFeature {

    static final StructureGrid PYRAMIDS = new StructureGrid(14357617, 32, 8, false);
    static final StructureGrid JUNGLE_TEMPLES = new StructureGrid(14357619, 32, 8, false);
    static final StructureGrid HUTS = new StructureGrid(14357620, 32, 8, false);
    /** Of the desert pyramid. */
    private static final int PYRAMID = 21;
    private static final int TEMPLE_WIDTH = 12;
    private static final int TEMPLE_DEPTH = 15;
    private static final int TEMPLE_HEIGHT = 10;
    /** From the numbers of the directions of 26.4 (north, east, south, west) to those of 1.7.10. */
    static final int[] MODES = { 2, 3, 0, 1 };
    private static final int STEP = 4;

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

    private GroundStructures ground() {
        if (this.asked) return this.ground;
        this.asked = true;
        return this.ground = Structures.onGround(this.worldObj);
    }

    private StructureStart plan(int chunkX, int chunkZ) {
        if (this.ground() != null) return plan(this.worldObj.getSeed(), chunkX, chunkZ, this.ground);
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
            return start(chunkX, chunkZ, new DesertPyramid(random, x, z));
        }
        if (JUNGLE_TEMPLES.isStart(seed, chunkX, chunkZ) && ground.onGround("jungle_pyramid", chunkX, chunkZ)
            && ground.lowest(x, z, TEMPLE_WIDTH, TEMPLE_DEPTH) >= GroundStructures.SEA_LEVEL)
            return start(
                chunkX,
                chunkZ,
                turned(new ComponentScatteredFeaturePieces.JunglePyramid(random, x, z), TEMPLE_HEIGHT));
        if (HUTS.isStart(seed, chunkX, chunkZ) && ground.onGround("swamp_hut", chunkX, chunkZ)) return start(
            chunkX,
            chunkZ,
            turned(new ComponentScatteredFeaturePieces.SwampHut(random, x, z), SwampHutPiece.HEIGHT));
        return null;
    }

    /** A piece of 1.7.10 that looks where that of 26.4 does. */
    private static StructureComponent turned(StructureComponent piece, int height) {
        NBTTagCompound data = piece.func_143010_b();
        data.setInteger("O", MODES[data.getInteger("O")]);
        data.setInteger("Height", height);
        int[] box = data.getIntArray("BB");
        box[4] = box[1] + height - 1;
        data.setIntArray("BB", box);
        piece.func_143009_a(null, data);
        return piece;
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

    /**
     * Builds what the temples of 26.4 of a kind have in the chunk of a decoration.
     *
     * @param seed of the decoration of the chunk
     */
    @SuppressWarnings("unchecked")
    void decorate(Kind kind, IDeepRegion region, Structures.Flow flow, BlockWriter writer, long seed) {
        int chunkX = region.centerChunkX();
        int chunkZ = region.centerChunkZ();
        if (this.ground() == null || this.ground.ground.isOld(chunkX, chunkZ)) return;
        super.hasStructureAt(0, 0, 0);
        DecorationLevel around = null;
        FeatureRandom random = new FeatureRandom();
        List<StructureStart> near = this.plans.near(this.structureMap, chunkX, chunkZ);
        for (StructureStart start : near) {
            StructureComponent old = (StructureComponent) start.getComponents()
                .get(0);
            if (!kind.old.isInstance(old)) continue;
            if (around == null) {
                around = new DecorationLevel(writer, region, flow);
                random.setFeatureSeed(seed, kind.index, STEP);
            }
            boolean news = kind.settle(old, around, chunkX, chunkZ, random);
            NBTTagCompound data = old.func_143010_b();
            if (!TemplePiece.isSettled(data)) continue;
            TemplePiece piece = kind.pieces.apply(old, data);
            piece.build(
                around.only(chunkX, chunkZ)
                    .dry(),
                random);
            if (news || piece.news) this.plans.save(start, this.func_143025_a());
        }
    }

    /** Those of 26.4 are built with the features of a chunk, see {@link #decorate}. */
    @Override
    public boolean generateStructuresInChunk(World world, Random random, int chunkX, int chunkZ) {
        return this.ground() == null && super.generateStructuresInChunk(world, random, chunkX, chunkZ);
    }

    /** With their places among the structures of their step. */
    enum Kind {

        DESERT_PYRAMID(19, ComponentScatteredFeaturePieces.DesertPyramid.class, DesertPyramidPiece::new),
        JUNGLE_TEMPLE(22, ComponentScatteredFeaturePieces.JunglePyramid.class, JungleTemplePiece::new),
        SWAMP_HUT(38, ComponentScatteredFeaturePieces.SwampHut.class, SwampHutPiece::new);

        private final int index;
        private final Class<?> old;
        private final BiFunction<StructureComponent, NBTTagCompound, TemplePiece> pieces;

        Kind(int index, Class<?> old, BiFunction<StructureComponent, NBTTagCompound, TemplePiece> pieces) {
            this.index = index;
            this.old = old;
            this.pieces = pieces;
        }

        /** @return whether the piece got its height now */
        private boolean settle(StructureComponent piece, DecorationLevel level, int chunkX, int chunkZ, Random random) {
            // the game draws it for each chunk
            int sunk = this == DESERT_PYRAMID ? random.nextInt(DesertPyramidPiece.SUNK) : 0;
            NBTTagCompound data = piece.func_143010_b();
            if (TemplePiece.isSettled(data)) return false;
            Box box = LegacyPiece.box(data.getIntArray("BB"));
            int height = this == DESERT_PYRAMID ? TemplePiece.lowest(level, box)
                : TemplePiece.average(level, box, chunkX, chunkZ);
            if (height < 0) return false;
            TemplePiece.settle(piece, height, -sunk);
            return true;
        }
    }
}
