package com.akashiic.vitagenesis.overworld.feature;

import java.util.ArrayList;
import java.util.List;

/**
 * The position of a block. Its hash is that of {@code Vec3i}, because trees walk through sets of positions and draw a
 * number at each; it must not become comparable for the same reason, as sets with collisions would order it.
 */
final class Pos {

    final int x;
    final int y;
    final int z;

    Pos(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    Pos add(int x, int y, int z) {
        return new Pos(this.x + x, this.y + y, this.z + z);
    }

    Pos step(Dir dir) {
        return this.step(dir, 1);
    }

    Pos step(Dir dir, int steps) {
        return this.add(dir.x * steps, dir.y * steps, dir.z * steps);
    }

    Pos up() {
        return this.up(1);
    }

    Pos up(int steps) {
        return new Pos(this.x, this.y + steps, this.z);
    }

    Pos down() {
        return this.up(-1);
    }

    int manhattan(Pos other) {
        return Math.abs(this.x - other.x) + Math.abs(this.y - other.y) + Math.abs(this.z - other.z);
    }

    /** Every position of a box, x first, then y, then z. */
    static List<Pos> box(Pos min, Pos max) {
        List<Pos> all = new ArrayList<>((max.x - min.x + 1) * (max.y - min.y + 1) * (max.z - min.z + 1));
        for (int z = min.z; z <= max.z; z++)
            for (int y = min.y; y <= max.y; y++) for (int x = min.x; x <= max.x; x++) all.add(new Pos(x, y, z));
        return all;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Pos pos && pos.x == this.x && pos.y == this.y && pos.z == this.z;
    }

    @Override
    public int hashCode() {
        return (this.y + this.z * 31) * 31 + this.x;
    }

    @Override
    public String toString() {
        return this.x + ", " + this.y + ", " + this.z;
    }
}
