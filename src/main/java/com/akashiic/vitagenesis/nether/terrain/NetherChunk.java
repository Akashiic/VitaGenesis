package com.akashiic.vitagenesis.nether.terrain;

/** What the terrain of the Nether is made of, before it becomes blocks: one byte per position of 16 x 128 x 16. */
public final class NetherChunk {

    public static final int HEIGHT = 128;
    /** The lava sea fills everything open below this height. */
    public static final int SEA_LEVEL = 32;
    public static final int SIZE = 16 * HEIGHT * 16;

    public static final byte AIR = 0;
    public static final byte LAVA = 1;
    // All of the others are solid
    public static final byte BEDROCK = 2;
    public static final byte NETHERRACK = 3;
    public static final byte BASALT = 4;
    public static final byte BLACKSTONE = 5;
    public static final byte SOUL_SAND = 6;
    public static final byte SOUL_SOIL = 7;
    public static final byte GRAVEL = 8;
    public static final byte CRIMSON_NYLIUM = 9;
    public static final byte WARPED_NYLIUM = 10;
    public static final byte NETHER_WART = 11;
    public static final byte WARPED_WART = 12;
    public static final int COUNT = 13;

    private NetherChunk() {}

    /** The order of the block arrays of 1.7.10 chunks; x and z are 0 to 15. */
    public static int index(int x, int y, int z) {
        return (x << 4 | z) << 7 | y;
    }

    public static boolean isSolid(byte block) {
        return block > LAVA;
    }
}
