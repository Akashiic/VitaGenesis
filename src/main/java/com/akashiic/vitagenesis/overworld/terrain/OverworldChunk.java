package com.akashiic.vitagenesis.overworld.terrain;

/** The blocks {@link OverworldTerrainGenerator} makes, before they are those of a world. */
public final class OverworldChunk {

    /** The bottom of the world of 26.4; that of a deeper one is a parameter of the generator. */
    public static final int MIN_Y = -64;
    /** The first height above the world. */
    public static final int TOP = 320;
    public static final int SEA_LEVEL = 63;

    public static final byte AIR = 0;
    public static final byte WATER = 1;
    public static final byte LAVA = 2;
    public static final byte STONE = 3;
    public static final byte DEEPSLATE = 4;
    public static final byte BEDROCK = 5;
    public static final byte GRANITE = 6;
    public static final byte TUFF = 7;
    public static final byte COPPER_ORE = 8;
    public static final byte RAW_COPPER_BLOCK = 9;
    public static final byte DEEPSLATE_IRON_ORE = 10;
    public static final byte RAW_IRON_BLOCK = 11;
    public static final byte GRASS_BLOCK = 12;
    public static final byte DIRT = 13;
    public static final byte COARSE_DIRT = 14;
    public static final byte PODZOL = 15;
    public static final byte MYCELIUM = 16;
    public static final byte MUD = 17;
    public static final byte SAND = 18;
    public static final byte RED_SAND = 19;
    public static final byte SANDSTONE = 20;
    public static final byte RED_SANDSTONE = 21;
    public static final byte GRAVEL = 22;
    public static final byte SNOW_BLOCK = 23;
    public static final byte POWDER_SNOW = 24;
    public static final byte ICE = 25;
    public static final byte PACKED_ICE = 26;
    public static final byte CALCITE = 27;
    public static final byte CINNABAR = 28;
    public static final byte SULFUR = 29;
    public static final byte TERRACOTTA = 30;
    public static final byte WHITE_TERRACOTTA = 31;
    public static final byte ORANGE_TERRACOTTA = 32;
    public static final byte YELLOW_TERRACOTTA = 33;
    public static final byte BROWN_TERRACOTTA = 34;
    public static final byte RED_TERRACOTTA = 35;
    public static final byte LIGHT_GRAY_TERRACOTTA = 36;
    public static final int COUNT = 37;

    private OverworldChunk() {}

    /** The number of blocks from a floor to the top of the world. */
    public static int size(int minY) {
        return 16 * 16 * (TOP - minY);
    }

    /** Where a block is above a floor: x and z from 0 to 15, and its height in the world. */
    public static int index(int minY, int x, int y, int z) {
        return (x << 4 | z) * (TOP - minY) + y - minY;
    }
}
