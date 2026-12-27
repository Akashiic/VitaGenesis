package com.akashiic.vitagenesis.overworld.feature;

import java.util.BitSet;
import java.util.Set;

/** The blocks of a tree within the box that holds them. */
final class Shape {

    private final int minX;
    private final int minY;
    private final int minZ;
    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private final BitSet full = new BitSet();

    private Shape(int[] min, int[] max) {
        this.minX = min[0];
        this.minY = min[1];
        this.minZ = min[2];
        this.sizeX = max[0] - min[0] + 1;
        this.sizeY = max[1] - min[1] + 1;
        this.sizeZ = max[2] - min[2] + 1;
    }

    /** An empty one that has room for all, or null if there is nothing. */
    @SafeVarargs
    static Shape around(Set<Pos>... parts) {
        int[] min = { Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE };
        int[] max = { Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE };
        boolean isEmpty = true;
        for (Set<Pos> part : parts) for (Pos pos : part) {
            isEmpty = false;
            int[] at = { pos.x, pos.y, pos.z };
            for (int i = 0; i < 3; i++) {
                min[i] = Math.min(min[i], at[i]);
                max[i] = Math.max(max[i], at[i]);
            }
        }
        return isEmpty ? null : new Shape(min, max);
    }

    boolean contains(Pos pos) {
        int x = pos.x - this.minX;
        int y = pos.y - this.minY;
        int z = pos.z - this.minZ;
        return x >= 0 && x < this.sizeX && y >= 0 && y < this.sizeY && z >= 0 && z < this.sizeZ;
    }

    boolean isFull(Pos pos) {
        return this.full.get(this.index(pos.x - this.minX, pos.y - this.minY, pos.z - this.minZ));
    }

    void fill(Pos pos) {
        this.full.set(this.index(pos.x - this.minX, pos.y - this.minY, pos.z - this.minZ));
    }

    private int index(int x, int y, int z) {
        return (x * this.sizeY + y) * this.sizeZ + z;
    }

    /**
     * {@code StructureTemplate.updateShapeAtEdge}: each block of the shape and the one outside next to it see each
     * other, along z first, then along y and x.
     */
    void updateEdges(SurfaceArea area) {
        for (int x = 0; x < this.sizeX; x++)
            for (int y = 0; y < this.sizeY; y++) this.updateLine(area, x, y, 0, Dir.SOUTH, this.sizeZ);
        for (int z = 0; z < this.sizeZ; z++)
            for (int x = 0; x < this.sizeX; x++) this.updateLine(area, x, 0, z, Dir.UP, this.sizeY);
        for (int y = 0; y < this.sizeY; y++)
            for (int z = 0; z < this.sizeZ; z++) this.updateLine(area, 0, y, z, Dir.EAST, this.sizeX);
    }

    private void updateLine(SurfaceArea area, int x, int y, int z, Dir along, int size) {
        boolean wasFull = false;
        for (int i = 0; i <= size; i++) {
            int atX = x + along.x * i;
            int atY = y + along.y * i;
            int atZ = z + along.z * i;
            boolean isFull = i < size && this.full.get(this.index(atX, atY, atZ));
            if (isFull != wasFull) {
                Pos pos = new Pos(this.minX + atX, this.minY + atY, this.minZ + atZ);
                if (isFull) updateEdge(area, pos, along.opposite());
                else updateEdge(area, pos.step(along, -1), along);
            }
            wasFull = isFull;
        }
    }

    private static void updateEdge(SurfaceArea area, Pos pos, Dir side) {
        Pos outside = pos.step(side);
        State state = area.get(pos);
        State neighbour = area.get(outside);
        State updated = state.kind.rule.update(state, area, pos, side, neighbour);
        if (updated != state) area.set(pos, updated);
        State updatedNeighbour = neighbour.kind.rule.update(neighbour, area, outside, side.opposite(), updated);
        if (updatedNeighbour != neighbour) area.set(outside, updatedNeighbour);
    }
}
