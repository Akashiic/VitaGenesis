package com.akashiic.vitagenesis.nether.noise;

import com.akashiic.vitagenesis.noise.LegacyRandom;
import com.akashiic.vitagenesis.noise.XoroshiroRandom;

/**
 * 26.4 {@code WorldgenRandom} as features get it, in the Nether too: the bits come from Xoroshiro, but every draw is
 * made of them as {@link java.util.Random} does.
 */
public final class FeatureRandom extends LegacyRandom {

    private XoroshiroRandom bits;

    public FeatureRandom() {
        super(0L);
    }

    @Override
    public void setSeed(long seed) {
        super.setSeed(seed);
        this.bits = new XoroshiroRandom(seed);
    }

    @Override
    protected int next(int bits) {
        return (int) (this.bits.nextLong() >>> 64 - bits);
    }

    /** The seed of a chunk, for {@link #setFeatureSeed}; the position is the lowest block of the chunk. */
    public long setDecorationSeed(long seed, int blockX, int blockZ) {
        this.setSeed(seed);
        long a = this.nextLong() | 1L;
        long b = this.nextLong() | 1L;
        long decoration = blockX * a + blockZ * b ^ seed;
        this.setSeed(decoration);
        return decoration;
    }

    public void setFeatureSeed(long decorationSeed, int index, int step) {
        this.setSeed(decorationSeed + index + 10000 * step);
    }
}
