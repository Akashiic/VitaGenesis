package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.List;

import com.akashiic.vitagenesis.overworld.terrain.OverworldTerrainGenerator;

/**
 * How the structures around a chunk of the overworld of 26.4 shape its ground ({@code Beardifier}), equal to the game
 * bit by bit.
 */
final class GroundBeard implements OverworldTerrainGenerator.Shaper {

    /** {@code TerrainAdjustment}. */
    enum Adaptation {
        /** Ground under the pieces. */
        THIN,
        /** Ground under the pieces and room for them. */
        BOX,
        /** Ground over and around the pieces. */
        BURY,
        /** Rock all around the pieces, and a little into them. */
        ENCAPSULATE
    }

    /** Blocks around a piece that it shapes. */
    static final int REACH = 12;
    private static final int KERNEL = 24;
    private static final float[] WEIGHTS = new float[KERNEL * KERNEL * KERNEL];

    static {
        for (int z = 0; z < KERNEL; z++) for (int x = 0; x < KERNEL; x++) for (int y = 0; y < KERNEL; y++) {
            double dx = x - REACH;
            double dy = y - REACH + 0.5D;
            double dz = z - REACH;
            WEIGHTS[(z * KERNEL + x) * KERNEL + y] = (float) Math.pow(Math.E, -(dx * dx + dy * dy + dz * dz) / 16.0D);
        }
    }

    private static final class Rigid {

        final Box box;
        final int ground;
        final Adaptation adaptation;

        Rigid(Box box, int ground, Adaptation adaptation) {
            this.box = box;
            this.ground = ground;
            this.adaptation = adaptation;
        }
    }

    private final int minX;
    private final int minZ;
    private final List<Rigid> rigids = new ArrayList<>();
    private final List<PoolPiece.Junction> junctions = new ArrayList<>();
    private int bottom = Integer.MAX_VALUE;
    private int top = Integer.MIN_VALUE;

    GroundBeard(int chunkX, int chunkZ) {
        this.minX = chunkX << 4;
        this.minZ = chunkZ << 4;
    }

    private boolean isNear(Box box) {
        return box.intersects(this.minX - REACH, this.minZ - REACH, this.minX + 15 + REACH, this.minZ + 15 + REACH);
    }

    /** Whether any of a structure can shape the chunk. */
    static boolean reaches(Box box, int chunkX, int chunkZ) {
        return box.grown(REACH)
            .intersectsChunk(chunkX, chunkZ);
    }

    void add(Start start, Adaptation adaptation) {
        for (Piece piece : start.pieces) {
            if (!this.isNear(piece.box)) continue;
            if (!(piece instanceof PoolPiece)) {
                this.add(piece.box, adaptation);
                continue;
            }
            PoolPiece pool = (PoolPiece) piece;
            if (pool.element.rigid) this.add(pool.box, pool.box.minY + pool.groundLevelDelta, adaptation);
            for (PoolPiece.Junction j : pool.junctions) {
                if (j.x <= this.minX - REACH || j.z <= this.minZ - REACH
                    || j.x >= this.minX + 15 + REACH
                    || j.z >= this.minZ + 15 + REACH) continue;
                this.junctions.add(j);
                this.reach(j.groundY, j.groundY);
            }
        }
    }

    /** A piece that is not from a pool. */
    void add(Box box, Adaptation adaptation) {
        if (this.isNear(box)) this.add(box, box.minY, adaptation);
    }

    private void add(Box box, int ground, Adaptation adaptation) {
        this.rigids.add(new Rigid(box, ground, adaptation));
        this.reach(Math.min(box.minY, ground), Math.max(box.maxY, ground));
    }

    private void reach(int from, int to) {
        this.bottom = Math.min(this.bottom, from - REACH);
        this.top = Math.max(this.top, to + REACH);
    }

    boolean isEmpty() {
        return this.rigids.isEmpty() && this.junctions.isEmpty();
    }

    @Override
    public int top() {
        return this.top;
    }

    @Override
    public double density(int x, int y, int z) {
        if (y < this.bottom || y > this.top) return 0.0D;
        float density = 0.0F;
        for (Rigid rigid : this.rigids) {
            Box box = rigid.box;
            int dx = Math.max(0, Math.max(box.minX - x, x - box.maxX));
            int dz = Math.max(0, Math.max(box.minZ - z, z - box.maxZ));
            if (dx > REACH || dz > REACH) continue;
            int up = y - rigid.ground;
            switch (rigid.adaptation) {
                case THIN:
                    density += beard(dx, up, dz, up) * 0.8F;
                    break;
                case BOX:
                    density += beard(dx, Math.max(0, Math.max(-up, y - box.maxY)), dz, up) * 0.8F;
                    break;
                case BURY:
                    density += bury(dx, up / 2.0F, dz);
                    break;
                default:
                    int dy = Math.max(0, Math.max(box.minY - y, y - box.maxY));
                    density += bury(dx / 2.0F, dy / 2.0F, dz / 2.0F) * 0.8F;
                    break;
            }
        }
        for (PoolPiece.Junction j : this.junctions) {
            int up = y - j.groundY;
            density += beard(x - j.x, up, z - j.z, up) * 0.4F;
        }
        return density;
    }

    private static float bury(float dx, float dy, float dz) {
        float distance = dx * dx + dy * dy + dz * dz;
        return distance >= 36.0F ? 0.0F : 1.0F - (float) Math.sqrt(distance) / 6.0F;
    }

    private static float beard(int dx, int dy, int dz, int toGround) {
        int kx = dx + REACH;
        int ky = dy + REACH;
        int kz = dz + REACH;
        if (kx < 0 || kx >= KERNEL || ky < 0 || ky >= KERNEL || kz < 0 || kz >= KERNEL) return 0.0F;
        float up = toGround + 0.5F;
        float distance = (float) dx * dx + up * up + (float) dz * dz;
        float value = -up * (float) Mth.fastInvSqrt(distance / 2.0F) / 2.0F;
        return value * WEIGHTS[(kz * KERNEL + kx) * KERNEL + ky];
    }
}
