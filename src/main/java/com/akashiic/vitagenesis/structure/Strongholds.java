package com.akashiic.vitagenesis.structure;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

import net.minecraft.block.Block;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.structure.MapGenStronghold;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraft.world.gen.structure.StructureStrongholdPieces;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.nether.noise.FeatureRandom;

/**
 * The strongholds on the ground of 26.4: its places, and its plans made of the pieces of 1.7.10, which
 * {@link StrongholdPiece} builds with the blocks of 26.4. It stays the class and the saved data that the game and other
 * mods look for.
 */
final class Strongholds extends MapGenStronghold implements OldStructures.Deep {

    private static final String BIOMES = "#minecraft:stronghold_biased_to";

    /** Their place among the structures of their step. */
    static final int INDEX = 37;
    private static final int STEP = 4;

    private final StartPlans plans;
    private final Map<StructureStart, List<StrongholdPiece>> pieces = new WeakHashMap<>();
    private GroundStructures ground;
    /** Null for the places of 1.7.10. */
    private Rings rings;
    private boolean asked;

    Strongholds(World world) {
        this.worldObj = world;
        this.plans = new StartPlans(world, this::plan);
        Structures.old(world)
            .strongholds(this);
    }

    private Rings rings() {
        if (this.asked) return this.rings;
        this.asked = true;
        this.ground = Structures.onGround(this.worldObj);
        if (this.ground != null) this.rings = rings(this.worldObj.getSeed(), this.ground);
        return this.rings;
    }

    static Rings rings(long seed, GroundStructures ground) {
        return new Rings(seed, ground.ground, ground.members(BIOMES));
    }

    private StructureStart plan(int chunkX, int chunkZ) {
        if (this.rings() == null) {
            if (!super.canSpawnStructureAtCoords(chunkX, chunkZ)) return null;
            this.plans.seed(this.rand, chunkX, chunkZ);
            return super.getStructureStart(chunkX, chunkZ);
        }
        for (int i = 0; i < this.rings.count(); i++) {
            if (!isNear(this.rings.about(i), chunkX, chunkZ, Rings.REACH)) continue;
            int[] at = this.rings.place(i);
            if (at[0] == chunkX && at[1] == chunkZ) return plan(this.worldObj, this.worldObj.getSeed(), chunkX, chunkZ);
        }
        return null;
    }

    private static boolean isNear(int[] place, int chunkX, int chunkZ, int reach) {
        return Math.abs(place[0] - chunkX) <= reach && Math.abs(place[1] - chunkZ) <= reach;
    }

    static StructureStart plan(World world, long seed, int chunkX, int chunkZ) {
        for (int tries = 0;; tries++) {
            PieceRandom random = new PieceRandom(seed + tries, chunkX, chunkZ, true);
            StructureStrongholdPieces.prepareStructurePieces();
            StructureStrongholdPieces.Stairs2 stairs = new StructureStrongholdPieces.Stairs2(
                0,
                random,
                (chunkX << 4) + 2,
                (chunkZ << 4) + 2);
            Pieces pieces = new Pieces(stairs);
            pieces.add(stairs);
            pieces.addFrom(stairs, random);
            while (!stairs.field_75026_c.isEmpty()) pieces.addFrom(
                (StructureComponent) stairs.field_75026_c.remove(random.nextInt(stairs.field_75026_c.size())),
                random);
            if (stairs.strongholdPortalRoom == null) continue;
            StructureStart start = StartPlans.start(new Start(), chunkX, chunkZ, pieces);
            random.moveBelowSea(start);
            return start;
        }
    }

    /**
     * The pieces of one, as they are added. 1.7.10 makes left turns where it draws right ones, and corridors one block
     * long where there is no room for any; 26.4 does neither.
     */
    private static final class Pieces extends ArrayList<StructureComponent> {

        private final StructureStrongholdPieces.Stairs2 stairs;

        Pieces(StructureStrongholdPieces.Stairs2 stairs) {
            this.stairs = stairs;
        }

        @Override
        public boolean add(StructureComponent piece) {
            return !isTooShort(piece) && super.add(this.isRightTurn(piece) ? rightTurn(piece) : piece);
        }

        /** Those that a piece leads to. */
        @SuppressWarnings("unchecked")
        void addFrom(StructureComponent piece, Random random) {
            int before = this.size();
            int waiting = this.stairs.field_75026_c.size();
            piece.buildComponent(this.stairs, this, random);
            List<StructureComponent> pending = this.stairs.field_75026_c;
            pending.subList(waiting, pending.size())
                .clear();
            pending.addAll(this.subList(before, this.size()));
        }

        private boolean isRightTurn(StructureComponent piece) {
            return piece.getClass() == StructureStrongholdPieces.LeftTurn.class
                && drawn(this.stairs.strongholdPieceWeight) == StructureStrongholdPieces.RightTurn.class;
        }

        /** @param weight one of a class that only the package of the game can see */
        private static Class<?> drawn(Object weight) {
            for (Class<?> type = weight.getClass(); type != null; type = type.getSuperclass())
                for (Field field : type.getDeclaredFields()) {
                    if (field.getType() != Class.class) continue;
                    try {
                        field.setAccessible(true);
                        return (Class<?>) field.get(weight);
                    } catch (IllegalAccessException e) {
                        throw new IllegalStateException(e);
                    }
                }
            throw new IllegalStateException("No class of a piece in " + weight.getClass());
        }

        private static StructureComponent rightTurn(StructureComponent left) {
            StructureComponent right = new StructureStrongholdPieces.RightTurn();
            right.func_143009_a(null, left.func_143010_b());
            return right;
        }

        private static boolean isTooShort(StructureComponent piece) {
            StructureBoundingBox box = piece.getBoundingBox();
            return piece instanceof StructureStrongholdPieces.Corridor
                && (box.minX == box.maxX || box.minZ == box.maxZ);
        }
    }

    /** The ground closes around them. */
    void shape(GroundBeard beard, int chunkX, int chunkZ) {
        if (this.rings() == null) return;
        for (int i = 0; i < this.rings.count(); i++) {
            if (!isNear(this.rings.about(i), chunkX, chunkZ, Rings.REACH + StartPlans.RANGE)) continue;
            int[] at = this.rings.place(i);
            StructureStart start = isNear(at, chunkX, chunkZ, StartPlans.RANGE) ? this.plans.at(at[0], at[1]) : null;
            if (start == null) continue;
            for (Object piece : start.getComponents()) {
                StructureBoundingBox b = ((StructureComponent) piece).getBoundingBox();
                beard.add(new Box(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ), GroundBeard.Adaptation.BURY);
            }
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

    /**
     * Builds what the strongholds of 26.4 have in the chunk of a decoration.
     *
     * @param seed of the decoration of the chunk
     */
    @SuppressWarnings("unchecked")
    void decorate(IDeepRegion region, Structures.Flow flow, BlockWriter writer, long seed) {
        int chunkX = region.centerChunkX();
        int chunkZ = region.centerChunkZ();
        if (this.rings() == null || this.ground.ground.isOld(chunkX, chunkZ)) return;
        super.hasStructureAt(0, 0, 0);
        List<StructureStart> near = this.plans.near(this.structureMap, chunkX, chunkZ);
        if (near.isEmpty()) return;
        DecorationLevel level = new DecorationLevel(writer, region, flow).only(chunkX, chunkZ)
            .dry();
        FeatureRandom random = new FeatureRandom();
        random.setFeatureSeed(seed, INDEX, STEP);
        for (StructureStart start : near) {
            boolean news = false;
            for (StrongholdPiece piece : this.pieces.computeIfAbsent(start, s -> StrongholdPiece.of(s.getComponents())))
                if (piece.box.intersects(chunkX << 4, chunkZ << 4, (chunkX << 4) + 15, (chunkZ << 4) + 15))
                    news |= piece.build(level, random);
            if (news) this.plans.save(start, this.func_143025_a());
        }
    }

    /** Those of 26.4 are built with the features of a chunk, see {@link #decorate}. */
    @Override
    public boolean generateStructuresInChunk(World world, Random random, int chunkX, int chunkZ) {
        if (this.rings() != null) return false;
        int x = (chunkX << 4) + 8;
        int z = (chunkZ << 4) + 8;
        super.hasStructureAt(0, 0, 0);
        return this.buildIn(new StructureBoundingBox(x, 0, z, x + 15, 255, z + 15), random);
    }

    @Override
    public void build(StructureBoundingBox area, Random random) {
        if (this.rings() != null) return;
        super.hasStructureAt(0, 0, 0);
        this.buildIn(area, random);
    }

    @SuppressWarnings("unchecked")
    private boolean buildIn(StructureBoundingBox area, Random random) {
        return this.plans.build(this.structureMap.values(), this.func_143025_a(), area, random);
    }

    /** The nearest one, also if none of its chunks was made yet. */
    @Override
    @SuppressWarnings("unchecked")
    public ChunkPosition func_151545_a(World world, int x, int y, int z) {
        // the eyes of ender find nothing in a world without structures
        if (!Structures.wantedIn(world)) return null;
        if (this.rings() == null) return super.func_151545_a(world, x, y, z);
        super.hasStructureAt(0, 0, 0);
        List<StructureStart> candidates = new ArrayList<>(this.structureMap.values());
        double nearest = Double.MAX_VALUE;
        ChunkPosition best = null;
        for (StructureStart start : candidates) {
            ChunkPosition at = this.goal(start);
            double distance = distance(at, x, z);
            if (distance >= nearest) continue;
            nearest = distance;
            best = at;
        }
        // blocks between what a ring says and the place
        int off = (Rings.REACH + 1) * 24;
        boolean[] seen = new boolean[this.rings.count()];
        while (true) {
            int next = -1;
            double distance = Math.pow(Math.sqrt(nearest) + off, 2);
            for (int i = 0; i < seen.length; i++) {
                int[] at = this.rings.about(i);
                double d = Math.pow((at[0] << 4) - x, 2) + Math.pow((at[1] << 4) - z, 2);
                if (seen[i] || d >= distance) continue;
                distance = d;
                next = i;
            }
            if (next < 0) return best;
            seen[next] = true;
            int[] place = this.rings.place(next);
            StructureStart start = this.plans.at(place[0], place[1]);
            if (start == null) continue;
            ChunkPosition at = this.goal(start);
            double d = distance(at, x, z);
            if (d >= nearest) continue;
            nearest = d;
            best = at;
        }
    }

    /**
     * The eyes of ender of 1.7.10 lead to the portal, those of 26.4 to the corner of the chunk with the first stairs.
     */
    private ChunkPosition goal(StructureStart start) {
        int chunkX = start.func_143019_e();
        int chunkZ = start.func_143018_f();
        StructureComponent stairs = (StructureComponent) start.getComponents()
            .get(0);
        if (this.plans.at(chunkX, chunkZ) == null) return stairs.func_151553_a();
        // not the middle that the stairs tell: they forget their portal with a restart
        StructureBoundingBox box = stairs.getBoundingBox();
        return new ChunkPosition(chunkX << 4, (box.minY + box.maxY) / 2, chunkZ << 4);
    }

    private static double distance(ChunkPosition at, int x, int z) {
        return Math.pow(at.chunkPosX - x, 2) + Math.pow(at.chunkPosZ - z, 2);
    }
}
