package com.akashiic.vitagenesis.end.terrain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.end.biome.EndBiomes;
import com.akashiic.vitagenesis.nether.Parity;
import com.akashiic.vitagenesis.noise.SampleGrid;

/** The islands, biomes and terrain of the End against what 26.4.1 generates (see tools/parity/parity.sh). */
class EndParityTest {

    private final Map<Long, EndTerrainGenerator> generators = new ConcurrentHashMap<>();

    @Test
    void everyBlockAndBiomeIsThatOfTheGame() throws IOException {
        Parity.check("end.txt", this::values);
    }

    @Test
    void theBiomesOfAChunkAreThoseOfItsBlocks() {
        EndBiomes biomes = this.generator(0L)
            .biomes();
        int mixed = 0;
        for (int chunk = -90; chunk < 90; chunk++) {
            byte[] stored = biomes.stored(chunk, 60);
            for (int i = 0; i < 256; i++) {
                assertEquals(biomes.at(chunk << 4 | i & 15, EndBiomes.STORED_Y, 60 << 4 | i >> 4), stored[i]);
                if (stored[i] != stored[0]) mixed++;
            }
        }
        assertTrue(mixed > 0, "no border of biomes in the area");
    }

    @Test
    void theHeightIsThatOfTheHighestBlock() {
        EndTerrainGenerator generator = this.generator(5L);
        int ground = 0;
        for (int chunk = -6; chunk < 6; chunk++) {
            boolean[] solid = generator.generate(chunk, -chunk);
            for (int i = 0; i < 256; i++) {
                int x = i >> 4;
                int z = i & 15;
                int y = EndTerrainGenerator.HEIGHT;
                while (y > 0 && !solid[EndTerrainGenerator.index(x, y - 1, z)]) y--;
                assertEquals(y, generator.height((chunk << 4) + x, (-chunk << 4) + z));
                if (y > 0) ground++;
            }
        }
        assertTrue(ground > 0, "no island in the area");
    }

    private EndTerrainGenerator generator(long seed) {
        return this.generators.computeIfAbsent(seed, EndTerrainGenerator::new);
    }

    private int[] values(String kind, long seed, SampleGrid grid) {
        EndTerrainGenerator generator = this.generator(seed);
        EndBiomes biomes = generator.biomes();
        switch (kind) {
            case "islands": {
                EndNoises noises = new EndNoises(seed);
                return Parity.each(grid, (x, y, z) -> Float.floatToRawIntBits(noises.islands(x, z)));
            }
            case "biome":
                return Parity.each(grid, (x, y, z) -> biomes.cell(x, z));
            case "zoomed_biome":
                return Parity.each(grid, biomes::at);
            case "base_height":
                return Parity.each(grid, (x, y, z) -> generator.height(x, z));
            case "final_density": {
                float[] density = generator.finalDensity(grid.minX >> 4, grid.minZ >> 4);
                return Parity.each(
                    grid,
                    (x, y, z) -> Float.floatToRawIntBits(density[EndTerrainGenerator.index(x & 15, y, z & 15)]));
            }
            case "block": {
                boolean[] solid = generator.generate(grid.minX >> 4, grid.minZ >> 4);
                return Parity.each(grid, (x, y, z) -> solid[EndTerrainGenerator.index(x & 15, y, z & 15)] ? 1 : 0);
            }
            default:
                throw new IllegalArgumentException(kind);
        }
    }
}
