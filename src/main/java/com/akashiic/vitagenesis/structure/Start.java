package com.akashiic.vitagenesis.structure;

import java.util.List;
import java.util.Random;

/** A structure that was planned: its pieces with their places in the world. */
final class Start {

    final StructureKind kind;
    /** The file in {@code worldgen/structure}, which says which one of its kind it is. */
    final String structure;
    final int chunkX;
    final int chunkZ;
    final List<? extends Piece> pieces;
    final Box box;

    Start(StructureKind kind, int chunkX, int chunkZ, List<? extends Piece> pieces) {
        this(kind, kind.id, chunkX, chunkZ, pieces);
    }

    Start(StructureKind kind, String structure, int chunkX, int chunkZ, List<? extends Piece> pieces) {
        this.kind = kind;
        this.structure = structure;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.pieces = pieces;
        Box all = pieces.get(0).box;
        for (Piece p : pieces) all = all.union(p.box);
        this.box = all;
    }

    /** Writes the part of the structure that is in the level. */
    void place(StructureLevel level, Box area, Random random) {
        int[] reference = this.reference();
        for (Piece p : this.pieces) if (p.box.grown(p.overhang())
            .intersects(area)) p.place(level, reference, random);
    }

    /** What the processors of the pieces measure distances from. */
    int[] reference() {
        Box first = this.pieces.get(0).box;
        return new int[] { (first.minX + first.maxX + 1) / 2, first.minY, (first.minZ + first.maxZ + 1) / 2 };
    }

    /** Whether a position is in one of the pieces. */
    boolean inside(int x, int y, int z) {
        if (!this.box.contains(x, y, z)) return false;
        for (Piece p : this.pieces) if (p.box.contains(x, y, z)) return true;
        return false;
    }
}
