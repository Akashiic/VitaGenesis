package com.akashiic.vitagenesis.nether.noise;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;

/** The noise of the Nether against hashes of what the classes of 26.4.1 give (see tools/parity/parity.sh). */
class NoiseParityTest {

    private final Map<Long, NetherNoises> noises = new HashMap<>();

    @Test
    void everyValueIsThatOfTheGame() throws IOException {
        int cases = 0;
        StringBuilder wrong = new StringBuilder();
        try (BufferedReader in = new BufferedReader(
            new InputStreamReader(
                NoiseParityTest.class.getResourceAsStream("/parity/noise.txt"),
                StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null;) {
                if (line.startsWith("#")) continue;
                cases++;
                String[] f = line.split(" ");
                int[] n = new int[9];
                for (int i = 0; i < 9; i++) n[i] = Integer.parseInt(f[i + 2]);
                SampleGrid grid = new SampleGrid(n[0], n[1], n[2], n[3], n[4], n[5], n[6], n[7], n[8]);
                int[] values = this.values(f[0], Long.parseLong(f[1]), grid);
                assertEquals(grid.size(), values.length);
                if (hash(values) != Long.parseUnsignedLong(f[11], 16)) {
                    String key = line.substring(0, line.lastIndexOf(' '));
                    wrong.append('\n')
                        .append(key)
                        .append(firstDifference(key, values));
                }
            }
        }
        assertTrue(cases > 0, "no reference values");
        if (wrong.length() > 0) fail("Not the values of 26.4.1:" + wrong);
    }

    @Test
    void oneHeightAtATimeGivesTheSameAsTheWholeGrid() {
        BlendedNoise base = new NetherNoises(42L).base;
        SampleGrid grid = new SampleGrid(-32, 0, 48, 9, 17, 9, 4, 8, 4);
        float[] all = new float[grid.size()];
        base.fill(all, grid);
        float[] one = new float[81];
        for (int y = 0; y < 17; y++) {
            SampleGrid layer = new SampleGrid(-32, y * 8, 48, 9, 1, 9, 4, 8, 4);
            base.fill(one, layer);
            for (int x = 0; x < 9; x++) {
                for (int z = 0; z < 9; z++) assertEquals(all[grid.index(x, y, z)], one[layer.index(x, 0, z)], 0.0F);
            }
        }
    }

    @Test
    void reseedingForgetsThePairOfGaussians() {
        LegacyRandom random = new LegacyRandom(5L);
        random.nextGaussian();
        random.setSeed(7L);
        assertEquals(new Random(7L).nextGaussian(), random.nextGaussian(), 0.0D);
    }

    private int[] values(String kind, long seed, SampleGrid grid) {
        NetherNoises noises = this.noises.computeIfAbsent(seed, NetherNoises::new);
        LegacyRandom random = new LegacyRandom(seed);
        switch (kind) {
            case "random_legacy":
                return draws(random, grid);
            case "random_named":
                return draws(
                    random.forkPositional()
                        .fromHashOf("minecraft:nether_wart"),
                    grid);
            case "random_carver":
                random.setLargeFeatureSeed(seed + 1L, grid.minX, grid.minZ);
                return draws(random, grid);
            case "random_feature":
                FeatureRandom feature = new FeatureRandom();
                feature.setFeatureSeed(feature.setDecorationSeed(seed, grid.minX << 4, grid.minZ << 4), 21, 7);
                return draws(feature, grid);
            case "base_3d_noise":
                float[] density = new float[grid.size()];
                noises.base.fill(density, grid);
                int[] bits = new int[density.length];
                for (int i = 0; i < bits.length; i++) bits[i] = Float.floatToRawIntBits(density[i]);
                return bits;
            case "temperature":
                return each(grid, (x, y, z) -> Float.floatToRawIntBits(noises.temperature(x, z)));
            case "vegetation":
                return each(grid, (x, y, z) -> Float.floatToRawIntBits(noises.humidity(x, z)));
            case "surface":
                return column(grid, noises.surface);
            case "nether_state_selector":
                return column(grid, noises.stateSelector);
            case "nether_wart":
                return column(grid, noises.netherWart);
            case "netherrack":
                return column(grid, noises.netherrack);
            case "soul_sand_layer":
                return column(grid, noises.soulSandLayer);
            case "gravel_layer":
                return column(grid, noises.gravelLayer);
            case "patch":
                return column(grid, noises.patch);
            case "surface_random":
                return each(grid, (x, y, z) -> {
                    random.setSeed(noises.surfaceRandom.seedAt(x, y, z));
                    return fold(Double.doubleToRawLongBits(random.nextDouble()));
                });
            case "bedrock_floor":
                return bedrock(grid, random, noises.bedrockFloor);
            case "bedrock_roof":
                return bedrock(grid, random, noises.bedrockRoof);
            default:
                throw new IllegalArgumentException("Unknown kind " + kind);
        }
    }

    private static int[] bedrock(SampleGrid grid, LegacyRandom random, LegacyRandom.Positional factory) {
        return each(grid, (x, y, z) -> {
            random.setSeed(factory.seedAt(x, y, z));
            return Float.floatToRawIntBits(random.nextFloat());
        });
    }

    private static int[] column(SampleGrid grid, ColumnNoise noise) {
        return each(grid, (x, y, z) -> Float.floatToRawIntBits(noise.get(x, z)));
    }

    /** The same mix of draws as {@code Reference.draws}. */
    private static int[] draws(Random random, SampleGrid grid) {
        return each(grid, (round, y, z) -> {
            int h = random.nextInt();
            h = h * 31 + random.nextInt(Math.floorMod(round, 300) + 1);
            h = h * 31 + fold(random.nextLong());
            h = h * 31 + Float.floatToRawIntBits(random.nextFloat());
            h = h * 31 + fold(Double.doubleToRawLongBits(random.nextDouble()));
            return h * 31 + (random.nextBoolean() ? 1 : 0);
        });
    }

    private static int[] each(SampleGrid grid, IntAt function) {
        int[] values = new int[grid.size()];
        for (int x = 0; x < grid.sizeX; x++) {
            for (int z = 0; z < grid.sizeZ; z++) {
                for (int y = 0; y < grid.sizeY; y++) {
                    values[grid.index(x, y, z)] = function.at(grid.blockX(x), grid.blockY(y), grid.blockZ(z));
                }
            }
        }
        return values;
    }

    private static long hash(int[] values) {
        long hash = 0xcbf29ce484222325L;
        for (int value : values) {
            hash = (hash ^ value) * 0x100000001b3L;
            hash ^= hash >>> 32;
        }
        return hash;
    }

    /** Where the values part, if {@code parity.sh --values} left those of the game. */
    private static String firstDifference(String key, int[] values) throws IOException {
        Path file = Paths.get("build/parity/values", key.replace(' ', '_') + ".bin");
        if (!Files.exists(file)) return "";
        ByteBuffer game = ByteBuffer.wrap(Files.readAllBytes(file));
        int first = -1;
        int count = 0;
        for (int i = 0; i < values.length; i++) {
            if (game.getInt(i * 4) == values[i]) continue;
            if (first < 0) first = i;
            count++;
        }
        if (first < 0) return ": the values left there are the same, run parity.sh --values again";
        return ": " + count
            + " of "
            + values.length
            + " differ, the first at index "
            + first
            + ": "
            + Float.intBitsToFloat(values[first])
            + " instead of "
            + Float.intBitsToFloat(game.getInt(first * 4));
    }

    private static int fold(long bits) {
        return (int) (bits ^ bits >>> 32);
    }

    private interface IntAt {

        int at(int x, int y, int z);
    }
}
