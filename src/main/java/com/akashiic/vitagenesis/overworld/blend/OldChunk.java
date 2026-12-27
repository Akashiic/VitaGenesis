package com.akashiic.vitagenesis.overworld.blend;

import java.util.Arrays;

import com.akashiic.vitagenesis.noise.Mth;

/**
 * 26.4 {@code BlendingData}: what the new terrain takes over from an old chunk, in the columns of its edge that face
 * new
 * chunks. The old terrain is Y 0 to 255. Immutable.
 *
 * <p>
 * The columns are {@link #INSIDE} at x = 0 or z = 0 and the others at x = 15 or z = 15, which count as the first ones
 * of
 * the next chunk: cells of 4 blocks, 0 to 4 in both directions.
 */
final class OldChunk {

    static final float NONE = Float.MAX_VALUE;
    static final int COLUMNS = 16;
    static final int HEIGHT = 256;

    /** Sides of a chunk, as bits. */
    static final int NORTH = 1;
    static final int EAST = 1 << 1;
    static final int SOUTH = 1 << 2;
    static final int WEST = 1 << 3;
    static final int NORTH_EAST = 1 << 4;
    static final int SOUTH_EAST = 1 << 5;
    static final int SOUTH_WEST = 1 << 6;
    static final int NORTH_WEST = 1 << 7;
    /** The chunk at each side, in the order of the bits. */
    static final int[] STEP_X = { 0, 1, 0, -1, 1, 1, -1, -1 };
    static final int[] STEP_Z = { -1, 0, 1, 0, -1, 1, 1, -1 };

    /** An old chunk among old chunks. */
    static final OldChunk BURIED = new OldChunk();

    private static final int INSIDE = 7;
    private static final int LAST = 4;
    private static final int CELL_Y = 8;
    private static final int CELLS_Y = HEIGHT / CELL_Y;
    private static final float DENSITY_FACTOR = 0.1F;
    /** The cell of each column. */
    static final int[] CELL_X = new int[COLUMNS];
    static final int[] CELL_Z = new int[COLUMNS];

    static {
        for (int i = 0; i < INSIDE; i++) {
            CELL_X[i] = Math.max(0, INSIDE / 2 - i);
            CELL_Z[i] = Math.max(0, i - INSIDE / 2);
        }
        for (int i = INSIDE; i < COLUMNS; i++) {
            CELL_X[i] = LAST - Math.max(0, LAST - (i - INSIDE));
            CELL_Z[i] = LAST - Math.max(0, i - INSIDE - LAST);
        }
    }

    /** The heights of the ground, {@link #NONE} in the columns that face no new chunk. */
    final float[] heights = new float[COLUMNS];
    /** From cell 1 up, or null. */
    final float[][] densities = new float[COLUMNS][];
    final int[] biomes = new int[COLUMNS];

    private OldChunk() {
        Arrays.fill(this.heights, NONE);
    }

    /** @param newSides the sides where the chunk is not an old one */
    OldChunk(Terrain terrain, int newSides) {
        this();
        boolean north = (newSides & NORTH) != 0;
        boolean east = (newSides & EAST) != 0;
        boolean south = (newSides & SOUTH) != 0;
        boolean west = (newSides & WEST) != 0;
        if ((newSides & (NORTH | WEST | NORTH_WEST)) != 0) this.read(terrain, inside(0, 0), 0, 0);
        for (int i = 1; i < LAST; i++) {
            if (north) this.read(terrain, inside(i, 0), i * 4, 0);
            if (west) this.read(terrain, inside(0, i), 0, i * 4);
            if (east) this.read(terrain, outside(LAST, i), 15, i * 4);
        }
        if (south) for (int i = 0; i < LAST; i++) this.read(terrain, outside(i, LAST), i * 4, 15);
        if (east && (newSides & NORTH_EAST) != 0) this.read(terrain, outside(LAST, 0), 15, 0);
        if (east && south && (newSides & SOUTH_EAST) != 0) this.read(terrain, outside(LAST, LAST), 15, 15);
    }

    private static int inside(int cellX, int cellZ) {
        return INSIDE / 2 - cellX + cellZ;
    }

    private static int outside(int cellX, int cellZ) {
        return INSIDE + cellX + LAST - cellZ;
    }

    private static int column(int cellX, int cellZ) {
        if (cellX == LAST || cellZ == LAST) return outside(cellX, cellZ);
        return cellX != 0 && cellZ != 0 ? -1 : inside(cellX, cellZ);
    }

    private void read(Terrain terrain, int column, int x, int z) {
        int height = HEIGHT - 1;
        while (height > 0 && !terrain.isSurface(x, height, z)) height--;
        this.heights[column] = height;
        this.densities[column] = densities(terrain, x, z, height);
        // the column in the middle of the quart. The game takes that of the opposite edge for x = 15 and z = 15
        this.biomes[column] = terrain.biome(x & ~3 | 2, z & ~3 | 2);
    }

    private static float[] densities(Terrain terrain, int x, int z, int height) {
        float[] densities = new float[CELLS_Y];
        densities[CELLS_Y - 1] = -1.0F;
        int y = HEIGHT;
        float above = 0.0F;
        for (int i = 0; i < 7; i++) above += ground(terrain, x, --y, z);
        for (int cell = CELLS_Y - 2; cell >= 0; cell--) {
            float middle = ground(terrain, x, --y, z);
            float below = 0.0F;
            for (int i = 0; i < 7; i++) below += ground(terrain, x, --y, z);
            densities[cell] = (above + middle + below) / 15.0F;
            above = below;
        }
        // the surface comes out at its height
        int cell = Mth.floorDiv(height, CELL_Y) - 1;
        if (cell >= 0 && cell < CELLS_Y - 1) {
            float inCell = (height + 0.5F) % 8.0F / 8.0F;
            float up = (1.0F - inCell) / inCell;
            float max = Math.max(up, 1.0F) * 0.25F;
            densities[cell + 1] = -up / max;
            densities[cell] = 1.0F / max;
        }
        return densities;
    }

    private static float ground(Terrain terrain, int x, int y, int z) {
        return terrain.isGround(x, y, z) ? 1.0F : -1.0F;
    }

    float height(int cellX, int cellZ) {
        int column = column(cellX, cellZ);
        return column < 0 ? NONE : this.heights[column];
    }

    float density(int cellX, int cellY, int cellZ) {
        if (cellY == 0) return DENSITY_FACTOR;
        int column = column(cellX, cellZ);
        if (column < 0 || this.densities[column] == null || cellY < 1 || cellY > CELLS_Y) return NONE;
        return densityAt(this.densities[column], cellY);
    }

    /** @param cellY 1 to 32 */
    static float densityAt(float[] column, int cellY) {
        return column[cellY - 1] * DENSITY_FACTOR;
    }

    /** The blocks of an old chunk, at coordinates in it. */
    interface Terrain {

        /** One of the blocks that the ground ends with. */
        boolean isSurface(int x, int y, int z);

        /** Something solid that is not part of a tree. */
        boolean isGround(int x, int y, int z);

        int biome(int x, int z);
    }
}
