package com.akashiic.vitagenesis.overworld.blend;

import java.util.Arrays;

import com.akashiic.vitagenesis.noise.FloatNoise;
import com.akashiic.vitagenesis.noise.XoroshiroRandom;

/**
 * 26.4 {@code Blender}: leads the terrain of one new chunk over to the old chunks around it. The numbers are those of
 * the game bit by bit ({@code tools/parity}), so the old columns are added up in its order, that of a hash map. For one
 * thread.
 */
public final class Blender {

    /** No old chunk is near: everything stays as the noise makes it. */
    public static final Blender EMPTY = new Blender(0, 0, new int[0], new OldChunk[0]);

    /** How far the heights of an old chunk reach, in chunks. */
    static final int RADIUS = 7;
    static final int SIZE = 2 * RADIUS + 1;
    private static final int MOST_DISTANCE_SQUARED = (RADIUS + 1) * (RADIUS + 1);

    /** The same in cells of 4 blocks. */
    private static final int HEIGHT_RANGE = 27;
    private static final int DENSITY_RANGE_SQUARED = 4;
    private static final int OLD_CELLS_Y = OldChunk.HEIGHT / 8;
    private static final int OLD_QUARTS_Y = OldChunk.HEIGHT / 4;

    /** By the square of the distance in cells. */
    private static final float[] DISTANCES = new float[HEIGHT_RANGE * HEIGHT_RANGE + 1];
    private static final double[] WEIGHTS = new double[DISTANCES.length];

    static {
        for (int i = 0; i < DISTANCES.length; i++) {
            DISTANCES[i] = (float) Math.sqrt(i);
            double d = DISTANCES[i];
            WEIGHTS[i] = 1.0D / (d * d * d * d);
        }
    }

    /** {@code NoiseData.DEFAULT_SHIFT}: the same in every world. */
    private static final FloatNoise SHIFT = new FloatNoise(
        new XoroshiroRandom(42L),
        -3,
        0.9381732587751005D,
        1.0D,
        1.0D,
        1.0D,
        0.0D);

    /** The cells whose offset is kept: the chunk and the 4 around it. */
    private static final int MARGIN = 16;
    private static final int KEPT = 4 + 2 * MARGIN;

    private final int chunkX;
    private final int chunkZ;
    /** By x and z from the corner of the area. */
    private final OldChunk[] area;
    /** The columns with a height, in the order of the game. */
    private final int[] cellsX;
    private final int[] cellsZ;
    private final float[] heights;
    private final int[] biomes;
    /** Those of the chunks that touch this one; their order is another. */
    private final int[] nearX;
    private final int[] nearZ;
    private final float[][] nearDensities;

    private final float[] alphas;
    private final float[] offsets;
    /** The columns that have a say in the density of the column {@link #lastX}, {@link #lastZ}. */
    private final float[][] says;
    private final int[] saysDistance;
    private int saysCount;
    private int lastX = Integer.MIN_VALUE;
    private int lastZ;

    /**
     * @param places where in the area each old chunk is, as {@link #place}, in ascending order
     */
    Blender(int chunkX, int chunkZ, int[] places, OldChunk[] chunks) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        int count = places.length;
        this.area = new OldChunk[count == 0 ? 0 : SIZE * SIZE];
        long[] keys = new long[count];
        long[] nearKeys = new long[count];
        int near = 0;
        for (int i = 0; i < count; i++) {
            int x = places[i] / SIZE - RADIUS;
            int z = places[i] % SIZE - RADIUS;
            this.area[places[i]] = chunks[i];
            keys[i] = key(chunkX + x, chunkZ + z);
            if (Math.abs(x) <= 1 && Math.abs(z) <= 1) nearKeys[near++] = keys[i];
        }

        int[] cellsX = new int[count * OldChunk.COLUMNS];
        int[] cellsZ = new int[cellsX.length];
        float[] heights = new float[cellsX.length];
        int[] biomes = new int[cellsX.length];
        int columns = 0;
        for (long key : inMapOrder(keys)) {
            OldChunk chunk = this.at((int) key, (int) (key >> 32));
            for (int i = 0; i < OldChunk.COLUMNS; i++) {
                if (chunk.heights[i] == OldChunk.NONE) continue;
                cellsX[columns] = ((int) key << 2) + OldChunk.CELL_X[i];
                cellsZ[columns] = ((int) (key >> 32) << 2) + OldChunk.CELL_Z[i];
                heights[columns] = chunk.heights[i];
                biomes[columns++] = chunk.biomes[i];
            }
        }
        this.cellsX = Arrays.copyOf(cellsX, columns);
        this.cellsZ = Arrays.copyOf(cellsZ, columns);
        this.heights = Arrays.copyOf(heights, columns);
        this.biomes = Arrays.copyOf(biomes, columns);

        int[] nearX = new int[near * OldChunk.COLUMNS];
        int[] nearZ = new int[nearX.length];
        float[][] densities = new float[nearX.length][];
        columns = 0;
        for (long key : inMapOrder(Arrays.copyOf(nearKeys, near))) {
            OldChunk chunk = this.at((int) key, (int) (key >> 32));
            for (int i = 0; i < OldChunk.COLUMNS; i++) {
                if (chunk.densities[i] == null) continue;
                nearX[columns] = ((int) key << 2) + OldChunk.CELL_X[i];
                nearZ[columns] = ((int) (key >> 32) << 2) + OldChunk.CELL_Z[i];
                densities[columns++] = chunk.densities[i];
            }
        }
        this.nearX = Arrays.copyOf(nearX, columns);
        this.nearZ = Arrays.copyOf(nearZ, columns);
        this.nearDensities = Arrays.copyOf(densities, columns);
        this.says = new float[columns][];
        this.saysDistance = new int[columns];

        this.alphas = new float[count == 0 ? 0 : KEPT * KEPT];
        this.offsets = new float[this.alphas.length];
        Arrays.fill(this.alphas, Float.NaN);
    }

    /** Where in the area a chunk is, by its distance from the middle, or -1 if it is too far away to matter. */
    static int place(int dx, int dz) {
        return dx * dx + dz * dz > MOST_DISTANCE_SQUARED ? -1 : (dx + RADIUS) * SIZE + dz + RADIUS;
    }

    private static long key(int chunkX, int chunkZ) {
        return chunkX & 0xFFFFFFFFL | (chunkZ & 0xFFFFFFFFL) << 32;
    }

    /** The order in which {@code Long2ObjectOpenHashMap} gives back the keys that were put into it in this order. */
    static long[] inMapOrder(long[] keys) {
        long[] table = new long[32];
        boolean zero = false;
        int size = 0;
        for (long key : keys) {
            if (key == 0L) zero = true;
            else insert(table, key);
            if (size++ < table.length / 4 * 3) continue;
            long[] larger = new long[table.length * 2];
            for (int i = table.length - 1; i >= 0; i--) if (table[i] != 0L) insert(larger, table[i]);
            table = larger;
        }
        long[] ordered = new long[size];
        int next = zero ? 1 : 0;
        for (int i = table.length - 1; i >= 0; i--) if (table[i] != 0L) ordered[next++] = table[i];
        return ordered;
    }

    private static void insert(long[] table, long key) {
        long hash = key * -7046029254386353131L;
        hash ^= hash >>> 32;
        int i = (int) (hash ^ hash >>> 16) & table.length - 1;
        while (table[i] != 0L) i = i + 1 & table.length - 1;
        table[i] = key;
    }

    private OldChunk at(int x, int z) {
        int dx = x - this.chunkX + RADIUS;
        int dz = z - this.chunkZ + RADIUS;
        return dx < 0 || dz < 0 || dx >= SIZE || dz >= SIZE ? null : this.area[dx * SIZE + dz];
    }

    public boolean isEmpty() {
        return this.area.length == 0;
    }

    /**
     * {@code blend_alpha} at a block, in this chunk or outside of it: how much of the offset, the factor and the
     * jaggedness is that of the noise. The rest is {@link #offset}, 10 and 0.
     */
    public float alpha(int blockX, int blockZ) {
        if (this.isEmpty()) return 1.0F;
        int at = this.kept(blockX >> 2, blockZ >> 2);
        return at < 0 ? (float) this.blend(blockX >> 2, blockZ >> 2, true) : this.alphas[at];
    }

    /** {@code blend_offset} at a block: the offset that puts the ground at the height of the old one. */
    public float offset(int blockX, int blockZ) {
        if (this.isEmpty()) return 0.0F;
        int at = this.kept(blockX >> 2, blockZ >> 2);
        return at < 0 ? (float) this.blend(blockX >> 2, blockZ >> 2, false) : this.offsets[at];
    }

    private int kept(int cellX, int cellZ) {
        int x = cellX - (this.chunkX << 2) + MARGIN;
        int z = cellZ - (this.chunkZ << 2) + MARGIN;
        if (x < 0 || z < 0 || x >= KEPT || z >= KEPT) return -1;
        int at = x * KEPT + z;
        if (Float.isNaN(this.alphas[at])) {
            this.offsets[at] = (float) this.blend(cellX, cellZ, false);
            this.alphas[at] = (float) this.blend(cellX, cellZ, true);
        }
        return at;
    }

    private double blend(int cellX, int cellZ, boolean alpha) {
        float fixed = this.fixed(cellX, 0, cellZ, false);
        if (fixed != OldChunk.NONE) return alpha ? 0.0D : heightToOffset(fixed);
        double weights = 0.0D;
        double total = 0.0D;
        int closest = Integer.MAX_VALUE;
        for (int i = 0; i < this.heights.length; i++) {
            int dx = cellX - this.cellsX[i];
            int dz = cellZ - this.cellsZ[i];
            // beyond the range either way, and the square would overflow far away
            if (dx > HEIGHT_RANGE || dx < -HEIGHT_RANGE || dz > HEIGHT_RANGE || dz < -HEIGHT_RANGE) continue;
            int distance = dx * dx + dz * dz;
            if (distance > HEIGHT_RANGE * HEIGHT_RANGE) continue;
            closest = Math.min(closest, distance);
            double weight = WEIGHTS[distance];
            total += this.heights[i] * weight;
            weights += weight;
        }
        if (closest == Integer.MAX_VALUE) return alpha ? 1.0D : 0.0D;
        if (!alpha) return heightToOffset(total / weights);
        double a = Math.min((double) DISTANCES[closest] / (HEIGHT_RANGE + 1), 1.0D);
        return 3.0D * a * a - 2.0D * a * a * a;
    }

    private static double heightToOffset(double height) {
        double y = height + 0.5D;
        double inCell = (y % 8.0D + 8.0D) % 8.0D;
        return (32.0D * (y - 128.0D) - 3.0D * (y - 120.0D) * inCell + 3.0D * inCell * inCell)
            / (128.0D * (32.0D - 3.0D * inCell));
    }

    /**
     * {@code blend_density}: the density at a corner of the cells of 4 x 8 x 4 blocks, before it is scaled and
     * interpolated.
     */
    public float density(int blockX, int blockY, int blockZ, float noise) {
        if (this.isEmpty()) return noise;
        int cellX = blockX >> 2;
        int cellY = blockY / 8;
        int cellZ = blockZ >> 2;
        float fixed = this.fixed(cellX, cellY, cellZ, true);
        if (fixed != OldChunk.NONE) return fixed;
        if (cellX != this.lastX || cellZ != this.lastZ) this.findSays(cellX, cellZ);
        int fromY = Math.max(1, cellY - 1);
        int toY = Math.min(OLD_CELLS_Y, cellY);
        double weights = 0.0D;
        double total = 0.0D;
        int closest = Integer.MAX_VALUE;
        for (int i = 0; i < this.saysCount; i++) {
            for (int y = fromY; y <= toY; y++) {
                int dy = (cellY - y) * 2;
                int distance = this.saysDistance[i] + dy * dy;
                if (distance > DENSITY_RANGE_SQUARED) continue;
                closest = Math.min(closest, distance);
                double weight = WEIGHTS[distance];
                total += OldChunk.densityAt(this.says[i], y) * weight;
                weights += weight;
            }
        }
        if (closest == Integer.MAX_VALUE) return noise;
        double average = total / weights;
        double alpha = Math.min(DISTANCES[closest] / 3.0D, 1.0D);
        return (float) (average + alpha * (noise - average));
    }

    private void findSays(int cellX, int cellZ) {
        this.lastX = cellX;
        this.lastZ = cellZ;
        this.saysCount = 0;
        for (int i = 0; i < this.nearDensities.length; i++) {
            int dx = cellX - this.nearX[i];
            int dz = cellZ - this.nearZ[i];
            if (dx > 2 || dx < -2 || dz > 2 || dz < -2 || dx * dx + dz * dz > DENSITY_RANGE_SQUARED) continue;
            this.says[this.saysCount] = this.nearDensities[i];
            this.saysDistance[this.saysCount++] = dx * dx + dz * dz;
        }
    }

    /** The height or density of the old terrain itself; its last columns are the first ones of the next chunk. */
    private float fixed(int cellX, int cellY, int cellZ, boolean density) {
        int x = cellX >> 2;
        int z = cellZ >> 2;
        boolean firstX = (cellX & 3) == 0;
        boolean firstZ = (cellZ & 3) == 0;
        float value = this.fixed(x, z, cellX, cellY, cellZ, density);
        if (value == OldChunk.NONE && firstX && firstZ) {
            value = this.fixed(x - 1, z - 1, cellX, cellY, cellZ, density);
        }
        if (value == OldChunk.NONE && firstX) value = this.fixed(x - 1, z, cellX, cellY, cellZ, density);
        if (value == OldChunk.NONE && firstZ) value = this.fixed(x, z - 1, cellX, cellY, cellZ, density);
        return value;
    }

    private float fixed(int chunkX, int chunkZ, int cellX, int cellY, int cellZ, boolean density) {
        OldChunk chunk = this.at(chunkX, chunkZ);
        if (chunk == null) return OldChunk.NONE;
        int x = cellX - (chunkX << 2);
        int z = cellZ - (chunkZ << 2);
        return density ? chunk.density(x, cellY, z) : chunk.height(x, z);
    }

    /** The id of the biome that an old chunk has here, in quarts, or -1 where the noise chooses. */
    public int biome(int quartX, int quartY, int quartZ) {
        if (quartY < 0 || quartY >= OLD_QUARTS_Y) return -1;
        int closest = HEIGHT_RANGE * HEIGHT_RANGE + 1;
        int biome = -1;
        for (int i = 0; i < this.biomes.length; i++) {
            int dx = quartX - this.cellsX[i];
            int dz = quartZ - this.cellsZ[i];
            if (dx > HEIGHT_RANGE || dx < -HEIGHT_RANGE || dz > HEIGHT_RANGE || dz < -HEIGHT_RANGE) continue;
            int distance = dx * dx + dz * dz;
            if (distance >= closest) continue;
            closest = distance;
            biome = this.biomes[i];
        }
        if (biome < 0) return -1;
        float shift = SHIFT.get(quartX, 0.0D, quartZ) * 12.0F;
        return (DISTANCES[closest] + shift) / (HEIGHT_RANGE + 1) > 0.5F ? -1 : biome;
    }

    /**
     * Whether carvers leave a block alone because the old terrain is too close: a cave would end there as if cut off,
     * or open the side of an old lake.
     *
     * <p>
     * 26.4.1 has this the wrong way round: since its carvers write to a mask, it keeps what they carve only where this
     * is true, and a chunk next to old terrain has no caves but there.
     *
     * @param x in the chunk, 0 to 15
     * @param z in the chunk, 0 to 15
     */
    public boolean blocksCarver(int x, int y, int z) {
        if (this.nearDensities.length == 0) return false;
        double dx = x + 0.5D + SHIFT.get(x, y, z) * 4.0F;
        double dy = y + 0.5D + SHIFT.get(y, z, x) * 4.0F;
        double dz = z + 0.5D + SHIFT.get(z, x, y) * 4.0F;
        double radiusY = OldChunk.HEIGHT / 2.0D;
        double outsideY = Math.max(0.0D, Math.abs(dy - radiusY) - radiusY);
        for (int side = 0; side < OldChunk.STEP_X.length; side++) {
            int stepX = OldChunk.STEP_X[side];
            int stepZ = OldChunk.STEP_Z[side];
            if (this.at(this.chunkX + stepX, this.chunkZ + stepZ) == null) continue;
            double outsideX = Math.max(0.0D, Math.abs(dx - 8.0D - stepX * 16) - 8.0D);
            double outsideZ = Math.max(0.0D, Math.abs(dz - 8.0D - stepZ * 16) - 8.0D);
            if (Math.sqrt(outsideX * outsideX + outsideY * outsideY + outsideZ * outsideZ) < 4.0D) return true;
        }
        return false;
    }
}
