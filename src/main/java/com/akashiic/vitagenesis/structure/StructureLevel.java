package com.akashiic.vitagenesis.structure;

import java.util.Map;
import java.util.Random;

/** The part of a world a structure is written to: one chunk, or a map in the unit tests. */
interface StructureLevel {

    /** Of the world. */
    long seed();

    /** Whether the position belongs to the part being written; everything else is written by another call. */
    boolean contains(int x, int y, int z);

    /** Whether any position of the column belongs to it. */
    boolean containsColumn(int x, int z);

    /** Whether the block there now is this block of the current version of the game. */
    boolean isBlock(int x, int y, int z, String block);

    /** Whether structures may not replace the block there: bedrock, spawners, chests, reinforced deepslate. */
    boolean isProtected(int x, int y, int z);

    /** Y of the first free block above the ground, fluids included. */
    int surface(int x, int z);

    /** @param nbt the data of the block entity in the structure file, or null */
    void set(int x, int y, int z, ModernState state, Map<String, Object> nbt);

    void entity(double x, double y, double z, Rotation rotation, Mirror mirror, Map<String, Object> nbt);

    /**
     * An item frame with an item.
     *
     * @param facing where it looks: it hangs on the block behind it
     */
    void itemFrame(int x, int y, int z, Dir facing, String item);

    /** A feature that a structure places at one of its jigsaws. */
    void feature(String feature, int x, int y, int z, Random random);

    /** The file of a structure is open here, and what the ground has stays. */
    default void leave(int x, int y, int z) {}
}
