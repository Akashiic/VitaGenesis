package com.akashiic.vitagenesis.overworld.feature;

/** What a feature asks of a block, one bit each. */
final class Traits {

    /** A source of water, or a block that holds one. */
    static final long WATER = 1L << 0;
    static final long LAVA = 1L << 1;
    /** The fluid itself, of any level. */
    static final long LIQUID = 1L << 2;
    /** {@code canBeReplaced}. */
    static final long REPLACEABLE = 1L << 3;
    static final long SOLID = 1L << 4;
    /** {@code isSolidRender}. */
    static final long OPAQUE = 1L << 5;
    /** {@code isFaceSturdy} of the top. */
    static final long STURDY_TOP = 1L << 6;
    static final long STURDY_SIDES = 1L << 7;
    /** What a vine or moss holds on to: a side that is full, as {@code MultifaceBlock.canAttachTo} sees it. */
    static final long FULL_SIDES = 1L << 8;
    static final long FULL_BOTTOM = 1L << 9;
    static final long FULL_TOP = 1L << 10;
    static final long STURDY_CENTER = 1L << 11;
    /** The top of the collision box is full, for snow. */
    static final long COLLISION_TOP = 1L << 12;
    /** Has something on top for a sea pickle to stand on. */
    static final long ANY_TOP = 1L << 13;
    /** {@code #blocks_motion_in_heightmap}. */
    static final long IN_HEIGHTMAP = 1L << 14;
    static final long AIR = 1L << 15;
    /** From here on, the block tags of the same name. */
    static final long BENEATH_BAMBOO_PODZOL_REPLACEABLE = 1L << 16;
    static final long BENEATH_TREE_PODZOL_REPLACEABLE = 1L << 17;
    static final long CANNOT_REPLACE_BELOW_TREE_TRUNK = 1L << 18;
    static final long CANNOT_SUPPORT_KELP = 1L << 19;
    static final long CANNOT_SUPPORT_SEAGRASS = 1L << 20;
    static final long CANNOT_SUPPORT_SNOW_LAYER = 1L << 21;
    static final long CORALS = 1L << 22;
    static final long FOREST_ROCK_CAN_PLACE_ON = 1L << 23;
    static final long HUGE_BROWN_MUSHROOM_CAN_PLACE_ON = 1L << 24;
    static final long HUGE_RED_MUSHROOM_CAN_PLACE_ON = 1L << 25;
    static final long ICE_SPIKE_REPLACEABLE = 1L << 26;
    static final long LEAVES = 1L << 27;
    static final long LOGS = 1L << 28;
    static final long MANGROVE_LOGS_CAN_GROW_THROUGH = 1L << 29;
    static final long MANGROVE_ROOTS_CAN_GROW_THROUGH = 1L << 30;
    static final long MOSS_REPLACEABLE = 1L << 31;
    static final long OVERRIDES_MUSHROOM_LIGHT_REQUIREMENT = 1L << 32;
    /** {@code #replaceable_by_mushrooms}. */
    static final long YIELDS_TO_MUSHROOMS = 1L << 33;
    /** {@code #replaceable_by_trees}. */
    static final long YIELDS_TO_TREES = 1L << 34;
    static final long SUPPORT_OVERRIDE_CACTUS_FLOWER = 1L << 35;
    static final long SUPPORT_OVERRIDE_SNOW_LAYER = 1L << 36;
    static final long SUPPORTS_BAMBOO = 1L << 37;
    static final long SUPPORTS_CACTUS = 1L << 38;
    static final long SUPPORTS_COCOA = 1L << 39;
    static final long SUPPORTS_DRY_VEGETATION = 1L << 40;
    static final long SUPPORTS_HANGING_MANGROVE_PROPAGULE = 1L << 41;
    static final long SUPPORTS_LILY_PAD = 1L << 42;
    static final long SUPPORTS_MANGROVE_PROPAGULE = 1L << 43;
    static final long SUPPORTS_SUGAR_CANE = 1L << 44;
    static final long SUPPORTS_VEGETATION = 1L << 45;
    /** Not of the terrain, such as a block of a structure or of another mod: no feature takes its place. */
    static final long PROTECTED = 1L << 46;

    /** A plain cube. */
    static final long FULL = SOLID | OPAQUE
        | STURDY_TOP
        | STURDY_SIDES
        | STURDY_CENTER
        | FULL_SIDES
        | FULL_BOTTOM
        | FULL_TOP
        | COLLISION_TOP
        | ANY_TOP
        | IN_HEIGHTMAP;
    static final long PLANT = YIELDS_TO_TREES | YIELDS_TO_MUSHROOMS;
    static final long LEAF = LEAVES | PLANT
        | SOLID
        | FULL_SIDES
        | FULL_BOTTOM
        | FULL_TOP
        | COLLISION_TOP
        | ANY_TOP
        | IN_HEIGHTMAP;
    static final long STONE = FOREST_ROCK_CAN_PLACE_ON | MOSS_REPLACEABLE;
    static final long SOIL = STONE | SUPPORTS_VEGETATION
        | SUPPORTS_DRY_VEGETATION
        | SUPPORTS_BAMBOO
        | SUPPORTS_SUGAR_CANE
        | SUPPORTS_MANGROVE_PROPAGULE
        | ICE_SPIKE_REPLACEABLE
        | HUGE_BROWN_MUSHROOM_CAN_PLACE_ON
        | HUGE_RED_MUSHROOM_CAN_PLACE_ON
        | BENEATH_TREE_PODZOL_REPLACEABLE
        | BENEATH_BAMBOO_PODZOL_REPLACEABLE;

    private Traits() {}
}
