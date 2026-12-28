package com.akashiic.vitagenesis.overworld.biome;

import java.util.Arrays;

import com.akashiic.vitagenesis.noise.BiomeZoom;
import com.akashiic.vitagenesis.overworld.blend.Blender;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;
import com.akashiic.vitagenesis.overworld.terrain.ColumnCache;
import com.akashiic.vitagenesis.overworld.terrain.OverworldChunk;
import com.akashiic.vitagenesis.overworld.terrain.OverworldDensity;

/**
 * The biomes of the overworld of 26.4 for one world seed: {@code MultiNoiseBiomeSource} with the preset of the
 * overworld, and {@code BiomeManager}, which bends the borders of its cells of 4 blocks. Equal to the game at every
 * block ({@code tools/parity}). Immutable, but {@link ColumnCache} is for one thread.
 */
public final class OverworldBiomes {

    private static final int SIZE = 6;
    private static final int MIN_CELL_Y = BiomeZoom.cell(OverworldChunk.MIN_Y);
    /** Where the world of 26.4 ends, above this one: features ask for biomes there. */
    private static final int TOP = 320;
    /** The cells of the world of 26.4. Blocks at its ends that look for others get these. */
    private static final int BOTTOM_CELL_Y = OverworldChunk.MIN_Y >> 2;
    private static final int TOP_CELL_Y = TOP - 1 >> 2;
    private static final int SIZE_Y = TOP_CELL_Y + 2 - MIN_CELL_Y;

    /** Continents just behind the coast, and ridges just above the valleys. */
    private static final float NEAR_INLAND = -0.04F;
    private static final float LOW_GROUND = 0.1F;

    private final OverworldNoises noises;
    private final BiomeZoom zoom;

    public OverworldBiomes(long seed, OverworldNoises noises) {
        this.noises = noises;
        this.zoom = new BiomeZoom(seed);
    }

    /** The biome of a cell of 4 blocks, by the coordinates of the cell. */
    public OverworldBiome cell(ColumnCache columns, int cellX, int cellY, int cellZ) {
        return this.cell(columns, cellX, cellY, cellZ, null);
    }

    /** @param last what the search before gave, or null: 26.4 stays with it where two biomes are as near */
    public OverworldBiome cell(ColumnCache columns, int cellX, int cellY, int cellZ, OverworldBiome last) {
        BiomeTable.Column biomes = new BiomeTable.Column();
        float offset = this.find(columns, cellX, cellZ, biomes);
        return OverworldBiome.of(biomes.at(depth(cellY, offset), last == null ? -1 : (byte) last.ordinal()));
    }

    /** The biome of the ground of a cell, never one of a cave. */
    public OverworldBiome surface(ColumnCache columns, int cellX, int cellZ) {
        BiomeTable.Column biomes = new BiomeTable.Column();
        this.find(columns, cellX, cellZ, biomes);
        return OverworldBiome.of(biomes.surface);
    }

    /**
     * The biome at the surface of a cell if there was no river or beach: that of the ground next to it, with the same
     * climate.
     */
    public OverworldBiome land(ColumnCache columns, int cellX, int cellZ, OverworldBiome instead) {
        int x = cellX << 2;
        int z = cellZ << 2;
        ColumnCache.Column column = columns.at(x, z);
        BiomeTable.Column biomes = new BiomeTable.Column();
        BiomeTable.find(
            BiomeTable.quantize(this.noises.temperature(x, z, column.shiftX, column.shiftZ)),
            BiomeTable.quantize(this.noises.vegetation(x, z, column.shiftX, column.shiftZ)),
            BiomeTable.quantize(instead == OverworldBiome.RIVER ? column.continents : NEAR_INLAND),
            BiomeTable.quantize(column.erosion),
            BiomeTable.quantize(column.ridges < 0.0F ? -LOW_GROUND : LOW_GROUND),
            biomes);
        return OverworldBiome.of(biomes.at(0));
    }

    /** What the biomes of the old terrain are here. */
    public interface OldBiomes {

        /** @return the biome of 26.4 that has the same ground, or null */
        OverworldBiome official(int id);
    }

    public Area chunk(ColumnCache columns, int chunkX, int chunkZ) {
        return this.chunk(columns, chunkX, chunkZ, Blender.EMPTY, id -> null);
    }

    /** @param blender what leads over to old terrain, whose biomes reach into the chunk */
    public Area chunk(ColumnCache columns, int chunkX, int chunkZ, Blender blender, OldBiomes oldBiomes) {
        columns.start(blender);
        return new Area(columns, chunkX, chunkZ, blender, oldBiomes);
    }

    private float find(ColumnCache columns, int cellX, int cellZ, BiomeTable.Column biomes) {
        int x = cellX << 2;
        int z = cellZ << 2;
        ColumnCache.Column column = columns.at(x, z);
        BiomeTable.find(
            BiomeTable.quantize(this.noises.temperature(x, z, column.shiftX, column.shiftZ)),
            BiomeTable.quantize(this.noises.vegetation(x, z, column.shiftX, column.shiftZ)),
            BiomeTable.quantize(column.continents),
            BiomeTable.quantize(column.erosion),
            BiomeTable.quantize(column.ridges),
            biomes);
        return column.offset;
    }

    private static int depth(int cellY, float offset) {
        return BiomeTable.quantize(OverworldDensity.depth(cellY << 2) + offset);
    }

    /** The biomes of the blocks of one chunk. */
    public final class Area {

        public final int chunkX;
        public final int chunkZ;
        public final Blender blender;
        private final int cellX;
        private final int cellZ;
        private final byte[] cells = new byte[SIZE * SIZE * SIZE_Y];
        private final byte[] surfaces = new byte[SIZE * SIZE];
        /** The ids of the biomes that come from old terrain, or -1; null if there are none. */
        private int[] old;
        private long present;

        private Area(ColumnCache columns, int chunkX, int chunkZ, Blender blender, OldBiomes oldBiomes) {
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.blender = blender;
            this.cellX = BiomeZoom.cell(chunkX << 4);
            this.cellZ = BiomeZoom.cell(chunkZ << 4);
            BiomeTable.Column biomes = new BiomeTable.Column();
            for (int x = 0; x < SIZE; x++) {
                for (int z = 0; z < SIZE; z++) {
                    float offset = OverworldBiomes.this.find(columns, this.cellX + x, this.cellZ + z, biomes);
                    int at = (x * SIZE + z) * SIZE_Y;
                    this.surfaces[x * SIZE + z] = biomes.surface;
                    for (int y = 0; y < SIZE_Y; y++) {
                        int cellY = Math.min(Math.max(MIN_CELL_Y + y, BOTTOM_CELL_Y), TOP_CELL_Y);
                        byte biome = biomes.at(depth(cellY, offset));
                        this.cells[at + y] = biome;
                        this.present |= 1L << biome;
                    }
                    // the old terrain says the same at each of its heights
                    int id = blender.biome(this.cellX + x, 0, this.cellZ + z);
                    if (id >= 0) this.setOld(at, id, oldBiomes.official(id));
                }
            }
        }

        private void setOld(int at, int id, OverworldBiome official) {
            if (this.old == null) {
                this.old = new int[this.cells.length];
                Arrays.fill(this.old, -1);
            }
            int from = at - MIN_CELL_Y;
            Arrays.fill(this.old, from, at + SIZE_Y, id);
            if (official == null) return;
            Arrays.fill(this.cells, from, at + SIZE_Y, (byte) official.ordinal());
            this.surfaces[at / SIZE_Y] = (byte) official.ordinal();
            this.present |= 1L << official.ordinal();
        }

        /** Whether some of its blocks can have one of the biomes of {@link #mask}. */
        public boolean hasAny(long mask) {
            return (this.present & mask) != 0L;
        }

        /** The biomes that some of its blocks can have, one bit for each ordinal. */
        public long present() {
            return this.present;
        }

        public OverworldBiome at(int x, int y, int z) {
            return OverworldBiome.of(this.cells[this.cell(x, y, z)]);
        }

        /**
         * The biome of the ground of a column, never one of a cave. The high mountains of an amplified world have cave
         * biomes up to the top of the world.
         */
        public OverworldBiome surface(int x, int z) {
            return OverworldBiome.of(this.surfaces[this.cell(x, TOP - 1, z) / SIZE_Y]);
        }

        /** The id of the biome of old terrain that is the one of a block, or -1. */
        public int oldAt(int x, int y, int z) {
            return this.old == null ? -1 : this.old[this.cell(x, y, z)];
        }

        /** Which of the cells around a block gives it its biome. Outside the world of 26.4 all is as at its ends. */
        private int cell(int x, int y, int z) {
            int cellY = Math.min(Math.max(BiomeZoom.cell(y) - MIN_CELL_Y, 0), SIZE_Y - 1);
            int up = BiomeZoom.cell(y) < MIN_CELL_Y || cellY == SIZE_Y - 1 ? 0 : 1;
            int at = ((BiomeZoom.cell(x) - this.cellX) * SIZE + BiomeZoom.cell(z) - this.cellZ) * SIZE_Y + cellY;
            byte[] c = this.cells;
            byte biome = c[at];
            int far = at + SIZE * SIZE_Y;
            if (this.old != null || biome != c[at + up]
                || biome != c[at + SIZE_Y]
                || biome != c[at + SIZE_Y + up]
                || biome != c[far]
                || biome != c[far + up]
                || biome != c[far + SIZE_Y]
                || biome != c[far + SIZE_Y + up]) {
                int nearest = OverworldBiomes.this.zoom.nearest(x, y, z);
                return ((nearest & 4) == 0 ? at : far) + (nearest & 1) * SIZE_Y + (nearest >> 1 & 1) * up;
            }
            return at;
        }
    }

    public static long mask(OverworldBiome... biomes) {
        long mask = 0L;
        for (OverworldBiome biome : biomes) mask |= 1L << biome.ordinal();
        return mask;
    }
}
