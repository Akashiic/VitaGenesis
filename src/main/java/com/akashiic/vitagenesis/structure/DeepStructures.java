package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.feature.CaveBiomes;
import com.akashiic.vitagenesis.feature.CaveFeatures;
import com.akashiic.vitagenesis.nether.noise.FeatureRandom;
import com.akashiic.vitagenesis.overworld.OverworldGeneration;
import com.akashiic.vitagenesis.terrain.DeepCaves;
import com.google.gson.JsonObject;

/**
 * Ancient cities and trial chambers in the deep layer of one world. A function of the seed, the biomes and the
 * settings: every chunk finds the structures around it again, so nothing is saved and the order of the chunks does not
 * matter.
 * Where the ground is that of 26.4 they are too, up to above 0, except next to older chunks. Main thread only.
 */
public final class DeepStructures {

    /** The floor that both structures are made for. */
    static final int FLOOR = -64;
    private static final int CITY_Y = -27;
    // 26.4 draws -40..-20; these are the heights that leave room below the seal
    private static final int CHAMBERS_MIN_Y = -40;
    private static final int CHAMBERS_MAX_Y = -30;
    private static final int CHAMBERS_PADDING = 10;
    private static final int CACHE = 256;
    private static final StructureKind[] KINDS = { StructureKind.ANCIENT_CITY, StructureKind.TRIAL_CHAMBERS };

    private final World world;
    private final long seed;
    private final int minY;
    private final CaveFeatures features;
    private final GameData data;
    private final BlockWriter writer;
    /** Null while the ground of the world is not that of 26.4. */
    private GroundStructures onGround;
    private final Map<Long, Start> starts = new LinkedHashMap<Long, Start>(CACHE, 0.75F, true) {

        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Start> eldest) {
            return this.size() > CACHE;
        }
    };

    DeepStructures(World world, int minY, CaveFeatures features, GameData data, BlockWriter writer) {
        this.world = world;
        this.seed = world.getSeed();
        this.minY = minY;
        this.features = features;
        this.data = data;
        this.writer = writer;
    }

    /** The structures of a kind that reach a chunk, or the ground {@code margin} blocks around it. */
    private List<Start> near(StructureKind kind, int chunkX, int chunkZ, int margin, int ceiling) {
        List<Start> found = new ArrayList<>();
        if (!Structures.enabled(kind)) return found;
        int x = chunkX << 4;
        int z = chunkZ << 4;
        kind.grid.near(this.seed, chunkX, chunkZ, StructureKind.REACH + 1, (sx, sz) -> {
            Start s = this.start(kind, sx, sz, ceiling);
            if (s != null && s.box.intersects(x - margin, z - margin, x + 15 + margin, z + 15 + margin)) found.add(s);
        });
        return found;
    }

    private Start start(StructureKind kind, int chunkX, int chunkZ, int ceiling) {
        long key = (chunkX & 0xFFFFFFFL) << 32 | (chunkZ & 0xFFFFFFFL) << 4 | kind.ordinal();
        if (this.starts.containsKey(key)) return this.starts.get(key);
        GroundStructures ground = this.onGround();
        Start start = ground == null ? this.plan(kind, chunkX, chunkZ, ceiling)
            : this.planOnGround(ground, kind, chunkX, chunkZ, ceiling);
        this.starts.put(key, start);
        return start;
    }

    private GroundStructures onGround() {
        if (this.onGround == null) {
            OverworldGround ground = OverworldGeneration.ground(this.world);
            if (ground != null) this.onGround = new GroundStructures(this.seed, this.data, ground);
        }
        return this.onGround;
    }

    /** Next to old chunks the structure that is or will be below them, and else the one of 26.4. */
    private Start planOnGround(GroundStructures ground, StructureKind kind, int chunkX, int chunkZ, int ceiling) {
        Start start = ground.plan(kind, chunkX, chunkZ);
        if (!near(ground.ground, chunkX, chunkZ)) return start;
        Start old = this.plan(kind, chunkX, chunkZ, ceiling);
        return touches(ground.ground, start) || touches(ground.ground, old) ? old : start;
    }

    private static boolean near(OverworldGround ground, int chunkX, int chunkZ) {
        for (int x = chunkX - StructureKind.REACH; x <= chunkX + StructureKind.REACH; x++)
            for (int z = chunkZ - StructureKind.REACH; z <= chunkZ + StructureKind.REACH; z++)
                if (ground.isOld(x, z)) return true;
        return false;
    }

    private static boolean touches(OverworldGround ground, Start start) {
        if (start == null) return false;
        Box box = start.box.grown(GroundBeard.REACH);
        for (int x = box.minX >> 4; x <= box.maxX >> 4; x++)
            for (int z = box.minZ >> 4; z <= box.maxZ >> 4; z++) if (ground.isOld(x, z)) return true;
        return false;
    }

    /** Adds what the structures around a chunk do to the ground of 26.4. */
    void shape(GroundBeard beard, int chunkX, int chunkZ, int ceiling) {
        for (StructureKind kind : KINDS) for (Start start : this.near(kind, chunkX, chunkZ, GroundBeard.REACH, ceiling))
            beard.add(start, GroundStructures.adaptation(kind));
    }

    /** Writes what is above 0 into a chunk with the ground of 26.4 that was made just now. */
    void placeAbove(Chunk chunk, int ceiling) {
        GroundStructures ground = this.onGround();
        if (ground == null || ground.ground.isOld(chunk.xPosition, chunk.zPosition)) return;
        ChunkLevel level = null;
        for (StructureKind kind : KINDS)
            for (Start start : this.near(kind, chunk.xPosition, chunk.zPosition, 0, ceiling)) {
                if (start.box.maxY < 0) continue;
                if (level == null) level = new ChunkLevel(this.writer, this.world, chunk);
                start.place(
                    level,
                    level.area,
                    StructureGrid.random(this.seed ^ start.chunkX, chunk.xPosition, chunk.zPosition));
            }
        if (level != null) level.finish();
    }

    private Start plan(StructureKind kind, int chunkX, int chunkZ, int ceiling) {
        boolean city = kind == StructureKind.ANCIENT_CITY;
        Random random = StructureGrid.random(this.seed, chunkX, chunkZ);
        int y = city ? CITY_Y : CHAMBERS_MIN_Y + random.nextInt(CHAMBERS_MAX_Y - CHAMBERS_MIN_Y + 1);
        JsonObject json = this.data.object("worldgen/structure/" + kind.id);
        List<PoolPiece> pieces = JigsawAssembler.assemble(
            this.data,
            json,
            chunkX << 4,
            y,
            chunkZ << 4,
            this.seed,
            random,
            new JigsawAssembler.Limits(city ? this.minY + 1 : this.minY + CHAMBERS_PADDING, ceiling, !city),
            (x, z) -> { throw new IllegalStateException("structure below 0 asks for the surface"); });
        if (pieces == null || pieces.isEmpty()) return null;
        Box centre = pieces.get(0).box;
        int biome = this.features.caveBiome(
            this.world,
            (centre.minX + centre.maxX) / 2,
            (centre.minY + centre.maxY) / 2,
            (centre.minZ + centre.maxZ) / 2);
        if ((biome == CaveBiomes.DEEP_DARK) != city) return null;
        return new Start(kind, chunkX, chunkZ, pieces);
    }

    /** What the structures and the deep dark do to the terrain of a chunk. */
    public DeepCaves.Shaper shaper(int chunkX, int chunkZ, int ceiling) {
        Beard beard = new Beard(chunkX, chunkZ);
        for (Start s : this.near(StructureKind.ANCIENT_CITY, chunkX, chunkZ, Beard.REACH, ceiling))
            beard.add(s, Beard.Shape.BOX);
        for (Start s : this.near(StructureKind.TRIAL_CHAMBERS, chunkX, chunkZ, Beard.REACH, ceiling))
            beard.add(s, Beard.Shape.ENCAPSULATE);
        boolean shapes = !beard.isEmpty();
        return new DeepCaves.Shaper() {

            @Override
            public boolean shapes() {
                return shapes;
            }

            @Override
            public double density(int x, int y, int z) {
                return beard.density(x, y, z);
            }

            @Override
            public boolean dry(int x, int z) {
                return DeepStructures.this.features.deepDarkClimate(x, z);
            }
        };
    }

    /** Writes the part of the structures of a kind that is in the centre chunk of the region. */
    public void place(StructureKind kind, IDeepRegion region, int ceiling, Random random) {
        int cx = region.centerChunkX();
        int cz = region.centerChunkZ();
        RegionLevel level = null;
        GroundStructures ground = this.onGround();
        // the rest went into the chunk with its ground
        int top = ground == null || ground.ground.isOld(cx, cz) ? ceiling : -1;
        for (Start s : this.near(kind, cx, cz, 0, ceiling)) {
            if (level == null) level = new RegionLevel(this.writer, region, top, kind != StructureKind.TRIAL_CHAMBERS);
            s.place(level, level.area, random);
        }
    }

    /** The same with the random numbers of 26.4, for its ground. */
    public void place(StructureKind kind, IDeepRegion region, int ceiling, long decorationSeed) {
        int cx = region.centerChunkX();
        int cz = region.centerChunkZ();
        List<Start> starts = this.near(kind, cx, cz, 0, ceiling);
        if (starts.isEmpty()) return;
        // the rest went into the chunk with its ground
        RegionLevel level = new RegionLevel(this.writer, region, -1, kind != StructureKind.TRIAL_CHAMBERS);
        FeatureRandom random = new FeatureRandom();
        for (Start start : starts) {
            random.setFeatureSeed(decorationSeed, this.data.number(start.structure), kind.step());
            int[] reference = start.reference();
            for (Piece piece : start.pieces) {
                if (!piece.box.intersectsChunk(cx, cz)) continue;
                piece.place(level, reference, random);
                level.drawLoot(random);
            }
        }
    }

    /** The structure a position is in, or null. */
    StructureKind at(int x, int y, int z, int ceiling) {
        for (StructureKind kind : KINDS) for (Start s : this.near(kind, x >> 4, z >> 4, 0, ceiling))
            // a city keeps monsters out of its whole box, chambers only out of their rooms
            if (kind == StructureKind.ANCIENT_CITY ? s.box.contains(x, y, z) : s.inside(x, y, z)) return kind;
        return null;
    }

    /** The space of the structure of a kind that starts at a place of its grid, or null. */
    Box located(StructureKind kind, int chunkX, int chunkZ) {
        Start start = this.start(kind, chunkX, chunkZ, Structures.ceiling());
        return start == null ? null : start.box;
    }

    /** The nearest structure of a kind: {x, y, z} of its middle, or null. */
    int[] locate(StructureKind kind, int x, int z, int ceiling, int cells) {
        int[] best = null;
        double nearest = Double.MAX_VALUE;
        int cellX = Math.floorDiv(x >> 4, kind.grid.spacing);
        int cellZ = Math.floorDiv(z >> 4, kind.grid.spacing);
        for (int cx = cellX - cells; cx <= cellX + cells; cx++)
            for (int cz = cellZ - cells; cz <= cellZ + cells; cz++) {
                int[] at = kind.grid.start(this.seed, cx, cz);
                double distance = Math.pow((at[0] << 4) - x, 2) + Math.pow((at[1] << 4) - z, 2);
                if (distance >= nearest) continue;
                Start s = this.start(kind, at[0], at[1], ceiling);
                if (s == null) continue;
                nearest = distance;
                Box b = s.pieces.get(0).box;
                best = new int[] { (b.minX + b.maxX) / 2, b.minY, (b.minZ + b.maxZ) / 2 };
            }
        return best;
    }
}
