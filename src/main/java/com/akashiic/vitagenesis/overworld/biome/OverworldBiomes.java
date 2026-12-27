package com.akashiic.vitagenesis.overworld.biome;

import com.akashiic.vitagenesis.noise.BiomeZoom;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;
import com.akashiic.vitagenesis.overworld.terrain.ColumnCache;
import com.akashiic.vitagenesis.overworld.terrain.OverworldDensity;

/**
 * The biomes of the overworld of 26.4 for one world seed: {@code MultiNoiseBiomeSource} with the preset of the
 * overworld, and {@code BiomeManager}, which bends the borders of its cells of 4 blocks. Equal to the game at every
 * block ({@code tools/parity}). Immutable, but {@link ColumnCache} is for one thread.
 */
public final class OverworldBiomes {

    private static final int SIZE = 6;
    private static final int MIN_CELL_Y = BiomeZoom.cell(OverworldDensity.MIN_Y);
    private static final int SIZE_Y = BiomeZoom.cell(OverworldDensity.MIN_Y + OverworldDensity.HEIGHT - 1) + 2
        - MIN_CELL_Y;

    private final OverworldNoises noises;
    private final BiomeZoom zoom;

    public OverworldBiomes(long seed, OverworldNoises noises) {
        this.noises = noises;
        this.zoom = new BiomeZoom(seed);
    }

    /** The biome of a cell of 4 blocks, by the coordinates of the cell. */
    public OverworldBiome cell(ColumnCache columns, int cellX, int cellY, int cellZ) {
        BiomeTable.Column biomes = new BiomeTable.Column();
        float offset = this.find(columns, cellX, cellZ, biomes);
        return OverworldBiome.of(biomes.at(depth(cellY, offset)));
    }

    public Area chunk(ColumnCache columns, int chunkX, int chunkZ) {
        return new Area(columns, chunkX << 4, chunkZ << 4);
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

        private final int cellX;
        private final int cellZ;
        private final byte[] cells = new byte[SIZE * SIZE * SIZE_Y];
        private long present;

        private Area(ColumnCache columns, int minX, int minZ) {
            this.cellX = BiomeZoom.cell(minX);
            this.cellZ = BiomeZoom.cell(minZ);
            BiomeTable.Column biomes = new BiomeTable.Column();
            for (int x = 0; x < SIZE; x++) {
                for (int z = 0; z < SIZE; z++) {
                    float offset = OverworldBiomes.this.find(columns, this.cellX + x, this.cellZ + z, biomes);
                    int at = (x * SIZE + z) * SIZE_Y;
                    for (int y = 0; y < SIZE_Y; y++) {
                        byte biome = biomes.at(depth(MIN_CELL_Y + y, offset));
                        this.cells[at + y] = biome;
                        this.present |= 1L << biome;
                    }
                }
            }
        }

        /** Whether some of its blocks can have one of the biomes of {@link #mask}. */
        public boolean hasAny(long mask) {
            return (this.present & mask) != 0L;
        }

        public OverworldBiome at(int x, int y, int z) {
            int at = ((BiomeZoom.cell(x) - this.cellX) * SIZE + BiomeZoom.cell(z) - this.cellZ) * SIZE_Y
                + BiomeZoom.cell(y)
                - MIN_CELL_Y;
            byte[] c = this.cells;
            byte biome = c[at];
            int far = at + SIZE * SIZE_Y;
            if (biome != c[at + 1] || biome != c[at + SIZE_Y]
                || biome != c[at + SIZE_Y + 1]
                || biome != c[far]
                || biome != c[far + 1]
                || biome != c[far + SIZE_Y]
                || biome != c[far + SIZE_Y + 1]) {
                int nearest = OverworldBiomes.this.zoom.nearest(x, y, z);
                biome = c[((nearest & 4) == 0 ? at : far) + (nearest & 1) * SIZE_Y + (nearest >> 1 & 1)];
            }
            return OverworldBiome.of(biome);
        }
    }

    public static long mask(OverworldBiome... biomes) {
        long mask = 0L;
        for (OverworldBiome biome : biomes) mask |= 1L << biome.ordinal();
        return mask;
    }
}
