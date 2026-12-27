package com.akashiic.vitagenesis.nether.noise;

/** The sine of 26.4, which rounds to the nearest entry of its table and not down, as those before it. */
public final class Sine {

    private static final double SCALE = 10430.378350470453D;
    private static final float[] TABLE = new float[65536];

    static {
        for (int i = 0; i < TABLE.length; i++) TABLE[i] = (float) Math.sin(i / SCALE);
        TABLE[0] = 0.0F;
        TABLE[16384] = 1.0F;
        TABLE[32768] = 0.0F;
        TABLE[49152] = -1.0F;
    }

    private Sine() {}

    public static float sin(double v) {
        return v >= 0.0D ? TABLE[(int) ((long) (v * SCALE + 0.5D) & 65535L)]
            : -TABLE[(int) ((long) (-v * SCALE + 0.5D) & 65535L)];
    }

    public static float cos(double v) {
        return TABLE[(int) ((long) (Math.abs(v) * SCALE + 16384.0D + 0.5D) & 65535L)];
    }
}
