package com.akashiic.vitagenesis.structure;

enum Mirror {

    NONE,
    /** North and south swapped. */
    LEFT_RIGHT,
    /** East and west swapped. */
    FRONT_BACK;

    Dir mirror(Dir dir) {
        if (this == LEFT_RIGHT && dir.dz != 0 || this == FRONT_BACK && dir.dx != 0) return dir.opposite();
        return dir;
    }
}
