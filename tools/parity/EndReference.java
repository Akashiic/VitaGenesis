import java.io.IOException;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.biome.TheEndBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/** The islands, the biomes and the terrain of the End, for Reference. */
final class EndReference {

    /**
     * Block corners: around the origin, the edges of the main island, where the outer ones begin, and far away on both
     * sides.
     */
    private static final int[][] CORNERS = { { -96, -96 }, { 1024, 0 }, { -1424, -640 }, { 640, -1680 },
        { -5008, 7008 }, { 99984, -250000 }, { -3749984, 3749936 }, { 29999744, -29999984 } };
    /** Chunks of each side of the square at each corner. */
    private static final int SIZE = 8;
    private static final LevelHeightAccessor HEIGHT = LevelHeightAccessor.create(0, 256);
    private static final List<ResourceKey<Biome>> BIOMES = List
        .of(Biomes.THE_END, Biomes.END_HIGHLANDS, Biomes.END_MIDLANDS, Biomes.SMALL_END_ISLANDS, Biomes.END_BARRENS);

    private final Reference reference;
    private final HolderLookup.Provider registries;
    private final long seed;

    EndReference(Reference reference, HolderLookup.Provider registries, long seed) {
        this.reference = reference;
        this.registries = registries;
        this.seed = seed;
    }

    void run() throws IOException {
        Holder<NoiseGeneratorSettings> settings = this.registries.lookupOrThrow(Registries.NOISE_SETTINGS)
            .getOrThrow(NoiseGeneratorSettings.END);
        RandomState state = RandomState
            .createForTesting(this.registries.lookupOrThrow(Registries.NOISE), this.seed, settings.value());
        TheEndBiomeSource source = TheEndBiomeSource.create(this.registries.lookupOrThrow(Registries.BIOME));
        NoiseBasedChunkGenerator generator = new NoiseBasedChunkGenerator(source, settings);
        NoiseBiomeResolver biomes = source.createUncachedResolver(state);
        BiomeManager zoomed = new BiomeManager(biomes, BiomeManager.obfuscateSeed(this.seed));

        for (int[] corner : CORNERS) {
            int x = corner[0];
            int z = corner[1];
            this.reference.density(
                "end.txt",
                "islands",
                this.seed,
                new DensityVolume(64, 1, 64, x, 0, z, 8, 1, 8),
                state.getSampler(settings.value()
                    .noiseRouter()
                    .erosion()));
            this.each("biome", new DensityVolume(256, 1, 256, x >> 2, 0, z >> 2, 1, 1, 1),
                (bx, by, bz) -> index(biomes.getNoiseBiome(bx, by, bz)));
            this.each("zoomed_biome", new DensityVolume(160, 16, 160, x, 0, z, 1, 8, 1),
                (bx, by, bz) -> index(zoomed.getBiome(bx, by, bz)));
            this.each("base_height", new DensityVolume(48, 1, 48, x + 5, 0, z + 3, 3, 1, 3),
                (bx, by, bz) -> generator.getFirstFreeHeight(bx, bz, Heightmap.Types.WORLD_SURFACE_WG, HEIGHT, state));

            // above that there is no block, which those of the whole chunk show
            DensityVolume terrain = new DensityVolume(16, 84, 16, x, 0, z, 1, 1, 1);
            DensityVolume whole = new DensityVolume(16, 128, 16, x, 0, z, 1, 1, 1);
            DensityBuffer density = DensityBuffer.createUnpooled(whole.size());
            state.getSampler(settings.value()
                .noiseRouter()
                .finalDensity())
                .sampleVolume(SamplerContext.EMPTY_UNCACHED, density, whole);
            this.each("final_density", terrain,
                (bx, by, bz) -> Float.floatToRawIntBits(density.get(whole.indexUnchecked(bx - x, by, bz - z))));

            for (int i = 0; i < SIZE * SIZE; i++) {
                // every second chunk
                ChunkPos pos = new ChunkPos((x >> 4) + i % SIZE * 2, (z >> 4) + i / SIZE * 2);
                ChunkAccess built = Reference
                    .build(this.registries, state, generator, zoomed, pos, HEIGHT, output -> output);
                this.each("block", new DensityVolume(16, 128, 16, pos.getMinBlockX(), 0, pos.getMinBlockZ(), 1, 1, 1),
                    (bx, by, bz) -> index(built.getBlockState(new BlockPos(bx, by, bz))));
            }
        }
    }

    private void each(String kind, DensityVolume volume, Reference.IntAt function) throws IOException {
        this.reference.each("end.txt", kind, this.seed, volume, function);
    }

    private static int index(Holder<Biome> biome) {
        for (int i = 0; i < BIOMES.size(); i++) if (biome.is(BIOMES.get(i))) return i;
        throw new IllegalStateException("Not a biome of the End: " + biome);
    }

    private static int index(BlockState block) {
        if (block.isAir()) return 0;
        if (block.is(Blocks.END_STONE)) return 1;
        throw new IllegalStateException("Not a block of the terrain of the End: " + block);
    }
}
