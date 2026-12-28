package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;

import net.minecraft.block.Block;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityMagmaCube;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.structure.MapGenNetherBridge;
import net.minecraft.world.gen.structure.MapGenStructureData;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureNetherBridgePieces;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraftforge.common.util.ForgeDirection;

import com.akashiic.vitagenesis.noise.LegacyRandom;

/**
 * The fortresses of 1.7.10 at the places of 26.4, which they share with the bastions. Their plan did not change since:
 * with the random of 26.4 the pieces of 1.7.10 make the same one. It stays the class and the saved data that other mods
 * look for. In worlds without new fortresses it does what its parent does.
 */
final class Fortresses extends MapGenNetherBridge {

    private static final String LOOT = "chests/nether_bridge";
    private static final int CELLS = 12;
    /** Of the chests, above the lowest blocks of their pieces. */
    private static final int CHEST_Y = 2;
    private static final ForgeDirection[] SIDES = { ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH,
        ForgeDirection.WEST };

    /** null: the world gets no new fortresses. */
    private SurfaceStructures structures;
    /** Fortresses at other places than the grid has, which were begun before VitaGenesis came. */
    private List<StructureStart> old;

    /** Learns its world with the first chunk, as every generator of structures. */
    Fortresses() {}

    /** Can be asked before the first chunk is made. */
    Fortresses(World world) {
        this.worldObj = world;
    }

    @SuppressWarnings("unchecked")
    private void open(World world) {
        if (this.worldObj == world && this.old != null) return;
        this.worldObj = world;
        this.old = new ArrayList<>();
        this.structures = Structures.fortressesIn(world);
        if (this.structures == null) return;
        super.hasStructureAt(0, 0, 0); // loads the saved ones
        for (Object value : this.structureMap.values()) {
            StructureStart start = (StructureStart) value;
            if (!this.structures.complexAt(start.func_143019_e(), start.func_143018_f())) this.old.add(start);
        }
        this.structures.fortresses(this);
        List<BiomeGenBase.SpawnListEntry> spawns = this.getSpawnList();
        spawns.clear();
        spawns.add(new BiomeGenBase.SpawnListEntry(EntityBlaze.class, 10, 2, 3));
        spawns.add(new BiomeGenBase.SpawnListEntry(EntityPigZombie.class, 5, 4, 4));
        // wither skeletons (8) and skeletons (2): in the Nether four of five skeletons of 1.7.10 are wither skeletons
        spawns.add(new BiomeGenBase.SpawnListEntry(EntitySkeleton.class, 10, 5, 5));
        spawns.add(new BiomeGenBase.SpawnListEntry(EntityMagmaCube.class, 3, 4, 4));
    }

    @Override
    public void func_151539_a(IChunkProvider provider, World world, int chunkX, int chunkZ, Block[] blocks) {
        this.open(world);
        if (this.structures == null) super.func_151539_a(provider, world, chunkX, chunkZ, blocks);
        else this.structures.nearComplexes(
            chunkX,
            chunkZ,
            this.range,
            (x, z) -> this.func_151538_a(world, x, z, chunkX, chunkZ, blocks));
    }

    @Override
    protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
        // 1.7.10 has them in every Nether, that of 26.4 only in worlds with structures
        if (Structures.terrain(this.worldObj) != null && !Structures.wantedIn(this.worldObj)) return false;
        return this.structures == null ? super.canSpawnStructureAtCoords(chunkX, chunkZ)
            : this.structures.starts(StructureKind.FORTRESS, chunkX, chunkZ);
    }

    @Override
    protected StructureStart getStructureStart(int chunkX, int chunkZ) {
        return this.structures == null ? super.getStructureStart(chunkX, chunkZ)
            : plan(this.worldObj, this.worldObj.getSeed(), chunkX, chunkZ);
    }

    static StructureStart plan(World world, long seed, int chunkX, int chunkZ) {
        return new Start(world, new PlanRandom(seed, chunkX, chunkZ), chunkX, chunkZ);
    }

    /** The first draw is the direction of the first piece, and 26.4 counts the directions from another one. */
    private static final class PlanRandom extends LegacyRandom {

        private boolean turned;

        PlanRandom(long seed, int chunkX, int chunkZ) {
            super(0L);
            this.setLargeFeatureSeed(seed, chunkX, chunkZ);
        }

        @Override
        public int nextInt(int bound) {
            int drawn = super.nextInt(bound);
            if (this.turned) return drawn;
            this.turned = true;
            return drawn + 2 & 3;
        }
    }

    /** Whether one of the fortresses that were there before VitaGenesis reaches into a box. */
    boolean oldIn(Box box) {
        for (StructureStart start : this.old) if (start.getBoundingBox()
            .intersectsWith(box.minX, box.minZ, box.maxX, box.maxZ)) return true;
        return false;
    }

    private interface Test {

        boolean test(StructureStart start);
    }

    /** The first fortress around a position that passes; looks at few of them however many there are. */
    private StructureStart find(int x, int z, Test test) {
        this.open(this.worldObj);
        StructureStart[] found = { null };
        this.structures.nearComplexes(x >> 4, z >> 4, StructureKind.FORTRESS.reach, (cx, cz) -> {
            StructureStart start = (StructureStart) this.structureMap.get(ChunkCoordIntPair.chunkXZ2Int(cx, cz));
            if (found[0] == null && start != null && test.test(start)) found[0] = start;
        });
        if (found[0] == null) for (StructureStart start : this.old) if (test.test(start)) return start;
        return found[0];
    }

    /** False, and not an exception, before the world is known: every tick of a player may ask. */
    @Override
    public boolean hasStructureAt(int x, int y, int z) {
        if (this.worldObj == null) return false;
        this.open(this.worldObj);
        return super.hasStructureAt(x, y, z);
    }

    /** The fortress one of whose pieces has a position: its creatures spawn there. */
    @Override
    protected StructureStart func_143028_c(int x, int y, int z) {
        if (this.structures == null || this.old == null) return super.func_143028_c(x, y, z);
        return this.find(x, z, start -> {
            if (!start.getBoundingBox()
                .isVecInside(x, y, z)) return false;
            for (Object piece : start.getComponents()) if (((StructureComponent) piece).getBoundingBox()
                .isVecInside(x, y, z)) return true;
            return false;
        });
    }

    /**
     * Whether a position is in the box around a whole fortress: there its creatures spawn on nether bricks. 1.7.10
     * looks
     * at the first fortress only, and not at the height.
     */
    @Override
    public boolean func_142038_b(int x, int y, int z) {
        if (this.worldObj == null) return false;
        this.open(this.worldObj);
        if (this.structures == null) return super.func_142038_b(x, y, z);
        return this.find(
            x,
            z,
            start -> start.getBoundingBox()
                .isVecInside(x, y, z))
            != null;
    }

    /** The nearest one. */
    @Override
    public ChunkPosition func_151545_a(World world, int x, int y, int z) {
        this.open(world);
        if (this.structures == null) return super.func_151545_a(world, x, y, z);
        int[] at = this.structures.locate(StructureKind.FORTRESS, x, z, CELLS);
        return at == null ? null : new ChunkPosition(at[0], at[1], at[2]);
    }

    @Override
    public boolean generateStructuresInChunk(World world, Random random, int chunkX, int chunkZ) {
        this.open(world);
        if (this.structures == null) return super.generateStructuresInChunk(world, random, chunkX, chunkZ);
        int x = (chunkX << 4) + 8;
        int z = (chunkZ << 4) + 8;
        StructureBoundingBox area = new StructureBoundingBox(x, z, x + 15, z + 15);
        return this.dressed(
            world,
            this.startsIn(area),
            area,
            () -> super.generateStructuresInChunk(world, random, chunkX, chunkZ));
    }

    private static StructureBoundingBox chunk(int chunkX, int chunkZ) {
        int x = chunkX << 4;
        int z = chunkZ << 4;
        return new StructureBoundingBox(x, z, x + 15, z + 15);
    }

    boolean isIn(int chunkX, int chunkZ) {
        this.open(this.worldObj);
        return !this.startsIn(chunk(chunkX, chunkZ))
            .isEmpty();
    }

    /** What the fortresses have in one chunk, as 26.4 builds it, and not between four of them. */
    void buildIn(World world, Random random, int chunkX, int chunkZ) {
        StructureBoundingBox area = chunk(chunkX, chunkZ);
        List<StructureStart> starts = this.startsIn(area);
        this.dressed(world, starts, area, () -> {
            for (StructureStart start : starts) start.generateStructure(world, random, area);
            return true;
        });
        MapGenStructureData data = (MapGenStructureData) world.perWorldStorage
            .loadData(MapGenStructureData.class, this.func_143025_a());
        if (data != null) for (StructureStart start : starts) StartPlans.save(start, data);
    }

    /** Those of the grid and the old ones. */
    @SuppressWarnings("unchecked")
    private List<StructureStart> startsIn(StructureBoundingBox area) {
        List<StructureStart> starts = new ArrayList<>();
        if (this.structures == null) {
            super.hasStructureAt(0, 0, 0); // loads the saved ones
            for (Object start : this.structureMap.values()) add(starts, (StructureStart) start, area);
            return starts;
        }
        this.find(area.minX, area.minZ, start -> {
            add(starts, start, area);
            return false;
        });
        return starts;
    }

    private static void add(List<StructureStart> starts, StructureStart start, StructureBoundingBox area) {
        if (start.isSizeableStructure() && start.getBoundingBox()
            .intersectsWith(area)) starts.add(start);
    }

    /** Builds, and gives what comes the loot and the details of 26.4. */
    private boolean dressed(World world, List<StructureStart> starts, StructureBoundingBox area,
        BooleanSupplier build) {
        if (this.structures == null) return build.getAsBoolean();
        List<StructureComponent> pieces = new ArrayList<>();
        for (StructureStart start : starts) for (Object o : start.getComponents()) {
            StructureComponent piece = (StructureComponent) o;
            if (piece.getBoundingBox()
                .intersectsWith(area)) pieces.add(piece);
        }
        if (pieces.isEmpty()) return false;
        Set<TileEntityChest> before = chests(world, area);
        boolean any = build.getAsBoolean();
        Set<TileEntityChest> after = chests(world, area);
        after.removeAll(before);
        for (StructureComponent piece : pieces) {
            this.fill(piece, after);
            finish(world, piece, area);
        }
        return any;
    }

    /** Gives the chests the loot of 26.4. */
    private void fill(StructureComponent piece, Set<TileEntityChest> chests) {
        if (!hasChest(piece)) return;
        StructureBoundingBox box = piece.getBoundingBox();
        for (TileEntityChest chest : chests)
            if (box.isVecInside(chest.xCoord, chest.yCoord, chest.zCoord)) this.structures.fill(chest, LOOT);
    }

    private static boolean hasChest(StructureComponent piece) {
        return piece instanceof StructureNetherBridgePieces.Corridor
            || piece instanceof StructureNetherBridgePieces.Corridor2;
    }

    /**
     * What 26.4 has that the pieces of 1.7.10 do not: a fence at the last corner of the large rooms, and other sides
     * for the chests.
     */
    static void finish(World world, StructureComponent piece, StructureBoundingBox area) {
        StructureBoundingBox box = piece.getBoundingBox();
        if (hasChest(piece)) {
            for (int x = Math.max(box.minX, area.minX); x <= Math.min(box.maxX, area.maxX); x++)
                for (int z = Math.max(box.minZ, area.minZ); z <= Math.min(box.maxZ, area.maxZ); z++)
                    if (world.getBlock(x, box.minY + CHEST_Y, z) == Blocks.chest) turn(world, x, box.minY + CHEST_Y, z);
        } else if (piece instanceof StructureNetherBridgePieces.Entrance
            || piece instanceof StructureNetherBridgePieces.NetherStalkRoom) {
                for (int x : new int[] { box.minX, box.maxX }) for (int z : new int[] { box.minZ, box.maxZ })
                    if (area.isVecInside(x, box.maxY, z) && world.getBlock(x, box.maxY, z) != Blocks.nether_brick_fence)
                        world.setBlock(x, box.maxY, z, Blocks.nether_brick_fence, 0, 2);
            }
    }

    /** Away from the only wall next to it, or else to a side that is open. */
    private static void turn(World world, int x, int y, int z) {
        ForgeDirection wall = null;
        for (ForgeDirection side : SIDES) {
            if (world.getBlock(x + side.offsetX, y, z + side.offsetZ) == Blocks.chest) return;
            if (!solid(world, x, y, z, side)) continue;
            if (wall != null) {
                wall = null;
                break;
            }
            wall = side;
        }
        ForgeDirection front = ForgeDirection.NORTH;
        if (wall != null) {
            front = wall.getOpposite();
        } else {
            if (solid(world, x, y, z, front)) front = ForgeDirection.SOUTH;
            if (solid(world, x, y, z, front)) front = ForgeDirection.WEST;
            if (solid(world, x, y, z, front)) front = ForgeDirection.EAST;
        }
        world.setBlockMetadataWithNotify(x, y, z, front.ordinal(), 2);
    }

    private static boolean solid(World world, int x, int y, int z, ForgeDirection side) {
        return world.getBlock(x + side.offsetX, y, z + side.offsetZ)
            .isOpaqueCube();
    }

    private static Set<TileEntityChest> chests(World world, StructureBoundingBox area) {
        Set<TileEntityChest> chests = new HashSet<>();
        for (int cx = area.minX >> 4; cx <= area.maxX >> 4; cx++)
            for (int cz = area.minZ >> 4; cz <= area.maxZ >> 4; cz++)
                for (Object te : world.getChunkFromChunkCoords(cx, cz).chunkTileEntityMap.values())
                    if (te instanceof TileEntityChest) {
                        TileEntityChest chest = (TileEntityChest) te;
                        if (area.isVecInside(chest.xCoord, area.minY, chest.zCoord)) chests.add(chest);
                    }
        return chests;
    }
}
