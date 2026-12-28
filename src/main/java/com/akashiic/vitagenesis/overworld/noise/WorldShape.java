package com.akashiic.vitagenesis.overworld.noise;

import net.minecraft.world.WorldType;

/** The noise settings of 26.4 with the ground of the overworld, by the type of the world. */
public enum WorldShape {

    NORMAL,
    /** The climate and the continents are four times as wide. */
    LARGE_BIOMES,
    /**
     * Higher mountains with less even ground. Those of 26.4 fade out towards 320, where chunks of 1.7.10 have no room;
     * here they do so towards 256, as in the other worlds.
     */
    AMPLIFIED;

    /** @return null if the type has a ground of its own */
    public static WorldShape of(WorldType type) {
        if (type == WorldType.DEFAULT) return NORMAL;
        if (type == WorldType.LARGE_BIOMES) return LARGE_BIOMES;
        return type == WorldType.AMPLIFIED ? AMPLIFIED : null;
    }
}
