package com.akashiic.vitagenesis.structure;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.structure.MapGenMineshaft;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureMineshaftStart;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraftforge.common.BiomeDictionary;

import com.akashiic.vitagenesis.noise.LegacyRandom;

/**
 * The mineshafts on the ground of 26.4: its places, and its plans made of the pieces of 1.7.10, or of Et Futurum Chrono
 * in the badlands.
 */
final class Mineshafts extends MapGenMineshaft implements OldStructures.Deep {

    private static final String CHRONO = "ganymedes01.etfuturum.world.structure.";
    private static final double FREQUENCY = 0.004D;
    /** Any chunk may have one. */
    static final StructureGrid EVERYWHERE = new StructureGrid(0, 1, 0, false);
    /** The height the pieces are made at. */
    private static final int MADE_AT = 50;

    private final StartPlans plans;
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
        if (!this.asked) {
            this.asked = true;
            this.ground = Structures.onGround(this.worldObj);
        }
        if (this.ground != null) return plan(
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

    @Override
    public boolean generateStructuresInChunk(World world, Random random, int chunkX, int chunkZ) {
        int x = (chunkX << 4) + 8;
        int z = (chunkZ << 4) + 8;
        super.hasStructureAt(0, 0, 0);
        return this.buildIn(new StructureBoundingBox(x, 0, z, x + 15, 255, z + 15), random);
    }

    @Override
    public void build(StructureBoundingBox area, Random random) {
        super.hasStructureAt(0, 0, 0);
        this.buildIn(area, random);
    }

    @SuppressWarnings("unchecked")
    private boolean buildIn(StructureBoundingBox area, Random random) {
        return this.plans.build(this.structureMap.values(), this.func_143025_a(), area, random);
    }
}
