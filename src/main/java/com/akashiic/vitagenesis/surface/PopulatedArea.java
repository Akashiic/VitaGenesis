package com.akashiic.vitagenesis.surface;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.world.World;

import com.akashiic.vitagenesis.overworld.OverworldGeneration;

/**
 * The four chunks around the corner that the population of a chunk is centred on. The population reaches 8 blocks into
 * three neighbours, which may be old and lived in: every write checks the mark of the chunk it goes to.
 */
abstract class PopulatedArea {

    final World world;
    final Random r;
    private final int chunkX;
    private final int chunkZ;
    /** The 16x16 columns that are populated now: 8 blocks from each edge of the four chunks. */
    final int minX;
    final int minZ;
    private final boolean[] writable = new boolean[4];

    PopulatedArea(World world, Random r, int chunkX, int chunkZ) {
        this.world = world;
        this.r = r;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.minX = (chunkX << 4) + 8;
        this.minZ = (chunkZ << 4) + 8;
        for (int i = 0; i < 4; i++)
            this.writable[i] = NewChunks.isNew(world.getChunkFromChunkCoords(chunkX + (i & 1), chunkZ + (i >> 1)));
    }

    final boolean anyWritable() {
        return this.writable[0] || this.writable[1] || this.writable[2] || this.writable[3];
    }

    /**
     * Inside the four chunks (which are loaded), and in one that was not there before; not where the generator of the
     * new surface has its own plants.
     */
    final boolean writable(int x, int z) {
        int dx = (x >> 4) - this.chunkX;
        int dz = (z >> 4) - this.chunkZ;
        return dx >= 0 && dx <= 1
            && dz >= 0
            && dz <= 1
            && this.writable[dz << 1 | dx]
            && !OverworldGeneration.hasPlants(this.world, x, z);
    }

    final boolean set(int x, int y, int z, Block block, int meta) {
        return y >= 0 && this.writable(x, z) && this.world.setBlock(x, y, z, block, meta, 2);
    }

    /** Sets a plant where it could be planted; a missing block is skipped. */
    final void plant(int x, int y, int z, Block block, int meta) {
        if (block != null && block.canPlaceBlockAt(this.world, x, y, z)) this.set(x, y, z, block, meta);
    }
}
