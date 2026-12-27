package com.akashiic.vitagenesis.nether;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.ChunkProviderHell;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.ChunkProviderEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;

import com.akashiic.vitagenesis.GenStats;
import com.akashiic.vitagenesis.nether.decor.DecorBlocks;
import com.akashiic.vitagenesis.nether.decor.NetherDecoration;
import com.akashiic.vitagenesis.nether.terrain.NetherChunk;
import com.akashiic.vitagenesis.nether.terrain.NetherTerrainGenerator;
import com.akashiic.vitagenesis.structure.NetherStructures;

/**
 * Generates the Nether of 26.4. A {@code ChunkProviderHell} because other mods look for that class and the fortresses
 * in
 * its field; nothing of the terrain and decoration of 1.7.10 is left, and its spawns ({@code getPossibleCreatures})
 * serve as they are.
 *
 * <p>
 * Of the events of the vanilla generator only {@code InitNoiseField} is missing: it offers the array of a noise that
 * does not exist here. The parent already fired those for the fortresses, caves and noises, but what other mods answer
 * is not used.
 */
public final class NetherGenerator extends ChunkProviderHell {

    private final World world;
    private final Random random = new Random();
    private final ShapedTerrain terrain;
    private final NetherDecoration decoration;

    NetherGenerator(World world) {
        super(world, world.getSeed());
        this.world = world;
        NetherTerrainGenerator plain = world.getWorldChunkManager() instanceof NetherChunkManager nether
            ? nether.terrain()
            : new NetherTerrainGenerator(world.getSeed());
        this.terrain = new ShapedTerrain(world, plain);
        this.decoration = new NetherDecoration(world, plain.biomes());
        this.genNetherBridge = NetherStructures.fortresses(world, this.terrain);
    }

    /** The terrain without structures and decoration, for the self test. */
    public byte[] terrain(int chunkX, int chunkZ) {
        return this.terrain.blocks(chunkX, chunkZ);
    }

    /** @return null if the world has another generator */
    static NetherDecoration decoration(World world) {
        return world instanceof WorldServer server && server.theChunkProviderServer != null
            && server.theChunkProviderServer.currentChunkProvider instanceof NetherGenerator generator
                ? generator.decoration
                : null;
    }

    @Override
    public Chunk provideChunk(int chunkX, int chunkZ) {
        long start = System.nanoTime();
        byte[] codes = this.terrain.blocks(chunkX, chunkZ);
        Block[] blocks = new Block[NetherChunk.SIZE];
        byte[] meta = new byte[NetherChunk.SIZE];
        for (int i = 0; i < codes.length; i++) {
            if (codes[i] == NetherChunk.AIR) continue; // null in the arrays of a generator of 1.7.10
            blocks[i] = DecorBlocks.block(codes[i]);
            meta[i] = DecorBlocks.meta(codes[i]);
        }
        GenStats.add(GenStats.NETHER, System.nanoTime() - start);

        WorldChunkManager manager = this.world.getWorldChunkManager();
        BiomeGenBase[] biomes = manager.loadBlockGeneratorData(null, chunkX << 4, chunkZ << 4, 16, 16);
        MinecraftForge.EVENT_BUS
            .post(new ChunkProviderEvent.ReplaceBiomeBlocks(this, chunkX, chunkZ, blocks, meta, biomes, this.world));
        this.genNetherBridge.func_151539_a(this, this.world, chunkX, chunkZ, blocks);

        Chunk chunk = new Chunk(this.world, blocks, meta, chunkX, chunkZ);
        // Not through getBiomeArray, which EndlessIDs refuses: a new chunk asks the manager and stores the answer
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) chunk.getBiomeGenForWorldCoords(x, z, manager);
        }
        // no resetRelightChecks: the features bring the light of the whole chunk
        NetherDecoration.generated(chunk);
        return chunk;
    }

    @Override
    public void populate(IChunkProvider provider, int chunkX, int chunkZ) {
        // unlike in 1.7.10 the chunk alone decides, not what was generated before it
        this.random.setSeed(this.world.getSeed());
        long a = this.random.nextLong() / 2L * 2L + 1L;
        long b = this.random.nextLong() / 2L * 2L + 1L;
        this.random.setSeed(chunkX * a + chunkZ * b ^ this.world.getSeed());

        int denied;
        BlockFalling.fallInstantly = true;
        MinecraftForge.EVENT_BUS
            .post(new PopulateChunkEvent.Pre(provider, this.world, this.random, chunkX, chunkZ, false));
        try {
            this.genNetherBridge.generateStructuresInChunk(this.world, this.random, chunkX, chunkZ);
            denied = NetherEvents.post(provider, this.world, this.random, chunkX, chunkZ);
        } finally {
            MinecraftForge.EVENT_BUS
                .post(new PopulateChunkEvent.Post(provider, this.world, this.random, chunkX, chunkZ, false));
            BlockFalling.fallInstantly = false;
        }
        this.decoration.populated(chunkX, chunkZ, denied);
    }

    @Override
    public void recreateStructures(int chunkX, int chunkZ) {
        this.genNetherBridge.func_151539_a(this, this.world, chunkX, chunkZ, null);
    }
}
