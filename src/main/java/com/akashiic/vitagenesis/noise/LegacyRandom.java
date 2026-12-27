package com.akashiic.vitagenesis.noise;

import java.util.Random;

/**
 * 26.4 {@code LegacyRandomSource}, which the Nether still uses ({@code legacy_random_source}). It is the generator of
 * {@link Random}, so 1.7.10 code takes it too, but without its atomic state: reseeding one instance for every position
 * costs next to nothing.
 */
public class LegacyRandom extends Random {

    private static final long MULTIPLIER = 25214903917L;
    private static final long INCREMENT = 11L;
    private static final long MASK = (1L << 48) - 1L;

    // No initializers: the constructor of Random calls setSeed before they would run
    private long state;
    private boolean gaussian;

    public LegacyRandom(long seed) {
        super(seed);
    }

    @Override
    public void setSeed(long seed) {
        this.state = (seed ^ MULTIPLIER) & MASK;
        if (this.gaussian) {
            super.setSeed(seed); // forgets the second value of the last pair
            this.gaussian = false;
        }
    }

    @Override
    protected int next(int bits) {
        this.state = this.state * MULTIPLIER + INCREMENT & MASK;
        return (int) (this.state >> 48 - bits);
    }

    @Override
    public double nextGaussian() {
        this.gaussian = true;
        return super.nextGaussian();
    }

    /** For {@link #restore}. */
    protected final long state() {
        return this.state;
    }

    /** Goes back to where it was. */
    protected final void restore(long state) {
        this.state = state;
    }

    /** {@code consumeCount}: throws away that many ints. */
    public final void skip(int count) {
        for (int i = 0; i < count; i++) this.next(32);
    }

    /** {@code WorldgenRandom.setLargeFeatureSeed}: carvers (with the world seed plus their index) and structures. */
    public final void setLargeFeatureSeed(long seed, int chunkX, int chunkZ) {
        this.setSeed(seed);
        long a = this.nextLong();
        long b = this.nextLong();
        this.setSeed(chunkX * a ^ chunkZ * b ^ seed);
    }

    public final Positional forkPositional() {
        return new Positional(this.nextLong());
    }

    /** {@code LegacyPositionalRandomFactory}. */
    public static final class Positional {

        private final long seed;

        public Positional(long seed) {
            this.seed = seed;
        }

        /** The seed of {@code at(x, y, z)}, to give to {@link #setSeed} of an instance that is kept. */
        public long seedAt(int x, int y, int z) {
            return Mth.getSeed(x, y, z) ^ this.seed;
        }

        /** Names are resource locations as text, e.g. {@code minecraft:nether_wart}. */
        public LegacyRandom fromHashOf(String name) {
            return new LegacyRandom(name.hashCode() ^ this.seed);
        }
    }
}
