package com.akashiic.vitagenesis.noise;

/** 26.4 {@code SimplexNoise} in two dimensions and without the offset. Immutable, so any thread can sample it. */
public final class FlatSimplex {

    private static final double SQRT_3 = Math.sqrt(3.0D);
    private static final double SKEW = 0.5D * (SQRT_3 - 1.0D);
    private static final double UNSKEW = (3.0D - SQRT_3) / 6.0D;
    private static final int[] GRADIENT_X = { 1, -1, 1, -1, 1, -1, 1, -1, 0, 0, 0, 0 };
    private static final int[] GRADIENT_Y = { 1, 1, -1, -1, 0, 0, 0, 0, 1, -1, 1, -1 };

    private final byte[] permutation = new byte[256];

    public FlatSimplex(LegacyRandom random) {
        for (int i = 0; i < 3; i++) random.nextDouble();
        for (int i = 0; i < 256; i++) this.permutation[i] = (byte) i;
        for (int i = 0; i < 256; i++) {
            int other = random.nextInt(256 - i) + i;
            byte swapped = this.permutation[i];
            this.permutation[i] = this.permutation[other];
            this.permutation[other] = swapped;
        }
    }

    public float get(double x, double y) {
        double s = (x + y) * SKEW;
        int i = Mth.floor(x + s);
        int j = Mth.floor(y + s);
        double t = (i + j) * UNSKEW;
        double x0 = x - (i - t);
        double y0 = y - (j - t);
        int i1 = x0 > y0 ? 1 : 0;
        int j1 = 1 - i1;
        double n0 = this.corner(i, j, x0, y0);
        double n1 = this.corner(i + i1, j + j1, x0 - i1 + UNSKEW, y0 - j1 + UNSKEW);
        double n2 = this.corner(i + 1, j + 1, x0 - 1.0D + 2.0D * UNSKEW, y0 - 1.0D + 2.0D * UNSKEW);
        return (float) (70.0D * (n0 + n1 + n2));
    }

    private double corner(int i, int j, double x, double y) {
        double t = 0.5D - x * x - y * y;
        if (t < 0.0D) return 0.0D;
        int gradient = this.permute(i + this.permute(j)) % 12;
        t *= t;
        return t * t * (GRADIENT_X[gradient] * x + GRADIENT_Y[gradient] * y);
    }

    private int permute(int i) {
        return this.permutation[i & 255] & 255;
    }
}
