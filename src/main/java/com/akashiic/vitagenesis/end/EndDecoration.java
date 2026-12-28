package com.akashiic.vitagenesis.end;

import java.util.LinkedHashSet;
import java.util.Random;

import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeDecorator;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;

import com.akashiic.vitagenesis.GenStats;
import com.akashiic.vitagenesis.end.biome.EndBiomes;
import com.akashiic.vitagenesis.end.feature.EndFeatures;

/**
 * Places the features in the chunks of one End. Those of 26.4 reach into all of the chunks around, while 1.7.10
 * populates between four of them: a chunk gets its features once all of the 3 x 3 are loaded and what other mods put
 * into it is there. So no feature ever loads or generates a chunk, and none is cut off, except where an older End
 * begins.
 *
 * <p>
 * Normally the population of a chunk completes such a square, and the features go in with it. Otherwise the chunk
 * waits, also in its save, until the chunks around are loaded again; those come one after the other in the ticks of the
 * world.
 */
final class EndDecoration {

    /** What the waiting chunks may take of a tick; at least one gets its turn. */
    private static final long TICK_NANOS = 5_000_000L;
    private static final int DRAGON_Y = 128;

    private final World world;
    private final EndFeatures features;
    private final LoadedEnd area;
    private final LinkedHashSet<Long> queue = new LinkedHashSet<>();

    EndDecoration(World world, EndBiomes biomes) {
        this.world = world;
        this.features = new EndFeatures(world.getSeed(), biomes);
        this.area = new LoadedEnd(world);
    }

    /**
     * What is left of the decoration of 1.7.10 on the main island: the events of the ores, for other mods, and the
     * dragon if nothing else brings it.
     */
    static void decorateMainIsland(World world, Random random, int chunkX, int chunkZ) {
        new BiomeDecorator() {

            @Override
            protected void genDecorations(BiomeGenBase biome) {
                this.generateOres();
            }
        }.decorateChunk(world, random, BiomeGenBase.sky, chunkX << 4, chunkZ << 4);
        if (chunkX != 0 || chunkZ != 0 || EndFight.isActive(world)) return;
        EntityDragon dragon = new EntityDragon(world);
        dragon.setLocationAndAngles(0.0D, DRAGON_Y, 0.0D, random.nextFloat() * 360.0F, 0.0F);
        world.spawnEntityInWorld(dragon);
    }

    /** After the population of a chunk, which was the last one missing for up to four chunks. */
    void populated(int chunkX, int chunkZ) {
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
        if (middle == null || !EndChunks.isBare(middle)) return false;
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
        Chunk chunk = this.loaded(chunkX, chunkZ);
        // first, so that a failure is not repeated each time the chunk is loaded
        EndChunks.decorated(chunk);
        this.area.moveTo(chunkX, chunkZ);
        try {
            this.features.decorate(this.area, chunkX, chunkZ);
        } finally {
            this.area.release();
        }
        if (this.area.isShining()) EndLight.darken(chunk);
        GenStats.add(GenStats.END_DECORATION, System.nanoTime() - start);
    }
}
