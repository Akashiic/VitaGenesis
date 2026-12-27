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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.attribute.EnvironmentAttributeReader;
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
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.Beardifier;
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
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelStorageSource;

import sun.misc.Unsafe;

/**
 * Builds the structures of the Nether with the classes of the official 26.4.1 server, over a made-up terrain that the
 * unit test (NetherStructuresParityTest) makes too, and writes where they are and hashes of their pieces and blocks.
 * Run by parity.sh.
 *
 * <p>
 * Usage: StructureReference &lt;output directory&gt; [directory for the raw values]
 */
public final class StructureReference {

    private static final long[] SEEDS = { 0L, -4172144997902289642L, 8675309123456789L };
    /** Chunks where structures are made; every one makes one of each kind. */
    private static final int[][] CORNERS = { { 0, 0 }, { -37, 1200 }, { 187400, -187300 } };
    private static final int CHUNKS = 5;
    /** The place of the portal among the structures of its step, and that step: by the names, as the packs are read. */
    private static final int PORTAL_INDEX = 32;
    private static final int PORTAL_STEP = 4;
    private static final int HEIGHT = 128;

    private final List<String> lines = new ArrayList<>();
    private final Path values;
    private final HolderLookup.Provider registries;
    private final RegistryAccess blocks;
    private final StructureTemplateManager templates;
    private final Generator generator;

    private StructureReference(Path values) throws IOException {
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
        Path saves = Files.createTempDirectory("structure-reference");
        this.templates = new StructureTemplateManager(
            resources,
            LevelStorageSource.createDefault(saves)
                .createAccess("none"),
            DataFixers.getDataFixer(),
            BuiltInRegistries.BLOCK);
        this.generator = new Generator(
            this.registries.lookupOrThrow(Registries.BIOME)
                .getOrThrow(Biomes.NETHER_WASTES));
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        StructureReference reference = new StructureReference(
            args.length > 1 ? Files.createDirectories(Path.of(args[1])) : null);
        for (long seed : SEEDS) reference.run(seed);
        reference.beard();
        Path dir = Files.createDirectories(Path.of(args[0]));
        Files.write(dir.resolve("structures.txt"), reference.lines);
        System.exit(0); // the workers of the game would keep it alive
    }

    private void run(long seed) throws Exception {
        this.places("nether_complexes", BuiltinStructureSets.NETHER_COMPLEXES, seed);
        this.places("ruined_portals", BuiltinStructureSets.RUINED_PORTALS, seed);
        this.places("nether_fossils", BuiltinStructureSets.NETHER_FOSSILS, seed);
        for (int[] corner : CORNERS) for (int x = 0; x < CHUNKS; x++) for (int z = 0; z < CHUNKS; z++) {
            ChunkPos chunk = new ChunkPos(corner[0] + x, corner[1] + z);
            StructureStart fortress = this.start(BuiltinStructures.FORTRESS, seed, chunk);
            this.pieces("fortress", fortress, seed, chunk);
            this.chunks("fortress_blocks", fortress, seed, chunk);
            StructureStart bastion = this.start(BuiltinStructures.BASTION_REMNANT, seed, chunk);
            this.pieces("bastion_remnant", bastion, seed, chunk);
            this.chunks("bastion_blocks", bastion, seed, chunk);
            this.placed(
                "ruined_portal_nether",
                this.start(BuiltinStructures.RUINED_PORTAL_NETHER, seed, chunk),
                seed,
                chunk);
            this.placed("nether_fossil", this.start(BuiltinStructures.NETHER_FOSSIL, seed, chunk), seed, chunk);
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
                .getOrThrow(NoiseGeneratorSettings.NETHER)
                .value());
        return structure.value()
            .generate(
                structure,
                Level.NETHER,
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

    /** The blocks that a structure writes chunk by chunk, as the game does it. */
    private void chunks(String name, StructureStart start, long seed, ChunkPos chunk) throws Exception {
        LevelProxy level = new LevelProxy(seed, this.blocks);
        BoundingBox around = start.getBoundingBox();
        for (int x = around.minX() >> 4; x <= around.maxX() >> 4; x++)
            for (int z = around.minZ() >> 4; z <= around.maxZ() >> 4; z++) start.placeInChunk(
                level.proxy(),
                null,
                this.generator,
                new WorldgenRandom(new XoroshiroRandomSource(0L)), // only the loot and the creatures depend on it
                new BoundingBox(x << 4, 1, z << 4, (x << 4) + 15, 255, (z << 4) + 15),
                new ChunkPos(x, z));
        this.write(name, seed + " " + chunk.x() + " " + chunk.z(), level.text());
    }

    /** The blocks that a structure of one piece writes. */
    private void placed(String name, StructureStart start, long seed, ChunkPos chunk) throws Exception {
        Collection<String> found = new TreeSet<>();
        if (start != null) {
            StructurePiece piece = start.getPieces()
                .get(0);
            BlockPos middle = piece.getBoundingBox()
                .getCenter();
            WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));
            long decoration = random.setDecorationSeed(seed, middle.getX() & ~15, middle.getZ() & ~15);
            random.setFeatureSeed(decoration, PORTAL_INDEX, PORTAL_STEP);
            LevelProxy level = new LevelProxy(seed, this.blocks);
            start.placeInChunk(
                level.proxy(),
                null,
                this.generator,
                random,
                new BoundingBox(-30000000, 0, -30000000, 30000000, 255, 30000000),
                new ChunkPos(middle.getX() >> 4, middle.getZ() >> 4));
            found = level.text();
        }
        this.write(name, seed + " " + chunk.x() + " " + chunk.z(), found);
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

    private void beard() throws Exception {
        int[][] boxes = { { 3, 40, 5, 9, 44, 12 }, { -6, 60, -3, 4, 63, 1 }, { 20, 50, 8, 26, 55, 13 } };
        List<Beardifier.Rigid> rigids = new ArrayList<>();
        BoundingBox around = null;
        for (int[] b : boxes) {
            BoundingBox box = new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]);
            rigids.add(new Beardifier.Rigid(box, TerrainAdjustment.BEARD_THIN, 0));
            around = around == null ? box : BoundingBox.encapsulating(around, box);
        }
        Beardifier beard = new Beardifier(rigids, List.of(), around.inflatedBy(24));
        List<String> found = new ArrayList<>();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 0; y < HEIGHT; y++) found.add(
            x + " "
                + y
                + " "
                + z
                + " "
                + Integer.toHexString(Float.floatToIntBits(beard.sampleValue(null, x, y, z) + 0.0F)));
        this.write("beard", "0 0 0", found);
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

    // The terrain: NetherStructuresParityTest has the same

    private static boolean solid(int x, int y, int z) {
        return y < 5 || y > 122 || ((x >> 2) * 31 + (z >> 2) * 17 + (y >> 3) * 11 & 7) < 4;
    }

    private static BlockState terrain(int x, int y, int z) {
        if (y < 0 || y >= HEIGHT) return Blocks.AIR.defaultBlockState();
        if (y == 0 || y == HEIGHT - 1) return Blocks.BEDROCK.defaultBlockState();
        if (!solid(x, y, z)) return (y < 32 ? Blocks.LAVA : Blocks.AIR).defaultBlockState();
        return (Math.floorMod(x + y + z, 5) == 0 ? Blocks.BASALT : Blocks.NETHERRACK).defaultBlockState();
    }

    private static final class Generator extends ChunkGenerator {

        Generator(Holder<Biome> biome) {
            super(new FixedBiomeSource(biome));
        }

        @Override
        public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
            NoiseColumn column = new NoiseColumn(0, HEIGHT);
            for (int y = 0; y < HEIGHT; y++) {
                if (solid(x, y, z)) column.setSolid(y);
                else if (y < 32) column.setFluid(y, Blocks.LAVA.defaultBlockState());
            }
            return column;
        }

        @Override
        public int getGenDepth() {
            return HEIGHT;
        }

        @Override
        public int getSeaLevel() {
            return 32;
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

    private static final ChunkAccess UNMARKED;
    static {
        try {
            Field unsafe = Unsafe.class.getDeclaredField("theUnsafe");
            unsafe.setAccessible(true);
            UNMARKED = (ChunkAccess) ((Unsafe) unsafe.get(null)).allocateInstance(Unmarked.class);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** As much of a level as the pieces ask for. */
    private static final class LevelProxy implements InvocationHandler {

        final Map<BlockPos, BlockState> written = new HashMap<>();
        private final long seed;
        private final RegistryAccess registries;

        LevelProxy(long seed, RegistryAccess registries) {
            this.seed = seed;
            this.registries = registries;
        }

        WorldGenLevel proxy() {
            return (WorldGenLevel) Proxy.newProxyInstance(
                StructureReference.class.getClassLoader(),
                new Class<?>[] { WorldGenLevel.class },
                this);
        }

        Collection<String> text() {
            Collection<String> found = new TreeSet<>();
            this.written.forEach(
                (pos, state) -> found
                    .add(pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + StructureReference.text(state)));
            return found;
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
                    return true;
                case "getBlockEntity":
                    if (args.length > 1) break;
                    BlockState state = this.state((BlockPos) args[0]);
                    return state.is(Blocks.CHEST) ? new ChestBlockEntity(((BlockPos) args[0]).immutable(), state)
                        : null;
                case "getSeed":
                    return this.seed;
                case "getRandom": // of the level, which the structure does not share
                    return RandomSource.create(0L);
                case "scheduleTick":
                case "getLevel":
                    return null;
                case "addFreshEntity":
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
                    return args == null ? 256 : HEIGHT;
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
