package com.akashiic.vitagenesis.structure;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;

/** The terrain of a Nether that VitaGenesis does not generate, from chunks that are made for it and thrown away. */
final class ProvidedTerrain implements NetherTerrain {

    interface Generator {

        Chunk provide(int chunkX, int chunkZ);
    }

    private static final int KEPT = 16;
    private static final int HEIGHT = 128;

    private final World world;
    private final Generator generator;
    private final Map<Long, byte[]> chunks = new LinkedHashMap<Long, byte[]>(KEPT, 0.75F, true) {

        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, byte[]> eldest) {
            return this.size() > KEPT;
        }
    };

    ProvidedTerrain(World world, Generator generator) {
        this.world = world;
        this.generator = generator;
    }

    @Override
    public BiomeGenBase biome(int x, int y, int z) {
        return this.world.getWorldChunkManager()
            .getBiomeGenAt(x, z);
    }

    @Override
    public void column(int x, int z, boolean[] solid) {
        byte[] codes = this.codes(x >> 4, z >> 4);
        int at = ((x & 15) << 4 | z & 15) << 7;
        for (int y = 0; y < solid.length; y++) solid[y] = y < HEIGHT && codes[at | y] > LAVA;
    }

    @Override
    public void blocks(int chunkX, int chunkZ, byte[] out) {
        System.arraycopy(this.codes(chunkX, chunkZ), 0, out, 0, out.length);
    }

    private byte[] codes(int chunkX, int chunkZ) {
        long key = ChunkCoordIntPair.chunkXZ2Int(chunkX, chunkZ);
        byte[] codes = this.chunks.get(key);
        if (codes != null) return codes;
        Chunk chunk = this.generator.provide(chunkX, chunkZ);
        codes = new byte[16 * 16 * HEIGHT];
        for (int i = 0; i < codes.length; i++) codes[i] = code(chunk.getBlock(i >> 11, i & 127, i >> 7 & 15));
        this.chunks.put(key, codes);
        return codes;
    }

    private static byte code(Block block) {
        if (block.getMaterial() == Material.lava) return LAVA;
        if (!block.getMaterial()
            .blocksMovement()) return AIR;
        return block == Blocks.bedrock ? BEDROCK : block == Blocks.netherrack ? NETHERRACK : SOLID;
    }

    private static final byte SOLID = 4;
}
