package com.akashiic.vitagenesis.structure;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.MapGenStructureData;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureStart;

import com.akashiic.vitagenesis.overworld.OverworldGeneration;

/**
 * Where a generator of 1.7.10 starts its structures on the ground of 26.4: nowhere in the way of an old chunk, which
 * would keep them cut in two. A plan depends on nothing but the seed and the old chunks, so it can be made at any time.
 */
final class StartPlans {

    interface Planner {

        /** @return null if there is none */
        StructureStart plan(int chunkX, int chunkZ);
    }

    private static final int KEPT = 4096;
    /** Chunks a generator looks around ({@code MapGenBase.range}). */
    static final int RANGE = 8;

    private final World world;
    private final Planner planner;
    private final Map<Long, StructureStart> plans = new LinkedHashMap<Long, StructureStart>(256, 0.75F, true) {

        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, StructureStart> eldest) {
            return this.size() > KEPT;
        }
    };
    /** The saved starts that are what is planned there now, or that stand in old chunks. */
    private final Set<Long> valid = new HashSet<>();

    StartPlans(World world, Planner planner) {
        this.world = world;
        this.planner = planner;
    }

    StructureStart at(int chunkX, int chunkZ) {
        long key = ChunkCoordIntPair.chunkXZ2Int(chunkX, chunkZ);
        if (this.plans.containsKey(key)) return this.plans.get(key);
        StructureStart start = this.planner.plan(chunkX, chunkZ);
        if (start != null && this.touchesOld(start.getBoundingBox())) start = null;
        this.plans.put(key, start);
        return start;
    }

    /**
     * Removes the saved starts around a chunk that belonged to a ground that is gone: none of their chunks is left, and
     * nothing is planned there now.
     */
    void clean(Map<Long, StructureStart> saved, int chunkX, int chunkZ) {
        for (int x = chunkX - RANGE; x <= chunkX + RANGE; x++) for (int z = chunkZ - RANGE; z <= chunkZ + RANGE; z++) {
            long key = ChunkCoordIntPair.chunkXZ2Int(x, z);
            StructureStart start = saved.get(key);
            if (start == null || !this.valid.add(key) || this.touchesOld(start.getBoundingBox())) continue;
            StructureStart plan = this.at(x, z);
            if (plan != null && same(plan.getBoundingBox(), start.getBoundingBox())) continue;
            saved.remove(key);
            this.valid.remove(key);
        }
    }

    private static boolean same(StructureBoundingBox a, StructureBoundingBox b) {
        return a.minX == b.minX && a.minY == b.minY
            && a.minZ == b.minZ
            && a.maxX == b.maxX
            && a.maxY == b.maxY
            && a.maxZ == b.maxZ;
    }

    private boolean touchesOld(StructureBoundingBox box) {
        OverworldGround ground = OverworldGeneration.ground(this.world);
        for (int x = box.minX >> 4; x <= box.maxX >> 4; x++)
            for (int z = box.minZ >> 4; z <= box.maxZ >> 4; z++) if (ground.isOld(x, z)) return true;
        return false;
    }

    /** The ones of 1.7.10 ask the world and draw their own pieces, so this fills one as it is done for a saved one. */
    @SuppressWarnings("unchecked")
    static StructureStart start(StructureStart empty, int chunkX, int chunkZ, List<StructureComponent> pieces) {
        StructureBoundingBox box = new StructureBoundingBox(
            pieces.get(0)
                .getBoundingBox());
        for (StructureComponent piece : pieces) box.expandTo(piece.getBoundingBox());
        NBTTagCompound data = new NBTTagCompound();
        data.setInteger("ChunkX", chunkX);
        data.setInteger("ChunkZ", chunkZ);
        data.setTag("BB", box.func_151535_h());
        empty.func_143020_a(null, data);
        empty.getComponents()
            .addAll(pieces);
        return empty;
    }

    /** Gives a random the state that the generators of 1.7.10 have for a chunk when they look whether one starts. */
    void seed(Random random, int chunkX, int chunkZ) {
        long seed = this.world.getSeed();
        random.setSeed(seed);
        long x = random.nextLong();
        long z = random.nextLong();
        random.setSeed(chunkX * x ^ chunkZ * z ^ seed);
        random.nextInt();
    }

    /** Saves what the pieces of a structure remember, if the server keeps anything of them. */
    void save(StructureStart start, String name) {
        MapGenStructureData data = (MapGenStructureData) this.world.perWorldStorage
            .loadData(MapGenStructureData.class, name);
        if (data != null) save(start, data);
    }

    private static void save(StructureStart start, MapGenStructureData data) {
        int x = start.func_143019_e();
        int z = start.func_143018_f();
        data.func_143043_a(start.func_143021_a(x, z), x, z);
        data.markDirty();
    }

    /**
     * Builds what the structures have in an area, and saves what their pieces remember, unless the server keeps nothing
     * of them: Spigot, and so Crucible, never does of mineshafts.
     *
     * @param name of the saved data
     * @return whether there was anything
     */
    boolean build(Iterable<StructureStart> starts, String name, StructureBoundingBox area, Random random) {
        MapGenStructureData data = null;
        boolean built = false;
        for (StructureStart start : starts) {
            if (!start.getBoundingBox()
                .intersectsWith(area)) continue;
            // a piece with a fluid at its border leaves out this part and not, as in 1.7.10, all that follows
            for (Object o : start.getComponents()) {
                StructureComponent piece = (StructureComponent) o;
                if (piece.getBoundingBox()
                    .intersectsWith(area)) piece.addComponentParts(this.world, random, area);
            }
            if (!built)
                data = (MapGenStructureData) this.world.perWorldStorage.loadData(MapGenStructureData.class, name);
            built = true;
            if (data != null) save(start, data);
        }
        return built;
    }
}
