package com.akashiic.vitagenesis.structure;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

import net.minecraft.block.Block;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.structure.MapGenMineshaft;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureMineshaftStart;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraftforge.common.BiomeDictionary;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.nether.noise.FeatureRandom;
import com.akashiic.vitagenesis.noise.LegacyRandom;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;

/**
 * The mineshafts on the ground of 26.4: its places, and its plans made of the pieces of 1.7.10, or of Et Futurum Chrono
 * in the badlands. {@link MineshaftPiece} builds them with the blocks of 26.4.
 */
final class Mineshafts extends MapGenMineshaft implements OldStructures.Deep {

    private static final String CHRONO = "ganymedes01.etfuturum.world.structure.";
    private static final double FREQUENCY = 0.004D;
    /** Any chunk may have one. */
    static final StructureGrid EVERYWHERE = new StructureGrid(0, 1, 0, false);
    /** The height the pieces are made at. */
    private static final int MADE_AT = 50;

    /** Their places among the structures of their step. */
    private static final int INDEX = 1;
    private static final int INDEX_MESA = 2;
    private static final int STEP = 3;

    private final StartPlans plans;
    private final Map<StructureStart, List<MineshaftPiece>> pieces = new WeakHashMap<>();
    private final boolean mesa;
    /** Null for the places of 1.7.10. */
    private GroundStructures ground;
    private boolean asked;

    /** @param mesa whether the badlands get those of Et Futurum Chrono */
    Mineshafts(World world, boolean mesa) {
        this.worldObj = world;
        this.mesa = mesa;
        this.plans = new StartPlans(world, this::plan);
        Structures.old(world)
            .mineshafts(this);
    }

    StructureStart at(int chunkX, int chunkZ) {
        return this.plans.at(chunkX, chunkZ);
    }

    /** Those of Et Futurum Chrono; without it both kinds are the same. */
    static boolean isInBadlands(StructureStart start) {
        return start.getClass() != StructureMineshaftStart.class;
    }

    /** Whether a generator is the one of Et Futurum Chrono. */
    static boolean isMesa(Class<?> generator) {
        return generator.getName()
            .equals(CHRONO + "MapGenMesaMineshaft");
    }

    private StructureStart plan(int chunkX, int chunkZ) {
        if (this.isOnGround()) return plan(
            this.worldObj,
            this.worldObj.getSeed(),
            chunkX,
            chunkZ,
            this.ground,
            this.mesa ? Mineshafts::mesaStart : StructureMineshaftStart::new);
        this.plans.seed(this.rand, chunkX, chunkZ);
        if (!super.canSpawnStructureAtCoords(chunkX, chunkZ)) return null;
        return this.mesa && BiomeDictionary.isBiomeOfType(
            this.worldObj.getWorldChunkManager()
                .getBiomeGenAt((chunkX << 4) + 8, (chunkZ << 4) + 8),
            BiomeDictionary.Type.MESA) ? mesaStart(this.worldObj, this.rand, chunkX, chunkZ)
                : super.getStructureStart(chunkX, chunkZ);
    }

    interface Maker {

        StructureStart make(World world, Random random, int chunkX, int chunkZ);
    }

    /** @param badlands makes the pieces of those in the badlands */
    static StructureStart plan(World world, long seed, int chunkX, int chunkZ, GroundStructures ground,
        Maker badlands) {
        LegacyRandom random = new LegacyRandom(0L);
        random.setLargeFeatureSeed(seed, chunkX, chunkZ);
        if (random.nextDouble() >= FREQUENCY) return null;
        random.setLargeFeatureSeed(seed, chunkX, chunkZ);
        // one of the two is drawn, and the other takes its place where the first cannot be
        boolean mesa = random.nextInt(2) == 1;
        StructureStart start = mesa ? inBadlands(world, seed, chunkX, chunkZ, ground, badlands)
            : below(world, seed, chunkX, chunkZ, ground);
        if (start != null) return start;
        return mesa ? below(world, seed, chunkX, chunkZ, ground)
            : inBadlands(world, seed, chunkX, chunkZ, ground, badlands);
    }

    private static StructureStart below(World world, long seed, int chunkX, int chunkZ, GroundStructures ground) {
        PieceRandom random = random(seed, chunkX, chunkZ);
        StructureStart start = new StructureMineshaftStart(world, random, chunkX, chunkZ);
        random.takeBackHeight(start);
        random.moveBelowSea(start);
        StructureComponent room = room(start);
        moveEntrances(room, room.getBoundingBox().minY - MADE_AT);
        return allowed("mineshaft", start, ground) ? start : null;
    }

    /** With their middle between the level of the sea and the ground. */
    private static StructureStart inBadlands(World world, long seed, int chunkX, int chunkZ, GroundStructures ground,
        Maker maker) {
        PieceRandom random = random(seed, chunkX, chunkZ);
        StructureStart start = maker.make(world, random, chunkX, chunkZ);
        boolean old = start.getClass() == StructureMineshaftStart.class;
        if (old) random.takeBackHeight(start);
        StructureBoundingBox box = start.getBoundingBox();
        int surface = ground.ground
            .surface(box.minX + (box.maxX - box.minX + 1) / 2, box.minZ + (box.maxZ - box.minZ + 1) / 2);
        int middle = surface <= GroundStructures.SEA_LEVEL ? GroundStructures.SEA_LEVEL
            : GroundStructures.SEA_LEVEL + random.nextInt(surface - GroundStructures.SEA_LEVEL + 1);
        int up = middle - (box.minY + (box.maxY - box.minY + 1) / 2);
        PieceRandom.move(start, up);
        StructureComponent room = room(start);
        // those of Et Futurum Chrono were moved with their room before
        moveEntrances(room, old ? room.getBoundingBox().minY - MADE_AT : up);
        return allowed("mineshaft_mesa", start, ground) ? start : null;
    }

    private static PieceRandom random(long seed, int chunkX, int chunkZ) {
        PieceRandom random = new PieceRandom(seed, chunkX, chunkZ, false);
        random.nextDouble(); // nothing depends on it any more
        return random;
    }

    private static boolean allowed(String structure, StructureStart start, GroundStructures ground) {
        return ground.allowsGround(
            structure,
            (start.func_143019_e() << 4) + 8,
            room(start).getBoundingBox().minY,
            start.func_143018_f() << 4);
    }

    private static StructureComponent room(StructureStart start) {
        return (StructureComponent) start.getComponents()
            .get(0);
    }

    /** The openings in the walls of the first room, which 1.7.10 forgets when it moves a mineshaft. */
    private static void moveEntrances(StructureComponent room, int up) {
        for (Field field : room.getClass()
            .getDeclaredFields()) {
            if (!List.class.isAssignableFrom(field.getType())) continue;
            try {
                field.setAccessible(true);
                for (Object box : (List<?>) field.get(room)) ((StructureBoundingBox) box).offset(0, up, 0);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static StructureStart mesaStart(World world, Random random, int chunkX, int chunkZ) {
        try {
            Constructor<? extends StructureStart> maker = (Constructor<? extends StructureStart>) Class
                .forName(CHRONO + "StructureMesaMineshaftStart")
                .getConstructor(World.class, Random.class, int.class, int.class);
            return maker.newInstance(world, random, chunkX, chunkZ);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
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

    /** Those on the ground of 26.4 are built with the features of a chunk, see {@link #decorate}. */
    private boolean isOnGround() {
        if (!this.asked) {
            this.asked = true;
            this.ground = Structures.onGround(this.worldObj);
        }
        return this.ground != null;
    }

    /**
     * Builds what the mineshafts have in the chunk of a decoration.
     *
     * @param seed of the decoration of the chunk
     */
    void decorate(IDeepRegion region, Structures.Flow flow, BlockWriter writer, long seed) {
        int chunkX = region.centerChunkX();
        int chunkZ = region.centerChunkZ();
        if (!this.isOnGround() || this.ground.ground.isOld(chunkX, chunkZ)) return;
        super.hasStructureAt(0, 0, 0);
        List<StructureStart> near = new ArrayList<>();
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        for (int x = chunkX - StartPlans.RANGE; x <= chunkX + StartPlans.RANGE; x++)
            for (int z = chunkZ - StartPlans.RANGE; z <= chunkZ + StartPlans.RANGE; z++) {
                StructureStart start = (StructureStart) this.structureMap.get(ChunkCoordIntPair.chunkXZ2Int(x, z));
                // Crucible does not save them
                if (start == null) start = this.plans.at(x, z);
                if (start != null && start.getBoundingBox()
                    .intersectsWith(minX, minZ, minX + 15, minZ + 15)) near.add(start);
            }
        if (near.isEmpty()) return;
        near.sort(
            Comparator.comparingInt(
                start -> -slot(ChunkCoordIntPair.chunkXZ2Int(start.func_143019_e(), start.func_143018_f()))));
        DecorationLevel level = new DecorationLevel(writer, region, flow).only(chunkX, chunkZ);
        int[] floors = new int[256];
        for (int i = 0; i < 256; i++) floors[i] = level.floor(minX + (i >> 4), minZ + (i & 15));
        MineshaftPiece.DarkTest dark = (x, y, z) -> this.ground.ground.biome(x, y, z) == OverworldBiome.DEEP_DARK;
        FeatureRandom random = new FeatureRandom();
        for (boolean badlands : new boolean[] { false, true }) {
            random.setFeatureSeed(seed, badlands ? INDEX_MESA : INDEX, STEP);
            for (StructureStart start : near) {
                if (isInBadlands(start) != badlands) continue;
                boolean news = false;
                for (MineshaftPiece piece : this.pieces.computeIfAbsent(
                    start,
                    s -> MineshaftPiece
                        .of(s.getComponents(), badlands ? MineshaftPiece.Wood.DARK_OAK : MineshaftPiece.Wood.OAK)))
                    if (piece.box.intersects(minX, minZ, minX + 15, minZ + 15))
                        news |= piece.build(level, floors, dark, random);
                if (news) this.plans.save(start, this.func_143025_a());
            }
        }
    }

    /**
     * Where the game keeps a start in the set of those of a chunk ({@code LongOpenHashSet} with 32 places), which it
     * goes through from the last one. It counts where two mineshafts cross.
     */
    private static int slot(long key) {
        long h = key * 0x9E3779B97F4A7C15L;
        h ^= h >>> 32;
        return (int) (h ^ h >>> 16) & 31;
    }

    @Override
    public boolean generateStructuresInChunk(World world, Random random, int chunkX, int chunkZ) {
        if (this.isOnGround()) return false;
        int x = (chunkX << 4) + 8;
        int z = (chunkZ << 4) + 8;
        super.hasStructureAt(0, 0, 0);
        return this.buildIn(new StructureBoundingBox(x, 0, z, x + 15, 255, z + 15), random);
    }

    @Override
    public void build(StructureBoundingBox area, Random random) {
        if (this.isOnGround()) return;
        super.hasStructureAt(0, 0, 0);
        this.buildIn(area, random);
    }

    @SuppressWarnings("unchecked")
    private boolean buildIn(StructureBoundingBox area, Random random) {
        return this.plans.build(this.structureMap.values(), this.func_143025_a(), area, random);
    }
}
