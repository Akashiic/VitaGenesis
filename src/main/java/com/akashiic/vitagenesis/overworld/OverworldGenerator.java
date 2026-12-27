package com.akashiic.vitagenesis.overworld;

import java.util.Arrays;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.ChunkProviderGenerate;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.ChunkProviderEvent;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.vitagenesis.GenStats;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;
import com.akashiic.vitagenesis.overworld.blend.OldTerrain;
import com.akashiic.vitagenesis.overworld.terrain.BaseHeights;
import com.akashiic.vitagenesis.overworld.terrain.ColumnCache;
import com.akashiic.vitagenesis.overworld.terrain.OverworldChunk;
import com.akashiic.vitagenesis.overworld.terrain.OverworldTerrainGenerator;
import com.akashiic.vitagenesis.structure.OverworldGround;

import cpw.mods.fml.common.eventhandler.Event;

/**
 * Generates the overworld of 26.4. A {@code ChunkProviderGenerate} because other mods look for that class; from it come
 * the structures and the population with their events, so what 1.7.10 and other mods put on the ground stays as it is.
 *
 * <p>
 * Of the events of the old generator only {@code InitNoiseField} is missing, and what other mods answer for its noises,
 * caves and ravines is not used: nothing of those is left.
 */
public final class OverworldGenerator extends ChunkProviderGenerate {

    private static final int HEIGHT = 256;
    /** The soil of a biome goes no further below the level of the surface. */
    private static final int SOIL_DEPTH = 16;
    /** Features look at the biomes of 3 x 3 chunks, and players generate them in rows. */
    private static final int AREAS = 256;

    private final WorldServer world;
    private final int minY;
    private final OverworldGeneration.Shapers shapers;
    private final OverworldChunkManager manager;
    private final OldTerrain oldTerrain;
    private final OverworldTerrainGenerator terrain;
    final OverworldGround ground;
    /** The numbers that the surface of a biome of 1.7.10 gets. */
    private final NoiseGeneratorPerlin stoneNoise;
    private final Random random = new Random();
    /** What is below 0 of the chunks that Below Core has not asked for yet. */
    private final Map<Chunk, Ground> waiting = new WeakHashMap<>();
    private double[] stone = new double[256];
    /** The biomes of the chunks that were asked for last. */
    private final Map<Long, OverworldBiomes.Area> areas = new LinkedHashMap<>(16, 0.75F, true) {

        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, OverworldBiomes.Area> eldest) {
            return this.size() > AREAS;
        }
    };

    OverworldGenerator(WorldServer world, OverworldChunkManager manager, OverworldGeneration.Shapers shapers) {
        super(
            world,
            world.getSeed(),
            world.getWorldInfo()
                .isMapFeaturesEnabled());
        this.world = world;
        this.minY = BellowAPI.getMinY(world);
        this.shapers = shapers;
        this.manager = manager;
        this.oldTerrain = OldTerrain.of(world);
        this.terrain = new OverworldTerrainGenerator(world.getSeed(), manager.noises, manager.biomes, this.minY);
        this.ground = new BeforeTerrain();
        this.stoneNoise = new NoiseGeneratorPerlin(new Random(world.getSeed()), 4);
    }

    /** The ground of a chunk without structures of 1.7.10 and features, for the self test. */
    public byte[] terrain(int chunkX, int chunkZ) {
        return this.generate(chunkX, chunkZ).codes;
    }

    private static long key(int chunkX, int chunkZ) {
        return (long) chunkX << 32 | chunkZ & 0xFFFFFFFFL;
    }

    /** The biomes of a chunk in three dimensions, or null for one of the old ground. */
    public OverworldBiomes.Area biomes(int chunkX, int chunkZ) {
        long key = key(chunkX, chunkZ);
        OverworldBiomes.Area area = this.areas.get(key);
        if (area == null) {
            if (this.isOld(chunkX, chunkZ)) return null;
            area = this.terrain.biomes(chunkX, chunkZ, this.oldTerrain.blender(chunkX, chunkZ), WorldBiomes::official);
            this.areas.put(key, area);
        }
        return area;
    }

    /** The biome of a block, or null in a chunk of the old ground. */
    public OverworldBiome biome(int x, int y, int z) {
        OverworldBiomes.Area area = this.biomes(x >> 4, z >> 4);
        return area == null ? null : area.at(x, y, z);
    }

    /** Whether a chunk existed before this generator, and must stay as it is. */
    public boolean isOld(int chunkX, int chunkZ) {
        return this.oldTerrain.isOld(chunkX, chunkZ);
    }

    private Ground generate(int chunkX, int chunkZ) {
        // first, as the structures ask for the biomes of other chunks
        OverworldTerrainGenerator.Shaper shaper = this.shapers.of(this.world, chunkX, chunkZ);
        OverworldBiomes.Area area = this.terrain
            .biomes(chunkX, chunkZ, this.oldTerrain.blender(chunkX, chunkZ), WorldBiomes::official);
        this.areas.put(key(chunkX, chunkZ), area);
        Ground ground = new Ground(area, OverworldChunk.size(this.minY));
        this.terrain.generate(area, shaper, ground.codes, ground.flowing);
        for (int i = 0; i < 256; i++) {
            int x = i & 15;
            int z = i >> 4;
            int height = Math.min(this.terrain.height(x, z), OverworldChunk.TOP - 1);
            ground.biomes[i] = this.manager.column(area, chunkX << 4 | x, height, chunkZ << 4 | z);
        }
        return ground;
    }

    @Override
    public Chunk provideChunk(int chunkX, int chunkZ) {
        long start = System.nanoTime();
        Ground ground = this.generate(chunkX, chunkZ);
        Block[] blocks = new Block[256 * HEIGHT];
        byte[] meta = new byte[256 * HEIGHT];
        for (int column = 0; column < 256; column++) {
            int from = column * (OverworldChunk.TOP - this.minY) - this.minY;
            for (int y = 0; y < HEIGHT; y++) {
                byte code = ground.codes[from + y];
                if (code == OverworldChunk.AIR) continue; // null in the arrays of a generator of 1.7.10
                blocks[column << 8 | y] = OverworldBlocks.block(code);
                meta[column << 8 | y] = OverworldBlocks.meta(code);
            }
        }
        ChunkProviderEvent.ReplaceBiomeBlocks event = new ChunkProviderEvent.ReplaceBiomeBlocks(
            this,
            chunkX,
            chunkZ,
            blocks,
            meta,
            ground.biomes,
            this.world);
        MinecraftForge.EVENT_BUS.post(event);
        if (event.getResult() != Event.Result.DENY) this.otherSurfaces(ground, blocks, meta);
        GenStats.add(GenStats.OVERWORLD, System.nanoTime() - start);

        this.manager.set(chunkX, chunkZ, ground.biomes);
        this.recreateStructures(chunkX, chunkZ);
        Chunk chunk = new Chunk(this.world, blocks, meta, chunkX, chunkZ);
        // Not through getBiomeArray, which EndlessIDs refuses: a new chunk asks the manager and stores the answer
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) chunk.getBiomeGenForWorldCoords(x, z, this.manager);
        }
        chunk.generateSkylightMap();
        this.oldTerrain.markNew(chunk);
        this.waiting.put(chunk, ground);
        return chunk;
    }

    /** The biomes that are not of 26.4 make their own surface, as they do in 1.7.10. */
    private void otherSurfaces(Ground ground, Block[] blocks, byte[] meta) {
        int chunkX = ground.area.chunkX;
        int chunkZ = ground.area.chunkZ;
        boolean started = false;
        for (int i = 0; i < 256; i++) {
            BiomeGenBase biome = ground.biomes[i];
            if (WorldBiomes.official(biome.biomeID) != null) continue;
            if (!started) {
                started = true;
                this.random.setSeed(chunkX * 341873128712L + chunkZ * 132897987541L);
                this.stone = this.stoneNoise
                    .func_151599_a(this.stone, chunkX * 16, chunkZ * 16, 16, 16, 0.0625D, 0.0625D, 1.0D);
            }
            this.otherSurface(ground, biome, i & 15, i >> 4, blocks, meta);
        }
    }

    private void otherSurface(Ground ground, BiomeGenBase biome, int x, int z, Block[] blocks, byte[] meta) {
        int chunkX = ground.area.chunkX;
        int chunkZ = ground.area.chunkZ;
        int surface = this.terrain.surface(ground.area.blender, chunkX << 4 | x, chunkZ << 4 | z);
        int start = (x << 4 | z) << 8;
        int codes = (x << 4 | z) * (OverworldChunk.TOP - this.minY) - this.minY;
        Block[] before = Arrays.copyOfRange(blocks, start, start + HEIGHT);
        byte[] metaBefore = Arrays.copyOfRange(meta, start, start + HEIGHT);
        for (int y = 0; y < HEIGHT; y++) {
            byte code = ground.codes[codes + y];
            // the caves come after the surface in 1.7.10, so it must not see them
            boolean cave = y < surface && code <= OverworldChunk.LAVA;
            if (!cave && !(OverworldBlocks.isSoil(code) && y >= surface - SOIL_DEPTH)) continue;
            before[y] = cave ? before[y] : Blocks.stone;
            metaBefore[y] = 0;
            blocks[start + y] = Blocks.stone;
            meta[start + y] = 0;
        }
        // 1.7.10 has x and z the other way round here, in the numbers and in the arrays
        biome.genTerrainBlocks(
            this.world,
            this.random,
            blocks,
            meta,
            (chunkX << 4) + z,
            (chunkZ << 4) + x,
            this.stone[x + z * 16]);
        for (int y = 0; y < HEIGHT; y++) {
            boolean open = ground.codes[codes + y] <= OverworldChunk.LAVA;
            Block block = blocks[start + y];
            // no bedrock in the middle of the ground, and no holes in it
            if (!open && block != Blocks.bedrock && block != null && block.getMaterial() != Material.air) continue;
            blocks[start + y] = before[y];
            meta[start + y] = metaBefore[y];
        }
    }

    /**
     * Writes what is below 0 of a chunk of this generator into its empty deep sections.
     *
     * @return the fluids of the chunk that have to move, as {@link #position}, or null if the chunk is not from here
     */
    int[] fillDeep(Chunk chunk) {
        Ground ground = this.waiting.remove(chunk);
        if (ground == null) {
            // it was made before the server stopped
            if (this.oldTerrain.isOld(chunk.xPosition, chunk.zPosition)) return null;
            ground = this.generate(chunk.xPosition, chunk.zPosition);
        }
        int height = OverworldChunk.TOP - this.minY;
        for (int sectionY = this.minY >> 4; sectionY < 0; sectionY++) {
            ExtendedBlockStorage section = BellowAPI.getDeepSection(chunk, sectionY);
            if (section == null) continue;
            for (int i = 0; i < 4096; i++) {
                int y = i & 15;
                byte code = ground.codes[(i >> 4) * height + (sectionY << 4) + y - this.minY];
                if (code == OverworldChunk.AIR) continue;
                section.func_150818_a(i >> 8, y, i >> 4 & 15, OverworldBlocks.block(code));
                byte meta = OverworldBlocks.meta(code);
                if (meta != 0) section.setExtBlockMetadata(i >> 8, y, i >> 4 & 15, meta);
            }
        }
        chunk.setChunkModified();
        int[] flowing = new int[ground.flowing.cardinality()];
        int count = 0;
        for (int i = ground.flowing.nextSetBit(0); i >= 0; i = ground.flowing.nextSetBit(i + 1)) {
            int x = i / height >> 4;
            int z = i / height & 15;
            if (!this.reachesOldTerrain(chunk, x, z)) flowing[count++] = position(x, i % height + this.minY, z);
        }
        return Arrays.copyOf(flowing, count);
    }

    /** Whether a fluid from this column could get to a chunk that must not change. */
    public boolean reachesOldTerrain(Chunk chunk, int x, int z) {
        int sideX = x < 8 ? -1 : 1;
        int sideZ = z < 8 ? -1 : 1;
        return this.oldTerrain.isOld(chunk.xPosition + sideX, chunk.zPosition)
            || this.oldTerrain.isOld(chunk.xPosition, chunk.zPosition + sideZ)
            || this.oldTerrain.isOld(chunk.xPosition + sideX, chunk.zPosition + sideZ);
    }

    /** A block of a chunk as one number. */
    static int position(int x, int y, int z) {
        return y << 8 | x << 4 | z;
    }

    /** What the ground will be; nothing is generated for it. */
    private final class BeforeTerrain implements OverworldGround {

        private final ColumnCache columns = new ColumnCache(OverworldGenerator.this.manager.noises);
        private final BaseHeights heights = new BaseHeights(
            OverworldGenerator.this.manager.noises,
            OverworldGenerator.this.minY,
            OverworldGenerator.this.oldTerrain::blender);

        @Override
        public OverworldBiome biome(int x, int y, int z, OverworldBiome last) {
            return OverworldGenerator.this.manager.biomes.cell(this.columns, x >> 2, y >> 2, z >> 2, last);
        }

        @Override
        public BiomeGenBase other(int x, int z, OverworldBiome biome) {
            return OverworldGenerator.this.manager.other(x, z, biome);
        }

        @Override
        public int surface(int x, int z) {
            return this.heights.surface(x, z);
        }

        @Override
        public int floor(int x, int z) {
            return this.heights.floor(x, z);
        }

        @Override
        public boolean isOld(int chunkX, int chunkZ) {
            return OverworldGenerator.this.oldTerrain.isOld(chunkX, chunkZ);
        }
    }

    private static final class Ground {

        final OverworldBiomes.Area area;
        final byte[] codes;
        final BitSet flowing = new BitSet();
        /** By z and then x. */
        final BiomeGenBase[] biomes = new BiomeGenBase[256];

        Ground(OverworldBiomes.Area area, int size) {
            this.area = area;
            this.codes = new byte[size];
        }
    }
}
