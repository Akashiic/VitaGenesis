package com.akashiic.vitagenesis.overworld.biome;

import java.util.Locale;

/** The biomes of the overworld of 26.4. */
public enum OverworldBiome {

    MUSHROOM_FIELDS,
    DEEP_FROZEN_OCEAN,
    DEEP_COLD_OCEAN,
    DEEP_OCEAN,
    DEEP_LUKEWARM_OCEAN,
    FROZEN_OCEAN,
    COLD_OCEAN,
    OCEAN,
    LUKEWARM_OCEAN,
    WARM_OCEAN,
    STONY_SHORE,
    BEACH,
    SNOWY_BEACH,
    RIVER,
    FROZEN_RIVER,
    SWAMP,
    MANGROVE_SWAMP,
    PLAINS,
    SUNFLOWER_PLAINS,
    SNOWY_PLAINS,
    ICE_SPIKES,
    DESERT,
    FOREST,
    FLOWER_FOREST,
    BIRCH_FOREST,
    OLD_GROWTH_BIRCH_FOREST,
    DARK_FOREST,
    PALE_GARDEN,
    DAPPLED_FOREST,
    TAIGA,
    SNOWY_TAIGA,
    OLD_GROWTH_PINE_TAIGA,
    OLD_GROWTH_SPRUCE_TAIGA,
    SAVANNA,
    SAVANNA_PLATEAU,
    WINDSWEPT_SAVANNA,
    JUNGLE,
    SPARSE_JUNGLE,
    BAMBOO_JUNGLE,
    BADLANDS,
    ERODED_BADLANDS,
    WOODED_BADLANDS,
    MEADOW,
    CHERRY_GROVE,
    GROVE,
    SNOWY_SLOPES,
    FROZEN_PEAKS,
    JAGGED_PEAKS,
    STONY_PEAKS,
    WINDSWEPT_HILLS,
    WINDSWEPT_GRAVELLY_HILLS,
    WINDSWEPT_FOREST,
    DRIPSTONE_CAVES,
    LUSH_CAVES,
    SULFUR_CAVES,
    ICE_CAVES,
    DEEP_DARK;

    private static final OverworldBiome[] ALL = values();

    /** The name in the game, without the namespace. */
    public final String id = this.name()
        .toLowerCase(Locale.ROOT);

    /** The biome with that {@link #ordinal()}. */
    public static OverworldBiome of(int ordinal) {
        return ALL[ordinal];
    }

    /** Whether it is only found under the ground. */
    public boolean isCave() {
        return this.ordinal() >= DRIPSTONE_CAVES.ordinal();
    }
}
