package com.akashiic.vitagenesis.overworld.terrain;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.nether.Parity;
import com.akashiic.vitagenesis.noise.SampleGrid;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;

/** The noise and the ground of the overworld against those of 26.4.1 (see tools/parity/parity.sh). */
class OverworldParityTest {

    private final Map<Long, OverworldNoises> noises = new HashMap<>();

    @Test
    void everyValueIsThatOfTheGame() throws IOException {
        Parity.check("overworld.txt", this::values);
    }

    private int[] values(String kind, long seed, SampleGrid grid) {
        OverworldNoises noises = this.noises.computeIfAbsent(seed, OverworldNoises::new);
        ColumnCache columns = new ColumnCache(noises);
        float[] values;
        switch (kind) {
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
