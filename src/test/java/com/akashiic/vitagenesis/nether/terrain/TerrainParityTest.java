package com.akashiic.vitagenesis.nether.terrain;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.nether.Parity;
import com.akashiic.vitagenesis.nether.biome.NetherBiomes;
import com.akashiic.vitagenesis.nether.noise.SampleGrid;

/** The biomes and the terrain of the Nether against what 26.4.1 generates (see tools/parity/parity.sh). */
class TerrainParityTest {

    private final Map<Long, NetherTerrainGenerator> generators = new HashMap<>();

    @Test
    void everyBlockAndBiomeIsThatOfTheGame() throws IOException {
        Parity.check("terrain.txt", this::values);
    }

    @Test
    void theBiomesOfAChunkAreThoseOfItsBlocks() {
        NetherBiomes biomes = this.generator(0L)
            .biomes();
        int mixed = 0;
        for (int chunk = -20; chunk < 20; chunk++) {
            NetherBiomes.Area area = biomes.chunk(chunk, 3 * chunk);
            byte[] stored = area.stored();
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    byte biome = biomes.at((chunk << 4) + x, NetherBiomes.STORED_Y, (3 * chunk << 4) + z);
                    assertEquals(biome, stored[z << 4 | x]);
                    if (area.column(x, z) < 0) mixed++;
                    else assertEquals(biome, area.column(x, z));
                }
            }
        }
        assertTrue(mixed > 0, "no border of biomes in the area");
    }

    @Test
    void aColumnAloneIsTheOneOfItsChunk() {
        NetherTerrainGenerator generator = this.generator(5L);
        boolean[] solid = new boolean[NetherChunk.HEIGHT];
        for (int chunk = -3; chunk < 3; chunk++) {
            float[] density = generator.finalDensity(chunk, -chunk);
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    generator.column((chunk << 4) + x, (-chunk << 4) + z, solid);
                    for (int y = 0; y < solid.length; y++) {
                        assertEquals(density[NetherChunk.index(x, y, z)] > 0.0F, solid[y]);
                    }
                }
            }
        }
    }

    @Test
    void aShapeThatAddsNothingChangesNothing() {
        NetherTerrainGenerator generator = this.generator(5L);
        byte[] plain = new byte[NetherChunk.SIZE];
        byte[] shaped = new byte[NetherChunk.SIZE];
        generator.generate(4, -9, null, plain);
        generator.generate(4, -9, (x, y, z) -> 0.0F, shaped);
        assertArrayEquals(plain, shaped);
    }

    private NetherTerrainGenerator generator(long seed) {
        return this.generators.computeIfAbsent(seed, NetherTerrainGenerator::new);
    }

    private int[] values(String kind, long seed, SampleGrid grid) {
        NetherTerrainGenerator generator = this.generator(seed);
        switch (kind) {
            case "final_density":
                float[] density = generator.finalDensity(grid.minX >> 4, grid.minZ >> 4);
                int[] bits = new int[density.length];
                for (int i = 0; i < bits.length; i++) bits[i] = Float.floatToRawIntBits(density[i]);
                return bits;
            case "biome":
                return Parity.each(
                    grid,
                    (x, y, z) -> generator.biomes()
                        .cell(x, z));
            case "zoomed_biome":
                return Parity.each(
                    grid,
                    (x, y, z) -> generator.biomes()
                        .at(x, y, z));
            case "block":
                byte[] blocks = new byte[NetherChunk.SIZE];
                generator.generate(grid.minX >> 4, grid.minZ >> 4, null, blocks);
                int[] values = new int[blocks.length];
                for (int i = 0; i < values.length; i++) values[i] = blocks[i];
                return values;
            default:
                throw new IllegalArgumentException("Unknown kind " + kind);
        }
    }
}
