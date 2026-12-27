import java.io.IOException;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import it.unimi.dsi.fastutil.shorts.ShortList;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/** The part of {@link Reference} about the overworld. */
final class OverworldReference {

    private static final String FILE = "overworld.txt";
    private static final int CHUNKS = 12;
    private static final int TERRAIN_CHUNKS = 24;

    /** The constants of {@code OverworldBiome}. */
    static final List<String> BIOMES = List.of("mushroom_fields", "deep_frozen_ocean", "deep_cold_ocean", "deep_ocean", "deep_lukewarm_ocean", "frozen_ocean", "cold_ocean", "ocean", "lukewarm_ocean", "warm_ocean", "stony_shore", "beach", "snowy_beach", "river", "frozen_river", "swamp", "mangrove_swamp", "plains", "sunflower_plains", "snowy_plains", "ice_spikes", "desert", "forest", "flower_forest", "birch_forest", "old_growth_birch_forest", "dark_forest", "pale_garden", "dappled_forest", "taiga", "snowy_taiga", "old_growth_pine_taiga", "old_growth_spruce_taiga", "savanna", "savanna_plateau", "windswept_savanna", "jungle", "sparse_jungle", "bamboo_jungle", "badlands", "eroded_badlands", "wooded_badlands", "meadow", "cherry_grove", "grove", "snowy_slopes", "frozen_peaks", "jagged_peaks", "stony_peaks", "windswept_hills", "windswept_gravelly_hills", "windswept_forest", "dripstone_caves", "lush_caves", "sulfur_caves", "ice_caves", "deep_dark");

    static final int FIRST_CAVE = BIOMES.indexOf("dripstone_caves");

    final Reference reference;
    final HolderLookup.Provider registries;
    final long seed;
    private final NoiseGeneratorSettings settings;
    final RandomState state;

    OverworldReference(Reference reference, HolderLookup.Provider registries, long seed) {
        this.reference = reference;
        this.registries = registries;
        this.seed = seed;
        this.settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS)
            .getOrThrow(NoiseGeneratorSettings.OVERWORLD)
            .value();
        this.state = RandomState.createForTesting(registries.lookupOrThrow(Registries.NOISE), seed, this.settings);
    }

    void run(int[][] corners) throws IOException {
        NoiseRouter router = this.settings.noiseRouter();
        for (int[] corner : corners) {
            int x = corner[0];
            int z = corner[1];
            DensityVolume columns = new DensityVolume(64, 1, 64, x, 0, z, 4, 1, 4);
            this.reference.density(FILE, "temperature", this.seed, columns, this.state.getSampler(router.temperature()));
            this.reference.density(FILE, "vegetation", this.seed, columns, this.state.getSampler(router.vegetation()));
            for (String name : List.of("continents", "erosion", "ridges", "offset", "factor")) {
                this.reference.density(FILE, name, this.seed, columns, this.sampler("overworld/" + name));
            }
            this.reference.density(FILE, "surface_level", this.seed, columns,
                this.sampler("overworld/preliminary_surface_level"));
            this.reference.density(FILE, "base_3d_noise", this.seed, new DensityVolume(5, 49, 5, x, -64, z, 4, 8, 4),
                this.sampler("overworld/base_3d_noise"));
            this.terrain(x, z);
            for (int i = 0; i < CHUNKS; i++) {
                // chunks far enough from each other to be in different places of the climate
                DensityVolume chunk = new DensityVolume(16, 384, 16, x + i % 4 * 1136, -64, z + i / 4 * 1136, 1, 1, 1);
                DensityBuffer density = DensityBuffer.createUnpooled(chunk.size());
                this.state.getSampler(router.finalDensity())
                    .sampleVolume(SamplerContext.EMPTY_UNCACHED, density, chunk);
                int[] next = { 0 };
                this.reference.each(FILE, "final_density", this.seed, chunk,
                    (bx, by, bz) -> Float.floatToRawIntBits(density.get(next[0]++)));
            }
        }
    }

    /** The biomes, and whole chunks as {@code NoiseBasedChunkGenerator} leaves them, without structures and features. */
    private void terrain(int x, int z) throws IOException {
        NoiseBiomeResolver biomes = biomes(this.source(), this.state.createClimateSampler(SamplerContext.EMPTY_UNCACHED));
        this.reference.each(FILE, "biome", this.seed, new DensityVolume(96, 24, 96, x >> 2, -16, z >> 2, 5, 3, 5),
            (cx, cy, cz) -> index(biomes.getNoiseBiome(cx, cy, cz)));
        // the noises of a cell are the same for all of its blocks
        Map<BlockPos, Holder<Biome>> cells = new HashMap<>();
        NoiseBiomeResolver cached = (cx, cy, cz) -> cells.computeIfAbsent(
            new BlockPos(cx, Math.clamp(cy, -16, 79), cz), // as ChunkAccess does
            cell -> biomes.getNoiseBiome(cell.getX(), cell.getY(), cell.getZ()));
        BiomeManager zoomed = new BiomeManager(cached, BiomeManager.obfuscateSeed(this.seed));
        for (int i = 0; i < TERRAIN_CHUNKS; i++) {
            ChunkPos pos = new ChunkPos((x >> 4) + i % 8 * 37, (z >> 4) + i / 8 * 37);
            ChunkAccess chunk = Reference.build(
                this.registries,
                this.state,
                this.generator(),
                zoomed,
                pos,
                LevelHeightAccessor.create(-64, 384),
                output -> output);
            DensityVolume blocks = new DensityVolume(16, 384, 16, pos.getMinBlockX(), -64, pos.getMinBlockZ(), 1, 1, 1);
            this.reference.each(FILE, "zoomed_biome", this.seed, blocks,
                (bx, by, bz) -> index(zoomed.getBiome(bx, by, bz)));
            this.reference.each(FILE, "block", this.seed, blocks,
                (bx, by, bz) -> TerrainBlocks.index(chunk.getBlockState(new BlockPos(bx, by, bz))));
            BitSet flowing = new BitSet();
            ShortList[] sections = chunk.getPostProcessing();
            for (int section = 0; section < sections.length; section++) {
                if (sections[section] == null) continue;
                for (short packed : sections[section]) {
                    BlockPos at = ProtoChunk.unpackOffsetCoordinates(packed, chunk.getSectionYFromSectionIndex(section), pos);
                    flowing.set((at.getX() - pos.getMinBlockX() << 4 | at.getZ() - pos.getMinBlockZ()) * 384 + at.getY() + 64);
                }
            }
            this.reference.each(FILE, "flowing", this.seed, blocks,
                (bx, by, bz) -> flowing.get(((bx & 15) << 4 | bz & 15) * 384 + by + 64) ? 1 : 0);
        }
    }

    private MultiNoiseBiomeSource source() {
        return MultiNoiseBiomeSource.createFromPreset(
            this.registries.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
    }

    /**
     * The game keeps the biome it found last where two are equally near, so there the result depends on what was asked
     * before. Here it is the first of them in {@link #BIOMES}: the surface before the caves.
     */
    NoiseBiomeResolver biomes() {
        return biomes(this.source(), this.state.createClimateSampler(SamplerContext.EMPTY_UNCACHED));
    }

    static NoiseBiomeResolver biomes(MultiNoiseBiomeSource source, Climate.Sampler climate) {
        return (x, y, z) -> {
            Climate.TargetPoint at = climate.sample(x, y, z);
            Holder<Biome> biome = source.getNoiseBiome(at);
            if (index(biome) < FIRST_CAVE) return biome;
            List<Climate.TargetPoint> neighbours = List.of(
                new Climate.TargetPoint(at.temperature(), at.humidity(), at.continentalness(), at.erosion(), 0L, at.weirdness()),
                new Climate.TargetPoint(at.temperature(), at.humidity(), at.continentalness(), at.erosion(), 10000L, at.weirdness()),
                new Climate.TargetPoint(at.temperature(), 0L, 9000L, at.erosion(), 5000L, at.weirdness()));
            for (Climate.TargetPoint neighbour : neighbours) {
                source.getNoiseBiome(neighbour);
                Holder<Biome> other = source.getNoiseBiome(at);
                if (index(other) < index(biome)) return other;
            }
            return biome;
        };
    }

    NoiseBasedChunkGenerator generator() {
        return new NoiseBasedChunkGenerator(this.source(),
            this.registries.lookupOrThrow(Registries.NOISE_SETTINGS)
                .getOrThrow(NoiseGeneratorSettings.OVERWORLD));
    }

    static int index(Holder<Biome> biome) {
        int index = BIOMES.indexOf(
            biome.unwrapKey()
                .orElseThrow()
                .identifier()
                .getPath());
        if (index < 0) throw new IllegalStateException("Not a biome of the overworld: " + biome);
        return index;
    }

    static int block(BlockState state) {
        return TerrainBlocks.index(state);
    }

    /** The constants of {@code OverworldChunk}. Loaded after the bootstrap. */
    private static final class TerrainBlocks {

        static final List<String> ALL = List.of("air", "water", "lava", "stone", "deepslate", "bedrock", "granite", "tuff",
            "copper_ore", "raw_copper_block", "deepslate_iron_ore", "raw_iron_block", "grass_block", "dirt",
            "coarse_dirt", "podzol", "mycelium", "mud", "sand", "red_sand", "sandstone", "red_sandstone", "gravel",
            "snow_block", "powder_snow", "ice", "packed_ice", "calcite", "cinnabar", "sulfur", "terracotta",
            "white_terracotta", "orange_terracotta", "yellow_terracotta", "brown_terracotta", "red_terracotta",
            "light_gray_terracotta");
        private static final Map<Block, Integer> INDICES = new IdentityHashMap<>();

        static int index(BlockState state) {
            return INDICES.computeIfAbsent(state.getBlock(), block -> {
                int i = ALL.indexOf(
                    BuiltInRegistries.BLOCK.getKey(block)
                        .getPath());
                if (i < 0) throw new IllegalStateException("Not a block of the overworld terrain: " + state);
                return i;
            });
        }
    }

    private DensitySampler sampler(String name) {
        ResourceKey<DensityFunction> key = ResourceKey.create(
            Registries.DENSITY_FUNCTION,
            Identifier.withDefaultNamespace(name));
        return this.state.getSampler(this.registries.lookupOrThrow(Registries.DENSITY_FUNCTION)
            .getOrThrow(key)
            .value());
    }
}
