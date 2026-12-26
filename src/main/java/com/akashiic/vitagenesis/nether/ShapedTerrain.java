package com.akashiic.vitagenesis.nether;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.akashiic.vitagenesis.nether.terrain.NetherChunk;
import com.akashiic.vitagenesis.nether.terrain.NetherTerrainGenerator;
import com.akashiic.vitagenesis.structure.NetherBeard;
import com.akashiic.vitagenesis.structure.NetherStructures;
import com.akashiic.vitagenesis.structure.NetherTerrain;

/**
 * The terrain of one Nether as its chunks are made of it and its structures see it. Keeps the last chunks, because a
 * structure looks at the ones it will stand in before they are generated.
 */
final class ShapedTerrain implements NetherTerrain {

    /** 32 KB each. */
    private static final int CACHE = 64;

    private final World world;
    private final NetherTerrainGenerator generator;
    private final Map<Long, byte[]> cache = new LinkedHashMap<Long, byte[]>(CACHE * 2, 0.75F, true) {

        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, byte[]> eldest) {
            return this.size() > CACHE;
        }
    };

    ShapedTerrain(World world, NetherTerrainGenerator generator) {
        this.world = world;
        this.generator = generator;
    }

    @Override
    public BiomeGenBase biome(int x, int y, int z) {
        return NetherGeneration.biome(
            this.generator.biomes()
                .cell(x >> 2, z >> 2));
    }

    @Override
    public void column(int x, int z, boolean[] solid) {
        this.generator.column(x, z, solid);
    }

    @Override
    public void blocks(int chunkX, int chunkZ, byte[] out) {
        System.arraycopy(this.blocks(chunkX, chunkZ), 0, out, 0, NetherChunk.SIZE);
    }

    /** By the codes and in the order of {@link NetherChunk}. Not to be changed. */
    byte[] blocks(int chunkX, int chunkZ) {
        Long key = ChunkCoordIntPair.chunkXZ2Int(chunkX, chunkZ);
        synchronized (this.cache) {
            byte[] known = this.cache.get(key);
            if (known != null) return known;
        }
        NetherBeard beard = NetherStructures.beard(this.world, chunkX, chunkZ);
        byte[] blocks = new byte[NetherChunk.SIZE];
        this.generator.generate(chunkX, chunkZ, beard == null ? null : beard::density, blocks);
        synchronized (this.cache) {
            this.cache.put(key, blocks);
        }
        return blocks;
    }
}
