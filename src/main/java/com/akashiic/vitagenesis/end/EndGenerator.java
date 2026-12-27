package com.akashiic.vitagenesis.end;

import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Blocks;
import net.minecraft.util.IProgressUpdate;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.ChunkProviderEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;

import com.akashiic.vitagenesis.GenStats;
import com.akashiic.vitagenesis.end.biome.EndBiomes;
import com.akashiic.vitagenesis.end.terrain.EndTerrainGenerator;
import com.akashiic.vitagenesis.structure.EndStructures;
import com.akashiic.vitagenesis.structure.EndTerrain;

/**
 * Generates the End of 26.4. Et Futurum Chrono asks it from inside its own generator, which is the one that other mods
 * find in the world.
 *
 * <p>
 * The events of the vanilla generator come in its order. Those of its noises ({@code InitNoiseGensEvent} and
 * {@code InitNoiseField}) are missing: they offer noises that do not exist here.
 */
public final class EndGenerator implements IChunkProvider {

    private final World world;
    private final Random random = new Random();
    private final EndTerrainGenerator terrain;
    private final EndDecoration decoration;

    EndGenerator(World world) {
        this.world = world;
        this.terrain = world.getWorldChunkManager() instanceof EndChunkManager end ? end.terrain()
            : new EndTerrainGenerator(world.getSeed());
        this.decoration = EndChunks.decorate(world, this.terrain.biomes());
        EndStructures.terrain(world, new EndTerrain() {

            @Override
            public String biome(int x, int y, int z) {
                return EndBiomes.name(
                    EndGenerator.this.terrain.biomes()
                        .cell(x >> 2, z >> 2));
            }

            @Override
            public int height(int x, int z) {
                return EndGenerator.this.terrain.height(x, z);
            }
        });
    }

    @Override
    public Chunk provideChunk(int chunkX, int chunkZ) {
        long start = System.nanoTime();
        boolean[] solid = this.terrain.generate(chunkX, chunkZ);
        Block[] blocks = new Block[EndTerrainGenerator.SIZE];
        for (int i = 0; i < blocks.length; i++) if (solid[i]) blocks[i] = Blocks.end_stone;
        byte[] meta = new byte[EndTerrainGenerator.SIZE];
        GenStats.add(GenStats.END, System.nanoTime() - start);

        WorldChunkManager manager = this.world.getWorldChunkManager();
        BiomeGenBase[] biomes = manager.loadBlockGeneratorData(null, chunkX << 4, chunkZ << 4, 16, 16);
        MinecraftForge.EVENT_BUS
            .post(new ChunkProviderEvent.ReplaceBiomeBlocks(this, chunkX, chunkZ, blocks, meta, biomes, this.world));

        Chunk chunk = new Chunk(this.world, blocks, meta, chunkX, chunkZ);
        // Not through getBiomeArray, which EndlessIDs refuses: a new chunk asks the manager and stores the answer
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) chunk.getBiomeGenForWorldCoords(x, z, manager);
        }
        chunk.generateSkylightMap();
        EndChunks.generated(chunk);
        return chunk;
    }

    @Override
    public void populate(IChunkProvider provider, int chunkX, int chunkZ) {
        // unlike in 1.7.10 the chunk alone decides, not what was generated before it
        this.random.setSeed(this.world.getSeed());
        long a = this.random.nextLong() / 2L * 2L + 1L;
        long b = this.random.nextLong() / 2L * 2L + 1L;
        this.random.setSeed(chunkX * a + chunkZ * b ^ this.world.getSeed());

        int x = chunkX << 4;
        int z = chunkZ << 4;
        BlockFalling.fallInstantly = true;
        MinecraftForge.EVENT_BUS
            .post(new PopulateChunkEvent.Pre(provider, this.world, this.random, chunkX, chunkZ, false));
        try {
            // the other biomes have nothing of 1.7.10
            if (this.world.getBiomeGenForCoords(x + 16, z + 16) == BiomeGenBase.sky) {
                EndDecoration.decorateMainIsland(this.world, this.random, chunkX, chunkZ);
            }
        } finally {
            MinecraftForge.EVENT_BUS
                .post(new PopulateChunkEvent.Post(provider, this.world, this.random, chunkX, chunkZ, false));
            BlockFalling.fallInstantly = false;
        }
        this.decoration.populated(chunkX, chunkZ);
    }

    @Override
    @SuppressWarnings("rawtypes")
    public List getPossibleCreatures(EnumCreatureType type, int x, int y, int z) {
        return this.world.getBiomeGenForCoords(x, z)
            .getSpawnableList(type);
    }

    /** Finds structures by name; there are none here. */
    @Override
    public ChunkPosition func_147416_a(World world, String structure, int x, int y, int z) {
        return null;
    }

    @Override
    public void recreateStructures(int chunkX, int chunkZ) {}

    @Override
    public Chunk loadChunk(int chunkX, int chunkZ) {
        return this.provideChunk(chunkX, chunkZ);
    }

    @Override
    public boolean chunkExists(int chunkX, int chunkZ) {
        return true;
    }

    @Override
    public boolean saveChunks(boolean all, IProgressUpdate progress) {
        return true;
    }

    @Override
    public void saveExtraData() {}

    @Override
    public boolean unloadQueuedChunks() {
        return false;
    }

    @Override
    public boolean canSave() {
        return true;
    }

    @Override
    public String makeString() {
        return "VitaGenesisEnd";
    }

    @Override
    public int getLoadedChunkCount() {
        return 0;
    }
}
