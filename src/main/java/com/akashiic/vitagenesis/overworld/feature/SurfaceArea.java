package com.akashiic.vitagenesis.overworld.feature;

import java.util.Arrays;
import java.util.Random;

import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;

/**
 * The 3 x 3 chunks that the features of the middle one can read and write. It asks for a block only when a feature
 * first
 * looks at it, and keeps what is placed until the owner reads {@link #changes}. The coordinates are those of the world.
 * Outside of it everything is air, and what is placed there is lost, as a feature of the game cannot leave it either.
 */
public final class SurfaceArea {

    private static final int SIZE = 48;
    private static final int COLUMNS = SIZE * SIZE;

    final int minY;
    /** The first height above the world. */
    final int maxY;
    private final int height;
    // one more than the number of the state, 0 where the source has not been asked
    private final short[] states;
    private final long[] changed;
    private int[] changes = new int[4096];
    private int changeCount;
    private final int[][] heights = new int[Surface.values().length][COLUMNS];
    /** The first height with nothing at it or above it, with what the features placed. */
    private final int[] tops = new int[COLUMNS];
    private Source source;
    private Random random;
    private int minX;
    private int minZ;

    public SurfaceArea(int minY, int maxY) {
        this.minY = minY;
        this.maxY = maxY;
        this.height = maxY - minY;
        this.states = new short[COLUMNS * this.height];
        this.changed = new long[(this.states.length >> 6) + 1];
    }

    /**
     * Starts over at another chunk, the middle one.
     *
     * @param random {@code WorldGenRegion.getRandom}, which the features do not draw from, but some blocks do
     */
    public void reset(int chunkX, int chunkZ, Source source, Random random) {
        Arrays.fill(this.states, (short) 0);
        for (int i = 0; i < this.changeCount; i++) this.changed[this.changes[i] >> 6] = 0L;
        this.changeCount = 0;
        for (int[] heights : this.heights) Arrays.fill(heights, Integer.MIN_VALUE);
        Arrays.fill(this.tops, Integer.MIN_VALUE);
        this.minX = chunkX - 1 << 4;
        this.minZ = chunkZ - 1 << 4;
        this.source = source;
        this.random = random;
    }

    Random random() {
        return this.random;
    }

    private boolean contains(int x, int z) {
        return x >= this.minX && x < this.minX + SIZE && z >= this.minZ && z < this.minZ + SIZE;
    }

    State get(int x, int y, int z) {
        if (y < this.minY || y >= this.maxY || !this.contains(x, z)) return State.AIR;
        int i = this.index(x, y, z);
        short state = this.states[i];
        if (state != 0) return State.of(state - 1);
        State read = this.source.state(x, y, z);
        this.states[i] = (short) (read.id + 1);
        return read;
    }

    State get(Pos pos) {
        return this.get(pos.x, pos.y, pos.z);
    }

    boolean isAir(Pos pos) {
        return this.get(pos)
            .isAir();
    }

    boolean has(long trait, Pos pos) {
        return this.get(pos)
            .has(trait);
    }

    /** Null where the biome is of another mod. */
    OverworldBiome biome(Pos pos) {
        return this.source.biome(pos.x, pos.y, pos.z);
    }

    /** Does nothing where something stands that is not of the terrain of 26.4, such as the blocks of a structure. */
    void set(Pos pos, State state) {
        if (pos.y < this.minY || pos.y >= this.maxY || !this.contains(pos.x, pos.z)) return;
        State old = this.get(pos);
        if (old == state || old.has(Traits.PROTECTED)) return;
        int i = this.index(pos.x, pos.y, pos.z);
        this.states[i] = (short) (state.id + 1);
        this.updateHeights(pos, state);
        long bit = 1L << i;
        if ((this.changed[i >> 6] & bit) != 0L) return;
        this.changed[i >> 6] |= bit;
        if (this.changeCount == this.changes.length) this.changes = Arrays.copyOf(this.changes, this.changeCount * 2);
        this.changes[this.changeCount++] = i;
    }

    /** The first height above the blocks that {@code surface} counts; {@link #minY} in an empty column. */
    int height(Surface surface, int x, int z) {
        if (!this.contains(x, z)) return this.minY;
        int[] heights = this.heights[surface.ordinal()];
        int column = this.column(x, z);
        int height = heights[column];
        if (height != Integer.MIN_VALUE) return height;
        if (surface.isOfTerrain) height = this.source.terrainHeight(surface == Surface.OCEAN_FLOOR_WG, x, z);
        else height = this.scan(surface, x, this.top(column, x, z) - 1, z);
        return heights[column] = height;
    }

    private int top(int column, int x, int z) {
        if (this.tops[column] == Integer.MIN_VALUE) this.tops[column] = Math.min(this.maxY, this.source.top(x, z));
        return this.tops[column];
    }

    private int scan(Surface surface, int x, int from, int z) {
        int y = from;
        while (y >= this.minY && !surface.counts(this.get(x, y, z))) y--;
        return y + 1;
    }

    private void updateHeights(Pos pos, State state) {
        int column = this.column(pos.x, pos.z);
        if (!state.isAir() && pos.y >= this.top(column, pos.x, pos.z)) this.tops[column] = pos.y + 1;
        for (Surface surface : Surface.LIVE) {
            int[] heights = this.heights[surface.ordinal()];
            int height = heights[column];
            if (height == Integer.MIN_VALUE) continue;
            if (surface.counts(state)) {
                if (pos.y >= height) heights[column] = pos.y + 1;
            } else if (pos.y == height - 1) heights[column] = this.scan(surface, pos.x, pos.y - 1, pos.z);
        }
    }

    /** Each position that a feature wrote, once. */
    public void changes(Visitor visitor) {
        for (int n = 0; n < this.changeCount; n++) {
            int i = this.changes[n];
            int column = i / this.height;
            visitor.block(
                this.minX + column / SIZE,
                this.minY + i % this.height,
                this.minZ + column % SIZE,
                State.of(this.states[i] - 1));
        }
    }

    private int column(int x, int z) {
        return (x - this.minX) * SIZE + z - this.minZ;
    }

    private int index(int x, int y, int z) {
        return this.column(x, z) * this.height + y - this.minY;
    }

    /** The world before the features. */
    public interface Source {

        State state(int x, int y, int z);

        /** A height with nothing but air at it and above it. */
        int top(int x, int z);

        /**
         * {@code WORLD_SURFACE_WG} and {@code OCEAN_FLOOR_WG}: the first height above the blocks of the terrain as it
         * was before any feature.
         *
         * @param floor whether water does not count
         */
        int terrainHeight(boolean floor, int x, int z);

        /** Null where the biome is of another mod. */
        OverworldBiome biome(int x, int y, int z);
    }

    public interface Visitor {

        void block(int x, int y, int z, State state);
    }
}
