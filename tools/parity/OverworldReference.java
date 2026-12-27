import java.io.IOException;
import java.util.List;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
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

    private final Reference reference;
    private final HolderLookup.Provider registries;
    private final long seed;
    private final NoiseGeneratorSettings settings;
    private final RandomState state;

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

    private DensitySampler sampler(String name) {
        ResourceKey<DensityFunction> key = ResourceKey.create(
            Registries.DENSITY_FUNCTION,
            Identifier.withDefaultNamespace(name));
        return this.state.getSampler(this.registries.lookupOrThrow(Registries.DENSITY_FUNCTION)
            .getOrThrow(key)
            .value());
    }
}
