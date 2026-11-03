package com.akashiic.vitagenesis.selftest;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import net.minecraft.init.Blocks;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.api.IDeepContext;
import com.akashiic.vitagenesis.api.Step;
import com.akashiic.vitagenesis.api.VitaGenesisAPI;
import com.akashiic.vitagenesis.layer.DeepLayer;

/**
 * Self test only: features registered through the public API. One in UNDERGROUND_ORES puts a block of obsidian in
 * the fill, one in UNDERGROUND_DECORATION always throws, one in VEGETAL_DECORATION only records that it ran; each
 * records the order it ran in per chunk.
 */
final class TestFeatures {

    static final String ORES = "vitagenesis:test_ores";
    static final String FAILING = "vitagenesis:test_failing";
    static final String VEGETAL = "vitagenesis:test_vegetal";

    /** (dimension, chunk) -> sequence number of the call, per feature. */
    static final Map<String, Long> ORES_SEQ = new HashMap<>();
    static final Map<String, Long> VEGETAL_SEQ = new HashMap<>();
    private static long sequence;

    private TestFeatures() {}

    static String key(int dim, int cx, int cz) {
        return dim + "/" + cx + "," + cz;
    }

    private static String key(IDeepRegion region) {
        return key(region.world().provider.dimensionId, region.centerChunkX(), region.centerChunkZ());
    }

    static void register() {
        VitaGenesisAPI.registerFeature(
            ORES,
            "1",
            Step.UNDERGROUND_ORES,
            (IDeepRegion region, Random random, IDeepContext context) -> {
                ORES_SEQ.put(key(region), ++sequence);
                int x = (region.centerChunkX() << 4) + random.nextInt(16);
                int z = (region.centerChunkZ() << 4) + random.nextInt(16);
                int y = region.minY() + 20;
                if (region.getBlock(x, y, z) == DeepLayer.fill) region.setBlock(x, y, z, Blocks.obsidian, 0);
            });
        VitaGenesisAPI.registerFeature(
            FAILING,
            "1",
            Step.UNDERGROUND_DECORATION,
            (region, random, context) -> {
                throw new IllegalStateException("self test: a feature of another mod fails");
            });
        VitaGenesisAPI.registerFeature(
            VEGETAL,
            "1",
            Step.VEGETAL_DECORATION,
            (region, random, context) -> { VEGETAL_SEQ.put(key(region), ++sequence); });
    }
}
