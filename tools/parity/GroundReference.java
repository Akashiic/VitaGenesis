import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelStorageSource;

/**
 * Asks the generator of the official 26.4.1 server which structures the overworld has around some places, of which
 * pieces they are, how high the ground is for them, and what they do to it. Usage as {@link StructureReference}.
 */
public final class GroundReference {

    private static final long[] SEEDS = { 0L, -4172144997902289642L, 8675309123456789L };
    /** The structures of these sets are looked for this many chunks around the corners. */
    private static final Map<String, Integer> SETS = new LinkedHashMap<>();
    static {
        SETS.put("villages", 300);
        SETS.put("pillager_outposts", 400);
        SETS.put("woodland_mansions", 1600);
        SETS.put("abandoned_camp", 300);
        SETS.put("trail_ruins", 300);
        SETS.put("igloos", 600);
        SETS.put("ocean_ruins", 200);
        SETS.put("buried_treasures", 100);
        SETS.put("desert_pyramids", 500);
        SETS.put("jungle_temples", 800);
        SETS.put("swamp_huts", 800);
        SETS.put("ancient_cities", 200);
        SETS.put("trial_chambers", 200);
        SETS.put("mineshafts", 64);
        SETS.put("ruined_portals", 400);
        SETS.put("shipwrecks", 250);
        SETS.put("ocean_monuments", 600);
    }
    /** Those that shape the ground, of which there is one on a level of its own. */
    private static final List<String> SHAPING = List.of("villages", "pillager_outposts", "abandoned_camp", "trail_ruins",
        "ancient_cities", "trial_chambers", "strongholds");
    /** Those of which only the places are written. */
    private static final List<String> PLACES = List.of("buried_treasures", "desert_pyramids", "jungle_temples", "swamp_huts");
    /** Those that find their height only when they are built. */
    private static final List<String> FLAT = List.of("igloos", "ocean_ruins", "shipwrecks");
    private static final int[][] CORNERS = { { 0, 0 }, { 6250, -15600 } };
    private static final LevelHeightAccessor HEIGHT = LevelHeightAccessor.create(-64, 384);
    private static final int REACH = 8;

    private final List<String> lines = new ArrayList<>();
    private final Path values;
    private final HolderLookup.Provider registries;
    private final StructureTemplateManager templates;

    // of the seed
    private long seed;
    private RandomState state;
    private NoiseBasedChunkGenerator generator;
    private ChunkGeneratorStructureState structures;
    private Climate.Sampler climate;

    private GroundReference(Path values) throws IOException {
        this.values = values;
        ResourceManager resources = new MultiPackResourceManager(
            PackType.SERVER_DATA,
            List.of(ServerPacksSource.createVanillaPackSource().fullResources()));
        RegistryAccess.Frozen blocks = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        List<Registry.PendingTags<?>> tags = TagLoader.loadTagsForExistingRegistries(resources, blocks);
        List<HolderLookup.RegistryLookup<?>> lookups = TagLoader.buildUpdatedLookups(blocks, tags);
        RegistryAccess.Frozen world = RegistryDataLoader
            .load(resources, lookups, RegistryDataLoader.WORLD_REGISTRIES, Runnable::run)
            .join();
        tags.forEach(Registry.PendingTags::apply);
        this.registries = HolderLookup.Provider.create(Stream.concat(blocks.listRegistries(), world.listRegistries()));
        this.templates = new StructureTemplateManager(
            resources,
            LevelStorageSource.createDefault(Files.createTempDirectory("ground-reference"))
                .createAccess("none"),
            DataFixers.getDataFixer(),
            BuiltInRegistries.BLOCK);
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        GroundReference reference = new GroundReference(
            args.length > 1 ? Files.createDirectories(Path.of(args[1])) : null);
        List<GroundReference> runs = new ArrayList<>();
        for (long seed : SEEDS) runs.add(new GroundReference(reference, seed));
        runs.parallelStream()
            .forEach(GroundReference::run);
        List<String> lines = new ArrayList<>();
        for (GroundReference run : runs) lines.addAll(run.lines);
        Path dir = Files.createDirectories(Path.of(args[0]));
        Files.write(dir.resolve("ground.txt"), lines);
        System.exit(0); // the workers of the game would keep it alive
    }

    private GroundReference(GroundReference shared, long seed) {
        this.values = shared.values;
        this.registries = shared.registries;
        this.templates = shared.templates;
        this.seed = seed;
        Holder<NoiseGeneratorSettings> settings = this.registries.lookupOrThrow(Registries.NOISE_SETTINGS)
            .getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        this.state = RandomState.createForTesting(this.registries.lookupOrThrow(Registries.NOISE), seed, settings.value());
        MultiNoiseBiomeSource source = MultiNoiseBiomeSource.createFromPreset(
            this.registries.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
        this.generator = new NoiseBasedChunkGenerator(source, settings);
        this.structures = ChunkGeneratorStructureState.createForNormal(
            this.state,
            seed,
            new ChunkPos(0, 0),
            source,
            this.registries.lookupOrThrow(Registries.STRUCTURE_SET));
        this.climate = this.state.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
    }

    private void run() {
        try {
            this.write();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private void write() throws Exception {
        for (int[] corner : CORNERS) this.heights(corner[0], corner[1]);
        Map<String, StructureStart> shaping = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> set : SETS.entrySet()) for (int[] corner : CORNERS) {
            Holder<StructureSet> holder = this.set(set.getKey());
            List<String> found = new ArrayList<>();
            int reach = set.getValue();
            for (ChunkPos place : this.places(holder, corner[0] - reach, corner[1] - reach, corner[0] + reach - 1, corner[1] + reach - 1)) {
                StructureStart start = this.start(holder, place);
                if (start == null) continue;
                if (SHAPING.contains(set.getKey())) shaping.putIfAbsent(set.getKey(), start);
                found.add(this.text(start, !PLACES.contains(set.getKey()), FLAT.contains(set.getKey())));
            }
            this.write(set.getKey(), this.seed + " " + corner[0] + " " + corner[1] + " " + reach, found);
        }
        this.strongholds(shaping);
        for (Map.Entry<String, StructureStart> entry : shaping.entrySet()) this.shaped(entry.getKey(), entry.getValue());
    }

    private Holder<StructureSet> set(String name) {
        return this.registries.lookupOrThrow(Registries.STRUCTURE_SET)
            .getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET, Identifier.withDefaultNamespace(name)));
    }

    /** The chunks of an area where a structure may start: every one for those that are not on a grid. */
    private List<ChunkPos> places(Holder<StructureSet> set, int minX, int minZ, int maxX, int maxZ) {
        List<ChunkPos> found = new ArrayList<>();
        RandomSpreadStructurePlacement grid = set.value()
            .placement() instanceof RandomSpreadStructurePlacement spread ? spread : null;
        int spacing = grid == null ? 1 : grid.spacing();
        for (int x = Math.floorDiv(minX, spacing); x <= Math.floorDiv(maxX, spacing); x++)
            for (int z = Math.floorDiv(minZ, spacing); z <= Math.floorDiv(maxZ, spacing); z++) {
                ChunkPos at = grid == null ? new ChunkPos(x, z)
                    : grid.getPotentialStructureChunk(this.seed, x * spacing, z * spacing);
                if (at.x() >= minX && at.x() <= maxX && at.z() >= minZ && at.z() <= maxZ) found.add(at);
            }
        return found;
    }

    private StructureStart start(Holder<StructureSet> set, ChunkPos chunk) {
        if (!set.value()
            .placement()
            .isStructureChunk(this.structures, chunk.x(), chunk.z())) return null;
        StructureStart start = set.value()
            .tryGenerateStartInChunk(
                this.generator,
                this.registries,
                this.structures,
                chunk,
                HEIGHT,
                this.templates,
                Level.OVERWORLD,
                this.climate);
        return start;
    }

    private String text(StructureStart start, boolean pieces, boolean flat) {
        StringBuilder text = new StringBuilder();
        text.append(start.getChunkPos().x())
            .append(' ')
            .append(start.getChunkPos().z());
        // 1.7.10 turns these another way
        if (!pieces) return text.toString();
        for (StructurePiece piece : start.getPieces()) {
            BoundingBox b = piece.getBoundingBox();
            if (flat) text.append(" | " + b.minX() + " " + b.minZ() + " " + b.maxX() + " " + b.maxZ());
            else text.append(" | " + b.minX() + " " + b.minY() + " " + b.minZ() + " " + b.maxX() + " " + b.maxY() + " " + b.maxZ());
        }
        return text.toString();
    }

    private void heights(int chunkX, int chunkZ) throws Exception {
        List<String> found = new ArrayList<>();
        for (int i = 0; i < 4096; i++) {
            int x = (chunkX << 4) + (i & 63) * 29;
            int z = (chunkZ << 4) + (i >> 6) * 31;
            found.add(
                x + " " + z + " " + this.generator.getFirstFreeHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, HEIGHT, this.state)
                    + " " + this.generator.getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, HEIGHT, this.state));
        }
        this.write("heights", this.seed + " " + chunkX + " " + chunkZ + " 0", found);
    }

    private void strongholds(Map<String, StructureStart> shaping) throws Exception {
        Holder<StructureSet> set = this.set("strongholds");
        List<String> found = new ArrayList<>();
        this.structures.ensureStructuresGenerated();
        List<ChunkPos> places = this.structures.getRingPositionsFor(
            (ConcentricRingsStructurePlacement) set.value()
                .placement());
        for (ChunkPos place : places) {
            StructureStart start = this.start(set, place);
            shaping.putIfAbsent("strongholds", start);
            found.add(this.text(start, true, false));
        }
        this.write("strongholds", this.seed + " 0 0 0", found);
    }

    /** The ground of the chunks around the first piece of a structure. */
    private void shaped(String name, StructureStart first) throws Exception {
        BlockPos middle = first.getPieces().get(0).getBoundingBox().getCenter();
        BiomeManager zoomed = new BiomeManager(
            this.generator.getBiomeSource().createUncachedResolver(this.state),
            BiomeManager.obfuscateSeed(this.seed));
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            ChunkPos pos = new ChunkPos((middle.getX() >> 4) + dx, (middle.getZ() >> 4) + dz);
            List<StructureStart> starts = this.around(pos);
            ChunkAccess chunk = Reference.build(this.registries, this.state, this.generator, zoomed, pos, HEIGHT,
                output -> output, new StructureManager(null, null, null) {

                    @Override
                    public boolean shouldGenerateStructures() {
                        return true;
                    }

                    @Override
                    public List<StructureStart> startsForStructure(int x, int z, Predicate<Structure> matcher) {
                        return starts.stream()
                            .filter(s -> matcher.test(s.getStructure()))
                            .toList();
                    }
                });
            List<String> found = new ArrayList<>();
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = -64; y < 320; y++) found.add(
                x + " " + y + " " + z + " " + OverworldReference.block(
                    chunk.getBlockState(new BlockPos(pos.getMinBlockX() + x, y, pos.getMinBlockZ() + z))));
            this.write("shaped_" + name, this.seed + " " + pos.x() + " " + pos.z() + " 0", found);
        }
    }

    /** Those that {@code createReferences} finds. */
    private List<StructureStart> around(ChunkPos pos) {
        List<StructureStart> found = new ArrayList<>();
        for (String name : SHAPING) {
            Holder<StructureSet> set = this.set(name);
            for (ChunkPos place : this.places(set, pos.x() - REACH, pos.z() - REACH, pos.x() + REACH, pos.z() + REACH)) {
                StructureStart start = this.start(set, place);
                if (start != null && start.getBoundingBox()
                    .intersects(pos.getMinBlockX(), pos.getMinBlockZ(), pos.getMaxBlockX(), pos.getMaxBlockZ()))
                    found.add(start);
            }
        }
        return found;
    }

    private void write(String kind, String of, Collection<String> found) throws Exception {
        String all = String.join("\n", found);
        byte[] hash = MessageDigest.getInstance("SHA-1")
            .digest(all.getBytes(StandardCharsets.UTF_8));
        this.lines.add(kind + " " + of + " " + found.size() + " " + HexFormat.of().formatHex(hash));
        if (this.values != null)
            Files.writeString(this.values.resolve(("ground " + kind + " " + of).replace(' ', '_') + ".txt"), all);
    }
}
