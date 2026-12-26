package com.akashiic.vitagenesis.structure;

import java.util.List;

/**
 * How the fossils around a chunk raise the ground they lie on ({@code Beardifier} with {@code beard_thin}), equal to
 * the game bit by bit.
 */
public final class NetherBeard {

    /** Blocks around a piece that it shapes. */
    static final int REACH = 12;
    private static final int KERNEL = 24;
    private static final float[] WEIGHTS = new float[KERNEL * KERNEL * KERNEL];

    static {
        for (int z = 0; z < KERNEL; z++) for (int x = 0; x < KERNEL; x++) for (int y = 0; y < KERNEL; y++) {
            double dx = x - REACH;
            double dy = y - REACH + 0.5D;
            double dz = z - REACH;
            WEIGHTS[(z * KERNEL + x) * KERNEL + y] = (float) Math
                .pow(Math.E, -(dx * dx + dy * dy + dz * dz) / 16.0D);
        }
    }

    private final Box[] boxes;

    NetherBeard(List<Box> boxes) {
        this.boxes = boxes.toArray(new Box[0]);
    }

    /** To be added to the final density of a block, after the interpolation and the squeeze. */
    public float density(int x, int y, int z) {
        float density = 0.0F;
        for (Box box : this.boxes) {
            int dx = Math.max(0, Math.max(box.minX - x, x - box.maxX));
            int dz = Math.max(0, Math.max(box.minZ - z, z - box.maxZ));
            density += beard(dx, y - box.minY, dz) * 0.8F;
        }
        return density;
    }

    private static float beard(int dx, int dy, int dz) {
        int kx = dx + REACH;
        int ky = dy + REACH;
        int kz = dz + REACH;
        if (kx >= KERNEL || ky < 0 || ky >= KERNEL || kz >= KERNEL) return 0.0F;
        float up = dy + 0.5F;
        float distance = (float) dx * dx + up * up + (float) dz * dz;
        float value = -up * (float) inverseRoot(distance / 2.0F) / 2.0F;
        return value * WEIGHTS[(kz * KERNEL + kx) * KERNEL + ky];
    }

    /** {@code Mth.fastInvSqrt}: only nearly 1 / sqrt(x). */
    private static double inverseRoot(double x) {
        double half = 0.5D * x;
        double r = Double.longBitsToDouble(6910469410427058090L - (Double.doubleToRawLongBits(x) >> 1));
        return r * (1.5D - half * r * r);
    }
}
