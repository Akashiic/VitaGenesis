package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** A piece from a template pool. */
final class PoolPiece extends Piece {

    /** Where two pieces meet: the terrain is shaped to the height of the ground there. */
    static final class Junction {

        final int x;
        final int groundY;
        final int z;
        final int deltaY;

        Junction(int x, int groundY, int z, int deltaY) {
            this.x = x;
            this.groundY = groundY;
            this.z = z;
            this.deltaY = deltaY;
        }
    }

    final Element element;
    int x;
    int y;
    int z;
    final int groundLevelDelta;
    final Rotation rotation;
    final List<Junction> junctions = new ArrayList<>();

    PoolPiece(Element element, int x, int y, int z, int groundLevelDelta, Rotation rotation, Box box) {
        super(box);
        this.element = element;
        this.x = x;
        this.y = y;
        this.z = z;
        this.groundLevelDelta = groundLevelDelta;
        this.rotation = rotation;
    }

    @Override
    void move(int dx, int dy, int dz) {
        super.move(dx, dy, dz);
        this.x += dx;
        this.y += dy;
        this.z += dz;
    }

    @Override
    int overhang() {
        return this.element.overhang();
    }

    @Override
    void place(StructureLevel level, int[] reference, Random random) {
        this.element.place(level, this.x, this.y, this.z, this.rotation, reference, random);
    }

    @Override
    public String toString() {
        return this.element + " " + this.rotation + " " + this.box;
    }
}
