package com.akashiic.vitagenesis.nether.feature;

import java.util.Arrays;

import com.akashiic.vitagenesis.nether.terrain.NetherChunk;

/**
 * The 3 x 3 chunks that the features of the middle one can read and write. It asks for a block only when a feature
 * first
 * looks at it, and keeps what is placed until the owner reads {@link #changes}. The coordinates are those of the world.
 */
public final class FeatureArea {

    private static final int SIZE = 48;
    private static final int HEIGHT = 256;
    private static final byte UNKNOWN = -1;

    private final byte[] blocks = new byte[SIZE * SIZE * HEIGHT];
    private final long[] changed = new long[blocks.length >> 6];
    private int[] changes = new int[4096];
    private int changeCount;
    private int[] springs = new int[64];
    private int springCount;
    private Source source;
    private int minX;
    private int minZ;

    /** Starts over at another chunk, the middle one. */
    public void reset(int chunkX, int chunkZ, Source source) {
        Arrays.fill(this.blocks, UNKNOWN);
        for (int i = 0; i < this.changeCount; i++) this.changed[this.changes[i] >> 6] = 0L;
        this.changeCount = 0;
        this.springCount = 0;
        this.minX = chunkX - 1 << 4;
        this.minZ = chunkZ - 1 << 4;
        this.source = source;
    }

    public byte get(int x, int y, int z) {
        if ((y & -HEIGHT) != 0) return NetherChunk.AIR;
        int i = this.index(x, y, z);
        byte block = this.blocks[i];
        if (block == UNKNOWN) this.blocks[i] = block = this.source.block(x, y, z);
        return block;
    }

    boolean isAir(int x, int y, int z) {
        return this.get(x, y, z) == NetherChunk.AIR;
    }

    boolean is(long set, int x, int y, int z) {
        return FeatureBlocks.in(set, this.get(x, y, z));
    }

    /** Does nothing where something stands that is not of the Nether of 26.4, such as the blocks of a fortress. */
    void set(int x, int y, int z, byte block) {
        if ((y & -HEIGHT) != 0 || this.is(FeatureBlocks.FOREIGNERS, x, y, z)) return;
        int i = this.index(x, y, z);
        this.blocks[i] = block;
        long bit = 1L << i;
        if ((this.changed[i >> 6] & bit) != 0L) return;
        this.changed[i >> 6] |= bit;
        if (this.changeCount == this.changes.length) this.changes = Arrays.copyOf(this.changes, this.changeCount * 2);
        this.changes[this.changeCount++] = i;
    }

    /** Lava that is to flow once the world runs. */
    void setSpring(int x, int y, int z) {
        this.set(x, y, z, NetherChunk.LAVA);
        if (this.springCount == this.springs.length) this.springs = Arrays.copyOf(this.springs, this.springCount * 2);
        this.springs[this.springCount++] = this.index(x, y, z);
    }

    /** Each position that a feature wrote, once. */
    public void changes(Visitor visitor) {
        this.visit(this.changes, this.changeCount, visitor);
    }

    /** Hands over what is placed so far, for somebody else to go on in the middle chunk, which is then read again. */
    public void pause(Visitor visitor, Runnable other) {
        this.changes(visitor);
        for (int i = 0; i < this.changeCount; i++) this.changed[this.changes[i] >> 6] = 0L;
        this.changeCount = 0;
        other.run();
        for (int x = SIZE / 3; x < SIZE / 3 * 2; x++) {
            int from = (x * SIZE + SIZE / 3) * HEIGHT;
            Arrays.fill(this.blocks, from, from + SIZE / 3 * HEIGHT, UNKNOWN);
        }
    }

    /** The positions of the springs; a later feature may have put something else there. */
    public void springs(Visitor visitor) {
        this.visit(this.springs, this.springCount, visitor);
    }

    private void visit(int[] indices, int count, Visitor visitor) {
        for (int n = 0; n < count; n++) {
            int i = indices[n];
            visitor.block(this.minX + (i >> 8) / SIZE, i & HEIGHT - 1, this.minZ + (i >> 8) % SIZE, this.blocks[i]);
        }
    }

    private int index(int x, int y, int z) {
        return ((x - this.minX) * SIZE + z - this.minZ) << 8 | y;
    }

    /** The world before the features. */
    public interface Source {

        /** @param y 0 to 255 */
        byte block(int x, int y, int z);
    }

    public interface Visitor {

        void block(int x, int y, int z, byte block);
    }
}
