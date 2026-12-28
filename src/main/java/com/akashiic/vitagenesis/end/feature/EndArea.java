package com.akashiic.vitagenesis.end.feature;

import java.util.Random;

/** What the features of a chunk see and change: the 3 x 3 chunks around it, in the coordinates of the world. */
public interface EndArea {

    byte AIR = 0;
    byte END_STONE = 1;
    byte CHORUS_PLANT = 2;
    /** One that does not grow any more, as all that generate. */
    byte CHORUS_FLOWER = 3;
    byte OBSIDIAN = 4;
    byte BEDROCK = 5;
    byte GATEWAY = 6;
    /** A block of a city or of another mod, or whatever is in a chunk that must not change. */
    byte FOREIGN = 7;

    byte block(int x, int y, int z);

    /** Leaves {@link #FOREIGN} blocks as they are. */
    void set(int x, int y, int z, byte block);

    /** {@code MOTION_BLOCKING}: the first height above all blocks that stop something, 0 where there are none. */
    int height(int x, int z);

    /** Builds a gateway around this block that leads to the platform of the main island. */
    void returnGateway(int x, int y, int z);

    /** Builds the pillars of obsidian whose middle is in this chunk. */
    void pillars(int chunkX, int chunkZ, Random random);
}
