package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.List;

/**
 * Shapes the terrain around the pieces of structures ({@code Beardifier}): ground under those that stand in caves and
 * rock around those that are buried. Adds to the density of one chunk.
 */
final class Beard {

    enum Shape {
        /** Air above the ground of the pieces and rock below it. */
        BOX,
        /** Rock all around the pieces. */
        ENCAPSULATE
    }

    static final int REACH = 12;
    private static final int KERNEL = 24;
    private static final float[] WEIGHTS = new float[KERNEL * KERNEL * KERNEL];

    static {
        for (int x = 0; x < KERNEL; x++) for (int y = 0; y < KERNEL; y++) for (int z = 0; z < KERNEL; z++) {
            double dx = x - REACH;
            double dy = y - REACH + 0.5D;
            double dz = z - REACH;
            WEIGHTS[(z * KERNEL + x) * KERNEL + y] = (float) Math.exp(-(dx * dx + dy * dy + dz * dz) / 16.0D);
        }
    }

    private static final class Rigid {

        final Box box;
        final int groundY;
        final Shape shape;

        Rigid(Box box, int groundY, Shape shape) {
            this.box = box;
            this.groundY = groundY;
            this.shape = shape;
        }
    }

    private final int chunkX;
    private final int chunkZ;
    private final List<Rigid> pieces = new ArrayList<>();
    private final List<PoolPiece.Junction> junctions = new ArrayList<>();

    Beard(int chunkX, int chunkZ) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
    }

    void add(Start start, Shape shape) {
        int x0 = this.chunkX << 4;
        int z0 = this.chunkZ << 4;
        Box near = new Box(x0 - REACH, 0, z0 - REACH, x0 + 15 + REACH, 0, z0 + 15 + REACH);
        for (Piece piece : start.pieces) {
            PoolPiece p = (PoolPiece) piece;
            if (!p.box.intersects(near.minX, near.minZ, near.maxX, near.maxZ)) continue;
            if (p.element.rigid) this.pieces.add(new Rigid(p.box, p.box.minY + p.groundLevelDelta, shape));
            for (PoolPiece.Junction j : p.junctions)
                if (j.x > near.minX && j.z > near.minZ && j.x < near.maxX && j.z < near.maxZ) this.junctions.add(j);
        }
    }

    boolean isEmpty() {
        return this.pieces.isEmpty() && this.junctions.isEmpty();
    }

    double density(int x, int y, int z) {
        double density = 0.0D;
        for (Rigid r : this.pieces) {
            int dx = Math.max(0, Math.max(r.box.minX - x, x - r.box.maxX));
            int dz = Math.max(0, Math.max(r.box.minZ - z, z - r.box.maxZ));
            if (dx > REACH || dz > REACH) continue;
            int bottom = r.shape == Shape.BOX ? r.groundY : r.box.minY;
            int dy = Math.max(0, Math.max(bottom - y, y - r.box.maxY));
            if (r.shape == Shape.BOX) density += beard(dx, dy, dz, y - r.groundY) * 0.8D;
            else density += bury(dx / 2.0D, dy / 2.0D, dz / 2.0D) * 0.8D;
        }
        for (PoolPiece.Junction j : this.junctions)
            density += beard(x - j.x, y - j.groundY, z - j.z, y - j.groundY) * 0.4D;
        return density;
    }

    static double bury(double dx, double dy, double dz) {
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        return distance >= 6.0D ? 0.0D : 1.0D - distance / 6.0D;
    }

    static double beard(int dx, int dy, int dz, int toGround) {
        int kx = dx + REACH;
        int ky = dy + REACH;
        int kz = dz + REACH;
        if (kx < 0 || kx >= KERNEL || ky < 0 || ky >= KERNEL || kz < 0 || kz >= KERNEL) return 0.0D;
        double up = toGround + 0.5D;
        double distance = dx * dx + up * up + dz * dz;
        double value = -up / Math.sqrt(distance / 2.0D) / 2.0D;
        return value * WEIGHTS[(kz * KERNEL + kx) * KERNEL + ky];
    }
}
