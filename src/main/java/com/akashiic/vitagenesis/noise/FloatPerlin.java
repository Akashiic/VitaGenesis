package com.akashiic.vitagenesis.noise;

import java.util.Random;
import java.util.function.DoubleSupplier;
import java.util.function.IntUnaryOperator;

/**
 * 26.4 {@code PerlinNoise}: positions are doubles and everything else is a float, unlike the 1.18 noise of the deep
 * layer ({@link ImprovedNoise}). The order of the operations is that of the game: any
 * other rounds differently.
 */
public final class FloatPerlin {

    private static final float[] GRADIENT_X = { 1, -1, 1, -1, 1, -1, 1, -1, 0, 0, 0, 0, 1, 0, -1, 0 };
    private static final float[] GRADIENT_Y = { 1, 1, -1, -1, 0, 0, 0, 0, 1, -1, 1, -1, 1, -1, 1, -1 };
    private static final float[] GRADIENT_Z = { 0, 0, 0, 0, 1, 1, -1, -1, 1, 1, -1, -1, 0, 1, 0, -1 };
    private static final double WRAP = 3.3554432E7D;
    private static final double HALF_WRAP = Math.nextDown(1.6777216E7D);

    private final byte[] permutation = new byte[256];
    private final double offsetX;
    private final double offsetY;
    private final double offsetZ;
    // y = 0, the only height the noises of columns are sampled at
    private final int zeroFloorY;
    private final float zeroY;
    private final float zeroAlphaY;

    public FloatPerlin(Random random) {
        this(random::nextDouble, random::nextInt);
    }

    public FloatPerlin(XoroshiroRandom random) {
        this(random::nextDouble, random::nextInt);
    }

    private FloatPerlin(DoubleSupplier nextDouble, IntUnaryOperator nextInt) {
        this.offsetX = nextDouble.getAsDouble() * 256.0D;
        this.offsetY = nextDouble.getAsDouble() * 256.0D;
        this.offsetZ = nextDouble.getAsDouble() * 256.0D;
        for (int i = 0; i < 256; i++) this.permutation[i] = (byte) i;
        for (int i = 0; i < 256; i++) {
            int j = i + nextInt.applyAsInt(256 - i);
            byte swapped = this.permutation[i];
            this.permutation[i] = this.permutation[j];
            this.permutation[j] = swapped;
        }
        this.zeroFloorY = Mth.floor(this.offsetY);
        this.zeroY = (float) (this.offsetY - this.zeroFloorY);
        this.zeroAlphaY = smoothstep(this.zeroY);
    }

    /** The noise at y = 0. */
    public float get(double x, double z) {
        return this.get(x, this.zeroFloorY, this.zeroY, this.zeroAlphaY, z);
    }

    public float get(double x, double y, double z) {
        double dy = wrap(y) + this.offsetY;
        int floorY = Mth.floor(dy);
        float fy = (float) (dy - floorY);
        return this.get(x, floorY, fy, smoothstep(fy), z);
    }

    private float get(double x, int floorY, float fy, float alphaY, double z) {
        double dx = wrap(x) + this.offsetX;
        double dz = wrap(z) + this.offsetZ;
        int floorX = Mth.floor(dx);
        int floorZ = Mth.floor(dz);
        float fx = (float) (dx - floorX);
        float fz = (float) (dz - floorZ);
        int x0 = this.permute(floorX) + floorY;
        int x1 = this.permute(floorX + 1) + floorY;
        int p00 = this.permute(x0) + floorZ;
        int p01 = this.permute(x0 + 1) + floorZ;
        int p10 = this.permute(x1) + floorZ;
        int p11 = this.permute(x1 + 1) + floorZ;
        return lerp3(
            smoothstep(fx),
            alphaY,
            smoothstep(fz),
            this.gradient(p00, fx, fy, fz),
            this.gradient(p10, fx - 1.0F, fy, fz),
            this.gradient(p01, fx, fy - 1.0F, fz),
            this.gradient(p11, fx - 1.0F, fy - 1.0F, fz),
            this.gradient(p00 + 1, fx, fy, fz - 1.0F),
            this.gradient(p10 + 1, fx - 1.0F, fy, fz - 1.0F),
            this.gradient(p01 + 1, fx, fy - 1.0F, fz - 1.0F),
            this.gradient(p11 + 1, fx - 1.0F, fy - 1.0F, fz - 1.0F));
    }

    /**
     * {@code SmearedPerlinNoise}: adds the noise, with the heights it takes the gradients at rounded down to multiples
     * of {@code smear}, to {@code out} where {@code selector} is not {@code skipped}.
     */
    void addSmeared(float[] out, SampleGrid grid, double scaleXZ, double scaleY, double smear, float amplitude,
        float[] selector, float skipped, Heights heights) {
        this.prepare(heights, grid, scaleY, smear);
        int[] floorsY = heights.floor;
        float[] gradientsY = heights.gradient;
        float[] alphasY = heights.alpha;
        int sizeY = grid.sizeY;
        int index = 0;
        for (int ix = 0; ix < grid.sizeX; ix++) {
            double dx = wrap(grid.blockX(ix) * scaleXZ) + this.offsetX;
            int floorX = Mth.floor(dx);
            float fx = (float) (dx - floorX);
            float alphaX = smoothstep(fx);
            int x0 = this.permute(floorX);
            int x1 = this.permute(floorX + 1);
            for (int iz = 0; iz < grid.sizeZ; iz++) {
                double dz = wrap(grid.blockZ(iz) * scaleXZ) + this.offsetZ;
                int floorZ = Mth.floor(dz);
                float fz = (float) (dz - floorZ);
                float alphaZ = smoothstep(fz);
                // the corners of the cell: the part of x and z, and the factor of y
                boolean known = false;
                int cellY = 0;
                float c000 = 0.0F, c100 = 0.0F, c010 = 0.0F, c110 = 0.0F, c001 = 0.0F, c101 = 0.0F, c011 = 0.0F,
                    c111 = 0.0F;
                float y000 = 0.0F, y100 = 0.0F, y010 = 0.0F, y110 = 0.0F, y001 = 0.0F, y101 = 0.0F, y011 = 0.0F,
                    y111 = 0.0F;
                for (int iy = 0; iy < sizeY; iy++, index++) {
                    if (selector != null && selector[index] == skipped) continue;
                    int floorY = floorsY[iy];
                    if (!known || floorY != cellY) {
                        known = true;
                        cellY = floorY;
                        int p00 = this.permute(x0 + floorY) + floorZ;
                        int p01 = this.permute(x0 + floorY + 1) + floorZ;
                        int p10 = this.permute(x1 + floorY) + floorZ;
                        int p11 = this.permute(x1 + floorY + 1) + floorZ;
                        int g = this.permute(p00) & 15;
                        c000 = GRADIENT_X[g] * fx + GRADIENT_Z[g] * fz;
                        y000 = GRADIENT_Y[g];
                        g = this.permute(p10) & 15;
                        c100 = GRADIENT_X[g] * (fx - 1.0F) + GRADIENT_Z[g] * fz;
                        y100 = GRADIENT_Y[g];
                        g = this.permute(p01) & 15;
                        c010 = GRADIENT_X[g] * fx + GRADIENT_Z[g] * fz;
                        y010 = GRADIENT_Y[g];
                        g = this.permute(p11) & 15;
                        c110 = GRADIENT_X[g] * (fx - 1.0F) + GRADIENT_Z[g] * fz;
                        y110 = GRADIENT_Y[g];
                        g = this.permute(p00 + 1) & 15;
                        c001 = GRADIENT_X[g] * fx + GRADIENT_Z[g] * (fz - 1.0F);
                        y001 = GRADIENT_Y[g];
                        g = this.permute(p10 + 1) & 15;
                        c101 = GRADIENT_X[g] * (fx - 1.0F) + GRADIENT_Z[g] * (fz - 1.0F);
                        y101 = GRADIENT_Y[g];
                        g = this.permute(p01 + 1) & 15;
                        c011 = GRADIENT_X[g] * fx + GRADIENT_Z[g] * (fz - 1.0F);
                        y011 = GRADIENT_Y[g];
                        g = this.permute(p11 + 1) & 15;
                        c111 = GRADIENT_X[g] * (fx - 1.0F) + GRADIENT_Z[g] * (fz - 1.0F);
                        y111 = GRADIENT_Y[g];
                    }
                    float fy = gradientsY[iy];
                    out[index] += amplitude * lerp3(
                        alphaX,
                        alphasY[iy],
                        alphaZ,
                        c000 + y000 * fy,
                        c100 + y100 * fy,
                        c010 + y010 * (fy - 1.0F),
                        c110 + y110 * (fy - 1.0F),
                        c001 + y001 * fy,
                        c101 + y101 * fy,
                        c011 + y011 * (fy - 1.0F),
                        c111 + y111 * (fy - 1.0F));
                }
            }
        }
    }

    /** What the noise needs of each height, the same for every column. */
    private void prepare(Heights heights, SampleGrid grid, double scaleY, double smear) {
        for (int iy = 0; iy < grid.sizeY; iy++) {
            double y = grid.blockY(iy) * scaleY;
            double dy = wrap(y) + this.offsetY;
            int floorY = Mth.floor(dy);
            double fy = dy - floorY;
            double limit = y >= 0.0D && y < fy ? y : fy;
            heights.floor[iy] = floorY;
            heights.gradient[iy] = (float) (fy - Mth.floor(limit / smear + 1.0E-7F) * smear);
            heights.alpha[iy] = smoothstep((float) fy);
        }
    }

    private int permute(int i) {
        return this.permutation[i & 255] & 255;
    }

    private float gradient(int i, float x, float y, float z) {
        int g = this.permute(i) & 15;
        return GRADIENT_X[g] * x + GRADIENT_Y[g] * y + GRADIENT_Z[g] * z;
    }

    private static double wrap(double v) {
        return v >= -HALF_WRAP && v < HALF_WRAP ? v : v - Math.floor(v / WRAP + 0.5D) * WRAP;
    }

    private static float smoothstep(float t) {
        return t * t * t * (t * (t * 6.0F - 15.0F) + 10.0F);
    }

    public static float lerp(float t, float a, float b) {
        return a + t * (b - a);
    }

    private static float lerp3(float tx, float ty, float tz, float v000, float v100, float v010, float v110, float v001,
        float v101, float v011, float v111) {
        return lerp(
            tz,
            lerp(ty, lerp(tx, v000, v100), lerp(tx, v010, v110)),
            lerp(ty, lerp(tx, v001, v101), lerp(tx, v011, v111)));
    }

    /** Working memory of {@link #addSmeared}. */
    static final class Heights {

        private final int[] floor;
        private final float[] gradient;
        private final float[] alpha;

        Heights(int size) {
            this.floor = new int[size];
            this.gradient = new float[size];
            this.alpha = new float[size];
        }
    }
}
