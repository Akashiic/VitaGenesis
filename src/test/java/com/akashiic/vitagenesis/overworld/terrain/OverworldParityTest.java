package com.akashiic.vitagenesis.overworld.terrain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.nether.Parity;
import com.akashiic.vitagenesis.noise.SampleGrid;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;
import com.akashiic.vitagenesis.overworld.blend.Blender;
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
                    .biomes(grid.minX >> 4, grid.minZ >> 4, Blender.EMPTY, id -> null);
                return Parity.each(
                    grid,
                    (x, y, z) -> area.at(x, y, z)
                        .ordinal());
            case "block":
            case "flowing":
                byte[] blocks = new byte[OverworldChunk.size(OverworldChunk.MIN_Y)];
                BitSet flowing = new BitSet();
                OverworldTerrainGenerator generator = this.generator(seed);
                int chunkX = grid.minX >> 4;
                int chunkZ = grid.minZ >> 4;
                generator.generate(generator.biomes(chunkX, chunkZ, Blender.EMPTY, id -> null), null, blocks, flowing);
                return Parity.each(grid, (x, y, z) -> {
                    int at = OverworldChunk.index(OverworldChunk.MIN_Y, x & 15, y, z & 15);
                    return kind.equals("block") ? blocks[at] : flowing.get(at) ? 1 : 0;
                });
            case "base_3d_noise":
                values = new float[grid.size()];
                noises.base.fill(values, grid);
                break;
            case "final_density":
                values = new float[OverworldChunk.size(OverworldChunk.MIN_Y)];
                new OverworldDensity(noises, columns, OverworldChunk.MIN_Y)
                    .fill(grid.minX >> 4, grid.minZ >> 4, 320, Blender.EMPTY, values);
                break;
            default:
                return Parity.each(grid, (x, y, z) -> Float.floatToRawIntBits(column(kind, noises, columns, x, z)));
        }
        int[] bits = new int[values.length];
        for (int i = 0; i < bits.length; i++) bits[i] = Float.floatToRawIntBits(values[i]);
        return bits;
    }

    private OverworldTerrainGenerator generator(long seed) {
        return this.generators.computeIfAbsent(seed, s -> this.generator(s, OverworldChunk.MIN_Y));
    }

    private OverworldTerrainGenerator generator(long seed, int minY) {
        OverworldNoises noises = this.noises.computeIfAbsent(seed, OverworldNoises::new);
        return new OverworldTerrainGenerator(seed, noises, new OverworldBiomes(seed, noises), minY);
    }

    /** What is above 0 is the same over a deeper floor. */
    @Test
    void aDeeperFloorLeavesTheSurfaceAsItIs() {
        long seed = 26L;
        int minY = -128;
        OverworldTerrainGenerator deeper = this.generator(seed, minY);
        byte[] expected = new byte[OverworldChunk.size(OverworldChunk.MIN_Y)];
        byte[] blocks = new byte[OverworldChunk.size(minY)];
        BitSet flowing = new BitSet();
        int open = 0;
        for (int chunk = 0; chunk < 40; chunk++) {
            this.generator(seed)
                .generate(
                    this.generator(seed)
                        .biomes(chunk * 9, -chunk, Blender.EMPTY, id -> null),
                    null,
                    expected,
                    flowing);
            deeper.generate(deeper.biomes(chunk * 9, -chunk, Blender.EMPTY, id -> null), null, blocks, flowing);
            for (int i = 0; i < 256; i++) {
                assertEquals(OverworldChunk.BEDROCK, blocks[OverworldChunk.index(minY, i >> 4, minY, i & 15)]);
                for (int y = 0; y < OverworldChunk.TOP; y++) {
                    assertEquals(
                        expected[OverworldChunk.index(OverworldChunk.MIN_Y, i >> 4, y, i & 15)],
                        blocks[OverworldChunk.index(minY, i >> 4, y, i & 15)]);
                }
                for (int y = minY + 24; y < OverworldChunk.MIN_Y; y++) {
                    if (blocks[OverworldChunk.index(minY, i >> 4, y, i & 15)] <= OverworldChunk.LAVA) open++;
                }
            }
        }
        assertTrue(open > 40 * 256 * 40 / 20, "only " + open + " blocks are open below -64");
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
