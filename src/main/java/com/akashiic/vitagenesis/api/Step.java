package com.akashiic.vitagenesis.api;

/**
 * The 1.18 {@code GenerationStep.Decoration} steps the deep layer is decorated in, in order. A registered feature runs
 * in its step after the features VitaGenesis places in that step.
 *
 * @since API 1
 */
public enum Step {
    /** Sulfur pools, amethyst geodes, large dripstone, large icicles. */
    LOCAL_MODIFICATIONS,
    /** Dungeons. */
    UNDERGROUND_STRUCTURES,
    /** The ores of the layer, underwater magma, ore_clay. */
    UNDERGROUND_ORES,
    /** Glow lichen, dripstone, sulfur spikes, the snow, crystals, icicles and crevasses of the ice caves. */
    UNDERGROUND_DECORATION,
    /** Water and lava springs. */
    FLUID_SPRINGS,
    /** Lush caves. */
    VEGETAL_DECORATION
}
