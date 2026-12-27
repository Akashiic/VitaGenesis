package com.akashiic.vitagenesis;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.api.IDeepGenerator;
import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.feature.CaveFeatures;
import com.akashiic.vitagenesis.feature.ExternalFeatures;
import com.akashiic.vitagenesis.feature.FluidActivation;
import com.akashiic.vitagenesis.layer.DeepLayer;
import com.akashiic.vitagenesis.layer.LayerConfig;
import com.akashiic.vitagenesis.layer.Ores;
import com.akashiic.vitagenesis.noise.XoroshiroRandom;
import com.akashiic.vitagenesis.overworld.OverworldGeneration;
import com.akashiic.vitagenesis.overworld.terrain.OverworldTerrainGenerator;
import com.akashiic.vitagenesis.structure.DeepStructures;
import com.akashiic.vitagenesis.structure.Structures;
import com.akashiic.vitagenesis.surface.NewChunks;
import com.akashiic.vitagenesis.surface.OceanLife;
import com.akashiic.vitagenesis.terrain.CaveNoise;
import com.akashiic.vitagenesis.terrain.DeepCaves;
import com.akashiic.vitagenesis.terrain.SectionTerrain;

/**
 * The deep generator registered with Below Core: caves in the terrain stage, cave features in the decoration stage,
 * fluids started once Below Core has lit the chunk.
 */
final class VitaGenerator implements IDeepGenerator {

    /** Bumped whenever the same settings would generate different terrain. */
    static final int GENERATOR = 1;
    /** Per-chunk data key: VitaGenesis decorated the chunk (Below Core calls generators that are switched off too). */
    private static final String DECORATED = "D";

    /** Noises per world seed (a server can run dimensions with different seeds). Main thread only. */
    private final Map<Long, CaveNoise> noises = new HashMap<>();
    private final Map<Long, CaveFeatures> features = new HashMap<>();
    private final Map<Long, XoroshiroRandom.Positional> bedrock = new HashMap<>();

    CaveFeatures features(long seed) {
        return this.features.computeIfAbsent(seed, CaveFeatures::new);
    }

    /** What the structures below 0 do to the ground of a chunk, or null. */
    OverworldTerrainGenerator.Shaper shaper(WorldServer world, int chunkX, int chunkZ) {
        DeepStructures structures = Structures.deep(world, this.features(world.getSeed()));
        if (structures == null) return null;
        int ceiling = CaveConfig.settings()
            .ceiling();
        DeepCaves.Shaper shaper = structures.shaper(chunkX, chunkZ, ceiling);
        if (!shaper.shapes()) return null;
        return new OverworldTerrainGenerator.Shaper() {

            @Override
            public int top() {
                return ceiling;
            }

            @Override
            public double density(int x, int y, int z) {
                return shaper.density(x, y, z);
            }
        };
    }

    /** Drops the per-seed caches (server stopped: the next world may have another seed, Mystcraft ages add more). */
    void clearCaches() {
        this.noises.clear();
        this.features.clear();
        this.bedrock.clear();
    }

    /**
     * The terrain settings: chunks are a function of (seed, position, settings), and Below Core warns when the version
     * of a dimension's generators changes between sessions (borders between old and new chunks would not match).
     */
    @Override
    public String version() {
        DeepCaves.Settings s = CaveConfig.settings();
        return GENERATOR + (CaveConfig.enabled ? "" : " off")
            + " noiseCaves="
            + s.noiseCaves
            + " aquifers="
            + s.aquifers
            + " carvers="
            + s.carvers
            + " oreVeins="
            + s.oreVeins
            + " seal="
            + s.seal
            + " fade="
            + s.fade
            + Ores.describe()
            + CaveFeatures.describe()
            + Structures.describe()
            + ExternalFeatures.describe()
            + (OverworldConfig.enabled ? OverworldConfig.oldOres ? " overworld=oldOres" : " overworld" : "");
    }

    /** Only {@link LayerConfig#dimensions}: other dimensions may have an underground of their own. */
    @Override
    public boolean appliesTo(WorldServer world) {
        int dim = world.provider.dimensionId;
        if (LayerConfig.dimensions != null) {
            for (int d : LayerConfig.dimensions) {
                if (d == dim) return true;
            }
        }
        VitaGenesis.LOG.info(
            "Not generating the deep layer of dimension {} (layer.dimensions = {})",
            dim,
            java.util.Arrays.toString(LayerConfig.dimensions));
        return false;
    }

    @Override
    public void generateTerrain(Chunk chunk, int minY, long seed, boolean retrogen) {
        long t = System.nanoTime();
        if (!retrogen) NewChunks.mark(chunk);
        if (!retrogen
            && OverworldGeneration.fillDeep(chunk, BellowAPI.getGeneratorData(chunk, VitaGenesis.GENERATOR_ID))) {
            GenStats.add(GenStats.TERRAIN, System.nanoTime() - t);
            return;
        }
        // the layer itself, always: VitaGenesis is what the deep layer is made of
        DeepLayer.generate(chunk, minY, this.bedrock.computeIfAbsent(seed, DeepLayer::bedrockRandom));
        if (!CaveConfig.enabled || retrogen && !CaveConfig.retrogen) {
            GenStats.add(GenStats.TERRAIN, System.nanoTime() - t);
            return;
        }
        CaveNoise noise = this.noises.computeIfAbsent(seed, CaveNoise::new);
        DeepCaves.Settings settings = CaveConfig.settings();
        SectionTerrain terrain = new SectionTerrain(chunk, minY);
        CaveFeatures features = this.features(seed);
        DeepStructures structures = Structures.deep(chunk.worldObj, features);
        DeepCaves.Shaper shaper = structures == null ? features.shaper()
            : structures.shaper(chunk.xPosition, chunk.zPosition, settings.ceiling());
        DeepCaves.generate(noise, chunk.xPosition, chunk.zPosition, minY, settings, terrain, shaper);
        features.paint(chunk, terrain, minY, settings);
        GenStats.add(GenStats.TERRAIN, System.nanoTime() - t);
    }

    @Override
    public void decorate(IDeepRegion region) {
        try {
            this.decorateLayer(region);
        } finally {
            OverworldGeneration.undergroundDone(region.chunkAt(region.centerChunkX() << 4, region.centerChunkZ() << 4));
        }
    }

    private void decorateLayer(IDeepRegion region) {
        long t = System.nanoTime();
        CaveFeatures features = this.features(region.seed());
        if (features.decorateNew(region)) {
            this.markDecorated(region);
            GenStats.add(GenStats.DECORATION, System.nanoTime() - t);
            return;
        }
        if (!CaveConfig.enabled) {
            features.decorateOres(
                region,
                CaveConfig.settings()
                    .ceiling());
            GenStats.add(GenStats.DECORATION, System.nanoTime() - t);
            return;
        }
        try {
            features.decorate(region, CaveConfig.settings());
        } finally {
            // ours to start the fluids of, even if a feature failed
            this.markDecorated(region);
        }
        GenStats.add(GenStats.DECORATION, System.nanoTime() - t);
    }

    private void markDecorated(IDeepRegion region) {
        Chunk centre = region.chunkAt(region.centerChunkX() << 4, region.centerChunkZ() << 4);
        BellowAPI.getGeneratorData(centre, VitaGenesis.GENERATOR_ID)
            .setBoolean(DECORATED, true);
        centre.setChunkModified();
    }

    @Override
    public void onLit(WorldServer world, Chunk chunk) {
        OceanLife.light(world, chunk);
        NBTTagCompound data = BellowAPI.getGeneratorData(chunk, VitaGenesis.GENERATOR_ID);
        CaveFeatures.light(world, chunk, data);
        if (FeatureConfig.flowingFluids) OverworldGeneration.startFluids(world, chunk, data);
        if (!CaveConfig.enabled || !FeatureConfig.flowingFluids) return;
        // decorated while VitaGenesis was off: what is there may be what players built
        if (!data.getBoolean(DECORATED)) return;
        long t = System.nanoTime();
        FluidActivation.run(world, chunk, BellowAPI.getMinY(world));
        GenStats.add(GenStats.FLUIDS, System.nanoTime() - t);
    }
}
