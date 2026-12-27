import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

import com.mojang.serialization.MapCodec;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.attribute.EnvironmentAttributeReader;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelStorageSource;

import sun.misc.Unsafe;

/**
 * Builds end cities with the classes of the official 26.4.1 server, over a made-up ground that the unit test
 * (EndCityParityTest) makes too, and writes where they are and hashes of their pieces, blocks and contents. Run by
 * parity.sh.
 *
 * <p>
 * Usage: EndCityReference &lt;output directory&gt; [directory for the raw values]
 */
public final class EndCityReference {

    private static final long[] SEEDS = { 0L, -4172144997902289642L, 8675309123456789L };
    /** Chunks where structures are made; every one makes one of each kind. */
    private static final int[][] CORNERS = { { 0, 0 }, { -37, 1200 }, { 187400, -187300 } };
    private static final int CHUNKS = 5;
    private static final int HEIGHT = 256;

    private final List<String> lines = new ArrayList<>();
    private final Path values;
    private final HolderLookup.Provider registries;
    private final RegistryAccess blocks;
    private final StructureTemplateManager templates;
    private final Generator generator;

    private EndCityReference(Path values) throws IOException {
        this.values = values;
        ResourceManager resources = new MultiPackResourceManager(
            PackType.SERVER_DATA,
            List.of(
                ServerPacksSource.createVanillaPackSource()
                    .fullResources()));
        this.blocks = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        TagLoader.loadTagsForExistingRegistries(resources, this.blocks)
            .forEach(Registry.PendingTags::apply);
        this.registries = VanillaRegistries.createWorldLookup();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(this.registries)
            .forEach(DataComponentInitializers.PendingComponents::apply); // for the elytra
        Path saves = Files.createTempDirectory("structure-reference");
        this.templates = new StructureTemplateManager(
            resources,
            LevelStorageSource.createDefault(saves)
                .createAccess("none"),
            DataFixers.getDataFixer(),
            BuiltInRegistries.BLOCK);
        this.generator = new Generator(
            this.registries.lookupOrThrow(Registries.BIOME)
                .getOrThrow(Biomes.END_HIGHLANDS));
    }

    public static void main(String[] args) throws Exception {
        EndCityReference reference = new EndCityReference(
            args.length > 1 ? Files.createDirectories(Path.of(args[1])) : null);
        for (long seed : SEEDS) reference.run(seed);
        Path dir = Files.createDirectories(Path.of(args[0]));
        Files.write(dir.resolve("end_cities.txt"), reference.lines);
        System.exit(0); // the workers of the game would keep it alive
    }

    private void run(long seed) throws Exception {
        this.places("end_cities", BuiltinStructureSets.END_CITIES, seed);
        for (int[] corner : CORNERS) for (int x = 0; x < CHUNKS; x++) for (int z = 0; z < CHUNKS; z++) {
            ChunkPos chunk = new ChunkPos(corner[0] + x, corner[1] + z);
            StructureStart city = this.start(BuiltinStructures.END_CITY, seed, chunk);
            this.pieces("end_city", city, seed, chunk);
            this.contents(city, seed, chunk);
        }
    }

    private void places(String name, ResourceKey<StructureSet> set, long seed) throws Exception {
        RandomSpreadStructurePlacement placement = (RandomSpreadStructurePlacement) this.registries
            .lookupOrThrow(Registries.STRUCTURE_SET)
            .getOrThrow(set)
            .value()
            .placement();
        List<String> found = new ArrayList<>();
        for (int x = -20; x < 20; x++) for (int z = -20; z < 20; z++) {
            ChunkPos at = placement.getPotentialStructureChunk(seed, x * placement.spacing(), z * placement.spacing());
            found.add(at.x() + " " + at.z());
        }
        this.write("places", name + " " + seed, found);
    }

    private StructureStart start(ResourceKey<Structure> key, long seed, ChunkPos chunk) {
        Holder<Structure> structure = this.registries.lookupOrThrow(Registries.STRUCTURE)
            .getOrThrow(key);
        RandomState random = RandomState.createForTesting(
            this.registries.lookupOrThrow(Registries.NOISE),
            seed,
            this.registries.lookupOrThrow(Registries.NOISE_SETTINGS)
                .getOrThrow(NoiseGeneratorSettings.END)
                .value());
        return structure.value()
            .generate(
                structure,
                Level.END,
                this.registries,
                this.generator,
                this.generator.getBiomeSource(),
                null,
                random,
                this.templates,
                seed,
                chunk,
                LevelHeightAccessor.create(0, 256),
                biome -> true);
    }

    private void pieces(String name, StructureStart start, long seed, ChunkPos chunk) throws Exception {
        List<String> found = new ArrayList<>();
        if (start != null) for (StructurePiece piece : start.getPieces()) found.add(text(piece.getBoundingBox()));
        this.write(name, seed + " " + chunk.x() + " " + chunk.z(), found);
    }

    private static String text(BoundingBox b) {
        return b.minX() + " " + b.minY() + " " + b.minZ() + " " + b.maxX() + " " + b.maxY() + " " + b.maxZ();
    }

    /**
     * What a city writes: its blocks, and what its markers became. In one go: chunk by chunk the game loses the
     * banners and ladders whose wall is in a chunk that comes later, whichever that is.
     */
    private void contents(StructureStart start, long seed, ChunkPos chunk) throws Exception {
        LevelProxy level = new LevelProxy(seed, this.blocks);
        if (start != null) start.placeInChunk(
            level.proxy(),
            null,
            this.generator,
            new WorldgenRandom(new XoroshiroRandomSource(0L)), // only the seeds of the loot depend on it
            new BoundingBox(-30000000, 1, -30000000, 30000000, 255, 30000000),
            chunk);
        String of = seed + " " + chunk.x() + " " + chunk.z();
        this.write("end_city_blocks", of, level.text());
        this.write("end_city_contents", of, level.contents());
    }

    /** The properties that 1.7.10 has, unless they are the default ones. */
    private static String text(BlockState state) {
        StringBuilder text = new StringBuilder(
            BuiltInRegistries.BLOCK.getKey(state.getBlock())
                .getPath());
        for (Property<?> property : state.getProperties()) {
            String name = property.getName();
            String value = value(state, property);
            if (name.equals("axis") && !value.equals("y") || name.equals("facing") && !value.equals("north")
                || name.equals("half") && !value.equals("bottom")
                || name.equals("type") && value.matches("top|double"))
                text.append(' ')
                    .append(name)
                    .append('=')
                    .append(value);
        }
        return text.toString();
    }

    private static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    private void write(String kind, String of, Collection<String> found) throws Exception {
        String all = String.join("\n", found);
        byte[] hash = MessageDigest.getInstance("SHA-1")
            .digest(all.getBytes(StandardCharsets.UTF_8));
        this.lines.add(
            kind + " "
                + of
                + " "
                + found.size()
                + " "
                + HexFormat.of()
                    .formatHex(hash));
        if (this.values != null)
            Files.writeString(this.values.resolve((kind + " " + of).replace(' ', '_') + ".txt"), all);
    }

    // The terrain: EndCityParityTest has the same

    /** Y of the first free block: every other place is too low for a city. */
    private static int ground(int x, int z) {
        return 56 + ((x >> 2) * 31 + (z >> 2) * 17 & 15);
    }

    private static BlockState terrain(int x, int y, int z) {
        return (y >= 0 && y < ground(x, z) ? Blocks.END_STONE : Blocks.AIR).defaultBlockState();
    }

    private static final class Generator extends ChunkGenerator {

        Generator(Holder<Biome> biome) {
            super(new FixedBiomeSource(biome));
        }

        @Override
        public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
            NoiseColumn column = new NoiseColumn(0, HEIGHT);
            for (int y = 0; y < ground(x, z); y++) column.setSolid(y);
            return column;
        }

        @Override
        public int getGenDepth() {
            return HEIGHT;
        }

        @Override
        public int getSeaLevel() {
            return 0;
        }

        @Override
        public int getMinY() {
            return 0;
        }

        @Override
        protected MapCodec<? extends ChunkGenerator> codec() {
            throw new UnsupportedOperationException();
        }

        @Override
        public void spawnOriginalMobs(WorldGenRegion region) {}

        @Override
        public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState random,
            StructureManager structures, WorldGenRegion region, Set<Holder<Biome>> biomes) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void addDebugScreenInfo(BiConsumer<String, String> info, RandomState random, BlockPos pos,
            SamplerContext context) {}
    }

    /** The pieces only mark blocks in it whose shape depends on their neighbors, which is not compared. */
    private static final class Unmarked extends ProtoChunk {

        Unmarked() {
            super(null, null, null, null, null);
        }

        @Override
        public void markPosForPostProcessing(BlockPos pos) {}
    }

    /** What the shulkers and item frames are made in. */
    private static final class Nowhere extends ServerLevel {

        Nowhere() {
            super(null, null, null, null, null, null, null, false);
        }

        @Override
        public MinecraftServer getServer() {
            return SERVER;
        }

        @Override
        public int getNextEntityId() {
            return 1;
        }

        @Override
        public FeatureFlagSet enabledFeatures() {
            return FeatureFlags.DEFAULT_FLAGS;
        }

        @Override
        public void playSound(Entity except, double x, double y, double z, SoundEvent sound, SoundSource source,
            float volume, float pitch) {}
    }

    private static final ChunkAccess UNMARKED;
    private static final ServerLevel NOWHERE;
    private static final MinecraftServer SERVER;
    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            Unsafe unsafe = (Unsafe) field.get(null);
            UNMARKED = (ChunkAccess) unsafe.allocateInstance(Unmarked.class);
            NOWHERE = (ServerLevel) unsafe.allocateInstance(Nowhere.class);
            SERVER = (MinecraftServer) unsafe.allocateInstance(DedicatedServer.class);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** As much of a level as the pieces ask for. */
    private static final class LevelProxy implements InvocationHandler {

        final Map<BlockPos, BlockState> written = new HashMap<>();
        private final Map<BlockPos, BlockEntity> tiles = new HashMap<>();
        private final Collection<String> entities = new TreeSet<>();
        private final long seed;
        private final RegistryAccess registries;

        LevelProxy(long seed, RegistryAccess registries) {
            this.seed = seed;
            this.registries = registries;
        }

        WorldGenLevel proxy() {
            return (WorldGenLevel) Proxy.newProxyInstance(
                EndCityReference.class.getClassLoader(),
                new Class<?>[] { WorldGenLevel.class },
                this);
        }

        Collection<String> text() {
            Collection<String> found = new TreeSet<>();
            this.written.forEach(
                (pos, state) -> found
                    .add(pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + EndCityReference.text(state)));
            return found;
        }

        /** The chests with their loot, the shulkers, and the item frames with where they look and what they hold. */
        Collection<String> contents() {
            Collection<String> found = new TreeSet<>(this.entities);
            this.tiles.forEach((pos, tile) -> {
                if (tile instanceof ChestBlockEntity chest) found.add(
                    pos.getX() + " " + pos.getY() + " " + pos.getZ() + " chest "
                        + (chest.getLootTable() == null ? "" : chest.getLootTable().identifier()));
            });
            return found;
        }

        private void add(Entity entity) {
            BlockPos pos = entity.blockPosition();
            String text = pos.getX() + " " + pos.getY() + " " + pos.getZ() + " "
                + BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            if (entity instanceof ItemFrame frame) text += " " + frame.getDirection() + " "
                + BuiltInRegistries.ITEM.getKey(frame.getItem().getItem());
            this.entities.add(text);
        }

        private BlockState state(BlockPos pos) {
            BlockState state = this.written.get(pos);
            return state == null ? terrain(pos.getX(), pos.getY(), pos.getZ()) : state;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            switch (method.getName()) {
                case "getBlockState":
                    return this.state((BlockPos) args[0]);
                case "getFluidState":
                    return this.state((BlockPos) args[0])
                        .getFluidState();
                case "setBlock":
                    this.written.put(((BlockPos) args[0]).immutable(), (BlockState) args[1]);
                    this.tiles.remove(args[0]);
                    return true;
                case "getBlockEntity":
                    if (args.length > 1) break;
                    BlockPos at = ((BlockPos) args[0]).immutable();
                    if (this.state(at)
                        .is(Blocks.CHEST)) return this.tiles
                            .computeIfAbsent(at, pos -> new ChestBlockEntity(pos, this.state(pos)));
                    return null;
                case "getSeed":
                    return this.seed;
                case "getRandom": // of the level, which the structure does not share
                    return RandomSource.create(0L);
                case "scheduleTick":
                    return null;
                case "getLevel":
                    return NOWHERE;
                case "addFreshEntity":
                    this.add((Entity) args[0]);
                    return true;
                case "getChunk":
                    return UNMARKED;
                case "environmentAttributes":
                    return EnvironmentAttributeReader.EMPTY;
                case "enabledFeatures":
                    return FeatureFlags.DEFAULT_FLAGS;
                case "registryAccess":
                    return this.registries;
                case "getHeight":
                    return args == null ? HEIGHT : ground((int) args[1], (int) args[2]);
                case "getMinY":
                    return 0;
                default:
                    break;
            }
            if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
            if (method.getReturnType() == void.class) return null;
            throw new UnsupportedOperationException(method.toString());
        }
    }
}
