package com.akashiic.vitagenesis.nether.decor;

import java.util.LinkedHashSet;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.ForgeModContainer;

import com.akashiic.vitagenesis.GenStats;
import com.akashiic.vitagenesis.nether.NetherGeneration;
import com.akashiic.vitagenesis.nether.biome.NetherBiomes;
import com.akashiic.vitagenesis.nether.feature.FeatureArea;
import com.akashiic.vitagenesis.nether.feature.NetherFeatures;
import com.akashiic.vitagenesis.nether.noise.FeatureRandom;
import com.akashiic.vitagenesis.nether.terrain.NetherChunk;

/**
 * Places the features in the chunks of one Nether. Those of 26.4 reach into all of the chunks around, while 1.7.10
 * populates between four of them: a chunk gets its features once all of the 3 x 3 are loaded and the structures of
 * 1.7.10 that touch it are there. So no feature ever loads or generates a chunk, and none is cut off.
 *
 * <p>
 * Normally the population of a chunk completes such a square, and the features go in with it. Otherwise the chunk
 * waits,
 * also in its save, until the chunks around are loaded again; those come one after the other in the ticks of the world.
 */
public final class NetherDecoration {

    /** What the waiting chunks may take of a tick; at least one gets its turn. */
    private static final long TICK_NANOS = 5_000_000L;

    private final World world;
    private final NetherBiomes biomes;
    private final NetherFeatures features;
    private final FeatureArea area = new FeatureArea();
    private final LoadedChunks chunks;
    private final BlockLight light;
    private final FeatureRandom animals = new FeatureRandom();
    private final LinkedHashSet<Long> queue = new LinkedHashSet<>();

    public NetherDecoration(World world, NetherBiomes biomes) {
        this.world = world;
        this.biomes = biomes;
        this.features = new NetherFeatures(world.getSeed());
        this.chunks = new LoadedChunks(world);
        this.light = new BlockLight(world, this.chunks);
    }

    /** A chunk that was just generated: from now on features may change it. */
    public static void generated(Chunk chunk) {
        ChunkMarks.add(chunk, ChunkMarks.GENERATED);
    }

    /**
     * After the population of a chunk, which was the last one missing for up to four chunks.
     *
     * @param denied the features that other mods forbid in this chunk, as in {@link NetherFeatures#decorate}
     */
    public void populated(int chunkX, int chunkZ, int denied) {
        Chunk chunk = this.loaded(chunkX, chunkZ);
        if (chunk == null) return;
        if (denied != 0) ChunkMarks.deny(chunk, denied);
        for (int x = chunkX; x <= chunkX + 1; x++) {
            for (int z = chunkZ; z <= chunkZ + 1; z++) if (this.isReady(x, z)) this.decorate(x, z);
        }
    }

    /** A chunk that comes from its save may be the one that others wait for. */
    void loaded(Chunk chunk) {
        for (int x = chunk.xPosition - 1; x <= chunk.xPosition + 1; x++) {
            for (int z = chunk.zPosition - 1; z <= chunk.zPosition + 1; z++) {
                if (this.isReady(x, z)) this.queue.add(ChunkCoordIntPair.chunkXZ2Int(x, z));
            }
        }
    }

    void tick() {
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
        if (middle == null || !ChunkMarks.isWaiting(middle)) return false;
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
        // first, so that a failure is not repeated each time the chunk is loaded
        ChunkMarks.add(chunk, ChunkMarks.DECORATED);
        try {
            this.area.reset(chunkX, chunkZ, this.chunks);
            this.features
                .decorate(this.area, this.biomes.chunk(chunkX, chunkZ), chunkX, chunkZ, ChunkMarks.denied(chunk));
            this.area.changes(this.chunks::set);
            this.area.springs(this::flow);
            this.light.light(chunkX, chunkZ, this.area);
            this.chunks.forEachChanged(this::changed);
        } finally {
            this.chunks.release();
        }
        if (this.world instanceof WorldServer server) {
            this.animals.setDecorationSeed(server.getSeed(), chunkX << 4, chunkZ << 4);
            NetherGeneration.spawnAnimals(server, chunkX, chunkZ, this.animals);
        }
        GenStats.add(GenStats.NETHER_DECORATION, System.nanoTime() - start);
    }

    /** Most springs are shut in, and stay as they are. */
    private void flow(int x, int y, int z, byte code) {
        if (code != NetherChunk.LAVA || this.chunks.blockAt(x, y, z) != Blocks.lava) return;
        boolean open = this.chunks.block(x, y - 1, z) == NetherChunk.AIR
            || this.chunks.block(x - 1, y, z) == NetherChunk.AIR
            || this.chunks.block(x + 1, y, z) == NetherChunk.AIR
            || this.chunks.block(x, y, z - 1) == NetherChunk.AIR
            || this.chunks.block(x, y, z + 1) == NetherChunk.AIR;
        if (!open) return;
        Block flowing = Blocks.flowing_lava;
        this.chunks.section(x, y, z)
            .func_150818_a(x & 15, y & 15, z & 15, flowing);
        this.world.scheduleBlockUpdate(x, y, z, flowing, 1);
    }

    /** Clients that have the chunk already get the sections anew: marked enough blocks, the game sends them whole. */
    private void changed(Chunk chunk, int sections) {
        chunk.setChunkModified();
        if (!(this.world instanceof WorldServer server) || !server.getPlayerManager()
            .func_152621_a(chunk.xPosition, chunk.zPosition)) return;
        int blocks = Math.max(ForgeModContainer.clumpingThreshold, Integer.bitCount(sections));
        int section = 0;
        for (int i = 0; i < blocks; i++) {
            do section = section + 1 & 15; while ((sections >> section & 1) == 0);
            // another position each time, or the game would count it once
            int x = (chunk.xPosition << 4) + (i & 15);
            int z = (chunk.zPosition << 4) + (i >> 4 & 15);
            this.world.markBlockForUpdate(x, (section << 4) + (i >> 8 & 15), z);
        }
    }
}
