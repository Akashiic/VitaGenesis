package com.akashiic.vitagenesis.overworld;

import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReferenceArray;

import net.minecraft.world.ChunkPosition;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;

import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;
import com.akashiic.vitagenesis.overworld.blend.Blender;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;
import com.akashiic.vitagenesis.overworld.terrain.ColumnCache;
import com.akashiic.vitagenesis.overworld.terrain.OverworldChunk;

/**
 * The biomes of the overworld for the rest of the game, which knows one per column: the one at the surface. For a chunk
 * that is not generated they can be a few blocks off at a border, and know nothing of old terrain near by; the
 * generator
 * gives those of its chunks. Any thread may ask it.
 */
public final class OverworldChunkManager extends WorldChunkManager {

    private static final int CACHE = 256;
    /** No cave biome is that high above the ground. */
    private static final int HIGH = OverworldChunk.TOP - 1;

    final OverworldNoises noises;
    final OverworldBiomes biomes;
    private final ModBiomes modBiomes;
    /** Guards itself: it is for one thread. */
    private final ColumnCache columns;
    /** Another one, as it is asked for while the first one is in use. Guards itself too. */
    private final ColumnCache landColumns;
    private final ModBiomes.Land land = this::findLand;
    private final AtomicReferenceArray<ChunkBiomes> cache = new AtomicReferenceArray<>(CACHE);

    OverworldChunkManager(long seed) {
        this.noises = new OverworldNoises(seed);
        this.biomes = new OverworldBiomes(seed, this.noises);
        this.modBiomes = new ModBiomes(seed);
        this.columns = new ColumnCache(this.noises);
        this.landColumns = new ColumnCache(this.noises);
    }

    /** The biome of a column whose highest block is just below {@code y}. */
    BiomeGenBase column(OverworldBiomes.Area area, int x, int y, int z) {
        int old = area.oldAt(x, y, z);
        if (old >= 0 && BiomeGenBase.getBiomeGenArray()[old] != null) return BiomeGenBase.getBiomeGenArray()[old];
        OverworldBiome biome = area.at(x, y, z);
        if (biome.isCave()) biome = area.at(x, HIGH, z);
        return this.choose(x, z, biome);
    }

    /** The biome of another mod that a column has in place of one of 26.4, or null. */
    BiomeGenBase other(int x, int z, OverworldBiome biome) {
        return this.modBiomes.at(x, z, biome, this.land);
    }

    private OverworldBiome findLand(int x, int z, OverworldBiome instead) {
        synchronized (this.landColumns) {
            return this.biomes.land(this.landColumns, x >> 2, z >> 2, instead);
        }
    }

    private BiomeGenBase choose(int x, int z, OverworldBiome biome) {
        BiomeGenBase other = this.other(x, z, biome);
        return other == null ? WorldBiomes.of(biome) : other;
    }

    /** The biomes of a chunk that is being generated, by z and then x. */
    void set(int chunkX, int chunkZ, BiomeGenBase[] biomes) {
        this.cache.set(slot(chunkX, chunkZ), new ChunkBiomes(chunkX, chunkZ, biomes));
    }

    private static int slot(int chunkX, int chunkZ) {
        return (chunkZ & 15) << 4 | chunkX & 15;
    }

    private BiomeGenBase[] chunk(int chunkX, int chunkZ) {
        int slot = slot(chunkX, chunkZ);
        ChunkBiomes entry = this.cache.get(slot);
        if (entry == null || entry.x != chunkX || entry.z != chunkZ) {
            entry = new ChunkBiomes(chunkX, chunkZ, this.find(chunkX, chunkZ));
            this.cache.set(slot, entry);
        }
        return entry.biomes;
    }

    private BiomeGenBase[] find(int chunkX, int chunkZ) {
        BiomeGenBase[] found = new BiomeGenBase[256];
        synchronized (this.columns) {
            OverworldBiomes.Area area = this.biomes.chunk(this.columns, chunkX, chunkZ, Blender.EMPTY, id -> null);
            for (int i = 0; i < 256; i++) {
                int x = chunkX << 4 | i & 15;
                int z = chunkZ << 4 | i >> 4;
                found[i] = this.column(area, x, this.columns.smoothSurface(x, z), z);
            }
        }
        return found;
    }

    private BiomeGenBase cell(int cellX, int cellZ) {
        OverworldBiome biome;
        synchronized (this.columns) {
            biome = this.biomes.cell(this.columns, cellX, HIGH >> 2, cellZ);
        }
        return this.choose((cellX << 2) + 2, (cellZ << 2) + 2, biome);
    }

    @Override
    public BiomeGenBase getBiomeGenAt(int x, int z) {
        return this.chunk(x >> 4, z >> 4)[(z & 15) << 4 | x & 15];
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

    private static BiomeGenBase[] array(BiomeGenBase[] reuse, int size) {
        return reuse == null || reuse.length < size ? new BiomeGenBase[size] : reuse;
    }

    private static final class ChunkBiomes {

        final int x;
        final int z;
        final BiomeGenBase[] biomes;

        ChunkBiomes(int x, int z, BiomeGenBase[] biomes) {
            this.x = x;
            this.z = z;
            this.biomes = biomes;
        }
    }
}
