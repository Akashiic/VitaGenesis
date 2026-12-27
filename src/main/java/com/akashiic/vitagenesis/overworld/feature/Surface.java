package com.akashiic.vitagenesis.overworld.feature;

/** {@code Heightmap.Types}: what counts as the ground of a column. */
enum Surface {

    WORLD_SURFACE(false),
    OCEAN_FLOOR(false),
    MOTION_BLOCKING(false),
    MOTION_BLOCKING_NO_LEAVES(false),
    /** As the terrain was before any feature. */
    WORLD_SURFACE_WG(true),
    OCEAN_FLOOR_WG(true);

    /** The ones that follow every block that is placed. */
    static final Surface[] LIVE = { WORLD_SURFACE, OCEAN_FLOOR, MOTION_BLOCKING, MOTION_BLOCKING_NO_LEAVES };

    final boolean isOfTerrain;

    Surface(boolean isOfTerrain) {
        this.isOfTerrain = isOfTerrain;
    }

    boolean counts(State state) {
        return switch (this) {
            case WORLD_SURFACE, WORLD_SURFACE_WG -> !state.isAir();
            case OCEAN_FLOOR, OCEAN_FLOOR_WG -> state.has(Traits.IN_HEIGHTMAP);
            case MOTION_BLOCKING -> state.has(Traits.IN_HEIGHTMAP | Traits.WATER | Traits.LIQUID);
            case MOTION_BLOCKING_NO_LEAVES -> state.has(Traits.IN_HEIGHTMAP | Traits.WATER | Traits.LIQUID)
                && !state.has(Traits.LEAVES);
        };
    }
}
