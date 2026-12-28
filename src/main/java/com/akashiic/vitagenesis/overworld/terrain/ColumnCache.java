package com.akashiic.vitagenesis.overworld.terrain;

import java.util.Arrays;

import com.akashiic.vitagenesis.noise.Mth;
import com.akashiic.vitagenesis.overworld.blend.Blender;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;

/**
 * What only depends on the column, at multiples of 4 blocks: the climate, the numbers the splines make of it and the
 * level of the surface. The aquifers of a chunk look at the surface 3 chunks away, so the columns are kept from one
 * chunk to the next. For one thread.
 */
public final class ColumnCache {

    /** The lowest level a surface can have, the bottom of the world of 26.4. */
    static final int LOWEST_SURFACE = OverworldChunk.MIN_Y;

    private static final int BITS = 7;
    private static final int SIZE = 1 << BITS;
    private static final int UNKNOWN = Integer.MIN_VALUE;

    private final OverworldNoises noises;
    private final TerrainShape shape;
    private final float closed;
    private final long[] keys = new long[SIZE * SIZE];
    private final Column[] columns = new Column[SIZE * SIZE];
    /** The last column asked for that is not at multiples of 4. */
    private final Column between = new Column();
    private final float[] coordinates = new float[TerrainShape.COORDINATES];
    private Blender blender = Blender.EMPTY;

    public ColumnCache(OverworldNoises noises) {
        this.noises = noises;
        this.shape = TerrainShape.of(noises.shape);
        this.closed = OverworldDensity.closed(noises.shape);
        Arrays.setAll(this.columns, i -> new Column());
        this.forget();
    }

    private void forget() {
        Arrays.fill(this.keys, 0L);
        // no column has the key of another place: 0 belongs to the first one
        this.keys[0] = 1L;
    }

    /** From now on the columns are those that a chunk with this blender sees, whatever chunk they are in. */
    public void start(Blender blender) {
        if (blender.isEmpty() && this.blender.isEmpty()) return;
        this.blender = blender;
        this.forget();
    }

    /** The column at a block, both of whose coordinates are multiples of 4. Valid until the next call. */
    public Column at(int x, int z) {
        int at = x >> 2 & SIZE - 1 | (z >> 2 & SIZE - 1) << BITS;
        long key = (long) x << 32 | z & 0xFFFFFFFFL;
        Column column = this.columns[at];
        if (this.keys[at] != key) {
            this.fill(column, x, z);
            this.keys[at] = key;
        }
        return column;
    }

    /** {@code preliminary_surface_level}: about where the ground is, to 8 blocks and without the noise. */
    public int surface(int x, int z) {
        Column column = this.at(x, z);
        if (column.surface == UNKNOWN) column.surface = this.findSurface(column.offset, column.factor);
        return column.surface;
    }

    /** {@code chunk_surface_level}: the same at any block, between those of the corners of its chunk. */
    public int smoothSurface(int x, int z) {
        int x0 = x & ~15;
        int z0 = z & ~15;
        float tx = (x & 15) / 16.0F;
        float tz = (z & 15) / 16.0F;
        float near = (1.0F - tx) * this.surface(x0, z0) + tx * this.surface(x0 + 16, z0);
        float far = (1.0F - tx) * this.surface(x0, z0 + 16) + tx * this.surface(x0 + 16, z0 + 16);
        return Mth.floor((1.0F - tz) * near + tz * far);
    }

    /** {@code overworld/offset} at any block. */
    float offsetAt(int x, int z) {
        if (((x | z) & 3) == 0) return this.at(x, z).offset;
        this.fillShape(this.between, x, z);
        return this.between.offset;
    }

    private void fill(Column column, int x, int z) {
        float[] c = this.fillShape(column, x, z);
        float jaggedness = this.shape.jaggedness.sample(c);
        if (!this.blender.isEmpty()) jaggedness = lerp(this.blender.alpha(x, z), 0.0F, jaggedness);
        float peaks = jaggedness == 0.0F ? 0.0F : this.noises.jagged.at(x, 0, z, 1500.0D, 0.0D);
        column.peaks = jaggedness * (peaks > 0.0F ? peaks : peaks * 0.5F);
        column.surface = UNKNOWN;
    }

    private float[] fillShape(Column column, int x, int z) {
        OverworldNoises n = this.noises;
        float shiftX = n.shiftX(x, z);
        float shiftZ = n.shiftZ(x, z);
        column.shiftX = shiftX;
        column.shiftZ = shiftZ;
        column.continents = n.continents(x, z, shiftX, shiftZ);
        column.erosion = n.erosion(x, z, shiftX, shiftZ);
        column.ridges = n.ridges(x, z, shiftX, shiftZ);
        float[] c = this.coordinates;
        c[TerrainShape.CONTINENTS] = column.continents;
        c[TerrainShape.EROSION] = column.erosion;
        c[TerrainShape.RIDGES] = column.ridges;
        c[TerrainShape.FOLDED_RIDGES] = TerrainShape.fold(column.ridges);
        column.offset = this.shape.offset.sample(c) + -0.50375F;
        column.factor = this.shape.factor.sample(c);
        if (!this.blender.isEmpty()) {
            float alpha = this.blender.alpha(x, z);
            column.offset = lerp(alpha, this.blender.offset(x, z), column.offset);
            column.factor = lerp(alpha, 10.0F, column.factor);
        }
        return c;
    }

    private static float lerp(float alpha, float first, float second) {
        return alpha == 0.0F ? first : alpha == 1.0F ? second : first + alpha * (second - first);
    }

    private int findSurface(float offset, float factor) {
        float upper = (0.2734375F / factor - offset) * -128.0F + 128.0F;
        int y = Mth.floor(Math.max(-40.0F, Math.min(upper, 320.0F)) / 8) * 8;
        for (; y > LOWEST_SURFACE; y -= 8) {
            float depth = (OverworldDensity.depth(y) + offset) * factor;
            float density = (depth > 0.0F ? depth : depth * 0.25F) * 4.0F + -0.703125F;
            density = OverworldDensity
                .slide(LOWEST_SURFACE, this.closed, y, Math.max(-64.0F, Math.min(density, 64.0F)));
            if (density + -0.390625F > 0.0F) break;
        }
        return Math.max(y, LOWEST_SURFACE);
    }

    /** One column; its numbers are named as the density functions of 26.4. */
    public static final class Column {

        public float shiftX;
        public float shiftZ;
        public float continents;
        public float erosion;
        public float ridges;
        public float offset;
        float factor;
        /** The jaggedness times its noise. */
        float peaks;
        private int surface;
    }
}
