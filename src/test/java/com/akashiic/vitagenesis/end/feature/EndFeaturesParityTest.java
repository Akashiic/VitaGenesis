package com.akashiic.vitagenesis.end.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.end.terrain.EndTerrainGenerator;
import com.akashiic.vitagenesis.nether.Parity;
import com.akashiic.vitagenesis.selftest.EndGrid;

/**
 * The features of the End against what 26.4.1 places (see tools/parity/parity.sh). The pillars are those of Et Futurum
 * Chrono: tools/selftest.sh compares them.
 */
class EndFeaturesParityTest {

    private static final int CHUNKS = 4;

    private final Map<Long, EndTerrainGenerator> generators = new HashMap<>();
    private final int[] found = new int[EndArea.FOREIGN + 1];

    @Test
    void everyBlockIsThatOfTheGame() throws IOException {
        Parity.check("end_features.txt", (kind, seed, grid) -> {
            int[] values = Parity.each(grid, this.decorated(seed, grid.minX >> 4, grid.minZ >> 4)::block);
            for (int value : values) this.found[value]++;
            return values;
        });
        for (int block = 0; block < EndArea.FOREIGN; block++) {
            assertTrue(this.found[block] > 0, "no case has block " + block);
        }
    }

    @Test
    void foreignBlocksStay() {
        EndTerrainGenerator generator = this.generator(0L);
        int kept = 0;
        for (int chunk = 70; chunk < 130; chunk += CHUNKS) {
            byte[] plain = this.decorated(0L, chunk, 0)
                .blocks();
            EndGrid built = new EndGrid(generator, chunk, 0, CHUNKS);
            byte[] blocks = built.blocks();
            // where the features would put something
            for (int i = 0; i < blocks.length; i += 3) if (plain[i] != blocks[i]) blocks[i] = EndArea.FOREIGN;
            byte[] before = blocks.clone();
            built.decorate(new EndFeatures(0L, generator.biomes()));
            for (int i = 0; i < before.length; i++) {
                if (before[i] != EndArea.FOREIGN) continue;
                assertEquals(EndArea.FOREIGN, blocks[i]);
                kept++;
            }
        }
        assertTrue(kept > 0, "no feature in the area");
    }

    private EndTerrainGenerator generator(long seed) {
        return this.generators.computeIfAbsent(seed, EndTerrainGenerator::new);
    }

    private EndGrid decorated(long seed, int minChunkX, int minChunkZ) {
        EndTerrainGenerator generator = this.generator(seed);
        return new EndGrid(generator, minChunkX, minChunkZ, CHUNKS)
            .decorate(new EndFeatures(seed, generator.biomes()));
    }
}
