package com.akashiic.vitagenesis.overworld.noise;

import com.akashiic.vitagenesis.noise.BlendedNoise;
import com.akashiic.vitagenesis.noise.FloatNoise;
import com.akashiic.vitagenesis.noise.FloatPerlin;
import com.akashiic.vitagenesis.noise.XoroshiroRandom;

/**
 * Every noise of the overworld of 26.4 for one world seed ({@code RandomState}), with the numbers of
 * {@code worldgen/noise/*.json}. The values are those of the game bit by bit ({@code tools/parity}). Creating it takes
 * some milliseconds: keep one per world. Immutable, so any thread can use it.
 */
public final class OverworldNoises {

    /** The positional random everything else is derived from; the surface draws from it at (x, 0, z). */
    public final XoroshiroRandom.Positional random;

    // Climate, one value per column
    private final FloatNoise offset;
    private final FloatNoise temperature;
    private final FloatNoise vegetation;
    private final FloatNoise continents;
    private final FloatNoise erosion;
    private final FloatNoise ridges;

    // The shape of the terrain
    public final BlendedNoise base;
    public final FloatNoise jagged;

    // Caves
    public final FloatNoise caveEntrance;
    public final FloatNoise caveLayer;
    public final FloatNoise caveCheese;
    public final FloatNoise spaghetti3dFirst;
    public final FloatNoise spaghetti3dSecond;
    public final FloatNoise spaghetti3dRarity;
    public final FloatNoise spaghetti3dThickness;
    public final FloatNoise spaghettiRoughness;
    public final FloatNoise spaghettiRoughnessModulator;
    public final FloatNoise spaghetti2d;
    public final FloatNoise spaghetti2dModulator;
    public final FloatNoise spaghetti2dElevation;
    public final FloatNoise spaghetti2dThickness;
    public final FloatNoise pillar;
    public final FloatNoise pillarRareness;
    public final FloatNoise pillarThickness;
    public final FloatNoise noodle;
    public final FloatNoise noodleThickness;
    public final FloatNoise noodleRidgeA;
    public final FloatNoise noodleRidgeB;

    // Underground water and lava
    public final FloatNoise aquiferBarrier;
    public final FloatNoise aquiferFloodedness;
    public final FloatNoise aquiferSpread;
    public final FloatNoise aquiferLava;

    // Ore veins
    public final FloatNoise oreVeininess;
    public final FloatNoise oreVeinA;
    public final FloatNoise oreVeinB;
    public final FloatNoise oreGap;

    // The blocks of the surface
    public final FloatNoise surface;
    public final FloatNoise surfaceSecondary;
    public final FloatNoise surfaceSwamp;
    public final FloatNoise smallPatch;
    public final FloatNoise clayBandsOffset;
    public final FloatNoise packedIce;
    public final FloatNoise ice;
    public final FloatNoise powderSnow;
    public final FloatNoise calcite;
    public final FloatNoise gravel;
    public final FloatNoise sulfurCaveGradient;
    public final FloatNoise iceCaveGradient;
    public final FloatNoise badlandsSurface;
    public final FloatNoise badlandsPillar;
    public final FloatNoise badlandsPillarRoof;
    public final FloatNoise icebergSurface;
    public final FloatNoise icebergPillar;
    public final FloatNoise icebergPillarRoof;

    public final WorldShape shape;

    public OverworldNoises(long seed) {
        this(seed, WorldShape.NORMAL);
    }

    public OverworldNoises(long seed, WorldShape shape) {
        this.shape = shape;
        boolean large = shape == WorldShape.LARGE_BIOMES;
        this.random = new XoroshiroRandom(seed).forkPositional();
        this.offset = this.noise("offset", -3, 0.9381732587751005D, 1, 1, 1, 0);
        this.temperature = this.climate("temperature", large, -10, 1.2453007926713473D, 1.5D, 0, 1, 0, 0, 0);
        this.vegetation = this.climate("vegetation", large, -8, 0.9494731054427978D, 1, 1, 0, 0, 0, 0);
        this.continents = this.climate("continentalness", large, -9, 0.8880832896205223D, 1, 1, 2, 2, 2, 1, 1, 1, 1);
        this.erosion = this.climate("erosion", large, -9, 1.063180125160734D, 1, 1, 0, 1, 1);
        this.ridges = this.noise("ridge", -7, 0.9147152149950137D, 1, 2, 1, 0, 0, 0);

        XoroshiroRandom terrain = this.random.fromHashOf("minecraft:terrain");
        this.base = new BlendedNoise(() -> new FloatPerlin(terrain), 0.25D, 0.125D, 80.0D, 160.0D, 8.0D);
        this.jagged = this.noise("jagged", -16, 1.0383104856073737D, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1);

        this.caveEntrance = this.noise("cave_entrance", -7, 0.8500634887071167D, 0.4D, 0.5D, 1);
        this.caveLayer = this.single("cave_layer", -8);
        this.caveCheese = this.noise("cave_cheese", -8, 0.8361300524356068D, 0.5D, 1, 2, 1, 2, 1, 0, 2, 0);
        this.spaghetti3dFirst = this.single("spaghetti_3d_1", -7);
        this.spaghetti3dSecond = this.single("spaghetti_3d_2", -7);
        this.spaghetti3dRarity = this.single("spaghetti_3d_rarity", -11);
        this.spaghetti3dThickness = this.single("spaghetti_3d_thickness", -8);
        this.spaghettiRoughness = this.single("spaghetti_roughness", -5);
        this.spaghettiRoughnessModulator = this.single("spaghetti_roughness_modulator", -8);
        this.spaghetti2d = this.single("spaghetti_2d", -7);
        this.spaghetti2dModulator = this.single("spaghetti_2d_modulator", -11);
        this.spaghetti2dElevation = this.single("spaghetti_2d_elevation", -8);
        this.spaghetti2dThickness = this.single("spaghetti_2d_thickness", -11);
        this.pillar = this.noise("pillar", -7, 0.9494731054427981D, 1, 1);
        this.pillarRareness = this.single("pillar_rareness", -8);
        this.pillarThickness = this.single("pillar_thickness", -8);
        this.noodle = this.single("noodle", -8);
        this.noodleThickness = this.single("noodle_thickness", -8);
        this.noodleRidgeA = this.single("noodle_ridge_a", -7);
        this.noodleRidgeB = this.single("noodle_ridge_b", -7);

        this.aquiferBarrier = this.single("aquifer_barrier", -3);
        this.aquiferFloodedness = this.single("aquifer_fluid_level_floodedness", -7);
        this.aquiferSpread = this.single("aquifer_fluid_level_spread", -5);
        this.aquiferLava = this.single("aquifer_lava", -1);

        this.oreVeininess = this.single("ore_veininess", -8);
        this.oreVeinA = this.single("ore_vein_a", -7);
        this.oreVeinB = this.single("ore_vein_b", -7);
        this.oreGap = this.single("ore_gap", -5);

        this.surface = this.three("surface");
        this.surfaceSecondary = this.noise("surface_secondary", -6, 1.0582769165096106D, 1, 1, 0, 1);
        this.surfaceSwamp = this.single("surface_swamp", -2);
        this.smallPatch = this.noise("small_patch", -3, 0.955388882960065D, 3);
        this.clayBandsOffset = this.single("clay_bands_offset", -8);
        this.packedIce = this.four("packed_ice", -7);
        this.ice = this.four("ice", -4);
        this.powderSnow = this.four("powder_snow", -6);
        this.calcite = this.four("calcite", -9);
        this.gravel = this.four("gravel", -8);
        this.sulfurCaveGradient = this.noise("sulfur_cave_gradient", -5, 1.1817507833955654D, 1, 0, 1);
        this.iceCaveGradient = this.noise("ice_cave_gradient", -4, 1.1817507833955654D, 1, 0, 1);
        this.badlandsSurface = this.three("badlands_surface");
        this.badlandsPillar = this.four("badlands_pillar", -2);
        this.badlandsPillarRoof = this.single("badlands_pillar_roof", -8);
        this.icebergSurface = this.three("iceberg_surface");
        this.icebergPillar = this.four("iceberg_pillar", -6);
        this.icebergPillarRoof = this.single("iceberg_pillar_roof", -3);
    }

    private FloatNoise noise(String name, int baseOctave, double baseAmplitude, double... modifiers) {
        return new FloatNoise(this.random.fromHashOf("minecraft:" + name), baseOctave, baseAmplitude, modifiers);
    }

    /** The large one is another noise, two octaves lower. */
    private FloatNoise climate(String name, boolean large, int baseOctave, double baseAmplitude, double... modifiers) {
        return large ? this.noise(name + "_large", baseOctave - 2, baseAmplitude, modifiers)
            : this.noise(name, baseOctave, baseAmplitude, modifiers);
    }

    private FloatNoise single(String name, int octave) {
        return this.noise(name, octave, 0.955388882960065D, 1);
    }

    private FloatNoise three(String name) {
        return this.noise(name, -6, 0.9381732587751008D, 1, 1, 1);
    }

    private FloatNoise four(String name, int baseOctave) {
        return this.noise(name, baseOctave, 0.939546696581729D, 1, 1, 1, 1);
    }

    /** {@code shift_x}, which moves the climate so that it does not follow a grid. */
    public float shiftX(int x, int z) {
        return this.offset.get(x * 0.25D, z * 0.25D) * 4.0F;
    }

    public float shiftZ(int x, int z) {
        return this.offset.get(z * 0.25D, x * 0.25D, 0.0D) * 4.0F;
    }

    // The climate at a block, with the shifts of the same block; the biomes sample it at multiples of 4

    public float temperature(int x, int z, float shiftX, float shiftZ) {
        return this.temperature.get(x * 0.25D + shiftX, z * 0.25D + shiftZ);
    }

    public float vegetation(int x, int z, float shiftX, float shiftZ) {
        return this.vegetation.get(x * 0.25D + shiftX, z * 0.25D + shiftZ);
    }

    public float continents(int x, int z, float shiftX, float shiftZ) {
        return this.continents.get(x * 0.25D + shiftX, z * 0.25D + shiftZ);
    }

    public float erosion(int x, int z, float shiftX, float shiftZ) {
        return this.erosion.get(x * 0.25D + shiftX, z * 0.25D + shiftZ);
    }

    public float ridges(int x, int z, float shiftX, float shiftZ) {
        return this.ridges.get(x * 0.25D + shiftX, z * 0.25D + shiftZ);
    }
}
