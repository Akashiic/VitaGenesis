package com.akashiic.vitagenesis.overworld.decor;

import java.util.LinkedHashSet;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockMushroom;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.SpawnerAnimals;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.vitagenesis.ChunkResend;
import com.akashiic.vitagenesis.GenStats;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.nether.noise.FeatureRandom;
import com.akashiic.vitagenesis.overworld.blend.OldTerrain;
import com.akashiic.vitagenesis.overworld.feature.State;
import com.akashiic.vitagenesis.overworld.feature.SurfaceArea;
import com.akashiic.vitagenesis.overworld.feature.SurfaceFeatures;
import com.akashiic.vitagenesis.structure.BuriedLoot;
import com.akashiic.vitagenesis.surface.OceanLife;

/**
 * Places the trees and plants of 26.4 in the new chunks of one overworld. They reach into all of the chunks around,
 * while 1.7.10 populates between four of them: a chunk gets its own once all of the 3 x 3 are loaded, the structures of
 * 1.7.10 that touch it are there and its underground is done. So no feature ever loads or generates a chunk, and none
 * is cut off, except where the old terrain begins: that never changes.
 *
 * <p>
 * Normally the population of a chunk completes such a square, and the features go in with it. Otherwise the chunk
 * waits, also in its save, until the chunks around are loaded again; those come one after the other in the ticks of the
 * world.
 */
public final class SurfaceDecoration {

    /** Among the denied groups of features: the animals that a new chunk comes with. */
    public static final int NO_ANIMALS = 1 << 30;

    /** What the waiting chunks may take of a tick; at least one gets its turn. */
    private static final long TICK_NANOS = 5_000_000L;
    /** In the data of a chunk that waits, next to its {@link TerrainHeights}. */
    private static final String DENIED = "X";
    private static final String UNDERGROUND_DONE = "U";

    private static final State WATER = State.of("water");

    private final WorldServer world;
    private final SurfaceArea area;
    private final LoadedArea chunks;
    private final AreaLight light;
    private final FeatureRandom random = new FeatureRandom();
    private final LinkedHashSet<Long> queue = new LinkedHashSet<>();

    public SurfaceDecoration(WorldServer world, OldTerrain oldTerrain) {
        this.world = world;
        this.area = new SurfaceArea(BellowAPI.getMinY(world), 256);
        this.chunks = new LoadedArea(world, oldTerrain);
        this.light = new AreaLight(world, this.chunks);
    }

    private static NBTTagCompound data(Chunk chunk) {
        return BellowAPI.getGeneratorData(chunk, VitaGenesis.GENERATOR_ID);
    }

    /** What is below the surface of the chunk is placed, so that nothing cuts through the trees any more. */
    public void undergroundDone(Chunk chunk) {
        NBTTagCompound data = data(chunk);
        if (!TerrainHeights.has(data)) return;
        data.setBoolean(UNDERGROUND_DONE, true);
        chunk.setChunkModified();
        if (this.isReady(chunk.xPosition, chunk.zPosition)) this.enqueue(chunk.xPosition, chunk.zPosition);
    }

    /**
     * After the population of a chunk, which was the last one missing for up to four chunks.
     *
     * @param denied what other mods forbid in this chunk: {@link SurfaceFeatures.Group}s, one bit each, and
     *               {@link #NO_ANIMALS}
     */
    public void populated(int chunkX, int chunkZ, int denied) {
        Chunk chunk = this.loaded(chunkX, chunkZ);
        if (chunk == null) return;
        NBTTagCompound data = data(chunk);
        if (denied != 0 && TerrainHeights.has(data)) data.setInteger(DENIED, denied);
        for (int x = chunkX; x <= chunkX + 1; x++) {
            for (int z = chunkZ; z <= chunkZ + 1; z++) if (this.isReady(x, z)) this.decorate(x, z);
        }
    }

    /** A chunk that comes from its save may be the one that others wait for. */
    public void loaded(Chunk chunk) {
        for (int x = chunk.xPosition - 1; x <= chunk.xPosition + 1; x++) {
            for (int z = chunk.zPosition - 1; z <= chunk.zPosition + 1; z++) {
                if (this.isReady(x, z)) this.enqueue(x, z);
            }
        }
    }

    private void enqueue(int chunkX, int chunkZ) {
        this.queue.add(ChunkCoordIntPair.chunkXZ2Int(chunkX, chunkZ));
    }

    public void tick() {
        if (this.queue.isEmpty()) return;
        long start = System.nanoTime();
        do {
            long next = this.queue.iterator()
                .next();
            this.queue.remove(next);
            int x = (int) next;
            int z = (int) (next >> 32);
            if (this.isReady(x, z)) this.decorate(x, z);
        } while (!this.queue.isEmpty() && System.nanoTime() - start < TICK_NANOS);
    }

    private Chunk loaded(int chunkX, int chunkZ) {
        IChunkProvider provider = this.world.getChunkProvider();
        return provider.chunkExists(chunkX, chunkZ) ? provider.provideChunk(chunkX, chunkZ) : null;
    }

    private boolean isReady(int chunkX, int chunkZ) {
        Chunk middle = this.loaded(chunkX, chunkZ);
        if (middle == null) return false;
        NBTTagCompound data = data(middle);
        if (!TerrainHeights.has(data) || !data.getBoolean(UNDERGROUND_DONE)) return false;
        for (int x = chunkX - 1; x <= chunkX + 1; x++) {
            for (int z = chunkZ - 1; z <= chunkZ + 1; z++) {
                Chunk chunk = this.loaded(x, z);
                // the population of a chunk builds up to the middle of the next ones
                if (chunk == null || !chunk.isTerrainPopulated && x <= chunkX && z <= chunkZ) return false;
            }
        }
        return true;
    }

    private void decorate(int chunkX, int chunkZ) {
        long start = System.nanoTime();
        this.chunks.moveTo(chunkX, chunkZ);
        Chunk chunk = this.chunks.chunk(chunkX << 4, chunkZ << 4);
        NBTTagCompound data = data(chunk);
        int denied = data.getInteger(DENIED);
        // first, so that a failure is not repeated each time the chunk is loaded
        TerrainHeights.forget(data);
        data.removeTag(DENIED);
        data.removeTag(UNDERGROUND_DONE);
        chunk.setChunkModified();
        long seed = this.world.getSeed();
        try {
            this.random.setDecorationSeed(seed, chunkX << 4, chunkZ << 4);
            this.area.reset(chunkX, chunkZ, this.chunks, new Random(this.random.nextLong()));
            SurfaceFeatures.place(this.area, seed, chunkX, chunkZ, this.chunks.presentBiomes(), denied);
            this.area.changes(this.chunks::set);
            this.area.changes((x, y, z, state) -> {
                this.dropIfLoose(x, y, z);
                this.dropIfLoose(x, y + 1, z);
                this.dropIfLoose(x, y - 1, z);
            });
            this.light.light(chunkX, chunkZ);
            for (int[] at : this.chunks.withTiles) this.fillTile(at[0], at[1], at[2]);
            for (int[] at : this.chunks.inWater) OceanLife.fillWater(this.world, at[0], at[1], at[2]);
            this.chunks.forEachChanged((changed, sections) -> ChunkResend.sections(this.world, changed, sections));
        } finally {
            this.chunks.release();
        }
        if ((denied & NO_ANIMALS) == 0) {
            this.random.setDecorationSeed(seed, chunkX << 4, chunkZ << 4);
            SpawnerAnimals.performWorldGenSpawning(
                this.world,
                this.world.getBiomeGenForCoords(chunkX << 4 | 8, chunkZ << 4 | 8),
                chunkX << 4,
                chunkZ << 4,
                16,
                16,
                this.random);
        }
        GenStats.add(GenStats.OVERWORLD_DECORATION, System.nanoTime() - start);
    }

    /**
     * Takes away a plant that the first tick of 1.7.10 would drop as an item: some may grow here only in 26.4, and some
     * lost what they stood on to a feature of the next chunk. The light is not there yet for mushrooms, but those stay
     * until something next to them changes, as in 26.4.
     */
    private void dropIfLoose(int x, int y, int z) {
        if (!LoadedArea.isInWorld(y) || !this.chunks.isLoadedAround(x, z)) return;
        Block block = this.chunks.blockAt(x, y, z);
        if (block == Blocks.air || block.isOpaqueCube()
            || block instanceof BlockMushroom
            || block.getMaterial() == Material.leaves
            || !this.chunks.isKnown(x, y, z)
            || block.canBlockStay(this.world, x, y, z)) return;
        this.chunks.set(x, y, z, block.getMaterial() == Material.water ? WATER : State.AIR);
        this.dropIfLoose(x, y + 1, z);
        this.dropIfLoose(x, y - 1, z);
    }

    /** Bees for a nest, what tells a creaking heart that it grew here, and what is in the sand of a well. */
    private void fillTile(int x, int y, int z) {
        TileEntity tile = this.world.getTileEntity(x, y, z);
        if (tile == null) return;
        Block block = this.world.getBlock(x, y, z);
        if (block == SurfaceBlocks.suspiciousSand) {
            BuriedLoot.bury(this.world, x, y, z, BuriedLoot.DESERT_WELL);
            return;
        }
        NBTTagCompound saved = new NBTTagCompound();
        tile.writeToNBT(saved);
        if (block == SurfaceBlocks.beeNest) {
            NBTTagList bees = new NBTTagList();
            for (int i = 2 + this.random.nextInt(2); i > 0; i--) {
                NBTTagCompound entity = new NBTTagCompound();
                entity.setString("id", "etfuturum.bee");
                NBTTagCompound bee = new NBTTagCompound();
                bee.setTag("EntityData", entity);
                bee.setInteger("TicksInHive", this.random.nextInt(599));
                bee.setInteger("MinOccupationTicks", 600);
                bees.appendTag(bee);
            }
            saved.setTag("Bees", bees);
        } else if (block == SurfaceBlocks.creakingHeart) {
            saved.setBoolean("natural", true);
        } else {
            return;
        }
        tile.readFromNBT(saved);
    }
}
