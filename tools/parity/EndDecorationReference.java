import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.mojang.serialization.Lifecycle;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.biome.TheEndBiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.feature.EndSpikeFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.FeaturePlacer;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/**
 * Chunks of the End with their features, placed by those of the official 26.4.1 server. The pillars are only
 * printed, as {@code EndTerrainTest} has them: Et Futurum Chrono builds them. Usage as {@link Reference}.
 */
public final class EndDecorationReference {

    private static final String FILE = "end_features.txt";
    /** Chunks along each side of the terrain; the 2 x 2 in the middle are decorated, by x and then z. */
    private static final int SIZE = 4;
    private static final int HEIGHT = 256;
    /** Above that there is no block. */
    private static final int TOP = 128;
    /** That of the world of tools/selftest.sh. */
    private static final long TEST_WORLD = "vitagenesis".hashCode();
    private static final long[] SEEDS = { 0L, -4172144997902289642L, 8675309123456789L };
    /** Chunks round which places are searched: near the main island, and far away on both sides. */
    private static final int[][] FROM = { { 70, 0 }, { -80, -45 }, { -400, 500 }, { -234000, 234000 } };
    private static final int ISLANDS = 5;
    private static final int HIGHLANDS = 5;
    private static final int GATEWAYS = 2;
    private static final List<ResourceKey<Biome>> BIOMES = List
        .of(Biomes.THE_END, Biomes.END_HIGHLANDS, Biomes.END_MIDLANDS, Biomes.SMALL_END_ISLANDS, Biomes.END_BARRENS);

    private final Reference reference;
    private final HolderLookup.Provider registries;
    private final long seed;
    private final RandomState state;
    private final NoiseBasedChunkGenerator generator;
    private final NoiseBiomeResolver cells;
    private final BiomeManager biomes;
    private final RegistryAccess features;
    private final ServerLevel fakeLevel;
    private final List<FeatureSorter.StepFeatureData> steps;
    private final Map<PlacedFeature, String> names = new IdentityHashMap<>();

    private ProtoChunk[] chunks;
    private int minChunkX;
    private int minChunkZ;

    private EndDecorationReference(Reference reference, HolderLookup.Provider registries, long seed) {
        this.reference = reference;
        this.registries = registries;
        this.seed = seed;
        Holder<NoiseGeneratorSettings> settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS)
            .getOrThrow(NoiseGeneratorSettings.END);
        this.state = RandomState.createForTesting(registries.lookupOrThrow(Registries.NOISE), seed, settings.value());
        TheEndBiomeSource source = TheEndBiomeSource.create(registries.lookupOrThrow(Registries.BIOME));
        this.generator = new NoiseBasedChunkGenerator(source, settings);
        this.cells = source.createUncachedResolver(this.state);
        this.biomes = new BiomeManager(this.cells, BiomeManager.obfuscateSeed(seed));
        MappedRegistry<Feature> all = new MappedRegistry<>(Registries.FEATURE, Lifecycle.stable());
        registries.lookupOrThrow(Registries.FEATURE)
            .listElements()
            .forEach(f -> all.register(f.key(), f.value(), RegistrationInfo.BUILT_IN));
        this.features = new RegistryAccess.ImmutableRegistryAccess(List.of(all.freeze()));
        this.fakeLevel = FeatureReference.fakeLevel(this.generator);
        registries.lookupOrThrow(Registries.PLACED_FEATURE)
            .listElements()
            .forEach(
                f -> this.names.put(
                    f.value(),
                    f.key()
                        .identifier()
                        .getPath()));
        // as the constructor of ChunkGenerator
        this.steps = FeatureSorter.buildFeaturesPerStep(
            List.copyOf(source.possibleBiomes()),
            biome -> biome.value()
                .getGenerationSettings()
                .features(),
            true);
    }

    public static void main(String[] args) throws IOException {
        SharedConstants.tryDetectVersion();
        PrintStream out = System.out;
        Bootstrap.bootStrap();
        Reference.loadTags();
        Reference reference = new Reference(args.length > 1 ? Files.createDirectories(Path.of(args[1])) : null);
        HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
        for (long seed : SEEDS) {
            EndDecorationReference end = new EndDecorationReference(reference, registries, seed);
            if (seed == SEEDS[0]) out.println("features of the End: " + end.list());
            end.run();
        }
        out.println("pillars of the test world: " + new EndDecorationReference(reference, registries, TEST_WORLD).pillars());
        reference.write(Path.of(args[0]));
        out.println("decorated the End");
        System.exit(0);
    }

    private String list() {
        StringBuilder s = new StringBuilder();
        for (int step = 0; step < this.steps.size(); step++) {
            List<PlacedFeature> features = this.steps.get(step)
                .features();
            for (int i = 0; i < features.size(); i++) {
                s.append(step + "/" + i + " " + this.names.get(features.get(i)) + "  ");
            }
        }
        return s.toString();
    }

    /** Of each pillar x, z, the radius, the height and 1 for one with a cage. */
    private String pillars() {
        return EndSpikeFeature.getSpikesForLevel(this.level(0, 0))
            .stream()
            .map(
                p -> p.getCenterX() + " " + p.getCenterZ() + " " + p.getRadius() + " " + p.getHeight() + " "
                    + (p.isGuarded() ? 1 : 0))
            .collect(Collectors.joining(", "));
    }

    private void run() throws IOException {
        this.decorate(5, -2); // the platform
        this.decorate(62, -12); // where the void of the main island ends
        for (int[] from : FROM) {
            this.search(from, Biomes.SMALL_END_ISLANDS, "end_island_decorated", 14, ISLANDS);
            this.search(from, Biomes.END_HIGHLANDS, "chorus_plant", 0, HIGHLANDS);
            this.search(from, Biomes.END_HIGHLANDS, "end_gateway_return", 700, GATEWAYS);
        }
    }

    /** Decorates the next chunks of a biome in which a feature passes its filter of rarity. */
    private void search(int[] from, ResourceKey<Biome> biome, String feature, int rarity, int count) throws IOException {
        for (int step = 0; step < this.steps.size(); step++) {
            List<PlacedFeature> features = this.steps.get(step)
                .features();
            for (int i = 0; i < features.size(); i++) {
                if (!this.names.get(features.get(i))
                    .equals(feature)) continue;
                int found = 0;
                for (int n = 0; found < count; n++) {
                    int x = from[0] + n % 300;
                    int z = from[1] + n / 300 * 3;
                    if (!this.cells.getNoiseBiome(x << 2 | 2, 0, z << 2 | 2)
                        .is(biome)) continue;
                    WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));
                    random.setFeatureSeed(random.setDecorationSeed(this.seed, x << 4, z << 4), i, step);
                    if (rarity > 0 && random.nextFloat() >= 1.0F / rarity) continue;
                    this.decorate(x - 1, z - 1);
                    found++;
                    n += 7;
                }
                return;
            }
        }
        throw new IllegalStateException("No feature " + feature);
    }

    private void decorate(int cornerX, int cornerZ) throws IOException {
        this.minChunkX = cornerX;
        this.minChunkZ = cornerZ;
        this.chunks = new ProtoChunk[SIZE * SIZE];
        for (int i = 0; i < this.chunks.length; i++) this.chunks[i] = this.build(cornerX + i / SIZE, cornerZ + i % SIZE);
        for (int x = 1; x < SIZE - 1; x++) for (int z = 1; z < SIZE - 1; z++) this.decorateChunk(cornerX + x, cornerZ + z);
        this.reference.each(FILE, "end_feature_block", this.seed,
            new DensityVolume(SIZE * 16, TOP, SIZE * 16, cornerX << 4, 0, cornerZ << 4, 1, 1, 1),
            (x, y, z) -> FeatureBlocks.index(
                this.chunk(x >> 4, z >> 4)
                    .getBlockState(new BlockPos(x, y, z))));
    }

    private ProtoChunk build(int x, int z) {
        ProtoChunk chunk = (ProtoChunk) Reference.build(
            this.registries,
            this.state,
            this.generator,
            this.biomes,
            new ChunkPos(x, z),
            LevelHeightAccessor.create(0, HEIGHT),
            output -> output);
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.MOTION_BLOCKING,
            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Heightmap.Types.OCEAN_FLOOR, Heightmap.Types.WORLD_SURFACE));
        chunk.setPersistedStatus(ChunkStatus.TERRAIN);
        return chunk;
    }

    /** The part of {@code ChunkGenerator.applyBiomeDecoration} about features. */
    private void decorateChunk(int chunkX, int chunkZ) {
        WorldGenLevel level = this.level(chunkX, chunkZ);
        BlockPos origin = new BlockPos(chunkX << 4, 0, chunkZ << 4);
        WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));
        long decoration = random.setDecorationSeed(this.seed, origin.getX(), origin.getZ());
        for (int step = 0; step < this.steps.size(); step++) {
            List<PlacedFeature> features = this.steps.get(step)
                .features();
            for (int i = 0; i < features.size(); i++) {
                random.setFeatureSeed(decoration, i, step);
                new FeaturePlacer(level, this.generator).placeWithBiomeCheck(features.get(i), random, origin);
            }
        }
    }

    private WorldGenLevel level(int chunkX, int chunkZ) {
        return (WorldGenLevel) Proxy.newProxyInstance(
            EndDecorationReference.class.getClassLoader(),
            new Class<?>[] { WorldGenLevel.class },
            new LevelHandler(chunkX, chunkZ));
    }

    private ProtoChunk chunk(int chunkX, int chunkZ) {
        return this.chunks[(chunkX - this.minChunkX) * SIZE + chunkZ - this.minChunkZ];
    }

    /** The constants of {@code EndArea}. Loaded after the bootstrap. */
    private static final class FeatureBlocks {

        static final List<Block> ALL = List.of(
            Blocks.AIR,
            Blocks.END_STONE,
            Blocks.CHORUS_PLANT,
            Blocks.CHORUS_FLOWER,
            Blocks.OBSIDIAN,
            Blocks.BEDROCK,
            Blocks.END_GATEWAY);

        static int index(BlockState state) {
            int i = ALL.indexOf(state.getBlock());
            if (i < 0 || state.is(Blocks.CHORUS_FLOWER) && state.getValue(ChorusFlowerBlock.AGE) != 5)
                throw new IllegalStateException("Not a block of the features of the End: " + state);
            return i;
        }
    }

    /** The 3 x 3 chunks around the one that is decorated. */
    private final class LevelHandler implements InvocationHandler {

        private final int chunkX;
        private final int chunkZ;

        private LevelHandler(int chunkX, int chunkZ) {
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            EndDecorationReference self = EndDecorationReference.this;
            switch (method.getName()) {
                case "getSeed":
                    return self.seed;
                case "getLevel":
                    return self.fakeLevel;
                case "registryAccess":
                    return self.features;
                case "getMinY":
                    return 0;
                case "getHeight":
                    if (args == null) return HEIGHT;
                    int x = (Integer) args[1];
                    int z = (Integer) args[2];
                    return self.chunk(this.check(x >> 4, this.chunkX), this.check(z >> 4, this.chunkZ))
                        .getHeight((Heightmap.Types) args[0], x & 15, z & 15) + 1;
                case "getBiome":
                    return self.biomes.getBiome((BlockPos) args[0]);
                case "getBlockState":
                    BlockPos pos = (BlockPos) args[0];
                    return self.chunk(this.check(pos.getX() >> 4, this.chunkX), this.check(pos.getZ() >> 4, this.chunkZ))
                        .getBlockState(pos);
                case "getBlockEntity":
                    return null;
                case "setBlock":
                    BlockPos at = (BlockPos) args[0];
                    self.chunk(this.check(at.getX() >> 4, this.chunkX), this.check(at.getZ() >> 4, this.chunkZ))
                        .setBlockState(at, (BlockState) args[1], (Integer) args[2]);
                    return true;
                default:
                    if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
                    throw new UnsupportedOperationException(method + " " + Arrays.toString(args));
            }
        }

        private int check(int chunk, int middle) {
            if (Math.abs(chunk - middle) > 1) throw new IllegalStateException("A feature reaches too far");
            return chunk;
        }
    }
}
