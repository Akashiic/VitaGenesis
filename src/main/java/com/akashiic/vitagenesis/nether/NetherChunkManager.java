package com.akashiic.vitagenesis.nether;

import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReferenceArray;

import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;

import com.akashiic.vitagenesis.nether.biome.NetherBiomes;
import com.akashiic.vitagenesis.nether.terrain.NetherTerrainGenerator;

/**
 * The biomes of the Nether for the rest of the game, which knows one per column: the one at
 * {@link NetherBiomes#STORED_Y}. One per loaded Nether; any thread may ask it.
 */
public final class NetherChunkManager extends WorldChunkManager {

    private static final int CACHE = 256;

    private final NetherTerrainGenerator terrain;
    private final AtomicReferenceArray<ChunkBiomes> cache = new AtomicReferenceArray<>(CACHE);

    NetherChunkManager(World world) {
        this.terrain = new NetherTerrainGenerator(world.getSeed());
    }

    /** Shared with the generator of the same world. */
    NetherTerrainGenerator terrain() {
        return this.terrain;
    }

    @Override
    public BiomeGenBase getBiomeGenAt(int x, int z) {
        return NetherGeneration.biome(this.chunk(x >> 4, z >> 4)[(z & 15) << 4 | x & 15]);
    }

    /** By block. */
    @Override
    public BiomeGenBase[] loadBlockGeneratorData(BiomeGenBase[] reuse, int x, int z, int width, int length) {
        BiomeGenBase[] biomes = array(reuse, width * length);
        for (int j = 0; j < length; j++) {
            for (int i = 0; i < width; i++) biomes[j * width + i] = this.getBiomeGenAt(x + i, z + j);
        }
        return biomes;
    }

    @Override
    public BiomeGenBase[] getBiomeGenAt(BiomeGenBase[] reuse, int x, int z, int width, int length, boolean cached) {
        return this.loadBlockGeneratorData(reuse, x, z, width, length);
    }

    /** By cell of 4 blocks. */
    @Override
    public BiomeGenBase[] getBiomesForGeneration(BiomeGenBase[] reuse, int x, int z, int width, int length) {
        BiomeGenBase[] biomes = array(reuse, width * length);
        for (int j = 0; j < length; j++) {
            for (int i = 0; i < width; i++) biomes[j * width + i] = this.cell(x + i, z + j);
        }
        return biomes;
    }

    @Override
    public float[] getRainfall(float[] reuse, int x, int z, int width, int length) {
        float[] rainfall = reuse == null || reuse.length < width * length ? new float[width * length] : reuse;
        for (int j = 0; j < length; j++) {
            for (int i = 0; i < width; i++) {
                rainfall[j * width + i] = Math.min(this.getBiomeGenAt(x + i, z + j).rainfall, 1.0F);
            }
        }
        return rainfall;
    }

    @Override
    @SuppressWarnings("rawtypes")
    public boolean areBiomesViable(int x, int z, int radius, List allowed) {
        for (int cz = z - radius >> 2; cz <= z + radius >> 2; cz++) {
            for (int cx = x - radius >> 2; cx <= x + radius >> 2; cx++) {
                if (!allowed.contains(this.cell(cx, cz))) return false;
            }
        }
        return true;
    }

    /** One of the cells around with an allowed biome, each with the same chance, or null. */
    @Override
    @SuppressWarnings("rawtypes")
    public ChunkPosition findBiomePosition(int x, int z, int radius, List allowed, Random random) {
        ChunkPosition found = null;
        int count = 0;
        for (int cz = z - radius >> 2; cz <= z + radius >> 2; cz++) {
            for (int cx = x - radius >> 2; cx <= x + radius >> 2; cx++) {
                if (!allowed.contains(this.cell(cx, cz))) continue;
                if (found == null || random.nextInt(count + 1) == 0) found = new ChunkPosition(cx << 2, 0, cz << 2);
                count++;
            }
        }
        return found;
    }

    private BiomeGenBase cell(int cellX, int cellZ) {
        return NetherGeneration.biome(
            this.terrain.biomes()
                .cell(cellX, cellZ));
    }

    private byte[] chunk(int chunkX, int chunkZ) {
        int slot = (chunkZ & 15) << 4 | chunkX & 15;
        ChunkBiomes entry = this.cache.get(slot);
        if (entry == null || entry.x != chunkX || entry.z != chunkZ) {
            byte[] biomes = this.terrain.biomes()
                .chunk(chunkX, chunkZ)
                .stored();
            entry = new ChunkBiomes(chunkX, chunkZ, biomes);
            this.cache.set(slot, entry);
        }
        return entry.biomes;
    }

    private static BiomeGenBase[] array(BiomeGenBase[] reuse, int size) {
        return reuse == null || reuse.length < size ? new BiomeGenBase[size] : reuse;
    }

    private static final class ChunkBiomes {

        final int x;
        final int z;
        final byte[] biomes;

        ChunkBiomes(int x, int z, byte[] biomes) {
            this.x = x;
            this.z = z;
            this.biomes = biomes;
        }
    }
}
