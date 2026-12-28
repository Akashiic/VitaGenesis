package com.akashiic.vitagenesis.structure;

import java.util.Random;

/** The one piece of a structure that is built in the decoration of the chunks. */
interface Decoration {

    /** Whether it, or a part of it, is built in the decoration of a chunk. */
    boolean belongsTo(int chunkX, int chunkZ);

    /** @return where it really is */
    Box build(DecorationLevel level, int chunkX, int chunkZ, Random random);
}
