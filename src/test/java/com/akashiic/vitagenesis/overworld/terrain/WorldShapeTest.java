package com.akashiic.vitagenesis.overworld.terrain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.BitSet;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;
import com.akashiic.vitagenesis.overworld.blend.Blender;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;
import com.akashiic.vitagenesis.overworld.noise.WorldShape;

/** The ground of the types "large biomes" and "amplified". */
class WorldShapeTest {

    private static final long SEED = 42L;

    /** The highest ground of columns of a server of 26.4.1, every 5 blocks along x, then z, away from structures. */
    @Test
    void theGroundIsAsHighAsThatOfTheGame() throws IOException {
        List<String> lines;
        try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(
                WorldShapeTest.class.getResourceAsStream("/parity/world_types.txt"),
                StandardCharsets.UTF_8))) {
            lines = reader.lines()
                .collect(Collectors.toList());
        }
        assertTrue(lines.size() >= 11);
        byte[] blocks = new byte[OverworldChunk.size(OverworldChunk.MIN_Y)];
        for (String line : lines) {
            String[] words = line.split(" ");
            OverworldTerrainGenerator generator = generator(WorldShape.valueOf(words[0]));
            generator.generate(
                generator.biomes(Integer.parseInt(words[1]), Integer.parseInt(words[2]), Blender.EMPTY, id -> null),
                null,
                blocks,
                new BitSet());
            StringBuilder found = new StringBuilder(words[0] + " " + words[1] + " " + words[2]);
            for (int z = 0; z < 16; z += 5) for (int x = 0; x < 16; x += 5) found.append(' ')
                .append(ground(blocks, x, z));
            assertEquals(line, found.toString());
        }
    }

    private static int ground(byte[] blocks, int x, int z) {
        int y = OverworldChunk.TOP - 1;
        while (blocks[OverworldChunk.index(OverworldChunk.MIN_Y, x, y, z)] <= OverworldChunk.LAVA) y--;
        return y;
    }

    /** The mountains here have cave biomes up to the top of the world. */
    @Test
    void theGroundOfAnAmplifiedWorldNeverHasTheBiomeOfACave() {
        OverworldBiomes.Area area = generator(WorldShape.AMPLIFIED).biomes(-1077, -111, Blender.EMPTY, id -> null);
        boolean caves = false;
        for (int i = 0; i < 256; i++) {
            int x = -1077 * 16 + (i & 15);
            int z = -111 * 16 + (i >> 4);
            caves |= area.at(x, OverworldChunk.TOP - 1, z)
                .isCave();
            assertFalse(
                area.surface(x, z)
                    .isCave());
        }
        assertTrue(caves);
    }

    private static OverworldTerrainGenerator generator(WorldShape shape) {
        OverworldNoises noises = new OverworldNoises(SEED, shape);
        return new OverworldTerrainGenerator(SEED, noises, new OverworldBiomes(SEED, noises), OverworldChunk.MIN_Y);
    }
}
