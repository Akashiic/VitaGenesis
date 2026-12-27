package com.akashiic.vitagenesis.overworld.feature;

import java.util.Locale;
import java.util.Random;

/** The directions in the order of 26.4, which the draws depend on. */
enum Dir {

    DOWN(0, -1, 0),
    UP(0, 1, 0),
    NORTH(0, 0, -1),
    SOUTH(0, 0, 1),
    WEST(-1, 0, 0),
    EAST(1, 0, 0);

    static final Dir[] ALL = values();
    /** {@code Direction.Plane.HORIZONTAL}, whose order is not that of {@link #ALL}. */
    static final Dir[] HORIZONTAL = { NORTH, EAST, SOUTH, WEST };

    final int x;
    final int y;
    final int z;
    /** The name of the property of a block that has one for each side. */
    final String id = this.name()
        .toLowerCase(Locale.ROOT);

    Dir(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    static Dir of(String id) {
        return valueOf(id.toUpperCase(Locale.ROOT));
    }

    static Dir randomHorizontal(Random random) {
        return HORIZONTAL[random.nextInt(4)];
    }

    Dir opposite() {
        return ALL[this.ordinal() ^ 1];
    }

    /** Seen from above. */
    Dir clockwise() {
        return switch (this) {
            case NORTH -> EAST;
            case EAST -> SOUTH;
            case SOUTH -> WEST;
            case WEST -> NORTH;
            default -> throw new IllegalStateException(this.id);
        };
    }

    boolean isHorizontal() {
        return this.y == 0;
    }

    String axis() {
        return this.x != 0 ? "x" : this.y != 0 ? "y" : "z";
    }
}
