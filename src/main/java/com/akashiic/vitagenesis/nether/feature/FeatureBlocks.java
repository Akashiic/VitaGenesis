package com.akashiic.vitagenesis.nether.feature;

import com.akashiic.vitagenesis.nether.terrain.NetherChunk;

/** What features read and place: the codes of {@link NetherChunk} and, after them, those of the decoration. */
public final class FeatureBlocks {

    public static final byte MAGMA = NetherChunk.COUNT;
    public static final byte ANCIENT_DEBRIS = MAGMA + 1;
    public static final byte GOLD_ORE = MAGMA + 2;
    public static final byte QUARTZ_ORE = MAGMA + 3;
    public static final byte GLOWSTONE = MAGMA + 4;
    public static final byte SHROOMLIGHT = MAGMA + 5;
    public static final byte CRIMSON_STEM = MAGMA + 6;
    public static final byte WARPED_STEM = MAGMA + 7;
    /** A full block that the Nether of 26.4 has not got, or that belongs to a structure: never replaced. */
    public static final byte FOREIGN_SOLID = MAGMA + 8;
    // From here on nothing is a full block
    /** Any other thing that is not air: never replaced either. */
    public static final byte FOREIGN = MAGMA + 9;
    public static final byte FIRE = MAGMA + 10;
    public static final byte SOUL_FIRE = MAGMA + 11;
    public static final byte BROWN_MUSHROOM = MAGMA + 12;
    public static final byte RED_MUSHROOM = MAGMA + 13;
    public static final byte CRIMSON_ROOTS = MAGMA + 14;
    public static final byte WARPED_ROOTS = MAGMA + 15;
    public static final byte NETHER_SPROUTS = MAGMA + 16;
    public static final byte CRIMSON_FUNGUS = MAGMA + 17;
    public static final byte WARPED_FUNGUS = MAGMA + 18;
    public static final byte WEEPING_VINES_PLANT = MAGMA + 19;
    public static final byte TWISTING_VINES_PLANT = MAGMA + 20;
    /** The tip of a vine has one code per age, from {@link #MIN_AGE} to {@link #MAX_AGE}. */
    public static final byte WEEPING_VINES = MAGMA + 21;
    public static final int MIN_AGE = 17;
    public static final int MAX_AGE = 25;
    private static final int AGES = MAX_AGE - MIN_AGE + 1;
    public static final byte TWISTING_VINES = WEEPING_VINES + AGES;
    public static final int COUNT = TWISTING_VINES + AGES;

    /** Blocks as sets of bits: the codes stay below 64. */
    static final long NETHERRACKS = set(NetherChunk.NETHERRACK);
    static final long NYLIUM = set(NetherChunk.CRIMSON_NYLIUM, NetherChunk.WARPED_NYLIUM);
    static final long BASE_STONE = set(NetherChunk.NETHERRACK, NetherChunk.BASALT, NetherChunk.BLACKSTONE);
    static final long WEEPING_SUPPORT = set(NetherChunk.NETHERRACK, NetherChunk.NETHER_WART);
    static final long TWISTING_SUPPORT = set(
        NetherChunk.NETHERRACK,
        NetherChunk.WARPED_NYLIUM,
        NetherChunk.WARPED_WART);
    static final long DELTA_SPRING_WALLS = set(
        NetherChunk.NETHERRACK,
        NetherChunk.SOUL_SAND,
        NetherChunk.GRAVEL,
        MAGMA,
        NetherChunk.BLACKSTONE);
    static final long FOREIGNERS = set(FOREIGN_SOLID, FOREIGN);
    /** Where roots, sprouts and fungi stand. */
    static final long PLANT_GROUND = NYLIUM | set(NetherChunk.SOUL_SOIL);
    /** Where mushrooms stand: every full block. */
    static final long FULL = -1L << NetherChunk.BEDROCK & (1L << FOREIGN) - 1L;
    /** {@code #cannot_place_basalt_pillar_on}, with the blocks of fortresses among the foreign ones. */
    static final long NO_COLUMN_ON = set(
        NetherChunk.LAVA,
        NetherChunk.BEDROCK,
        MAGMA,
        NetherChunk.SOUL_SAND,
        FOREIGN_SOLID,
        FOREIGN);
    static final long NOT_FOR_DELTAS = set(NetherChunk.BEDROCK, FOREIGN_SOLID, FOREIGN);
    /** {@code canBeReplaced}. */
    static final long REPLACEABLE = set(
        NetherChunk.AIR,
        NetherChunk.LAVA,
        FIRE,
        SOUL_FIRE,
        CRIMSON_ROOTS,
        WARPED_ROOTS,
        NETHER_SPROUTS);
    /** The stem of a huge fungus goes through these too. */
    static final long REPLACED_BY_STEM = REPLACEABLE | set(BROWN_MUSHROOM, RED_MUSHROOM, CRIMSON_FUNGUS, WARPED_FUNGUS)
        | -1L << WEEPING_VINES_PLANT & (1L << COUNT) - 1L;

    private FeatureBlocks() {}

    private static long set(int... codes) {
        long set = 0L;
        for (int code : codes) set |= 1L << code;
        return set;
    }

    static boolean in(long set, byte code) {
        return (set >>> code & 1L) != 0L;
    }

    /** The age of the tip of a vine, or -1 for any other block. */
    public static int age(byte code) {
        return code < WEEPING_VINES || code >= COUNT ? -1 : MIN_AGE + (code - WEEPING_VINES) % AGES;
    }

    /** Fires, plants and vines: what does not stop light. */
    public static boolean isPlant(byte code) {
        return code >= FIRE;
    }
}
