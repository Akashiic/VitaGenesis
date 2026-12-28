package com.akashiic.vitagenesis.overworld.terrain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.overworld.biome.SpawnClimate;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;

/** The place of the spawn against that of 26.4.1 (see tools/parity/SpawnReference.java). */
class SpawnClimateTest {

    @Test
    void theSpawnIsWhereTheGameHasIt() throws IOException {
        List<String> lines;
        try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(
                SpawnClimateTest.class.getResourceAsStream("/parity/spawn.txt"),
                StandardCharsets.UTF_8))) {
            lines = reader.lines()
                .collect(Collectors.toList());
        }
        assertTrue(lines.size() >= 10);
        for (String line : lines) {
            long seed = Long.parseLong(line.substring(0, line.indexOf(' ')));
            int[] found = SpawnClimate.find(new OverworldNoises(seed));
            assertEquals(line, seed + " " + found[0] + " " + found[1]);
        }
    }
}
