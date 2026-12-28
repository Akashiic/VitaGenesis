import java.io.DataOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

import com.mojang.serialization.Lifecycle;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;
import net.minecraft.world.level.levelgen.synth.Noise;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * Evaluates the Nether noise with the classes of the official 26.4.1 server and writes one line per case:
 * {@code kind seed minX minY minZ sizeX sizeY sizeZ stepX stepY stepZ hash}. Run by parity.sh.
 *
 * <p>
 * Usage: Reference &lt;output directory&gt; [directory for the raw values]
 */
public final class Reference {

    private static final long[] SEEDS = { 0L, -4172144997902289642L, 8675309123456789L };
    private static final String[] SURFACE_NOISES = { "surface", "nether_state_selector", "nether_wart", "netherrack",
        "soul_sand_layer", "gravel_layer", "patch" };
    /** Block corners: origin, negative, far, and beyond the point where Perlin coordinates wrap. */
    private static final int[][] CORNERS = { { 0, 0 }, { -128, -4096 }, { 99984, -250000 }, { -3749984, 3749936 },
        { 29999872, -29999984 } };
    private static final List<ResourceKey<Biome>> BIOMES = List.of(
        Biomes.NETHER_WASTES,
        Biomes.SOUL_SAND_VALLEY,
        Biomes.CRIMSON_FOREST,
        Biomes.WARPED_FOREST,
        Biomes.BASALT_DELTAS);

    private final Map<String, List<String>> files = new LinkedHashMap<>();
    private final Path values;
    private int written;

    Reference(Path values) {
        this.values = values;
    }

    public static void main(String[] args) throws IOException {
        SharedConstants.tryDetectVersion();
        PrintStream out = System.out;
        Bootstrap.bootStrap();
        loadTags();
        Reference reference = new Reference(args.length > 1 ? Files.createDirectories(Path.of(args[1])) : null);
        HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
        for (long seed : SEEDS) {
            reference.run(registries, seed);
            new OverworldReference(reference, registries, seed).run(CORNERS);
            new EndReference(reference, registries, seed).run();
        }
        reference.write(Path.of(args[0]));
        out.println(reference.written + " cases");
        System.exit(0);
    }

    /** Caves do not open the blocks of a tag (the bedrock), and tags are data that only a world loads. */
    static void loadTags() {
        try (MultiPackResourceManager data = new MultiPackResourceManager(
            PackType.SERVER_DATA,
            List.of(ServerPacksSource.createVanillaPackSource().fullResources()))) {
            TagLoader.loadTagsForExistingRegistries(data, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY))
                .forEach(Registry.PendingTags::apply);
        }
    }

    void write(Path directory) throws IOException {
        Path dir = Files.createDirectories(directory);
        for (Map.Entry<String, List<String>> file : this.files.entrySet()) {
            List<String> lines = new ArrayList<>();
            lines.add("# Minecraft 26.4.1, written by tools/parity/parity.sh. Do not edit.");
            lines.add("# kind seed minX minY minZ sizeX sizeY sizeZ stepX stepY stepZ hash");
            lines.addAll(file.getValue());
            Files.write(dir.resolve(file.getKey()), lines);
        }
    }

    private void run(HolderLookup.Provider registries, long seed) throws IOException {
        NoiseGeneratorSettings settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS)
            .getOrThrow(NoiseGeneratorSettings.NETHER)
            .value();
        RandomState state = RandomState.createForTesting(registries.lookupOrThrow(Registries.NOISE), seed, settings);
        NoiseRouter router = settings.noiseRouter();

        this.randoms(seed);
        for (int[] corner : CORNERS) {
            int x = corner[0];
            int z = corner[1];
            // one chunk as the terrain samples it, and a wide area with every height
            DensityVolume chunk = new DensityVolume(5, 17, 5, x, 0, z, 4, 8, 4);
            DensityVolume area = new DensityVolume(33, 17, 33, x, 0, z, 4, 8, 4);
            DensityVolume blocks = new DensityVolume(7, 128, 7, x + 3, 0, z + 5, 1, 1, 1);
            BlendedNoise blended = new BlendedNoise(0.25, 0.375, 80.0, 60.0, 8.0);
            for (DensityVolume v : List.of(chunk, area, blocks)) {
                this.density("noise.txt", "base_3d_noise", seed, v, state.getSampler(blended));
            }
            DensityVolume climate = new DensityVolume(64, 1, 64, x, 0, z, 4, 1, 4);
            this.density("noise.txt", "temperature", seed, climate, state.getSampler(router.temperature()));
            this.density("noise.txt", "vegetation", seed, climate, state.getSampler(router.vegetation()));

            DensityVolume columns = new DensityVolume(64, 1, 64, x, 0, z, 1, 1, 1);
            for (String name : SURFACE_NOISES) {
                Noise noise = state.getOrCreateNoise(
                    ResourceKey.create(Registries.NOISE, Identifier.withDefaultNamespace(name)));
                this.each("noise.txt", name, seed, columns, (bx, by, bz) -> Float.floatToRawIntBits(noise.get(bx, 0.0, bz)));
            }
            this.each("noise.txt", "surface_random", seed, columns, (bx, by, bz) -> {
                RandomSource random = new LegacyRandomSource(seed).forkPositional()
                    .at(bx, by, bz);
                return fold(Double.doubleToRawLongBits(random.nextDouble()));
            });
            for (String name : new String[] { "bedrock_floor", "bedrock_roof" }) {
                this.each("noise.txt", name, seed, new DensityVolume(16, 128, 16, x, 0, z, 1, 1, 1), (bx, by, bz) -> {
                    RandomSource random = state.getOrCreateRandomFactory(Identifier.withDefaultNamespace(name))
                        .at(bx, by, bz);
                    return Float.floatToRawIntBits(random.nextFloat());
                });
            }

            // For the terrain and biomes, which are built on top of the noise
            // (the interpolation rounds differently for a single point: only the whole chunk is what the game generates)
            DensityVolume terrain = new DensityVolume(16, 128, 16, x, 0, z, 1, 1, 1);
            DensityBuffer density = DensityBuffer.createUnpooled(terrain.size());
            state.getSampler(router.finalDensity())
                .sampleVolume(SamplerContext.EMPTY_UNCACHED, density, terrain);
            this.each("terrain.txt", "final_density", seed, terrain,
                (bx, by, bz) -> Float.floatToRawIntBits(density.get(terrain.indexUnchecked(bx - x, by, bz - z))));
            NoiseBiomeResolver biomes = MultiNoiseBiomeSource.createFromPreset(
                registries.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                    .getOrThrow(MultiNoiseBiomeSourceParameterLists.NETHER))
                .createUncachedResolver(state);
            this.each("terrain.txt", "biome", seed, new DensityVolume(256, 1, 256, x >> 2, 0, z >> 2, 1, 1, 1),
                (bx, by, bz) -> index(biomes.getNoiseBiome(bx, by, bz)));
            BiomeManager zoomed = new BiomeManager(biomes, BiomeManager.obfuscateSeed(seed));
            // a corner every 7 chunks: other places of the biomes and caves than those of the density
            for (int i = 0; i < 40; i++) {
                ChunkPos pos = new ChunkPos((x >> 4) + i % 8 * 7, (z >> 4) + i / 8 * 7);
                ChunkAccess built = build(registries, state, this.generator(registries), zoomed, pos, NETHER_HEIGHT, output -> output);
                this.each("terrain.txt", "block", seed,
                    new DensityVolume(16, 128, 16, pos.getMinBlockX(), 0, pos.getMinBlockZ(), 1, 1, 1),
                    (bx, by, bz) -> TerrainBlocks.index(built.getBlockState(new BlockPos(bx, by, bz))));
            }
            for (int i = 0; i < 4; i++) {
                int chunkX = (x >> 4) + i % 2 * 23;
                int chunkZ = (z >> 4) + i / 2 * 23;
                FeatureReference features = new FeatureReference(this.generator(registries), zoomed, seed, chunkX, chunkZ);
                for (int cx = 0; cx < FeatureReference.SIZE; cx++) {
                    for (int cz = 0; cz < FeatureReference.SIZE; cz++) {
                        features.setTerrain(
                            cx,
                            cz,
                            build(registries, state, this.generator(registries), zoomed, new ChunkPos(chunkX + cx, chunkZ + cz), NETHER_HEIGHT,
                                features::addBiomes));
                    }
                }
                features.decorate(noStructures());
                int size = FeatureReference.SIZE * 16;
                this.each("features.txt", "decorated_block", seed,
                    new DensityVolume(size, FeatureReference.HEIGHT, size, chunkX << 4, 0, chunkZ << 4, 1, 1, 1),
                    features::block);
            }
            this.each("terrain.txt", "zoomed_biome", seed, new DensityVolume(128, 32, 128, x, 0, z, 1, 4, 1),
                (bx, by, bz) -> index(zoomed.getBiome(bx, by, bz)));
        }
    }

    /** One chunk as {@code NoiseBasedChunkGenerator} leaves it, with caves and without structures and features. */
    static ChunkAccess build(HolderLookup.Provider registries, RandomState state, NoiseBasedChunkGenerator generator,
        BiomeManager zoomed, ChunkPos pos, LevelHeightAccessor height, UnaryOperator<Set<Holder<Biome>>> allBiomes) {
        return build(registries, state, generator, zoomed, pos, height, allBiomes, noStructures());
    }

    static ChunkAccess build(HolderLookup.Provider registries, RandomState state, NoiseBasedChunkGenerator generator,
        BiomeManager zoomed, ChunkPos pos, LevelHeightAccessor height, UnaryOperator<Set<Holder<Biome>>> allBiomes,
        StructureManager structures) {
        MappedRegistry<Biome> registry = new MappedRegistry<>(Registries.BIOME, Lifecycle.stable());
        registries.lookupOrThrow(Registries.BIOME)
            .listElements()
            .forEach(b -> registry.register(b.key(), b.value(), RegistrationInfo.BUILT_IN));
        // the biomes come straight from their source: the holders of the chunk would be those of the other registry
        ProtoChunk chunk = new ProtoChunk(pos, UpgradeData.EMPTY, height,
            PalettedContainerFactory.create(registry.freeze()), null) {

            @Override
            public Holder<Biome> getBiome(int x, int y, int z) {
                return zoomed.getBiome(x, y, z);
            }

            @Override
            public Set<Holder<Biome>> collectBiomesInPalette(Set<Holder<Biome>> output) {
                return allBiomes.apply(output);
            }
        };
        return generator
            .buildTerrain(chunk, Blender.empty(), state, structures, null, null)
            .join();
    }

    private NoiseBasedChunkGenerator generator(HolderLookup.Provider registries) {
        return new NoiseBasedChunkGenerator(
            MultiNoiseBiomeSource.createFromPreset(
                registries.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                    .getOrThrow(MultiNoiseBiomeSourceParameterLists.NETHER)),
            registries.lookupOrThrow(Registries.NOISE_SETTINGS)
                .getOrThrow(NoiseGeneratorSettings.NETHER));
    }

    private static final LevelHeightAccessor NETHER_HEIGHT = LevelHeightAccessor.create(0, 256);

    private static StructureManager noStructures() {
        return new StructureManager(null, null, null) {

            @Override
            public boolean shouldGenerateStructures() {
                return false;
            }

            @Override
            public List<StructureStart> startsForStructure(int x, int z, Predicate<Structure> matcher) {
                return List.of();
            }
        };
    }

    private void randoms(long seed) throws IOException {
        DensityVolume rounds = new DensityVolume(2000, 1, 1, 0, 0, 0, 1, 1, 1);
        this.each("noise.txt", "random_legacy", seed, rounds, draws(new LegacyRandomSource(seed)));
        this.each("noise.txt", "random_named", seed, rounds,
            draws(new LegacyRandomSource(seed).forkPositional().fromHashOf("minecraft:nether_wart")));
        for (int[] corner : CORNERS) {
            DensityVolume at = new DensityVolume(200, 1, 1, corner[0] >> 4, 0, corner[1] >> 4, 1, 1, 1);
            WorldgenRandom carver = new WorldgenRandom(new LegacyRandomSource(0L));
            carver.setLargeFeatureSeed(seed + 1L, at.minBlockX(), at.minBlockZ());
            this.each("noise.txt", "random_carver", seed, at, draws(carver));
            WorldgenRandom feature = new WorldgenRandom(new XoroshiroRandomSource(0L));
            long decoration = feature.setDecorationSeed(seed, at.minBlockX() << 4, at.minBlockZ() << 4);
            feature.setFeatureSeed(decoration, 21, 7);
            this.each("noise.txt", "random_feature", seed, at, draws(feature));
        }
    }

    /** A fixed mix of every kind of draw; each call of the function makes one more round. */
    private static IntAt draws(RandomSource random) {
        return (round, y, z) -> {
            int h = random.nextInt();
            h = h * 31 + random.nextInt(Math.floorMod(round, 300) + 1);
            h = h * 31 + fold(random.nextLong());
            h = h * 31 + Float.floatToRawIntBits(random.nextFloat());
            h = h * 31 + fold(Double.doubleToRawLongBits(random.nextDouble()));
            return h * 31 + (random.nextBoolean() ? 1 : 0);
        };
    }

    private static int index(Holder<Biome> biome) {
        for (int i = 0; i < BIOMES.size(); i++) if (biome.is(BIOMES.get(i))) return i;
        throw new IllegalStateException("Not a Nether biome: " + biome);
    }

    /** The game samples whole volumes in the generator and single points elsewhere: both must agree. */
    void density(String file, String kind, long seed, DensityVolume v, DensitySampler sampler) throws IOException {
        DensityBuffer buffer = DensityBuffer.createUnpooled(v.size());
        sampler.sampleVolume(SamplerContext.EMPTY_UNCACHED, buffer, v);
        int[] next = { 0 };
        this.each(file, kind, seed, v, (x, y, z) -> {
            float volume = buffer.get(next[0]++);
            float point = sampler.sampleValue(SamplerContext.EMPTY_UNCACHED, x, y, z);
            if (Float.floatToRawIntBits(volume) != Float.floatToRawIntBits(point)) {
                throw new IllegalStateException(kind + " differs at " + x + " " + y + " " + z + ": " + volume + " " + point);
            }
            return Float.floatToRawIntBits(volume);
        });
    }

    void each(String file, String kind, long seed, DensityVolume v, IntAt function) throws IOException {
        long hash = 0xcbf29ce484222325L;
        String box = v.minBlockX() + " " + v.minBlockY() + " " + v.minBlockZ() + " " + v.sizeX() + " " + v.sizeY() + " "
            + v.sizeZ() + " " + v.stepBlockX() + " " + v.stepBlockY() + " " + v.stepBlockZ();
        String key = kind + " " + seed + " " + box;
        try (DataOutputStream raw = this.values == null ? null
            : new DataOutputStream(new java.io.BufferedOutputStream(
                Files.newOutputStream(this.values.resolve(key.replace(' ', '_') + ".bin"))))) {
            for (int x = 0; x < v.sizeX(); x++) {
                for (int z = 0; z < v.sizeZ(); z++) {
                    for (int y = 0; y < v.sizeY(); y++) {
                        int value = function.at(v.blockX(x), v.blockY(y), v.blockZ(z));
                        hash = (hash ^ value) * 0x100000001b3L;
                        hash ^= hash >>> 32;
                        if (raw != null) raw.writeInt(value);
                    }
                }
            }
        }
        this.files.computeIfAbsent(file, f -> new ArrayList<>())
            .add(key + " " + Long.toHexString(hash));
        this.written++;
    }

    private static int fold(long bits) {
        return (int) (bits ^ bits >>> 32);
    }

    /** The constants of {@code NetherChunk}. Loaded after the bootstrap. */
    private static final class TerrainBlocks {

        static final List<Block> ALL = List.of(
            Blocks.AIR,
            Blocks.LAVA,
            Blocks.BEDROCK,
            Blocks.NETHERRACK,
            Blocks.BASALT,
            Blocks.BLACKSTONE,
            Blocks.SOUL_SAND,
            Blocks.SOUL_SOIL,
            Blocks.GRAVEL,
            Blocks.CRIMSON_NYLIUM,
            Blocks.WARPED_NYLIUM,
            Blocks.NETHER_WART_BLOCK,
            Blocks.WARPED_WART_BLOCK);

        static int index(BlockState state) {
            int i = ALL.indexOf(state.getBlock());
            if (i < 0) throw new IllegalStateException("Not a block of the Nether terrain: " + state);
            return i;
        }
    }

    interface IntAt {

        int at(int x, int y, int z);
    }
}
