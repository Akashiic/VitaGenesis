import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSpawnFinder;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/** Where the climate of 26.4.1 puts the spawn of a new world, before the search for ground around it: seed, x and z. */
public final class SpawnReference {

    private static final long[] SEEDS = { 0L, 1L, 7L, 42L, 26L, 1234567890L, -4172144997902289642L, 3556498L, -1L, 987654321987654321L };

    public static void main(String[] args) throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
        NoiseGeneratorSettings settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS)
            .getOrThrow(NoiseGeneratorSettings.OVERWORLD)
            .value();
        StringBuilder out = new StringBuilder();
        for (long seed : SEEDS) {
            RandomState state = RandomState.createForTesting(registries.lookupOrThrow(Registries.NOISE), seed, settings);
            BlockPos found = NoiseSpawnFinder.findSpawnPosition(
                settings.spawnTarget(),
                state.samplersWithContext(
                    SamplerContext.builder()
                        .enableCaches()
                        .build()));
            out.append(seed)
                .append(' ')
                .append(found.getX())
                .append(' ')
                .append(found.getZ())
                .append('\n');
        }
        Files.createDirectories(Path.of(args[0]));
        Files.writeString(Path.of(args[0], "spawn.txt"), out);
    }
}
