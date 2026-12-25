package com.akashiic.vitagenesis.structure;

/** Integer maths of the game that seeds depend on. */
final class Mth {

    private Mth() {}

    /** Seed of the random of a block position. */
    static long seed(int x, int y, int z) {
        long l = (long) (x * 3129871) ^ z * 116129781L ^ y;
        l = l * l * 42317861L + l * 11L;
        return l >> 16;
    }

    static float inverseLerp(float v, float from, float to) {
        return (v - from) / (to - from);
    }

    static float clampedLerp(float t, float from, float to) {
        return t < 0.0F ? from : t > 1.0F ? to : from + t * (to - from);
    }
}
