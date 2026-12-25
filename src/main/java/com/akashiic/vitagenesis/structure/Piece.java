package com.akashiic.vitagenesis.structure;

import java.util.Random;

/** A placed part of a structure. */
abstract class Piece {

    Box box;

    Piece(Box box) {
        this.box = box;
    }

    /** Writes the blocks of the piece that are inside the level. */
    abstract void place(StructureLevel level, int[] reference, Random random);

    /** Blocks that it may write around its box. */
    int overhang() {
        return 0;
    }

    void move(int dx, int dy, int dz) {
        this.box = this.box.moved(dx, dy, dz);
    }
}
