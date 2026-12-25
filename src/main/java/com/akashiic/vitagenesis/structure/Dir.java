package com.akashiic.vitagenesis.structure;

import java.util.Locale;

/** The six directions, in the order of Forge and of the block sides. */
enum Dir {

    DOWN(0, -1, 0),
    UP(0, 1, 0),
    NORTH(0, 0, -1),
    SOUTH(0, 0, 1),
    WEST(-1, 0, 0),
    EAST(1, 0, 0);

    /** North, east, south, west: the order of the game when it draws a random one. */
    static final Dir[] HORIZONTAL = { NORTH, EAST, SOUTH, WEST };

    final int dx;
    final int dy;
    final int dz;
    /** Name in block states. */
    final String id = this.name()
        .toLowerCase(Locale.ROOT);

    Dir(int dx, int dy, int dz) {
        this.dx = dx;
        this.dy = dy;
        this.dz = dz;
    }

    static Dir of(String id) {
        for (Dir d : values()) if (d.id.equals(id)) return d;
        return null;
    }

    boolean horizontal() {
        return this.dy == 0;
    }

    Dir opposite() {
        return values()[this.ordinal() ^ 1];
    }

    Dir clockwise() {
        switch (this) {
            case NORTH:
                return EAST;
            case EAST:
                return SOUTH;
            case SOUTH:
                return WEST;
            case WEST:
                return NORTH;
            default:
                return this;
        }
    }

    Dir counterClockwise() {
        return this.horizontal() ? this.clockwise()
            .opposite() : this;
    }
}
