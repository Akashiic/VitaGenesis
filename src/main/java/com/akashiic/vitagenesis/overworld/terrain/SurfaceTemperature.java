package com.akashiic.vitagenesis.overworld.terrain;

import com.akashiic.vitagenesis.noise.FlatSimplex;
import com.akashiic.vitagenesis.noise.LegacyRandom;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;

/** The temperature of the biomes of 26.4 at a height, which decides where water freezes and snow lies. */
public final class SurfaceTemperature {

    private static final FlatSimplex VARIATION = new FlatSimplex(new LegacyRandom(1234L));
    /** 17 blocks above the sea; it gets colder from there on. */
    private static final int COOLING_FROM = 80;

    private SurfaceTemperature() {}

    public static boolean isCold(OverworldBiome biome, int x, int y, int z) {
        return get(biome, x, y, z) < 0.15F;
    }

    public static boolean snows(OverworldBiome biome, int x, int y, int z) {
        return biome.temperature < 1.5F && isCold(biome, x, y, z);
    }

    private static float get(OverworldBiome biome, int x, int y, int z) {
        float temperature = biome.temperature;
        if ((biome == OverworldBiome.FROZEN_OCEAN || biome == OverworldBiome.DEEP_FROZEN_OCEAN)
            && SurfacePillars.isLessCold(x, z)) temperature = 0.2F;
        if (y <= COOLING_FROM) return temperature;
        float variation = VARIATION.get(x / 8.0F, z / 8.0F) * 8.0F;
        return temperature - (variation + y - COOLING_FROM) * 0.05F / 40.0F;
    }
}
