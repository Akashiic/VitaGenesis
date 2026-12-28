package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

import net.minecraft.block.material.Material;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.structure.MapGenVillage;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.StructureConfig;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.feature.TileData;
import com.akashiic.vitagenesis.nether.noise.FeatureRandom;
import com.akashiic.vitagenesis.overworld.OverworldGeneration;
import com.akashiic.vitagenesis.surface.OceanLife;
import com.google.gson.JsonObject;

/**
 * The structures above 0 of one dimension. They are written into chunks right after the
 * generator of the world made them and before they are populated, chunk by chunk, and never into a chunk that existed
 * before: a structure starts only if none of its chunks does. Main thread only.
 */
final class SurfaceStructures {

    /** Blocks around an outpost over which the ground is sloped towards it. */
    static final int SLOPE = 6;
    /** How far the ground may be from the height of a piece, by the distance: steeper outwards, not cut off. */
    private static final int[] STEEPNESS = { 0, 1, 2, 3, 5, 8, 12 };
    private static final int MANSION_MIN_Y = 60;
    private static final int OUTPOST_ONE_OF = 5;
    private static final int BASTION_Y = 33;
    /** Weights of fortresses and bastions, which share their places. */
    private static final int FORTRESS = 2;
    private static final int BASTION = 3;
    /** Chunks between an outpost and a village, or a bastion and a fortress at a place of 1.7.10. */
    private static final int DISTANCE = 10;
    private static final int VILLAGE_SHARE_SALT = 1912;
    private static final int TRAIL_RUINS_Y = -15;
    private static final float TREASURE_PROBABILITY = 0.01F;
    /** Chunks from the middle of the End to its outer islands. */
    private static final long OUTER_ISLANDS = 64;
    private static final int MAX_HEIGHTS = 64;
    private static final int MAX_STARTS = 4096;

    private final WorldServer world;
    private final long seed;
    private final GameData data;
    private final BlockWriter writer;
    private final StructureData decisions;
    private final StructureKind[] kinds;
    /** Where 1.7.10 has villages, which leave some of their places to new ones. */
    private final StructureGrid oldVillages;
    /** The plans that were asked last. One that is forgotten is made again, and is the same. */
    private final Map<String, Start> starts = new LinkedHashMap<String, Start>(64, 0.75F, true) {

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Start> eldest) {
            return this.size() > MAX_STARTS;
        }
    };
    /** Ground of chunks as the generator of the world makes them, and then the same without fluids. */
    private final Map<Long, int[]> heights = new HashMap<>();
    /** Names in the configuration that were complained about. */
    private final Set<String> unknown = new HashSet<>();
    private boolean villagesAsked;
    private boolean fortressesAsked;
    /** Null while the fortresses of the world are not at the places of 26.4. */
    private Fortresses fortresses;
    private NetherTerrain provided;
    /** Null while the ground of the world is not that of 26.4. */
    private GroundStructures onGround;

    SurfaceStructures(WorldServer world, GameData data, BlockWriter writer, StructureKind... kinds) {
        this.world = world;
        this.seed = world.getSeed();
        this.data = data;
        this.writer = writer;
        this.kinds = kinds;
        this.oldVillages = StructureKind.VILLAGE.grid.of(world);
        this.decisions = StructureData.of(world);
    }

    boolean has(StructureKind kind) {
        return Arrays.asList(this.kinds)
            .contains(kind) && (!kind.isDecoration() || this.onGround() != null);
    }

    /** What decides about the structures if the ground of the world is that of 26.4, or null. */
    GroundStructures onGround() {
        if (this.onGround == null) {
            OverworldGround ground = OverworldGeneration.ground(this.world);
            if (ground != null) this.onGround = new GroundStructures(this.seed, this.data, ground);
        }
        return this.onGround;
    }

    StructureGrid grid(StructureKind kind) {
        if (this.onGround() != null) return GroundStructures.grid(kind);
        return kind == StructureKind.VILLAGE ? this.oldVillages : kind.grid;
    }

    /** A chunk that the generator of the world has just made. On the ground of 26.4 all come with its features. */
    void generate(Chunk chunk) {
        if (this.onGround() != null) return;
        ChunkLevel level = null;
        for (StructureKind kind : this.kinds) {
            // the generator of the world builds the fortresses
            if (!Structures.enabled(kind) || kind == StructureKind.FORTRESS || kind.isDecoration()) continue;
            if (this.small(kind)) {
                level = this.small(kind, chunk, level);
                continue;
            }
            int margin = margin(kind);
            List<int[]> near = new ArrayList<>();
            this.grid(kind)
                .near(this.seed, chunk.xPosition, chunk.zPosition, kind.reach, (x, z) -> near.add(new int[] { x, z }));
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

    /**
     * What is built with the features of a chunk on the ground of 26.4.
     *
     * @param seed of the decoration of the chunk
     * @param step the {@code GenerationStep.Decoration}
     */
    Building building(IDeepRegion region, Structures.Flow flow, long seed, int step) {
        Building building = new Building(region, flow, seed, step);
        if (this.onGround() == null || this.onGround().ground.isOld(building.chunkX, building.chunkZ)) return building;
        for (StructureKind kind : this.kinds)
            if (kind.step() == step && Structures.enabled(kind)) this.addTo(building, kind);
        building.parts.sort(Comparator.comparingInt(part -> part.number));
        return building;
    }

    private void addTo(Building building, StructureKind kind) {
        int chunkX = building.chunkX;
        int chunkZ = building.chunkZ;
        if (kind == StructureKind.BURIED_TREASURE) {
            if (!this.smallPossible(kind, chunkX, chunkZ)) return;
            Piece chest = SmallStructures.treasure(building.level(), chunkX, chunkZ);
            if (chest != null) building.add(new Start(kind, chunkX, chunkZ, Collections.singletonList(chest)));
            return;
        }
        this.grid(kind)
            .near(this.seed, chunkX, chunkZ, kind.reach, (x, z) -> {
                Start start = this.start(kind, x, z, null);
                if (start == null) return;
                Piece first = start.pieces.get(0);
                if (kind.isDecoration() ? ((Decoration) first).belongsTo(chunkX, chunkZ)
                    : start.box.intersectsChunk(chunkX, chunkZ)) building.add(start);
            });
    }

    /** The structures of one step that a chunk has a part of, to be built in the order of their numbers. */
    final class Building {

        private final class Part {

            final Start start;
            final int number;

            Part(Start start) {
                this.start = start;
                this.number = SurfaceStructures.this.data.number(start.structure);
            }
        }

        private final IDeepRegion region;
        private final Structures.Flow flow;
        private final long seed;
        private final int step;
        final int chunkX;
        final int chunkZ;
        final List<Part> parts = new ArrayList<>();
        /** Those with the same number go on with the random numbers of the one before. */
        private final FeatureRandom random = new FeatureRandom();
        private int number = -1;
        private int next;

        private Building(IDeepRegion region, Structures.Flow flow, long seed, int step) {
            this.region = region;
            this.flow = flow;
            this.seed = seed;
            this.step = step;
            this.chunkX = region.centerChunkX();
            this.chunkZ = region.centerChunkZ();
        }

        private DecorationLevel level() {
            return new DecorationLevel(SurfaceStructures.this.writer, this.region, this.flow);
        }

        private void add(Start start) {
            this.parts.add(new Part(start));
        }

        /** Builds those that are left with a number up to this one. */
        void upTo(int last) {
            for (; this.next < this.parts.size() && this.parts.get(this.next).number <= last; this.next++) {
                Part part = this.parts.get(this.next);
                if (part.number != this.number) this.random.setFeatureSeed(this.seed, part.number, this.step);
                this.number = part.number;
                this.build(part.start);
            }
        }

        private void build(Start start) {
            StructureData known = SurfaceStructures.this.decisions;
            Box box = start.box;
            if (start.kind.isDecoration())
                box = ((Decoration) start.pieces.get(0)).build(this.level(), this.chunkX, this.chunkZ, this.random);
            else this.write(start);
            if (!box.equals(known.box(start.kind, start.chunkX, start.chunkZ)))
                known.decide(start.kind, start.chunkX, start.chunkZ, box);
        }

        /** The part in the chunk alone, but the trees and the like of a piece may leave it. */
        private void write(Start start) {
            DecorationLevel level = this.level()
                .only(this.chunkX, this.chunkZ);
            if (start.pieces.get(0) instanceof PoolPiece) level.still();
            int[] reference = start.reference();
            for (Piece piece : start.pieces) {
                if (!piece.box.intersectsChunk(this.chunkX, this.chunkZ)) continue;
                piece.place(level, reference, this.random);
                level.drawLoot(this.random);
            }
            if (start.kind == StructureKind.MANSION) foundation(start, level);
        }
    }

    /** Whether a structure never leaves its chunk. The fossils do in the terrain of 26.4, which is shaped for them. */
    private boolean small(StructureKind kind) {
        return kind == StructureKind.BURIED_TREASURE
            || kind == StructureKind.NETHER_FOSSIL && Structures.terrain(this.world) == null;
    }

    /** A structure that is only in this chunk. It needs no other one, so what already exists does not matter. */
    private ChunkLevel small(StructureKind kind, Chunk chunk, ChunkLevel open) {
        int x = chunk.xPosition;
        int z = chunk.zPosition;
        int[] at = kind.grid.start(this.seed, Math.floorDiv(x, kind.grid.spacing), Math.floorDiv(z, kind.grid.spacing));
        if (at[0] != x || at[1] != z) return open;
        Start start = this.smallPossible(kind, x, z) ? this.planSmall(kind, chunk) : null;
        if (start == null) return open;
        ChunkLevel level = open == null ? new ChunkLevel(this.writer, this.world, chunk) : open;
        start.place(level, level.area, StructureGrid.random(this.seed ^ kind.ordinal(), x, z));
        this.decisions.decide(kind, x, z, start.box);
        return level;
    }

    private Start planSmall(StructureKind kind, Chunk chunk) {
        int x = chunk.xPosition;
        int z = chunk.zPosition;
        Piece piece = kind == StructureKind.BURIED_TREASURE ? SmallStructures.treasure(chunk)
            : SmallStructures.fossil(
                this.data,
                chunk,
                this.biome((x << 4) + 8, (z << 4) + 8, StructureConfig.netherFossilBiomes),
                this.seed);
        return piece == null ? null : new Start(kind, x, z, Collections.singletonList(piece));
    }

    /** Whether a small structure may start in a chunk, before its terrain is asked. */
    private boolean smallPossible(StructureKind kind, int chunkX, int chunkZ) {
        if (kind == StructureKind.BURIED_TREASURE && this.onGround() != null) return this.onGround()
            .treasure(chunkX, chunkZ, TREASURE_PROBABILITY);
        return kind != StructureKind.BURIED_TREASURE
            || StructureGrid.kept(this.seed, chunkX, chunkZ, TREASURE_PROBABILITY)
                && this.biome((chunkX << 4) + 9, (chunkZ << 4) + 9, StructureConfig.buriedTreasureBiomes);
    }

    /** Blocks around a structure where it changes the ground. */
    private static int margin(StructureKind kind) {
        switch (kind) {
            case PILLAGER_OUTPOST:
            case VILLAGE:
            case ABANDONED_CAMP:
                return SLOPE;
            case TRAIL_RUINS:
                return ChunkLevel.BURIED;
            case RUINED_PORTAL_NETHER:
                return NetherPortal.SPREAD;
            default:
                return 0;
        }
    }

    private void place(Start start, ChunkLevel level, Chunk chunk) {
        level.measure();
        if (margin(start.kind) > 0 && start.kind != StructureKind.RUINED_PORTAL_NETHER) {
            if (start.kind == StructureKind.TRAIL_RUINS) level.bury(start);
            else this.slope(start, level);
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
            if (nearest <= SLOPE) level.slope(x, z, height, STEEPNESS[nearest]);
        }
    }

    /** Cobblestone from the lowest floor of a mansion down to the ground. */
    private static void foundation(Start start, WorldLevel level) {
        int bottom = start.box.minY;
        ModernState cobblestone = ModernState.parse("cobblestone");
        for (int i = 0; i < 256; i++) {
            int x = level.area.minX + (i & 15);
            int z = level.area.minZ + (i >> 4);
            if (level.block(x, bottom, z)
                .getMaterial() == Material.air || !start.inside(x, bottom, z)) continue;
            for (int y = bottom - 1; y > level.area.minY; y--) {
                Material m = level.block(x, y, z)
                    .getMaterial();
                if (m != Material.air && !m.isLiquid()) break;
                level.set(x, y, z, cobblestone, null);
            }
        }
    }

    private Start start(StructureKind kind, int chunkX, int chunkZ, Chunk current) {
        if (kind.isDecoration() && this.onGround() == null) return null;
        String key = kind.id + " " + chunkX + " " + chunkZ;
        if (this.starts.containsKey(key)) return this.starts.get(key);
        if (this.onGround() != null) {
            Start start = this.startOnGround(kind, chunkX, chunkZ);
            this.starts.put(key, start);
            return start;
        }
        boolean decided = this.decisions.decided(kind, chunkX, chunkZ);
        Start start = null;
        if (!decided || this.decisions.box(kind, chunkX, chunkZ) != null) {
            start = this.plan(kind, chunkX, chunkZ);
            if (!decided) {
                // what is not planned now never is: only the plans that were refused are worth remembering
                if (start != null) {
                    if (!this.free(start, current) || this.oldFortress(start)) start = null;
                    this.decisions.decide(kind, chunkX, chunkZ, start == null ? null : start.box);
                }
                // chunks are saved at other times than this data: a crash must not forget a structure that was begun
                if (start != null && kind != StructureKind.NETHER_FOSSIL) this.world.perWorldStorage.saveAllData();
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

    /**
     * On the ground of 26.4 a structure depends on nothing but the seed and the chunks that are older than the
     * generator, of which it must not touch any. The others were made with it, so what is there does not matter.
     */
    private Start startOnGround(StructureKind kind, int chunkX, int chunkZ) {
        Box known = this.decisions.box(kind, chunkX, chunkZ);
        // one that stands in old chunks stays known, but what is missing of it was planned for another ground
        if (known != null && this.touchesOld(known)) return null;
        Start start = this.plan(kind, chunkX, chunkZ);
        int around = kind == StructureKind.RUINED_PORTAL ? NetherPortal.SPREAD
            : GroundStructures.adaptation(kind) == null ? 0 : GroundBeard.REACH;
        if (start != null && this.touchesOld(start.box.grown(around))) start = null;
        // the height of one that is built is known better than that of its plan
        if (start != null && known != null && kind.isDecoration()) return start;
        Box box = start == null ? null : start.box;
        if (!Objects.equals(known, box)) this.decisions.decide(kind, chunkX, chunkZ, box);
        return start;
    }

    private boolean touchesOld(Box box) {
        OverworldGround ground = this.onGround().ground;
        for (int x = box.minX >> 4; x <= box.maxX >> 4; x++)
            for (int z = box.minZ >> 4; z <= box.maxZ >> 4; z++) if (ground.isOld(x, z)) return true;
        return false;
    }

    /** Adds what the structures around a chunk do to the ground of 26.4. */
    void shape(GroundBeard beard, int chunkX, int chunkZ) {
        for (StructureKind kind : this.kinds) {
            GroundBeard.Adaptation adaptation = GroundStructures.adaptation(kind);
            if (adaptation == null || !Structures.enabled(kind)) continue;
            this.grid(kind)
                .near(this.seed, chunkX, chunkZ, kind.reach, (x, z) -> {
                    Start start = this.start(kind, x, z, null);
                    if (start != null && GroundBeard.reaches(start.box, chunkX, chunkZ)) beard.add(start, adaptation);
                });
        }
    }

    /** @param current the chunk that is being made now, or null */
    private boolean free(Start start, Chunk current) {
        Box box = start.box.grown(margin(start.kind));
        if (start.kind == StructureKind.END_CITY && ChaosIslands.touchIn(this.world.provider.dimensionId, box))
            return false;
        // what lies beyond the reach is never written: the game cuts the longest end cities there too
        int reach = start.kind.reach;
        int maxX = Math.min(box.maxX >> 4, start.chunkX + reach);
        int maxZ = Math.min(box.maxZ >> 4, start.chunkZ + reach);
        for (int x = Math.max(box.minX >> 4, start.chunkX - reach); x <= maxX; x++)
            for (int z = Math.max(box.minZ >> 4, start.chunkZ - reach); z <= maxZ; z++) {
                if (current != null && x == current.xPosition && z == current.zPosition) continue;
                if (this.exists(x, z)) return false;
            }
        return true;
    }

    /** Whether a fortress of 1.7.10 that is not wholly built yet is in the way. */
    private boolean oldFortress(Start start) {
        return start.kind.grid == StructureKind.BASTION.grid && this.fortresses != null
            && this.fortresses.oldIn(start.box);
    }

    /** Whether a chunk is loaded or saved. */
    private boolean exists(int chunkX, int chunkZ) {
        ChunkProviderServer provider = this.world.theChunkProviderServer;
        return provider.chunkExists(chunkX, chunkZ) || provider.currentChunkLoader instanceof AnvilChunkLoader
            && ((AnvilChunkLoader) provider.currentChunkLoader).chunkExists(this.world, chunkX, chunkZ);
    }

    private Start plan(StructureKind kind, int chunkX, int chunkZ) {
        if (this.onGround() != null) return kind == StructureKind.VILLAGE && !this.newVillage(chunkX, chunkZ) ? null
            : this.onGround()
                .plan(kind, chunkX, chunkZ);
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
            case FORTRESS:
                pieces = this.fortress(chunkX, chunkZ);
                break;
            case RUINED_PORTAL_NETHER:
                pieces = Collections
                    .singletonList(NetherPortal.plan(this.data, this.seed, chunkX, chunkZ, this.terrain()));
                break;
            case NETHER_FOSSIL:
                pieces = this.fossil(chunkX, chunkZ);
                break;
            case VILLAGE:
                pieces = this.newVillage(chunkX, chunkZ) && this.villagesShared(chunkX, chunkZ)
                    ? this.jigsaw("village_" + this.villageStyle(chunkX, chunkZ), chunkX, chunkZ, 0, 255)
                    : null;
                break;
            case TRAIL_RUINS:
                pieces = this.trailRuins(chunkX, chunkZ);
                break;
            case ABANDONED_CAMP:
                pieces = this.camp(chunkX, chunkZ);
                break;
            case OCEAN_RUIN:
                pieces = this.oceanRuin(chunkX, chunkZ);
                break;
            case IGLOO:
                pieces = this.igloo(chunkX, chunkZ);
                break;
            case END_CITY:
                pieces = EndCity.plan(this.data, this.seed, chunkX, chunkZ, this.endTerrain(chunkX, chunkZ));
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

    private EndTerrain endTerrain(int chunkX, int chunkZ) {
        EndTerrain terrain = Structures.endTerrain(this.world);
        return terrain != null ? terrain : new EndTerrain() {

            /** Those of an End without biomes begin where its outer islands do. */
            @Override
            public String biome(int x, int y, int z) {
                return (long) chunkX * chunkX + (long) chunkZ * chunkZ > OUTER_ISLANDS * OUTER_ISLANDS ? "end_highlands"
                    : "the_end";
            }

            @Override
            public int height(int x, int z) {
                return SurfaceStructures.this.ground(x, z);
            }
        };
    }

    private List<? extends Piece> outpost(int chunkX, int chunkZ) {
        if (!StructureGrid.rare(this.seed, chunkX, chunkZ, OUTPOST_ONE_OF)
            || !this.biome((chunkX << 4) + 8, (chunkZ << 4) + 8, StructureConfig.outpostBiomes)
            || this.village(chunkX, chunkZ)) return null;
        return this.jigsaw(StructureKind.PILLAGER_OUTPOST.id, chunkX, chunkZ, 0, 255);
    }

    /**
     * The game draws one of the two for each place, and the other one if that cannot be there: bastions are not in
     * basalt
     * deltas, fortresses are everywhere.
     */
    private List<? extends Piece> bastion(int chunkX, int chunkZ) {
        if (StructureGrid.random(this.seed, chunkX, chunkZ)
            .nextInt(FORTRESS + BASTION) < FORTRESS
            || !this.sharesFortresses(chunkX, chunkZ) && this.oldFortress(chunkX, chunkZ)) return null;
        List<PoolPiece> pieces = this.jigsaw(StructureKind.BASTION.id, chunkX, chunkZ, BASTION_Y, 126);
        if (pieces == null) return null;
        Box first = pieces.get(0).box;
        BiomeGenBase biome = this.terrain()
            .biome((first.minX + first.maxX) / 2, BASTION_Y, (first.minZ + first.maxZ) / 2);
        return named(biome, StructureConfig.noBastionBiomes) ? null : pieces;
    }

    private List<? extends Piece> fortress(int chunkX, int chunkZ) {
        if (Structures.enabled(StructureKind.BASTION) && this.bastion(chunkX, chunkZ) != null) return null;
        List<Piece> pieces = new ArrayList<>();
        for (Object part : Fortresses.plan(this.world, this.seed, chunkX, chunkZ)
            .getComponents()) {
            StructureBoundingBox b = ((StructureComponent) part).getBoundingBox();
            pieces.add(new FortressPiece(new Box(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ)));
        }
        return pieces;
    }

    /** Only says where it is: {@link Fortresses} builds it. */
    private static final class FortressPiece extends Piece {

        FortressPiece(Box box) {
            super(box);
        }

        @Override
        void place(StructureLevel level, int[] reference, Random random) {}
    }

    /** Whether the fortresses are at the places of 26.4; their generator tells with the first chunk. */
    private boolean sharesFortresses(int chunkX, int chunkZ) {
        if (!Structures.enabled(StructureKind.FORTRESS)) return false;
        if (this.fortresses == null && !this.fortressesAsked) {
            this.fortressesAsked = true;
            this.provide(chunkX, chunkZ);
        }
        return this.fortresses != null;
    }

    void fortresses(Fortresses fortresses) {
        this.fortresses = fortresses;
    }

    /** Whether a chunk is one of the places of fortresses and bastions. */
    boolean complexAt(int chunkX, int chunkZ) {
        StructureGrid grid = StructureKind.FORTRESS.grid;
        int[] at = grid.start(this.seed, Math.floorDiv(chunkX, grid.spacing), Math.floorDiv(chunkZ, grid.spacing));
        return at[0] == chunkX && at[1] == chunkZ;
    }

    void nearComplexes(int chunkX, int chunkZ, int reach, StructureGrid.Visitor visitor) {
        StructureKind.FORTRESS.grid.near(this.seed, chunkX, chunkZ, reach, visitor);
    }

    /** Whether a structure starts at a place of its grid. Decided for good when the first chunk around it is made. */
    boolean starts(StructureKind kind, int chunkX, int chunkZ) {
        return this.start(kind, chunkX, chunkZ, null) != null;
    }

    Set<String> missingLoot(String table) {
        return this.writer.loot.missing(table);
    }

    /** Fills a chest from a loot table of 26.4. */
    void fill(TileEntityChest chest, String table) {
        TileData.merge(
            chest,
            this.writer.tile(
                ModernState.parse("chest"),
                TemplatePiece.loot(table),
                WorldLevel.random(this.seed, chest.xCoord, chest.yCoord, chest.zCoord)));
    }

    private List<? extends Piece> fossil(int chunkX, int chunkZ) {
        TemplatePiece piece = SmallStructures.fossil(this.data, this.seed, chunkX, chunkZ, this.terrain());
        return piece == null || !named(
            this.terrain()
                .biome(piece.x, piece.y, piece.z),
            StructureConfig.netherFossilBiomes) ? null : Collections.singletonList(piece);
    }

    /** What the fossils do to the terrain of a chunk, or null. */
    NetherBeard beard(int chunkX, int chunkZ) {
        if (!Structures.enabled(StructureKind.NETHER_FOSSIL)) return null;
        List<Box> boxes = new ArrayList<>();
        StructureKind kind = StructureKind.NETHER_FOSSIL;
        kind.grid.near(this.seed, chunkX, chunkZ, kind.reach, (x, z) -> {
            Start start = this.start(kind, x, z, null);
            if (start != null && start.box.grown(NetherBeard.REACH)
                .intersectsChunk(chunkX, chunkZ)) boxes.add(start.box);
        });
        return boxes.isEmpty() ? null : new NetherBeard(boxes);
    }

    private NetherTerrain terrain() {
        NetherTerrain terrain = Structures.terrain(this.world);
        if (terrain != null) return terrain;
        if (this.provided == null) this.provided = new ProvidedTerrain(this.world, this::provide);
        return this.provided;
    }

    private List<? extends Piece> trailRuins(int chunkX, int chunkZ) {
        if (!this.biome((chunkX << 4) + 8, (chunkZ << 4) + 8, StructureConfig.trailRuinBiomes)) return null;
        return this.jigsaw(StructureKind.TRAIL_RUINS.id, chunkX, chunkZ, TRAIL_RUINS_Y, 255);
    }

    private List<? extends Piece> camp(int chunkX, int chunkZ) {
        String variant = this.variant(StructureKind.ABANDONED_CAMP, chunkX, chunkZ, StructureConfig.campBiomes);
        return variant == null ? null
            : this.jigsaw(StructureKind.ABANDONED_CAMP.id + "_" + variant, chunkX, chunkZ, 0, 255);
    }

    /** Which one of its files a structure has in the biome of a chunk, or null for none. */
    private String variant(StructureKind kind, int chunkX, int chunkZ, String[] biomes) {
        BiomeGenBase biome = this.world.getWorldChunkManager()
            .getBiomeGenAt((chunkX << 4) + 8, (chunkZ << 4) + 8);
        String variant = biome == null ? null : StructureConfig.variant(biomes, biome.biomeName);
        if (variant == null || this.data.has("worldgen/structure/" + kind.id + "_" + variant)) return variant;
        if (this.unknown.add(kind.id + "_" + variant))
            VitaGenesis.LOG.warn("There is no {} named {}", kind.id, variant);
        return null;
    }

    private String villageStyle(int chunkX, int chunkZ) {
        return this.variant(StructureKind.VILLAGE, chunkX, chunkZ, StructureConfig.villageBiomes);
    }

    /**
     * Whether a village place belongs to a village of the current version: by chance, and always where 1.7.10 has none
     * or lays out too few houses.
     * Asked while the terrain is made, so it must not ask for the terrain.
     */
    boolean newVillage(int chunkX, int chunkZ) {
        if (!Structures.enabled(StructureKind.VILLAGE)) return false;
        if (!this.grid(StructureKind.VILLAGE)
            .isStart(this.seed, chunkX, chunkZ)) return false;
        if (this.onGround() == null && this.villageStyle(chunkX, chunkZ) == null) return false;
        return StructureGrid.kept(this.seed + VILLAGE_SHARE_SALT, chunkX, chunkZ, (float) StructureConfig.villageShare)
            || !this.oldVillage(chunkX, chunkZ)
            || this.onGround() != null && !Structures.old(this.world)
                .villageHasHouses(chunkX, chunkZ);
    }

    private boolean oldVillage(int chunkX, int chunkZ) {
        return this.world.getWorldChunkManager()
            .areBiomesViable((chunkX << 4) + 8, (chunkZ << 4) + 8, 0, MapGenVillage.villageSpawnBiomes);
    }

    /** Whether the terrain generator leaves the places of the new villages free; it tells with its first chunk. */
    private boolean villagesShared(int chunkX, int chunkZ) {
        if (!Structures.villagesShared(this.world) && !this.villagesAsked) {
            this.villagesAsked = true;
            this.provide(chunkX, chunkZ);
        }
        return Structures.villagesShared(this.world);
    }

    private List<? extends Piece> oceanRuin(int chunkX, int chunkZ) {
        int x = chunkX << 4;
        int z = chunkZ << 4;
        Boolean warm = OceanLife.warmOcean(this.world, x + 8, z + 8);
        if (warm == null) return null;
        Random random = StructureGrid.random(this.seed, chunkX, chunkZ);
        return OceanRuins.plan(this.data, warm, x, z, this::floor, random);
    }

    private List<? extends Piece> igloo(int chunkX, int chunkZ) {
        int x = chunkX << 4;
        int z = chunkZ << 4;
        if (!this.biome(x + 8, z + 8, StructureConfig.iglooBiomes)) return null;
        return Igloo.plan(this.data, x, z, this::ground, StructureGrid.random(this.seed, chunkX, chunkZ));
    }

    /** @param structure the file in {@code worldgen/structure} */
    private List<PoolPiece> jigsaw(String structure, int chunkX, int chunkZ, int y, int maxY) {
        JsonObject json = this.data.object("worldgen/structure/" + structure);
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
        return named(
            this.world.getWorldChunkManager()
                .getBiomeGenAt(x, z),
            names);
    }

    private static boolean named(BiomeGenBase biome, String[] names) {
        return biome != null && names != null
            && Arrays.asList(names)
                .contains(biome.biomeName);
    }

    /** Whether a village may start within {@link #DISTANCE} chunks. */
    private boolean village(int chunkX, int chunkZ) {
        boolean[] found = { false };
        this.oldVillages.near(
            this.seed,
            chunkX,
            chunkZ,
            DISTANCE,
            (x, z) -> found[0] |= this.oldVillage(x, z) || this.newVillage(x, z));
        return found[0];
    }

    /** Whether a fortress of 1.7.10 starts within {@link #DISTANCE} chunks. */
    private boolean oldFortress(int chunkX, int chunkZ) {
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
        return this.heights(x >> 4, z >> 4)[(z & 15) << 4 | x & 15];
    }

    /** Y of the first position above the ground, fluids not counted. */
    private int floor(int x, int z) {
        return this.heights(x >> 4, z >> 4)[256 | (z & 15) << 4 | x & 15];
    }

    private int[] heights(int chunkX, int chunkZ) {
        long key = ChunkCoordIntPair.chunkXZ2Int(chunkX, chunkZ);
        int[] heights = this.heights.get(key);
        if (heights == null) {
            Chunk chunk = this.provide(chunkX, chunkZ);
            heights = new int[512];
            for (int i = 0; i < 256; i++) {
                heights[i] = ChunkLevel.ground(chunk, i & 15, i >> 4);
                heights[256 | i] = SmallStructures.floor(chunk, i & 15, i >> 4);
            }
            if (this.heights.size() >= MAX_HEIGHTS) this.heights.clear();
            this.heights.put(key, heights);
        }
        return heights;
    }

    /** A chunk as the generator of the world makes it; it does not become part of the world. */
    private Chunk provide(int chunkX, int chunkZ) {
        IChunkProvider generator = this.world.theChunkProviderServer.currentChunkProvider;
        return generator.provideChunk(chunkX, chunkZ);
    }

    /** Calls the visitor for the places of a kind around a chunk, also for those that old chunks had. */
    private void near(StructureKind kind, int chunkX, int chunkZ, int reach, StructureGrid.Visitor visitor) {
        StructureGrid old = kind == StructureKind.VILLAGE ? this.oldVillages : kind.grid;
        old.near(this.seed, chunkX, chunkZ, reach, visitor);
        if (this.grid(kind) != old) this.grid(kind)
            .near(this.seed, chunkX, chunkZ, reach, visitor);
    }

    /** The structure whose box has a position, among those near enough to be known. */
    StructureKind at(int x, int y, int z) {
        for (StructureKind kind : this.kinds) {
            boolean[] found = { false };
            this.near(kind, x >> 4, z >> 4, kind.reach, (cx, cz) -> {
                Box box = this.decisions.box(kind, cx, cz);
                if (box != null && box.contains(x, y, z)) found[0] = true;
            });
            if (found[0]) return kind;
        }
        return null;
    }

    /** Whether a position is in one of the pieces of a structure, not only in the box around it. */
    boolean inside(StructureKind kind, int x, int y, int z) {
        boolean[] found = { false };
        this.near(kind, x >> 4, z >> 4, kind.reach, (cx, cz) -> {
            Box box = this.decisions.box(kind, cx, cz);
            if (box == null || !box.contains(x, y, z)) return;
            Start start = this.start(kind, cx, cz, null);
            if (start != null && start.inside(x, y, z)) found[0] = true;
        });
        return found[0];
    }

    /** Whether one of the structures reaches into an area. */
    boolean touches(int x0, int z0, int x1, int z1) {
        boolean[] found = { false };
        for (StructureKind kind : this.kinds) this.near(kind, x0 >> 4, z0 >> 4, kind.reach + 2, (cx, cz) -> {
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
        StructureGrid grid = this.grid(kind);
        int spacing = grid.spacing;
        int cellX = Math.floorDiv(x >> 4, spacing);
        int cellZ = Math.floorDiv(z >> 4, spacing);
        // rings of cells, until none of the next one can be nearer
        for (int ring = 0; ring <= cells; ring++) {
            if (best != null && Math.pow((ring - 1) * spacing << 4, 2) > nearest) break;
            for (int cx = cellX - ring; cx <= cellX + ring; cx++) {
                boolean side = Math.abs(cx - cellX) == ring;
                for (int cz = cellZ - ring; cz <= cellZ + ring; cz += side || ring == 0 ? 1 : 2 * ring) {
                    int[] at = grid.start(this.seed, cx, cz);
                    double distance = Math.pow((at[0] << 4) - x, 2) + Math.pow((at[1] << 4) - z, 2);
                    if (distance >= nearest) continue;
                    Box box = this.located(kind, at[0], at[1]);
                    if (box == null) continue;
                    nearest = distance;
                    best = new int[] { (box.minX + box.maxX) / 2, box.minY, (box.minZ + box.maxZ) / 2 };
                }
            }
        }
        return best;
    }

    /** The space of the first piece of a structure on the ground of 26.4, or null if it is only known where it is. */
    Box first(StructureKind kind, int chunkX, int chunkZ) {
        Start start = this.start(kind, chunkX, chunkZ, null);
        return start == null ? null : start.pieces.get(0).box;
    }

    /** The name that 26.4 has for the structure of a kind that starts in a chunk, or null. */
    String name(StructureKind kind, int chunkX, int chunkZ) {
        Start start = this.start(kind, chunkX, chunkZ, null);
        return start == null ? null : start.structure;
    }

    /** The file of a village or a camp in the biome of a chunk, where the ground is not that of 26.4, or null. */
    String file(StructureKind kind, int chunkX, int chunkZ) {
        String variant = this.variant(
            kind,
            chunkX,
            chunkZ,
            kind == StructureKind.VILLAGE ? StructureConfig.villageBiomes : StructureConfig.campBiomes);
        return variant == null ? null : kind.id + "_" + variant;
    }

    /** Whether a chunk is in one of the warmer oceans, or null if it is in none. */
    Boolean isWarmOcean(int chunkX, int chunkZ) {
        return OceanLife.warmOcean(this.world, (chunkX << 4) + 8, (chunkZ << 4) + 8);
    }

    /** The space of the structure of a kind that starts at a place of its grid, or null. */
    Box located(StructureKind kind, int chunkX, int chunkZ) {
        if (kind.isDecoration() && this.onGround() == null) return null;
        if (this.decisions.decided(kind, chunkX, chunkZ) && this.onGround() == null)
            return this.decisions.box(kind, chunkX, chunkZ);
        Start start;
        if (this.small(kind)) {
            Box known = this.decisions.box(kind, chunkX, chunkZ);
            if (known != null) return known;
            start = this.exists(chunkX, chunkZ) || !this.smallPossible(kind, chunkX, chunkZ) ? null
                : this.planSmall(kind, this.provide(chunkX, chunkZ));
        } else if (this.onGround() != null) {
            start = this.start(kind, chunkX, chunkZ, null);
            if (start == null) return this.decisions.box(kind, chunkX, chunkZ);
        } else {
            start = this.plan(kind, chunkX, chunkZ);
            if (start != null && (!this.free(start, null) || this.oldFortress(start))) start = null;
        }
        return start == null ? null : start.box;
    }
}
