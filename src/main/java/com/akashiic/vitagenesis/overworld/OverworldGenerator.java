package com.akashiic.vitagenesis.overworld;

import java.util.Arrays;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.SpawnerAnimals;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.ChunkProviderGenerate;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import net.minecraft.world.gen.feature.WorldGenDungeons;
import net.minecraft.world.gen.feature.WorldGenLakes;
import net.minecraft.world.gen.structure.MapGenMineshaft;
import net.minecraft.world.gen.structure.MapGenScatteredFeature;
import net.minecraft.world.gen.structure.MapGenStronghold;
import net.minecraft.world.gen.structure.MapGenVillage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.ChunkProviderEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent.Populate.EventType;
import net.minecraftforge.event.terraingen.TerrainGen;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.vitagenesis.GenStats;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;
import com.akashiic.vitagenesis.overworld.biome.SpawnClimate;
import com.akashiic.vitagenesis.overworld.blend.OldTerrain;
import com.akashiic.vitagenesis.overworld.decor.SurfaceDecoration;
import com.akashiic.vitagenesis.overworld.decor.TerrainHeights;
import com.akashiic.vitagenesis.overworld.feature.SurfaceFeatures.Group;
import com.akashiic.vitagenesis.overworld.terrain.BaseHeights;
import com.akashiic.vitagenesis.overworld.terrain.ColumnCache;
import com.akashiic.vitagenesis.overworld.terrain.OverworldChunk;
import com.akashiic.vitagenesis.overworld.terrain.OverworldTerrainGenerator;
import com.akashiic.vitagenesis.structure.OverworldGround;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.relauncher.ReflectionHelper;

/**
 * Generates the overworld of 26.4. A {@code ChunkProviderGenerate} because other mods look for that class; from it come
 * the structures. The population keeps the events of 1.7.10, so what other mods put on the ground stays as it is.
 *
 * <p>
 * Of the events of the old generator only {@code InitNoiseField} is missing, and what other mods answer for its noises,
 * caves and ravines is not used: nothing of those is left.
 */
public final class OverworldGenerator extends ChunkProviderGenerate {

    private static final int HEIGHT = 256;
    /** The soil of a biome goes no further below the level of the surface. */
    private static final int SOIL_DEPTH = 16;
    /** How much ground there is over a cave under a surface of another mod. */
    private static final int CAVE_ROOF = 8;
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
    private final SurfaceDecoration decoration;
    private final MapGenMineshaft mineshafts;
    private final MapGenVillage villages;
    private final MapGenStronghold strongholds;
    private final MapGenScatteredFeature temples;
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
        this.decoration = new SurfaceDecoration(world, this.oldTerrain);
        // other mods may have replaced them
        this.mineshafts = this.old("mineshaftGenerator", "field_73223_w");
        this.villages = this.old("villageGenerator", "field_73224_v");
        this.strongholds = this.old("strongholdGenerator", "field_73225_u");
        this.temples = this.old("scatteredFeatureGenerator", "field_73233_x");
    }

    private <T> T old(String... names) {
        return ReflectionHelper.getPrivateValue(ChunkProviderGenerate.class, this, names);
    }

    public SurfaceDecoration decoration() {
        return this.decoration;
    }

    /** The ground of a chunk without structures of 1.7.10 and features, for the self test. */
    public byte[] terrain(int chunkX, int chunkZ) {
        return this.generate(chunkX, chunkZ).codes;
    }

    /** The x and the z of the place near the middle of the world whose climate is the one to start in. */
    int[] spawnClimate() {
        return SpawnClimate.find(this.manager.noises);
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
        this.findReshaped(ground, blocks, meta);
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

    /**
     * Finds the columns that another mod gave a shape of its own (the Luminous Cliffs of ChromatiCraft, and the slopes
     * around them). Their surface is made anew, and the caves far below it stay.
     */
    private void findReshaped(Ground ground, Block[] blocks, byte[] meta) {
        int height = OverworldChunk.TOP - this.minY;
        int lowest = HEIGHT;
        for (int column = 0; column < 256; column++) {
            int codes = column * height - this.minY;
            int start = column << 8;
            int changed = -1;
            for (int y = 0; y < HEIGHT && changed < 0; y++) {
                if (opened(blocks[start + y], ground.codes[codes + y]) != 0) changed = y;
            }
            if (changed < 0) continue;
            if (ground.reshaped == null) {
                ground.reshaped = new int[256];
                Arrays.fill(ground.reshaped, -1);
            }
            // where the ground ends that was not open before, or else where it did
            int surface = this.terrain.surface(
                ground.area.blender,
                ground.area.chunkX << 4 | column >> 4,
                ground.area.chunkZ << 4 | column & 15);
            for (int y = changed; y < surface; y++) {
                if (opened(blocks[start + y], ground.codes[codes + y]) > 0) surface = y;
            }
            ground.reshaped[column] = surface;
            lowest = Math.min(lowest, surface);
        }
        if (ground.reshaped == null) return;
        for (int column = 0; column < 256; column++) {
            if (ground.reshaped[column] < 0) continue;
            int codes = column * height - this.minY;
            int start = column << 8;
            for (int y = 0; y < HEIGHT; y++) {
                byte code = ground.codes[codes + y];
                Block block = blocks[start + y];
                if (isUnchanged(block, code)) continue;
                if (y < lowest - CAVE_ROOF) {
                    if (opened(block, code) == 0) continue;
                    blocks[start + y] = code == OverworldChunk.AIR ? null : OverworldBlocks.block(code);
                    meta[start + y] = OverworldBlocks.meta(code);
                } else if (!isOpen(block)) {
                    ground.codes[codes + y] = block.getMaterial() == Material.rock ? OverworldChunk.STONE
                        : OverworldChunk.DIRT;
                } else if (block != null && block.getMaterial() == Material.water) {
                    ground.codes[codes + y] = OverworldChunk.WATER;
                } else if (block == null || block.getMaterial() != Material.lava) {
                    ground.codes[codes + y] = OverworldChunk.AIR;
                }
            }
        }
    }

    /** @return more than 0 for an open block that was ground, less for ground that was open, or else 0 */
    private static int opened(Block block, byte code) {
        boolean open = code <= OverworldChunk.LAVA;
        return isUnchanged(block, code) || isOpen(block) == open ? 0 : open ? -1 : 1;
    }

    private static boolean isUnchanged(Block block, byte code) {
        return code == OverworldChunk.AIR ? block == null : block == OverworldBlocks.block(code);
    }

    /** Air, a fluid or a plant. */
    private static boolean isOpen(Block block) {
        return block == null || !block.getMaterial()
            .blocksMovement();
    }

    /** The biomes that are not of 26.4 make their own surface, as they do in 1.7.10. */
    private void otherSurfaces(Ground ground, Block[] blocks, byte[] meta) {
        int chunkX = ground.area.chunkX;
        int chunkZ = ground.area.chunkZ;
        boolean started = false;
        for (int i = 0; i < 256; i++) {
            BiomeGenBase biome = ground.biomes[i];
            boolean reshaped = ground.reshaped != null && ground.reshaped[(i & 15) << 4 | i >> 4] >= 0;
            if (!reshaped && WorldBiomes.official(biome.biomeID) != null) continue;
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
        int surface = ground.reshaped == null ? -1 : ground.reshaped[x << 4 | z];
        if (surface < 0) surface = this.terrain.surface(ground.area.blender, chunkX << 4 | x, chunkZ << 4 | z);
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
     * As in 1.7.10, but in the biomes of 26.4 the trees, plants, snow and animals come from {@link SurfaceDecoration}.
     */
    @Override
    public void populate(IChunkProvider provider, int chunkX, int chunkZ) {
        BlockFalling.fallInstantly = true;
        try {
            this.random.setSeed(this.world.getSeed());
            long factorX = this.random.nextLong() / 2L * 2L + 1L;
            long factorZ = this.random.nextLong() / 2L * 2L + 1L;
            this.random.setSeed(chunkX * factorX + chunkZ * factorZ ^ this.world.getSeed());
            this.decoration.populated(chunkX, chunkZ, this.populate(provider, this.random, chunkX, chunkZ));
        } finally {
            BlockFalling.fallInstantly = false;
        }
    }

    /** @return what other mods forbid, as {@link SurfaceDecoration#populated} takes it */
    private int populate(IChunkProvider provider, Random random, int chunkX, int chunkZ) {
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        BiomeGenBase biome = this.world.getBiomeGenForCoords(minX + 16, minZ + 16);
        MinecraftForge.EVENT_BUS.post(new PopulateChunkEvent.Pre(provider, this.world, random, chunkX, chunkZ, false));
        boolean village = false;
        if (this.world.getWorldInfo()
            .isMapFeaturesEnabled()) {
            this.mineshafts.generateStructuresInChunk(this.world, random, chunkX, chunkZ);
            village = this.villages.generateStructuresInChunk(this.world, random, chunkX, chunkZ);
            this.strongholds.generateStructuresInChunk(this.world, random, chunkX, chunkZ);
            this.temples.generateStructuresInChunk(this.world, random, chunkX, chunkZ);
        }
        if (biome != BiomeGenBase.desert && biome != BiomeGenBase.desertHills
            && !village
            && random.nextInt(4) == 0
            && TerrainGen.populate(provider, this.world, random, chunkX, chunkZ, village, EventType.LAKE)) {
            int x = minX + random.nextInt(16) + 8;
            int y = random.nextInt(HEIGHT);
            int z = minZ + random.nextInt(16) + 8;
            new WorldGenLakes(Blocks.water).generate(this.world, random, x, y, z);
        }
        if (TerrainGen.populate(provider, this.world, random, chunkX, chunkZ, village, EventType.LAVA) && !village
            && random.nextInt(8) == 0) {
            int x = minX + random.nextInt(16) + 8;
            int y = random.nextInt(random.nextInt(248) + 8);
            int z = minZ + random.nextInt(16) + 8;
            if (y < 63 || random.nextInt(10) == 0) new WorldGenLakes(Blocks.lava).generate(this.world, random, x, y, z);
        }
        if (TerrainGen.populate(provider, this.world, random, chunkX, chunkZ, village, EventType.DUNGEON)) {
            for (int i = 0; i < 8; i++) {
                int x = minX + random.nextInt(16) + 8;
                int y = random.nextInt(HEIGHT);
                int z = minZ + random.nextInt(16) + 8;
                new WorldGenDungeons().generate(this.world, random, x, y, z);
            }
        }
        int denied = 0;
        boolean official = WorldBiomes.official(biome.biomeID) != null;
        if (official) denied = new OfficialDecorator().decorate(this.world, random, biome, minX, minZ);
        else biome.decorate(this.world, random, minX, minZ);
        boolean animals = TerrainGen.populate(provider, this.world, random, chunkX, chunkZ, village, EventType.ANIMALS);
        if (animals && !official)
            SpawnerAnimals.performWorldGenSpawning(this.world, biome, minX + 8, minZ + 8, 16, 16, random);
        if (!animals || !official) denied |= SurfaceDecoration.NO_ANIMALS;
        if (TerrainGen.populate(provider, this.world, random, chunkX, chunkZ, village, EventType.ICE))
            this.freeze(minX + 8, minZ + 8);
        else denied |= 1 << Group.SNOW_AND_ICE.ordinal();
        MinecraftForge.EVENT_BUS
            .post(new PopulateChunkEvent.Post(provider, this.world, random, chunkX, chunkZ, village));
        return denied;
    }

    /** The snow and ice of the biomes that are not of 26.4. */
    private void freeze(int minX, int minZ) {
        for (int x = minX; x < minX + 16; x++) {
            for (int z = minZ; z < minZ + 16; z++) {
                if (WorldBiomes.official(this.world.getBiomeGenForCoords(x, z).biomeID) != null) continue;
                int y = this.world.getPrecipitationHeight(x, z);
                if (this.world.isBlockFreezable(x, y - 1, z)) this.world.setBlock(x, y - 1, z, Blocks.ice, 0, 2);
                if (this.world.func_147478_e(x, y, z, true)) this.world.setBlock(x, y, z, Blocks.snow_layer, 0, 2);
            }
        }
    }

    /**
     * Writes what is below 0 of a chunk of this generator into its empty deep sections, and notes its heights.
     *
     * @param data what is saved with the chunk
     * @return the fluids of the chunk that have to move, as {@link #position}, or null if the chunk is not from here
     */
    int[] fillDeep(Chunk chunk, NBTTagCompound data) {
        Ground ground = this.waiting.remove(chunk);
        if (ground == null) {
            // it was made before the server stopped
            if (this.oldTerrain.isOld(chunk.xPosition, chunk.zPosition)) return null;
            ground = this.generate(chunk.xPosition, chunk.zPosition);
        }
        TerrainHeights.save(data, this.heights(ground.codes));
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

    private int[] heights(byte[] codes) {
        int height = OverworldChunk.TOP - this.minY;
        int[] heights = new int[256];
        for (int column = 0; column < 256; column++) {
            int from = column * height;
            int surface = height;
            while (surface > 0 && codes[from + surface - 1] == OverworldChunk.AIR) surface--;
            int floor = surface;
            while (floor > 0 && codes[from + floor - 1] <= OverworldChunk.LAVA) floor--;
            heights[column] = TerrainHeights.pack(surface + this.minY, floor + this.minY);
        }
        return heights;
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
        public void column(int x, int z, byte[] out) {
            this.heights.column(x, z, out);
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
        /** By x and then z: where the surface begins in a column that another mod changed, or -1; null if none is. */
        int[] reshaped;

        Ground(OverworldBiomes.Area area, int size) {
            this.area = area;
            this.codes = new byte[size];
        }
    }
}
