package com.akashiic.vitagenesis.nether.noise;

import com.akashiic.vitagenesis.noise.BlendedNoise;
import com.akashiic.vitagenesis.noise.FloatPerlin;
import com.akashiic.vitagenesis.noise.LegacyRandom;

/**
 * Every noise and positional random of the Nether of 26.4 for one world seed ({@code RandomState}), with the numbers of
 * {@code worldgen/noise/*.json}. The values are those of the game bit by bit ({@code tools/parity}). Creating it takes
 * some milliseconds: keep one per world. Immutable, so any thread can use it.
 */
public final class NetherNoises {

    /**
     * The density before the floor and the roof are blended in; sampled at the corners of cells of 4 x 8 x 4 blocks.
     */
    public final BlendedNoise base;

    // The noises of the material rules, at block coordinates
    /** The depth of the surface: {@code (int) (surface * 2.75 + 3 + surfaceRandom.nextDouble() * 0.25)}. */
    public final ColumnNoise surface;
    public final ColumnNoise stateSelector;
    public final ColumnNoise netherWart;
    public final ColumnNoise netherrack;
    public final ColumnNoise soulSandLayer;
    public final ColumnNoise gravelLayer;
    public final ColumnNoise patch;

    /** At (x, 0, z): one {@code nextDouble} for the depth of the surface. */
    public final LegacyRandom.Positional surfaceRandom;
    /** At each block: one {@code nextFloat} against the gradient of the bedrock. */
    public final LegacyRandom.Positional bedrockFloor;
    public final LegacyRandom.Positional bedrockRoof;

    private final ColumnNoise temperature;
    private final ColumnNoise humidity;

    public NetherNoises(long seed) {
        LegacyRandom terrain = new LegacyRandom(seed);
        this.base = new BlendedNoise(() -> new FloatPerlin(terrain), 0.25D, 0.375D, 80.0D, 60.0D, 8.0D);
        this.temperature = ColumnNoise.createClimate(new LegacyRandom(seed), -7, 0.9494731054427981D, 2);
        this.humidity = ColumnNoise.createClimate(new LegacyRandom(seed + 1L), -7, 0.9494731054427981D, 2);

        LegacyRandom.Positional world = new LegacyRandom(seed).forkPositional();
        this.surface = noise(world, "surface", -6, 0.9381732587751008D, 1, 1, 1);
        this.stateSelector = noise(world, "nether_state_selector", -4, 0.955388882960065D, 1);
        this.netherWart = noise(world, "nether_wart", -3, 1.3827102115748344D, 1, 0, 0, 0.9D);
        this.netherrack = noise(world, "netherrack", -3, 1.4659491761370222D, 1, 0, 0, 0.35D);
        double[] layer = { 1, 1, 1, 1, 0, 0, 0, 0, 0.013333333333333334D };
        this.soulSandLayer = noise(world, "soul_sand_layer", -8, 1.0569606747151457D, layer);
        this.gravelLayer = noise(world, "gravel_layer", -8, 1.0569606747151457D, layer);
        this.patch = noise(world, "patch", -5, 1.637127519350388D, 1, 0, 0, 0, 0, 0.013333333333333334D);

        this.surfaceRandom = world;
        this.bedrockFloor = world.fromHashOf("minecraft:bedrock_floor")
            .forkPositional();
        this.bedrockRoof = world.fromHashOf("minecraft:bedrock_roof")
            .forkPositional();
    }

    private static ColumnNoise noise(LegacyRandom.Positional world, String name, int baseOctave, double baseAmplitude,
        double... modifiers) {
        return ColumnNoise.create(world.fromHashOf("minecraft:" + name), baseOctave, baseAmplitude, modifiers);
    }

    /** The temperature the biomes are chosen by; the game samples it at multiples of 4 blocks. */
    public float temperature(int blockX, int blockZ) {
        return this.temperature.get(blockX * 0.25D, blockZ * 0.25D);
    }

    /** The humidity ({@code vegetation}) the biomes are chosen by, sampled as {@link #temperature}. */
    public float humidity(int blockX, int blockZ) {
        return this.humidity.get(blockX * 0.25D, blockZ * 0.25D);
    }
}
