package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.minecraft.block.material.Material;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.structure.MapGenVillage;

import com.akashiic.vitagenesis.StructureConfig;
import com.akashiic.vitagenesis.VitaGenesis;
import com.google.gson.JsonObject;

/**
 * Mansions, pillager outposts and bastion remnants of one dimension. They are written into chunks right after the
 * generator of the world made them and before they are populated, chunk by chunk, and never into a chunk that existed
 * before: a structure starts only if none of its chunks does. Main thread only.
 */
final class SurfaceStructures {

    /** Blocks around an outpost over which the ground is sloped towards it. */
    static final int SLOPE = 6;
    private static final int MANSION_MIN_Y = 60;
    private static final int OUTPOST_ONE_OF = 5;
    private static final int BASTION_Y = 33;
    /** Weights of fortresses and bastions; the fortresses are those of 1.7.10. */
    private static final int FORTRESS = 2;
    private static final int BASTION = 3;
    /** Chunks between an outpost and a village, or a bastion and a fortress. */
    private static final int DISTANCE = 10;
    private static final int VILLAGE_SPACING = 32;
    private static final int VILLAGE_SEPARATION = 8;
    private static final int VILLAGE_SALT = 10387312;
    private static final int MAX_HEIGHTS = 64;

    private final WorldServer world;
    private final long seed;
    private final GameData data;
    private final BlockWriter writer;
    private final StructureData decisions;
    private final StructureKind[] kinds;
    private final Map<String, Start> starts = new HashMap<>();
    /** Ground of chunks as the generator of the world makes them. */
    private final Map<Long, int[]> heights = new HashMap<>();

    SurfaceStructures(WorldServer world, GameData data, BlockWriter writer, StructureKind... kinds) {
        this.world = world;
        this.seed = world.getSeed();
        this.data = data;
        this.writer = writer;
        this.kinds = kinds;
        this.decisions = StructureData.of(world);
    }

    boolean has(StructureKind kind) {
        return Arrays.asList(this.kinds)
            .contains(kind);
    }

    /** A chunk that the generator of the world has just made. */
    void generate(Chunk chunk) {
        ChunkLevel level = null;
        for (StructureKind kind : this.kinds) {
            if (!Structures.enabled(kind)) continue;
            int margin = kind == StructureKind.PILLAGER_OUTPOST ? SLOPE : 0;
            List<int[]> near = new ArrayList<>();
            kind.grid.near(
                this.seed,
                chunk.xPosition,
                chunk.zPosition,
                StructureKind.REACH,
                (x, z) -> near.add(new int[] { x, z }));
            for (int[] at : near) {
                Start start = this.start(kind, at[0], at[1], chunk);
                if (start == null || !start.box.grown(margin)
                    .intersectsChunk(chunk.xPosition, chunk.zPosition)) continue;
                if (level == null) level = new ChunkLevel(this.writer, this.world, chunk);
                this.place(start, level, chunk);
            }
        }
        if (level != null) level.finish();
    }

    private void place(Start start, ChunkLevel level, Chunk chunk) {
        level.measure();
        if (start.kind == StructureKind.PILLAGER_OUTPOST) {
            this.slope(start, level);
            level.measure();
        }
        start
            .place(level, level.area, StructureGrid.random(this.seed ^ start.chunkX, chunk.xPosition, chunk.zPosition));
        if (start.kind == StructureKind.MANSION) foundation(start, level);
    }

    /** Ground under the pieces that stand on it, and slopes around them. */
    private void slope(Start start, ChunkLevel level) {
        for (int i = 0; i < 256; i++) {
            int x = level.area.minX + (i & 15);
            int z = level.area.minZ + (i >> 4);
            int nearest = SLOPE + 1;
            int height = 0;
            for (Piece piece : start.pieces) {
                PoolPiece p = (PoolPiece) piece;
                if (!p.element.rigid) continue;
                int dx = Math.max(0, Math.max(p.box.minX - x, x - p.box.maxX));
                int dz = Math.max(0, Math.max(p.box.minZ - z, z - p.box.maxZ));
                int distance = Math.max(dx, dz);
                int ground = p.box.minY + p.groundLevelDelta;
                if (distance > nearest || distance == nearest && ground >= height) continue;
                nearest = distance;
                height = ground;
            }
            if (nearest <= SLOPE) level.slope(x, z, height, nearest);
        }
    }

    /** Cobblestone from the lowest floor of a mansion down to the ground. */
    private static void foundation(Start start, ChunkLevel level) {
        int bottom = start.box.minY;
        ModernState cobblestone = ModernState.parse("cobblestone");
        for (int i = 0; i < 256; i++) {
            int x = level.area.minX + (i & 15);
            int z = level.area.minZ + (i >> 4);
            if (level.block(x, bottom, z)
                .getMaterial() == Material.air || !start.inside(x, bottom, z)) continue;
            for (int y = bottom - 1; y > 1; y--) {
                Material m = level.block(x, y, z)
                    .getMaterial();
                if (m != Material.air && !m.isLiquid()) break;
                level.set(x, y, z, cobblestone, null);
            }
        }
    }

    private Start start(StructureKind kind, int chunkX, int chunkZ, Chunk current) {
        String key = kind.id + " " + chunkX + " " + chunkZ;
        if (this.starts.containsKey(key)) return this.starts.get(key);
        boolean decided = this.decisions.decided(kind, chunkX, chunkZ);
        Start start = null;
        if (!decided || this.decisions.box(kind, chunkX, chunkZ) != null) {
            start = this.plan(kind, chunkX, chunkZ);
            if (!decided) {
                if (start != null && !this.free(start, current)) start = null;
                this.decisions.decide(kind, chunkX, chunkZ, start == null ? null : start.box);
                // chunks are saved at other times than this data: a crash must not forget a structure that was begun
                if (start != null) this.world.perWorldStorage.saveAllData();
            } else if (start == null) {
                VitaGenesis.LOG.warn(
                    "The {} at chunk {}, {} cannot be planned again: the settings of the world generation changed",
                    kind.id,
                    chunkX,
                    chunkZ);
            }
        }
        this.starts.put(key, start);
        return start;
    }

    /** @param current the chunk that is being made now, or null */
    private boolean free(Start start, Chunk current) {
        ChunkProviderServer provider = this.world.theChunkProviderServer;
        AnvilChunkLoader saved = provider.currentChunkLoader instanceof AnvilChunkLoader
            ? (AnvilChunkLoader) provider.currentChunkLoader
            : null;
        Box box = start.kind == StructureKind.PILLAGER_OUTPOST ? start.box.grown(SLOPE) : start.box;
        for (int x = box.minX >> 4; x <= box.maxX >> 4; x++) for (int z = box.minZ >> 4; z <= box.maxZ >> 4; z++) {
            if (current != null && x == current.xPosition && z == current.zPosition) continue;
            if (provider.chunkExists(x, z) || saved != null && saved.chunkExists(this.world, x, z)) return false;
        }
        return true;
    }

    private Start plan(StructureKind kind, int chunkX, int chunkZ) {
        List<? extends Piece> pieces;
        switch (kind) {
            case MANSION:
                pieces = this.mansion(chunkX, chunkZ);
                break;
            case PILLAGER_OUTPOST:
                pieces = this.outpost(chunkX, chunkZ);
                break;
            case BASTION:
                pieces = this.bastion(chunkX, chunkZ);
                break;
            default:
                throw new IllegalArgumentException(kind.id);
        }
        return pieces == null || pieces.isEmpty() ? null : new Start(kind, chunkX, chunkZ, pieces);
    }

    private List<? extends Piece> mansion(int chunkX, int chunkZ) {
        int x = (chunkX << 4) + 7;
        int z = (chunkZ << 4) + 7;
        if (!this.biome(x, z, StructureConfig.mansionBiomes)) return null;
        Random random = StructureGrid.random(this.seed, chunkX, chunkZ);
        Rotation rotation = Rotation.random(random);
        int dx = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.CLOCKWISE_180 ? -5 : 5;
        int dz = rotation == Rotation.COUNTERCLOCKWISE_90 || rotation == Rotation.CLOCKWISE_180 ? -5 : 5;
        int y = Math.min(
            Math.min(this.ground(x, z), this.ground(x, z + dz)),
            Math.min(this.ground(x + dx, z), this.ground(x + dx, z + dz))) - 1;
        return y < MANSION_MIN_Y ? null : Mansion.plan(this.data, x, y, z, rotation, random);
    }

    private List<? extends Piece> outpost(int chunkX, int chunkZ) {
        if (!StructureGrid.rare(this.seed, chunkX, chunkZ, OUTPOST_ONE_OF)
            || !this.biome((chunkX << 4) + 8, (chunkZ << 4) + 8, StructureConfig.outpostBiomes)
            || this.village(chunkX, chunkZ)) return null;
        return this.jigsaw(StructureKind.PILLAGER_OUTPOST, chunkX, chunkZ, 0, 255);
    }

    private List<? extends Piece> bastion(int chunkX, int chunkZ) {
        if (StructureGrid.random(this.seed, chunkX, chunkZ)
            .nextInt(FORTRESS + BASTION) < FORTRESS || this.fortress(chunkX, chunkZ)
            || this.biome((chunkX << 4) + 8, (chunkZ << 4) + 8, StructureConfig.noBastionBiomes)) return null;
        return this.jigsaw(StructureKind.BASTION, chunkX, chunkZ, BASTION_Y, 126);
    }

    private List<PoolPiece> jigsaw(StructureKind kind, int chunkX, int chunkZ, int y, int maxY) {
        JsonObject json = this.data.object("worldgen/structure/" + kind.id);
        return JigsawAssembler.assemble(
            this.data,
            json,
            chunkX << 4,
            y,
            chunkZ << 4,
            this.seed,
            StructureGrid.random(this.seed, chunkX, chunkZ),
            new JigsawAssembler.Limits(1, maxY, false),
            this::ground);
    }

    private boolean biome(int x, int z, String[] names) {
        BiomeGenBase biome = this.world.getWorldChunkManager()
            .getBiomeGenAt(x, z);
        return biome != null && names != null
            && Arrays.asList(names)
                .contains(biome.biomeName);
    }

    /** Whether a village of 1.7.10 may start within {@link #DISTANCE} chunks. */
    private boolean village(int chunkX, int chunkZ) {
        boolean[] found = { false };
        new StructureGrid(VILLAGE_SALT, VILLAGE_SPACING, VILLAGE_SEPARATION, false).near(
            this.seed,
            chunkX,
            chunkZ,
            DISTANCE,
            (x, z) -> found[0] |= this.world.getWorldChunkManager()
                .areBiomesViable((x << 4) + 8, (z << 4) + 8, 0, MapGenVillage.villageSpawnBiomes));
        return found[0];
    }

    /** Whether a fortress of 1.7.10 starts within {@link #DISTANCE} chunks. */
    private boolean fortress(int chunkX, int chunkZ) {
        for (int x = chunkX - DISTANCE >> 4; x <= chunkX + DISTANCE >> 4; x++)
            for (int z = chunkZ - DISTANCE >> 4; z <= chunkZ + DISTANCE >> 4; z++) {
                Random random = new Random(x ^ z << 4 ^ this.seed);
                random.nextInt();
                if (random.nextInt(3) != 0) continue;
                int fx = (x << 4) + 4 + random.nextInt(8);
                int fz = (z << 4) + 4 + random.nextInt(8);
                if (Math.abs(fx - chunkX) <= DISTANCE && Math.abs(fz - chunkZ) <= DISTANCE) return true;
            }
        return false;
    }

    /** Y of the first free block above the ground, in a chunk that may not exist: made for this and thrown away. */
    private int ground(int x, int z) {
        long key = ChunkCoordIntPair.chunkXZ2Int(x >> 4, z >> 4);
        int[] ground = this.heights.get(key);
        if (ground == null) {
            IChunkProvider generator = this.world.theChunkProviderServer.currentChunkProvider;
            Chunk chunk = generator.provideChunk(x >> 4, z >> 4);
            ground = new int[256];
            for (int i = 0; i < 256; i++) ground[i] = ChunkLevel.ground(chunk, i & 15, i >> 4);
            if (this.heights.size() >= MAX_HEIGHTS) this.heights.clear();
            this.heights.put(key, ground);
        }
        return ground[(z & 15) << 4 | x & 15];
    }

    /** The structure whose box has a position, among those near enough to be known. */
    StructureKind at(int x, int y, int z) {
        for (StructureKind kind : this.kinds) {
            boolean[] found = { false };
            kind.grid.near(this.seed, x >> 4, z >> 4, StructureKind.REACH, (cx, cz) -> {
                Box box = this.decisions.box(kind, cx, cz);
                if (box != null && box.contains(x, y, z)) found[0] = true;
            });
            if (found[0]) return kind;
        }
        return null;
    }

    /** Whether one of the structures reaches into an area. */
    boolean touches(int x0, int z0, int x1, int z1) {
        boolean[] found = { false };
        for (StructureKind kind : this.kinds)
            kind.grid.near(this.seed, x0 >> 4, z0 >> 4, StructureKind.REACH + 2, (cx, cz) -> {
                Box box = this.decisions.box(kind, cx, cz);
                if (box != null && box.intersects(x0, z0, x1, z1)) found[0] = true;
            });
        return found[0];
    }

    /**
     * The nearest structure of a kind that exists, or that would be built if its chunks do not exist yet: {x, y, z} of
     * its first piece, or null.
     */
    int[] locate(StructureKind kind, int x, int z, int cells) {
        int[] best = null;
        double nearest = Double.MAX_VALUE;
        int cellX = Math.floorDiv(x >> 4, kind.grid.spacing);
        int cellZ = Math.floorDiv(z >> 4, kind.grid.spacing);
        for (int cx = cellX - cells; cx <= cellX + cells; cx++)
            for (int cz = cellZ - cells; cz <= cellZ + cells; cz++) {
                int[] at = kind.grid.start(this.seed, cx, cz);
                double distance = Math.pow((at[0] << 4) - x, 2) + Math.pow((at[1] << 4) - z, 2);
                if (distance >= nearest) continue;
                Box box = null;
                if (this.decisions.decided(kind, at[0], at[1])) {
                    box = this.decisions.box(kind, at[0], at[1]);
                } else {
                    Start start = this.plan(kind, at[0], at[1]);
                    if (start != null && this.free(start, null)) box = start.box;
                }
                if (box == null) continue;
                nearest = distance;
                best = new int[] { (box.minX + box.maxX) / 2, box.minY, (box.minZ + box.maxZ) / 2 };
            }
        return best;
    }
}
