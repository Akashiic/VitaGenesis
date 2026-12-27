package com.akashiic.vitagenesis.nether;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.akashiic.vitagenesis.noise.SampleGrid;

/** Compares values with the hashes of those of 26.4.1 that {@code tools/parity/parity.sh} wrote. */
public final class Parity {

    private Parity() {}

    /** Fails with every case of the file that has other values, and the first one that differs if it is known. */
    public static void check(String file, Values function) throws IOException {
        check(cases(file).stream(), function);
    }

    /** For a slow {@code function} that shares nothing between cases. */
    public static void checkInParallel(String file, Values function) throws IOException {
        check(cases(file).parallelStream(), function);
    }

    private static List<String> cases(String file) throws IOException {
        try (BufferedReader in = new BufferedReader(
            new InputStreamReader(Parity.class.getResourceAsStream("/parity/" + file), StandardCharsets.UTF_8))) {
            List<String> cases = in.lines()
                .filter(line -> !line.startsWith("#"))
                .collect(Collectors.toList());
            assertFalse(cases.isEmpty(), "no reference values");
            return cases;
        }
    }

    private static void check(Stream<String> cases, Values function) {
        String wrong = cases.map(line -> wrong(line, function))
            .collect(Collectors.joining());
        if (!wrong.isEmpty()) fail("Not the values of 26.4.1:" + wrong);
    }

    /** What is wrong with the case, or nothing. */
    private static String wrong(String line, Values function) {
        String[] f = line.split(" ");
        int[] n = new int[9];
        for (int i = 0; i < 9; i++) n[i] = Integer.parseInt(f[i + 2]);
        SampleGrid grid = new SampleGrid(n[0], n[1], n[2], n[3], n[4], n[5], n[6], n[7], n[8]);
        int[] values = function.of(f[0], Long.parseLong(f[1]), grid);
        assertEquals(grid.size(), values.length);
        if (hash(values) == Long.parseUnsignedLong(f[11], 16)) return "";
        String key = line.substring(0, line.lastIndexOf(' '));
        try {
            return "\n" + key + firstDifference(key, values);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static int[] each(SampleGrid grid, IntAt function) {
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
            + show(key, values[first])
            + " instead of "
            + show(key, game.getInt(first * 4));
    }

    private static String show(String key, int value) {
        boolean index = key.contains("block") || key.contains("biome");
        return index ? Integer.toString(value) : Float.toString(Float.intBitsToFloat(value));
    }

    public interface Values {

        int[] of(String kind, long seed, SampleGrid grid);
    }

    public interface IntAt {

        int at(int x, int y, int z);
    }
}
