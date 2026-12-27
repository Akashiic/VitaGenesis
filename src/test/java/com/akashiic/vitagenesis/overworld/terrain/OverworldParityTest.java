package com.akashiic.vitagenesis.overworld.terrain;

import java.io.IOException;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.nether.Parity;
import com.akashiic.vitagenesis.noise.SampleGrid;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;

/** The noise and the ground of the overworld against those of 26.4.1 (see tools/parity/parity.sh). */
class OverworldParityTest {

    private final Map<Long, OverworldNoises> noises = new HashMap<>();
    private final Map<Long, OverworldTerrainGenerator> generators = new HashMap<>();

    @Test
    void everyValueIsThatOfTheGame() throws IOException {
        Parity.check("overworld.txt", this::values);
    }

    private int[] values(String kind, long seed, SampleGrid grid) {
        OverworldNoises noises = this.noises.computeIfAbsent(seed, OverworldNoises::new);
        ColumnCache columns = new ColumnCache(noises);
        float[] values;
        switch (kind) {
            case "biome":
                OverworldBiomes biomes = new OverworldBiomes(seed, noises);
                return Parity.each(
                    grid,
                    (x, y, z) -> biomes.cell(columns, x, y, z)
                        .ordinal());
            case "zoomed_biome":
                OverworldBiomes.Area area = this.generator(seed)
                    .biomes(grid.minX >> 4, grid.minZ >> 4);
                return Parity.each(
                    grid,
                    (x, y, z) -> area.at(x, y, z)
                        .ordinal());
            case "block":
            case "flowing":
                byte[] blocks = new byte[OverworldChunk.SIZE];
                BitSet flowing = new BitSet();
                OverworldTerrainGenerator generator = this.generator(seed);
                int chunkX = grid.minX >> 4;
                int chunkZ = grid.minZ >> 4;
                generator.generate(chunkX, chunkZ, generator.biomes(chunkX, chunkZ), blocks, flowing);
                return Parity.each(grid, (x, y, z) -> {
                    int at = OverworldChunk.index(x & 15, y, z & 15);
                    return kind.equals("block") ? blocks[at] : flowing.get(at) ? 1 : 0;
                });
            case "base_3d_noise":
                values = new float[grid.size()];
                noises.base.fill(values, grid);
                break;
            case "final_density":
                values = new float[16 * 16 * OverworldDensity.HEIGHT];
                new OverworldDensity(noises, columns).fill(grid.minX >> 4, grid.minZ >> 4, 320, values);
                break;
            default:
                return Parity.each(grid, (x, y, z) -> Float.floatToRawIntBits(column(kind, noises, columns, x, z)));
        }
        int[] bits = new int[values.length];
        for (int i = 0; i < bits.length; i++) bits[i] = Float.floatToRawIntBits(values[i]);
        return bits;
    }

    private OverworldTerrainGenerator generator(long seed) {
        return this.generators.computeIfAbsent(seed, OverworldTerrainGenerator::new);
    }

    private static float column(String kind, OverworldNoises noises, ColumnCache columns, int x, int z) {
        ColumnCache.Column column = columns.at(x, z);
        switch (kind) {
            case "temperature":
                return noises.temperature(x, z, column.shiftX, column.shiftZ);
            case "vegetation":
                return noises.vegetation(x, z, column.shiftX, column.shiftZ);
            case "continents":
                return column.continents;
            case "erosion":
                return column.erosion;
            case "ridges":
                return column.ridges;
            case "offset":
                return column.offset;
            case "factor":
                return column.factor;
            case "surface_level":
                return columns.surface(x, z);
            default:
                throw new IllegalArgumentException("Unknown kind " + kind);
        }
    }
}
