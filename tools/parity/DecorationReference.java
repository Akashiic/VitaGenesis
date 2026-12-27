import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import com.mojang.serialization.Lifecycle;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.foliageplacers.CherryFoliagePlacer;
import net.minecraft.world.level.levelgen.placement.FeaturePlacer;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * Chunks of the overworld with their trees and plants, placed by the features of the official 26.4.1 server: only those
 * that VitaGenesis has in {@code SurfaceFeatures}, with the numbers that they have among all. Usage as {@link Reference}.
 */
public final class DecorationReference {

    private static final String FILE = "surface_features.txt";
    /** Chunks along each side of the terrain; the 2 x 2 in the middle are decorated, by x and then z. */
    private static final int SIZE = 4;
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;
    private static final long[] SEEDS = { 0L, -4172144997902289642L, 8675309123456789L };
    /** Those of the step of the plants that belong to the caves. */
    private static final Set<String> CAVE_PLANTS = Set.of("cave_vines", "classic_vines_cave_feature", "glow_lichen",
        "lush_caves_ceiling_vegetation", "lush_caves_clay", "lush_caves_vegetation", "rooted_azalea_tree", "spore_blossom");
    private static final Set<String> OTHERS = Set.of("forest_rock", "ice_spike", "ice_patch", "disk_clay", "disk_grass",
        "disk_gravel", "disk_sand", "freeze_top_layer", "iceberg_packed", "iceberg_blue", "blue_ice", "desert_well");
    /** Those that a place of their biome seldom has, with their chance per chunk and how many places of them to keep. */
    private static final List<Rare> RARE = List.of(new Rare("iceberg_packed", 16, 6), new Rare("iceberg_blue", 200, 2),
        new Rare("desert_well", 1000, 2));

    private record Rare(String name, int oneIn, int places) {}


    private static StructureTemplateManager files;

    private final OverworldReference overworld;
    private final Map<PlacedFeature, String> names = new IdentityHashMap<>();
    private final RegistryAccess registries;
    private final NoiseBasedChunkGenerator generator;
    private final BiomeManager biomes;
    private final NoiseBiomeResolver cells;
    private final List<FeatureSorter.StepFeatureData> steps;
    private final ServerLevel fakeLevel;
    private final Map<BlockState, Integer> hashes = new IdentityHashMap<>();

    private ProtoChunk[] chunks;
    private int minChunkX;
    private int minChunkZ;

    private DecorationReference(OverworldReference overworld) {
        this.overworld = overworld;
        overworld.registries.lookupOrThrow(Registries.PLACED_FEATURE)
            .listElements()
            .forEach(
                f -> this.names.put(
                    f.value(),
                    f.key()
                        .identifier()
                        .getPath()));
        MappedRegistry<Feature> features = new MappedRegistry<>(Registries.FEATURE, Lifecycle.stable());
        overworld.registries.lookupOrThrow(Registries.FEATURE)
            .listElements()
            .forEach(f -> {
                if (f.value() instanceof TreeFeature tree && tree.foliagePlacer() instanceof CherryFoliagePlacer cherry) asInGame(cherry);
                features.register(f.key(), f.value(), RegistrationInfo.BUILT_IN);
            });
        this.registries = new RegistryAccess.ImmutableRegistryAccess(List.of(features.freeze()));
        this.generator = overworld.generator();
        this.fakeLevel = FeatureReference.fakeLevel(this.generator);
        CaveReference.addFiles(this.fakeLevel, files);
        NoiseBiomeResolver resolver = overworld.biomes();
        Map<BlockPos, Holder<Biome>> known = new HashMap<>();
        this.cells = (x, y, z) -> known.computeIfAbsent(new BlockPos(x, y, z), cell -> resolver.getNoiseBiome(x, y, z));
        this.biomes = new BiomeManager(this.cells, BiomeManager.obfuscateSeed(overworld.seed));
        // as the constructor of ChunkGenerator
        this.steps = FeatureSorter.buildFeaturesPerStep(
            List.copyOf(this.generator.getBiomeSource().possibleBiomes()),
            biome -> biome.value()
                .getGenerationSettings()
                .features(),
            true);
    }

    public static void main(String[] args) throws IOException {
        SharedConstants.tryDetectVersion();
        PrintStream out = System.out;
        Bootstrap.bootStrap();
        files = CaveReference.files(CaveReference.openData());
        Reference reference = new Reference(args.length > 1 ? Files.createDirectories(Path.of(args[1])) : null);
        HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
        for (int i = 0; i < SEEDS.length; i++) {
            DecorationReference decoration = new DecorationReference(new OverworldReference(reference, registries, SEEDS[i]));
            if (i == 0) decoration.writeFeatures(reference);
            for (int biome = i; biome < OverworldReference.FIRST_CAVE; biome += SEEDS.length) decoration.decorate(decoration.find(biome));
            for (Rare rare : RARE) decoration.decorate(rare);
        }
        reference.write(Path.of(args[0]));
        out.println("decorated the overworld");
        System.exit(0);
    }

    /**
     * The code has other corners for the crown of the cherry than the data of the game, which its codec writes from the
     * wrong field: a server reads the data.
     */
    private static void asInGame(CherryFoliagePlacer cherry) {
        try {
            Field written = CherryFoliagePlacer.class.getDeclaredField("wideBottomLayerHoleChance");
            Field corner = CherryFoliagePlacer.class.getDeclaredField("cornerHoleChance");
            written.setAccessible(true);
            corner.setAccessible(true);
            corner.setFloat(cherry, written.getFloat(cherry));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private boolean isMine(int step, String name) {
        return step == 9 ? !CAVE_PLANTS.contains(name) : OTHERS.contains(name);
    }

    /** The step and number of each feature and the biomes that have it, in the order in which they run. */
    private void writeFeatures(Reference reference) throws IOException {
        List<int[]> all = new ArrayList<>();
        for (int step = 0; step < this.steps.size(); step++) {
            List<PlacedFeature> features = this.steps.get(step)
                .features();
            for (int i = 0; i < features.size(); i++) {
                PlacedFeature feature = features.get(i);
                String name = this.names.get(feature);
                if (!this.isMine(step, name)) continue;
                long mask = 0L;
                for (Holder<Biome> biome : this.generator.getBiomeSource().possibleBiomes()) {
                    if (biome.value().getGenerationSettings().hasFeature(feature)) mask |= 1L << OverworldReference.index(biome);
                }
                all.add(new int[] { step, i, name.hashCode(), (int) mask, (int) (mask >>> 32) });
            }
        }
        reference.each(FILE, "surface_feature", 0L, new DensityVolume(all.size(), 5, 1, 0, 0, 0, 1, 1, 1),
            (x, y, z) -> all.get(x)[y]);
    }

    /** The place nearest to the origin that has a lot of the biome. */
    private ChunkPos find(int biome) {
        for (int needed = 9; needed > 0; needed -= 4) {
            for (int r = 0; r < 150; r++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
                // high enough to be of the surface
                if (OverworldReference.index(this.cells.getNoiseBiome(x * 24, 50, z * 24)) != biome) continue;
                int found = 0;
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) found += OverworldReference
                    .index(this.cells.getNoiseBiome(x * 24 + dx * 5, 50, z * 24 + dz * 5)) == biome ? 1 : 0;
                if (found >= needed) return new ChunkPos(x * 6 - 2, z * 6 - 2);
            }
        }
        throw new IllegalStateException("No " + OverworldReference.BIOMES.get(biome));
    }

    /** The places nearest to the origin where the chance and the biome allow it in the first of the decorated chunks. */
    private void decorate(Rare rare) throws IOException {
        WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));
        for (int step = 0; step < this.steps.size(); step++) {
            List<PlacedFeature> features = this.steps.get(step)
                .features();
            for (int i = 0; i < features.size(); i++) {
                if (!rare.name.equals(this.names.get(features.get(i)))) continue;
                PlacedFeature feature = features.get(i);
                int found = 0;
                for (int r = 0; found < rare.places; r++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                    if (found == rare.places || Math.max(Math.abs(x), Math.abs(z)) != r) continue;
                    long decoration = random.setDecorationSeed(this.overworld.seed, x << 4, z << 4);
                    random.setFeatureSeed(decoration, i, step);
                    if (random.nextFloat() >= 1.0F / rare.oneIn) continue;
                    int blockX = (x << 4) + random.nextInt(16);
                    int blockZ = (z << 4) + random.nextInt(16);
                    if (!this.cells.getNoiseBiome(blockX >> 2, 16, blockZ >> 2)
                        .value()
                        .getGenerationSettings()
                        .hasFeature(feature)) continue;
                    this.decorate(new ChunkPos(x - 1, z - 1));
                    found++;
                }
            }
        }
    }

    private void decorate(ChunkPos corner) throws IOException {
        this.minChunkX = corner.x();
        this.minChunkZ = corner.z();
        this.chunks = new ProtoChunk[SIZE * SIZE];
        for (int i = 0; i < this.chunks.length; i++) this.chunks[i] = this.build(corner.x() + i / SIZE, corner.z() + i % SIZE);
        for (int x = 1; x < SIZE - 1; x++) for (int z = 1; z < SIZE - 1; z++) this.decorate(corner.x() + x, corner.z() + z);
        this.overworld.reference.each(FILE, "surface_block", this.overworld.seed,
            new DensityVolume(SIZE * 16, HEIGHT, SIZE * 16, corner.getMinBlockX(), MIN_Y, corner.getMinBlockZ(), 1, 1, 1),
            (x, y, z) -> this.hashes.computeIfAbsent(
                this.chunk(x >> 4, z >> 4)
                    .getBlockState(new BlockPos(x, y, z)),
                state -> text(state).hashCode()));
    }

    private ProtoChunk build(int x, int z) {
        ProtoChunk chunk = (ProtoChunk) Reference.build(
            this.overworld.registries,
            this.overworld.state,
            this.generator,
            this.biomes,
            new ChunkPos(x, z),
            LevelHeightAccessor.create(MIN_Y, HEIGHT),
            output -> output);
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.MOTION_BLOCKING,
            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Heightmap.Types.OCEAN_FLOOR, Heightmap.Types.WORLD_SURFACE));
        // from here on the blocks no longer change the heights of the terrain, which are those before the features
        chunk.setPersistedStatus(ChunkStatus.TERRAIN);
        for (int i = 0; i < 256; i++) {
            if (chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, i >> 4, i & 15) != chunk.getHeight(Heightmap.Types.WORLD_SURFACE, i >> 4, i & 15)
                || chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, i >> 4, i & 15) != chunk.getHeight(Heightmap.Types.OCEAN_FLOOR, i >> 4, i & 15))
                throw new IllegalStateException("The heights of the terrain are not those of its blocks: " + x + " " + z);
        }
        return chunk;
    }

    /** The part of {@code ChunkGenerator.applyBiomeDecoration} about features. */
    private void decorate(int chunkX, int chunkZ) {
        WorldGenLevel level = (WorldGenLevel) Proxy.newProxyInstance(
            DecorationReference.class.getClassLoader(),
            new Class<?>[] { WorldGenLevel.class },
            new LevelHandler(chunkX, chunkZ));
        BlockPos origin = new BlockPos(chunkX << 4, MIN_Y, chunkZ << 4);
        WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));
        long decoration = random.setDecorationSeed(this.overworld.seed, origin.getX(), origin.getZ());
        for (int step = 0; step < this.steps.size(); step++) {
            List<PlacedFeature> features = this.steps.get(step)
                .features();
            for (int i = 0; i < features.size(); i++) {
                if (!this.isMine(step, this.names.get(features.get(i)))) continue;
                random.setFeatureSeed(decoration, i, step);
                new FeaturePlacer(level, this.generator).placeWithBiomeCheck(features.get(i), random, origin);
            }
        }
    }

    private ProtoChunk chunk(int chunkX, int chunkZ) {
        return this.chunks[(chunkX - this.minChunkX) * SIZE + chunkZ - this.minChunkZ];
    }

    /** As {@code State.toString}; whether grass is covered by snow is not stored there. */
    private static String text(BlockState state) {
        String name = BuiltInRegistries.BLOCK.getKey(state.getBlock())
            .getPath();
        String[] properties = state.getProperties()
            .stream()
            .filter(p -> !p.getName().equals("snowy"))
            .map(p -> p.getName() + "=" + value(state, p))
            .sorted()
            .toArray(String[]::new);
        return properties.length == 0 ? name : name + "[" + String.join(",", properties) + "]";
    }

    private static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    /** The 3 x 3 chunks around the one that is decorated. */
    private final class LevelHandler implements InvocationHandler {

        private final int chunkX;
        private final int chunkZ;
        private final RandomSource random = RandomSource.create(0L);

        private LevelHandler(int chunkX, int chunkZ) {
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            DecorationReference self = DecorationReference.this;
            switch (method.getName()) {
                case "getSeed":
                    return self.overworld.seed;
                case "getLevel":
                    return self.fakeLevel;
                case "registryAccess":
                    return self.registries;
                case "getMinY":
                    return MIN_Y;
                case "getSeaLevel":
                    return 63;
                case "getBrightness":
                    return 0;
                case "getHeight":
                    if (args == null) return HEIGHT;
                    int x = (Integer) args[1];
                    int z = (Integer) args[2];
                    if (!this.contains(x, z)) return MIN_Y;
                    return self.chunk(x >> 4, z >> 4)
                        .getHeight((Heightmap.Types) args[0], x & 15, z & 15) + 1;
                case "getBiome":
                    return self.biomes.getBiome((BlockPos) args[0]);
                case "getBlockState":
                    return this.state((BlockPos) args[0]);
                case "getFluidState":
                    return this.state((BlockPos) args[0])
                        .getFluidState();
                case "isStateAtPosition":
                    @SuppressWarnings("unchecked")
                    Predicate<BlockState> predicate = (Predicate<BlockState>) args[1];
                    return predicate.test(this.state((BlockPos) args[0]));
                case "isFluidAtPosition":
                    @SuppressWarnings("unchecked")
                    Predicate<Object> fluid = (Predicate<Object>) args[1];
                    return fluid.test(
                        this.state((BlockPos) args[0])
                            .getFluidState());
                case "getBlockEntity":
                    if (args.length > 1) return InvocationHandler.invokeDefault(proxy, method, args);
                    BlockState holder = this.state((BlockPos) args[0]);
                    return holder.getBlock() instanceof EntityBlock block ? block.newBlockEntity((BlockPos) args[0], holder) : null;
                case "setBlock":
                    BlockPos at = (BlockPos) args[0];
                    if (!this.contains(at.getX(), at.getZ())) return false;
                    self.chunk(at.getX() >> 4, at.getZ() >> 4)
                        .setBlockState(at, (BlockState) args[1], (Integer) args[2]);
                    return true;
                case "getChunk":
                    if (args.length == 1) return self.chunk(((BlockPos) args[0]).getX() >> 4, ((BlockPos) args[0]).getZ() >> 4);
                    return self.chunk((Integer) args[0], (Integer) args[1]);
                case "updateNeighborsAt":
                case "scheduleTick":
                    return null;
                case "getRandom":
                    return this.random;
                default:
                    if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
                    throw new UnsupportedOperationException(method + " " + Arrays.toString(args));
            }
        }

        private boolean contains(int x, int z) {
            return Math.abs((x >> 4) - this.chunkX) <= 1 && Math.abs((z >> 4) - this.chunkZ) <= 1;
        }

        private BlockState state(BlockPos pos) {
            if (!this.contains(pos.getX(), pos.getZ())) return Blocks.AIR.defaultBlockState();
            return DecorationReference.this.chunk(pos.getX() >> 4, pos.getZ() >> 4)
                .getBlockState(pos);
        }
    }
}
