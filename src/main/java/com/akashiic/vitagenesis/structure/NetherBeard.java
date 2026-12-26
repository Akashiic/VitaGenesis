package com.akashiic.vitagenesis.structure;

/** How the fossils around a chunk raise the ground they lie on ({@code Beardifier} with {@code beard_thin}). */
public final class NetherBeard {

    NetherBeard() {}

    /** To be added to the final density of a block, after the interpolation and the squeeze. */
    public float density(int x, int y, int z) {
        return 0.0F;
    }
}
