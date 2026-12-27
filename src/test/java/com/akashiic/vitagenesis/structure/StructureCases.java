package com.akashiic.vitagenesis.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Compares structures with the hashes that the classes of the official server gave ({@code tools/parity}). */
final class StructureCases {

    static final File GAME = new File("build/parity/server/META-INF/versions/26.4.1/server-26.4.1.jar");
    private static final Path VALUES = Paths.get("build/parity/values");

    private StructureCases() {}

    interface Case {

        /** What is there, for the numbers in the name of the case. */
        Collection<String> of(long seed, int chunkX, int chunkZ);
    }

    static GameData game() throws IOException {
        assumeTrue(GAME.isFile(), "needs the files of the game: run tools/parity/parity.sh");
        return new GameData(GAME);
    }

    static String text(Box b) {
        return b.minX + " " + b.minY + " " + b.minZ + " " + b.maxX + " " + b.maxY + " " + b.maxZ;
    }

    /** A block with the properties that 1.7.10 has, unless they are the default ones. */
    static String text(ModernState state) {
        StringBuilder text = new StringBuilder(state.id);
        for (String property : new String[] { "axis", "facing", "half", "type" }) {
            String value = state.get(property, "");
            boolean plain = value.isEmpty() || value.matches("y|left|right")
                || value.equals("north")
                || value.equals("bottom")
                || value.equals("single");
            if (!plain) text.append(' ')
                .append(property)
                .append('=')
                .append(value);
        }
        return text.toString();
    }

    /**
     * Lines: the kind, the seed, the chunk (not for places), how many values and their hash.
     *
     * @param values what the names of the files with the values begin with
     */
    static void compare(String file, String values, String kind, Case made) {
        int cases = 0;
        try (BufferedReader in = new BufferedReader(
            new InputStreamReader(
                StructureCases.class.getResourceAsStream("/parity/" + file),
                StandardCharsets.UTF_8))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                if (!line.startsWith(kind + " ")) continue;
                cases++;
                String[] w = line.substring(kind.length() + 1)
                    .split(" ");
                boolean chunk = w.length > 3;
                Collection<String> found = made
                    .of(Long.parseLong(w[0]), chunk ? Integer.parseInt(w[1]) : 0, chunk ? Integer.parseInt(w[2]) : 0);
                String all = String.join("\n", found);
                String expected = w[w.length - 2] + " " + w[w.length - 1];
                String name = line.substring(0, line.length() - expected.length() - 1);
                String actual = found.size() + " " + sha1(all);
                if (!expected.equals(actual)) difference(values + name, new ArrayList<>(found));
                assertEquals(expected, actual, name);
            }
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        assertTrue(cases > 0, kind);
    }

    /** Tells the first difference, where parity.sh --values has left the values. */
    private static void difference(String name, List<String> found) throws IOException {
        Path values = VALUES.resolve(name.replace(' ', '_') + ".txt");
        if (!Files.isRegularFile(values)) return;
        List<String> expected = Files.readAllLines(values, StandardCharsets.UTF_8);
        for (int i = 0; i < Math.max(found.size(), expected.size()); i++) assertEquals(
            i < expected.size() ? expected.get(i) : "nothing",
            i < found.size() ? found.get(i) : "nothing",
            name + ", value " + i);
    }

    private static String sha1(String text) {
        try {
            StringBuilder hex = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-1")
                .digest(text.getBytes(StandardCharsets.UTF_8))) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
}
