import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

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
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.placement.FeaturePlacer;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.LevelStorageSource;

import sun.misc.Unsafe;

/**
 * What each feature under the ground of the overworld of 26.4.1 changes when it is the only one: its blocks in and around
 * one chunk of ground without structures. The features do not see each other here, so that a difference in one of them
 * is not one in all that follow.
 */
public final class CaveReference {

    private static final long[] SEEDS = { 0L, -4172144997902289642L, 8675309123456789L };
    private static final int MIN_Y = -64;
    /** There is no more of the world in 1.7.10. */
    private static final int TOP = 256;
    /** The biomes with features of their own, or with ground of its own. */
    private static final List<String> PLACES = List.of("lush_caves", "dripstone_caves", "deep_dark", "sulfur_caves",
        "ice_caves", "desert", "swamp", "badlands", "windswept_hills", "meadow", "snowy_slopes", "ocean", "plains");
    private static final Set<String> FOSSILS = Set.of("desert", "swamp", "mangrove_swamp");
    private static final int[] HEIGHTS = { -50, -30, -10, 20, 45, 80 };
    /** Features with a chance per chunk below 1 in 10, and that chance: they get chunks of their own. */
    private static final Map<String, Integer> RARE = new LinkedHashMap<>();
    /** How many chunks with changes of one feature are kept per seed. */
    private static final int KEPT = 4;
    /** How many chunks are looked at for each feature with roots. */
    private static final int ROOTED = 40;

    static {
        RARE.put("lake_lava_surface", 200);
        RARE.put("lake_lava_underground", 9);
        RARE.put("amethyst_geode", 24);
        RARE.put("fossil_upper", 64);
        RARE.put("fossil_lower", 64);
    }

    /** A level whose server has the structure files, and nothing else. */
    private static ServerLevel files;

    private record Entry(String name, PlacedFeature feature, int step, int index) {}

    private final HolderLookup.Provider registries;
    private final long seed;
    private final RandomState state;
    private final MultiNoiseBiomeSource source;
    private final NoiseBasedChunkGenerator generator;
    private final BiomeManager zoomed;
    private final Map<Long, ChunkAccess> chunks = new HashMap<>();
    /** The sections of the chunks as they were without features. */
    private final Map<Long, LevelChunkSection[]> sections = new HashMap<>();
    private final Map<BlockPos, BlockState> changes = new HashMap<>();
    private final Map<BlockPos, BlockEntity> entities = new HashMap<>();
    private final Climate.Sampler climate;
    private final RegistryAccess access = new RegistryAccess() {

        private final Map<Object, Object> copies = new HashMap<>();

        @Override
        @SuppressWarnings("unchecked")
        public <E> Optional<Registry<E>> lookup(ResourceKey<? extends Registry<? extends E>> key) {
            return Optional.of((Registry<E>) this.copies.computeIfAbsent(key, k -> this.copy(key)));
        }

        @SuppressWarnings("unchecked")
        private <E> Registry<E> copy(ResourceKey<? extends Registry<? extends E>> key) {
            MappedRegistry<E> registry = new MappedRegistry<>((ResourceKey<? extends Registry<E>>) key, Lifecycle.stable());
            CaveReference.this.registries.<E>lookupOrThrow(key)
                .listElements()
                .forEach(e -> registry.register(e.key(), e.value(), RegistrationInfo.BUILT_IN));
            return registry.freeze();
        }

        @Override
        public Stream<RegistryEntry<?>> registries() {
            throw new UnsupportedOperationException();
        }
    };
    private int centreX;
    private int centreZ;

    private CaveReference(HolderLookup.Provider registries, long seed) {
        this.registries = registries;
        this.seed = seed;
        NoiseGeneratorSettings settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS)
            .getOrThrow(NoiseGeneratorSettings.OVERWORLD)
            .value();
        this.state = RandomState.createForTesting(registries.lookupOrThrow(Registries.NOISE), seed, settings);
        this.source = MultiNoiseBiomeSource.createFromPreset(
            registries.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
        this.generator = new NoiseBasedChunkGenerator(this.source,
            registries.lookupOrThrow(Registries.NOISE_SETTINGS)
                .getOrThrow(NoiseGeneratorSettings.OVERWORLD));
        this.climate = this.state.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
        Map<BlockPos, Holder<Biome>> cells = new HashMap<>();
        NoiseBiomeResolver biomes = OverworldReference.biomes(this.source, this.climate);
        NoiseBiomeResolver cached = (x, y, z) -> cells.computeIfAbsent(new BlockPos(x, Math.clamp(y, -16, 79), z),
            cell -> biomes.getNoiseBiome(cell.getX(), cell.getY(), cell.getZ()));
        this.zoomed = new BiomeManager(cached, BiomeManager.obfuscateSeed(seed));
    }

    public static void main(String[] args) throws IOException {
        SharedConstants.tryDetectVersion();
        java.io.PrintStream out = System.out;
        Bootstrap.bootStrap();
        files = withFiles(openData());
        HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
        Path values = args.length > 1 ? Files.createDirectories(Path.of(args[1])) : null;
        List<String> lines = java.util.Arrays.stream(SEEDS)
            .parallel()
            .mapToObj(seed -> new CaveReference(registries, seed).run(values))
            .flatMap(List::stream)
            .toList();
        List<String> all = new ArrayList<>();
        all.add("# Minecraft 26.4.1, written by tools/parity/parity.sh. Do not edit.");
        all.add("# feature step index seed chunkX chunkZ changed hash");
        all.addAll(lines);
        Files.write(Files.createDirectories(Path.of(args[0]))
            .resolve("caves.txt"), all);
        out.println(lines.size() + " cases");
        System.exit(0);
    }

    /** The files of the game, whose tags it loads. */
    static ResourceManager openData() {
        // stays open for the structure files
        MultiPackResourceManager data = new MultiPackResourceManager(
            PackType.SERVER_DATA,
            List.of(ServerPacksSource.createVanillaPackSource().fullResources()));
        TagLoader.loadTagsForExistingRegistries(data, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY))
            .forEach(Registry.PendingTags::apply);
        return data;
    }

    static StructureTemplateManager files(ResourceManager data) throws IOException {
        Path saves = Files.createTempDirectory("parity");
        return new StructureTemplateManager(
            data,
            LevelStorageSource.createDefault(saves)
                .createAccess("none"),
            DataFixers.getDataFixer(),
            BuiltInRegistries.BLOCK);
    }

    private static ServerLevel withFiles(ResourceManager data) throws IOException {
        try {
            ServerLevel level = (ServerLevel) unsafe().allocateInstance(ServerLevel.class);
            addFiles(level, files(data));
            return level;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** Gives a level that was made without its constructor a server that has the structure files, and nothing else. */
    static void addFiles(ServerLevel level, StructureTemplateManager templates) {
        try {
            Unsafe unsafe = unsafe();
            Object server = unsafe.allocateInstance(DedicatedServer.class);
            set(unsafe, server, MinecraftServer.class, StructureTemplateManager.class, templates);
            set(unsafe, level, ServerLevel.class, MinecraftServer.class, server);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static Unsafe unsafe() throws ReflectiveOperationException {
        Field field = Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return (Unsafe) field.get(null);
    }

    @SuppressWarnings("deprecation")
    private static void set(Unsafe unsafe, Object object, Class<?> owner, Class<?> type, Object value) {
        for (Field field : owner.getDeclaredFields()) {
            if (field.getType() == type) unsafe.putObject(object, unsafe.objectFieldOffset(field), value);
        }
    }

    private List<Entry> features() {
        List<FeatureSorter.StepFeatureData> steps = FeatureSorter.buildFeaturesPerStep(
            List.copyOf(this.source.possibleBiomes()),
            biome -> this.generator.getBiomeGenerationSettings(biome)
                .features(),
            true);
        Map<PlacedFeature, String> names = new HashMap<>();
        this.registries.lookupOrThrow(Registries.PLACED_FEATURE)
            .listElements()
            .forEach(holder -> names.put(holder.value(), holder.key()
                .identifier()
                .getPath()));
        List<Entry> found = new ArrayList<>();
        for (int step = 0; step < steps.size(); step++) {
            for (PlacedFeature feature : steps.get(step)
                .features()) {
                String name = names.get(feature);
                if (!isUnderground(step, name)) continue;
                found.add(new Entry(name, feature, step, steps.get(step)
                    .indexMapping()
                    .applyAsInt(feature)));
            }
        }
        return found;
    }

    private static boolean isUnderground(int step, String name) {
        if (name.startsWith("iceberg") || name.startsWith("disk") || name.equals("forest_rock")) return false;
        // snow does not lie on packed ice in 1.7.10
        if (name.equals("snow_layers")) return false;
        if (step == 9) {
            return name.equals("glow_lichen") || name.contains("cave") || name.equals("spore_blossom") || name.startsWith("rooted");
        }
        return step == 1 || step == 2 || step == 3 || step == 6 || step == 7 || step == 8;
    }

    private List<String> run(Path values) {
        WorldGenLevel level = (WorldGenLevel) Proxy.newProxyInstance(CaveReference.class.getClassLoader(),
            new Class<?>[] { WorldGenLevel.class }, new LevelHandler());
        List<Entry> features = this.features();
        Map<String, Integer> kept = new HashMap<>();
        List<String> lines = new ArrayList<>();
        if (values != null) for (Entry e : features) System.err.println(e.step + " " + e.index + " " + e.name);
        Map<Long, String> only = new HashMap<>();
        Set<Long> centres = this.centres();
        for (Entry e : features) {
            if (!e.name.startsWith("rooted")) continue;
            for (long centre : this.rooted(e, e.name.equals("rooted_azalea_tree") ? "lush_caves" : "sulfur_caves")) {
                if (centres.add(centre)) only.put(centre, e.name);
            }
        }
        for (long centre : centres) {
            String single = only.get(centre);
            if (single != null && kept.getOrDefault(single, 0) >= KEPT) continue;
            this.centreX = ChunkPos.getX(centre);
            this.centreZ = ChunkPos.getZ(centre);
            this.chunks.clear();
            this.sections.clear();
            for (Entry entry : features) {
                if (single != null && !single.equals(entry.name)) continue;
                if (kept.getOrDefault(entry.name, 0) >= KEPT) continue;
                this.changes.clear();
                this.entities.clear();
                this.sections.forEach((at, before) -> {
                    for (int i = 0; i < before.length; i++) {
                        this.chunks.get(at)
                            .getSections()[i] = new Recorder(before[i], ChunkPos.getX(at) << 4, MIN_Y + i * 16, ChunkPos.getZ(at) << 4);
                    }
                });
                WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));
                long decoration = random.setDecorationSeed(this.seed, this.centreX << 4, this.centreZ << 4);
                random.setFeatureSeed(decoration, entry.index, entry.step);
                new FeaturePlacer(level, this.generator)
                    .placeWithBiomeCheck(entry.feature, random, new BlockPos(this.centreX << 4, MIN_Y, this.centreZ << 4));
                // what stands in water there is not here, and a later one of the same chunk can meet it
                if (entry.name.equals("pointed_dripstone") && this.changes.values()
                    .stream()
                    .anyMatch(block -> block.is(Blocks.POINTED_DRIPSTONE) && name(block).equals("water"))) continue;
                Map<String, String> text = new TreeMap<>();
                this.changes.forEach((at, block) -> {
                    if (at.getY() >= TOP) return;
                    String placed = name(block);
                    if (this.standsInWater(at, block)) return;
                    if (!placed.contains("dripleaf") && !placed.equals(name(this.ground(at))))
                        text.put(at.getX() + " " + at.getY() + " " + at.getZ(), placed);
                });
                if (text.isEmpty()) continue;
                kept.merge(entry.name, 1, Integer::sum);
                long hash = 0xcbf29ce484222325L;
                for (Map.Entry<String, String> e : text.entrySet()) {
                    hash = (hash ^ (e.getKey() + " " + e.getValue()).hashCode()) * 0x100000001b3L;
                    hash ^= hash >>> 32;
                }
                String key = entry.name + " " + entry.step + " " + entry.index + " " + this.seed + " " + this.centreX + " " + this.centreZ;
                lines.add(key + " " + text.size() + " " + Long.toHexString(hash));
                if (values == null) continue;
                List<String> blocks = new ArrayList<>();
                text.forEach((at, block) -> blocks.add(at + " " + block));
                try {
                    Files.write(values.resolve("cave_" + key.replace(' ', '_') + ".txt"), blocks);
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }
        }
        return lines;
    }

    private static String name(BlockState state) {
        String name = BuiltInRegistries.BLOCK.getKey(state.getBlock())
            .getPath();
        // blocks of 1.7.10 cannot stand in water, and the plants of clay pools stand beside it
        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED)
            && state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED)) return "water";
        return name.equals("cave_air") ? "air" : name;
    }

    /** Whether a speleothem grows out of the water of a pool. In 1.7.10 it cannot, and there is none. */
    private boolean standsInWater(BlockPos at, BlockState block) {
        BlockPos below = at;
        for (BlockState b = block; b != null && b.is(Blocks.POINTED_DRIPSTONE) && isUp(b); b = this.changes.get(below)) {
            if (name(b).equals("water")) return !below.equals(at);
            below = below.below();
        }
        return false;
    }

    private static boolean isUp(BlockState pointed) {
        return pointed.toString().contains("vertical_direction=up");
    }

    /** For each biome some chunks that have it, and those where the dice of a rare feature say yes. */
    private Set<Long> centres() {
        Set<Long> found = new LinkedHashSet<>();
        for (Map.Entry<String, Integer> rare : RARE.entrySet()) {
            Entry entry = this.features()
                .stream()
                .filter(e -> e.name.equals(rare.getKey()))
                .findFirst()
                .orElseThrow();
            WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));
            int count = 0;
            for (int i = 0; count < 6; i++) {
                int x = i % 100 * 7;
                int z = i / 100 * 7 + 300;
                random.setFeatureSeed(random.setDecorationSeed(this.seed, x << 4, z << 4), entry.index, entry.step);
                if (random.nextFloat() >= 1.0F / rare.getValue()) continue;
                if (rare.getKey()
                    .startsWith("fossil") && !FOSSILS.contains(this.biome(x, 64, z))) continue;
                found.add(ChunkPos.pack(x, z));
                count++;
            }
        }
        Map<String, Integer> places = new HashMap<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 40000; i++) {
            int x = (i % 200 - 100) * 11;
            int z = (i / 200 - 100) * 11;
            seen.clear();
            for (int y : HEIGHTS) {
                seen.add(this.biome(x, y, z));
            }
            for (String place : seen) {
                if (!PLACES.contains(place) || places.getOrDefault(place, 0) >= 3) continue;
                places.merge(place, 1, Integer::sum);
                found.add(ChunkPos.pack(x, z));
            }
            if (PLACES.stream()
                .allMatch(place -> places.getOrDefault(place, 0) >= 3)) break;
        }
        return found;
    }

    /** Chunks where the first draw of a feature with roots is in its biome: few of them reach a place to stand. */
    private Set<Long> rooted(Entry entry, String place) {
        Set<Long> found = new LinkedHashSet<>();
        WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));
        for (int i = 0; i < 200000 && found.size() < ROOTED; i++) {
            int x = i % 400 - 200;
            int z = i / 400 * 5 - 1000;
            random.setFeatureSeed(random.setDecorationSeed(this.seed, x << 4, z << 4), entry.index, entry.step);
            random.nextInt(2);
            random.nextInt(16);
            random.nextInt(16);
            int y = random.nextInt(321) + MIN_Y;
            if (y < 60 && this.biome(x, y, z)
                .equals(place)) found.add(ChunkPos.pack(x, z));
        }
        return found;
    }

    private String biome(int chunkX, int y, int chunkZ) {
        return this.source.getNoiseBiome(this.climate.sample((chunkX << 2) + 2, y >> 2, (chunkZ << 2) + 2))
            .unwrapKey()
            .orElseThrow()
            .identifier()
            .getPath();
    }

    /** The block before the feature. */
    private BlockState ground(BlockPos pos) {
        return this.sections.get(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4))[pos.getY() - MIN_Y >> 4]
            .getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
    }

    private ChunkAccess chunk(int x, int z) {
        if (Math.abs(x - this.centreX) > 1 || Math.abs(z - this.centreZ) > 1) throw new IllegalStateException("Too far: " + x + " " + z);
        long key = ChunkPos.pack(x, z);
        ChunkAccess chunk = this.chunks.get(key);
        if (chunk == null) {
            chunk = Reference.build(this.registries, this.state, this.generator, this.zoomed, new ChunkPos(x, z),
                LevelHeightAccessor.create(MIN_Y, 384), output -> output);
            this.chunks.put(key, chunk);
            this.sections.put(key, chunk.getSections()
                .clone());
            for (int i = 0; i < 24; i++) {
                chunk.getSections()[i] = new Recorder(chunk.getSections()[i], x << 4, MIN_Y + i * 16, z << 4);
            }
        }
        return chunk;
    }

    /** A copy of a section that notes what is written into it: ores do so without the level. */
    private final class Recorder extends LevelChunkSection {

        private final BlockPos corner;

        Recorder(LevelChunkSection section, int x, int y, int z) {
            super(section.getStates()
                .copy(), section.getBiomes());
            this.corner = new BlockPos(x, y, z);
        }

        @Override
        public BlockState setBlockState(int x, int y, int z, BlockState state, boolean lock) {
            CaveReference.this.changes.put(this.corner.offset(x, y, z), state);
            return super.setBlockState(x, y, z, state, lock);
        }
    }

    private final class LevelHandler implements InvocationHandler {

        private BlockState state(BlockPos pos) {
            if (pos.getY() < MIN_Y || pos.getY() >= MIN_Y + 384) return Blocks.VOID_AIR.defaultBlockState();
            return CaveReference.this.chunk(pos.getX() >> 4, pos.getZ() >> 4)
                .getSections()[pos.getY() - MIN_Y >> 4].getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
        }

        private boolean near(BlockPos pos) {
            return Math.abs((pos.getX() >> 4) - CaveReference.this.centreX) <= 1
                && Math.abs((pos.getZ() >> 4) - CaveReference.this.centreZ) <= 1;
        }

        private int height(Heightmap.Types type, int x, int z) {
            for (int y = MIN_Y + 383; y >= MIN_Y; y--) {
                if (type.isOpaque()
                    .test(this.state(new BlockPos(x, y, z)))) return y + 1;
            }
            return MIN_Y;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            CaveReference self = CaveReference.this;
            switch (method.getName()) {
                case "getLevel":
                    return files;
                case "getSeed":
                    return self.seed;
                // not lit yet
                case "getBrightness":
                    return 0;
                case "getSeaLevel":
                    return 63;
                case "registryAccess":
                    return self.access;
                case "getMinY":
                    return MIN_Y;
                case "getHeight":
                    if (args == null) return 384;
                    if (args[1] instanceof BlockPos pos) return this.height((Heightmap.Types) args[0], pos.getX(), pos.getZ());
                    return this.height((Heightmap.Types) args[0], (Integer) args[1], (Integer) args[2]);
                case "anyHeightMatches":
                    for (int x = (Integer) args[1]; x <= (Integer) args[3]; x++) {
                        for (int z = (Integer) args[2]; z <= (Integer) args[4]; z++) {
                            int height = this.height((Heightmap.Types) args[0], x, z);
                            if (height >= (Integer) args[5] && height <= (Integer) args[6]) return true;
                        }
                    }
                    return false;
                case "getHeightmapPos":
                    BlockPos column = (BlockPos) args[1];
                    return column.atY(this.height((Heightmap.Types) args[0], column.getX(), column.getZ()));
                case "getBiome":
                    return self.zoomed.getBiome((BlockPos) args[0]);
                case "getChunk":
                    if (args[0] instanceof BlockPos pos) return self.chunk(pos.getX() >> 4, pos.getZ() >> 4);
                    return self.chunk((Integer) args[0], (Integer) args[1]);
                case "getBlockState":
                    return this.state((BlockPos) args[0]);
                case "getFluidState":
                    return this.state((BlockPos) args[0])
                        .getFluidState();
                case "isStateAtPosition":
                    @SuppressWarnings("unchecked")
                    java.util.function.Predicate<BlockState> predicate = (java.util.function.Predicate<BlockState>) args[1];
                    return predicate.test(this.state((BlockPos) args[0]));
                case "isFluidAtPosition":
                    @SuppressWarnings("unchecked")
                    java.util.function.Predicate<FluidState> fluid = (java.util.function.Predicate<FluidState>) args[1];
                    return fluid.test(this.state((BlockPos) args[0])
                        .getFluidState());
                case "ensureCanWrite":
                    return this.near((BlockPos) args[0]);
                case "setBlock":
                    BlockPos at = ((BlockPos) args[0]).immutable();
                    if (!this.near(at)) return false;
                    if (at.getY() < MIN_Y || at.getY() >= MIN_Y + 384) return false;
                    self.chunk(at.getX() >> 4, at.getZ() >> 4)
                        .getSections()[at.getY() - MIN_Y >> 4].setBlockState(at.getX() & 15, at.getY() & 15, at.getZ() & 15, (BlockState) args[1], false);
                    return true;
                case "getBlockEntity":
                    BlockPos entityAt = ((BlockPos) args[0]).immutable();
                    BlockState state = this.state(entityAt);
                    if (!(state.getBlock() instanceof EntityBlock block)) return null;
                    return self.entities.computeIfAbsent(entityAt, k -> block.newBlockEntity(k, state));
                case "scheduleTick":
                    return null;
                case "getRandom":
                    return RandomSource.create(0L);
                default:
                    if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
                    // sounds and the like
                    if (method.getReturnType() == void.class) return null;
                    throw new UnsupportedOperationException(method.toString());
            }
        }
    }
}
