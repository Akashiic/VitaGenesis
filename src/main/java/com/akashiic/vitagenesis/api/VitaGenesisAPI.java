package com.akashiic.vitagenesis.api;

import com.akashiic.vitagenesis.feature.ExternalFeatures;

/**
 * Public API of VitaGenesis for other mods. Only this package is stable; compile against the {@code -api.jar}.
 *
 * @since API 1
 */
public final class VitaGenesisAPI {

    private VitaGenesisAPI() {}

    /**
     * Version of this API, raised when something is added or removed. 1: features ({@link #registerFeature}). 2: the
     * cave biomes {@link IDeepContext#CAVE_ICE} and {@link IDeepContext#CAVE_SULFUR}. 3:
     * {@link IDeepContext#CAVE_DEEP_DARK}. 4: {@link IDeepContext#caveBiome(int, int, int)}.
     * Read at runtime.
     */
    public static int apiVersion() {
        return 4;
    }

    /**
     * Registers a feature in the decoration of the deep layer, in a step, until the first server starts (register in
     * preInit, init or postInit). Features of a step run after VitaGenesis' own features of that step, among
     * themselves by id. The ids and versions are part of the version of VitaGenesis' generator, so Below Core warns
     * when they change in a world.
     *
     * @param id      unique, {@code modid:name}
     * @param version what the feature produces (change it when the same seed would place something else)
     * @throws IllegalArgumentException for a duplicate or malformed id, or a null argument
     * @throws IllegalStateException    after the first server started
     */
    public static void registerFeature(String id, String version, Step step, IDeepFeature feature) {
        ExternalFeatures.register(id, version, step, feature);
    }
}
