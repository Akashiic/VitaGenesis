package com.akashiic.vitagenesis.overworld.biome;

import java.util.Locale;

/** The biomes of the overworld of 26.4. */
public enum OverworldBiome {

    MUSHROOM_FIELDS(0.9F),
    DEEP_FROZEN_OCEAN(0.5F),
    DEEP_COLD_OCEAN(0.5F),
    DEEP_OCEAN(0.5F),
    DEEP_LUKEWARM_OCEAN(0.5F),
    FROZEN_OCEAN(0.0F),
    COLD_OCEAN(0.5F),
    OCEAN(0.5F),
    LUKEWARM_OCEAN(0.5F),
    WARM_OCEAN(0.5F),
    STONY_SHORE(0.2F),
    BEACH(0.8F),
    SNOWY_BEACH(0.05F),
    RIVER(0.5F),
    FROZEN_RIVER(0.0F),
    SWAMP(0.8F),
    MANGROVE_SWAMP(0.8F),
    PLAINS(0.8F),
    SUNFLOWER_PLAINS(0.8F),
    SNOWY_PLAINS(0.0F),
    ICE_SPIKES(0.0F),
    DESERT(2.0F),
    FOREST(0.7F),
    FLOWER_FOREST(0.7F),
    BIRCH_FOREST(0.6F),
    OLD_GROWTH_BIRCH_FOREST(0.6F),
    DARK_FOREST(0.7F),
    PALE_GARDEN(0.7F),
    DAPPLED_FOREST(0.6F),
    TAIGA(0.25F),
    SNOWY_TAIGA(-0.5F),
    OLD_GROWTH_PINE_TAIGA(0.3F),
    OLD_GROWTH_SPRUCE_TAIGA(0.25F),
    SAVANNA(2.0F),
    SAVANNA_PLATEAU(2.0F),
    WINDSWEPT_SAVANNA(2.0F),
    JUNGLE(0.95F),
    SPARSE_JUNGLE(0.95F),
    BAMBOO_JUNGLE(0.95F),
    BADLANDS(2.0F),
    ERODED_BADLANDS(2.0F),
    WOODED_BADLANDS(2.0F),
    MEADOW(0.5F),
    CHERRY_GROVE(0.5F),
    GROVE(-0.2F),
    SNOWY_SLOPES(-0.3F),
    FROZEN_PEAKS(-0.7F),
    JAGGED_PEAKS(-0.7F),
    STONY_PEAKS(1.0F),
    WINDSWEPT_HILLS(0.2F),
    WINDSWEPT_GRAVELLY_HILLS(0.2F),
    WINDSWEPT_FOREST(0.2F),
    DRIPSTONE_CAVES(0.8F),
    LUSH_CAVES(0.5F),
    SULFUR_CAVES(0.8F),
    ICE_CAVES(0.0F),
    DEEP_DARK(0.8F);

    private static final OverworldBiome[] ALL = values();

    /** The name in the game, without the namespace. */
    public final String id = this.name()
        .toLowerCase(Locale.ROOT);

    /** At the height of the sea. No rain or snow falls in those of 2. */
    public final float temperature;

    OverworldBiome(float temperature) {
        this.temperature = temperature;
    }

    /** The biome with that {@link #ordinal()}. */
    public static OverworldBiome of(int ordinal) {
        return ALL[ordinal];
    }

    /** Whether it is only found under the ground. */
    public boolean isCave() {
        return this.ordinal() >= DRIPSTONE_CAVES.ordinal();
    }
}
