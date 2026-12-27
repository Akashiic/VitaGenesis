package com.akashiic.vitagenesis.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.nether.noise.FeatureRandom;
import com.akashiic.vitagenesis.structure.GameFiles;

/**
 * The features under the ground against those of 26.4.1 (see tools/parity/parity.sh), each alone in the ground of the
 * generator. Those that 1.7.10 cannot have block for block are listed with the reason.
 */
class UndergroundParityTest {

    @Test
    void everyFeatureIsThatOfTheGame() throws IOException {
        Map<Long, UndergroundFeatures> features = new HashMap<>();
        Map<String, int[]> results = new TreeMap<>();
        Set<String> wrong = new TreeSet<>();
        TestGround ground = null;
        boolean hasFiles = GameFiles.open();
        try (BufferedReader in = new BufferedReader(
            new InputStreamReader(
                UndergroundParityTest.class.getResourceAsStream("/parity/caves.txt"),
                StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null;) {
                if (line.startsWith("#")) continue;
                String[] f = line.split(" ");
                if (!hasFiles && (f[0].startsWith("fossil") || f[0].equals("rooted_sulfur_spring"))) continue;
                long seed = Long.parseLong(f[3]);
                int chunkX = Integer.parseInt(f[4]);
                int chunkZ = Integer.parseInt(f[5]);
                if (ground == null || !ground.isAt(seed, chunkX, chunkZ)) ground = TestGround.of(seed, chunkX, chunkZ);
                ground.clear();
                UndergroundFeatures.Feature feature = find(
                    features.computeIfAbsent(seed, UndergroundFeatures::new).features,
                    f[0]);
                assertEquals(f[1] + " " + f[2], feature.step + " " + feature.index, f[0]);
                FeatureRandom random = new FeatureRandom();
                long decoration = random.setDecorationSeed(seed, chunkX << 4, chunkZ << 4);
                feature.place(new Level(ground, ground), random, decoration);
                TreeMap<String, String> placed = ground.changes();
                int[] result = results.computeIfAbsent(f[0], k -> new int[2]);
                result[1]++;
                if (placed.size() == Integer.parseInt(f[6]) && hash(placed) == Long.parseUnsignedLong(f[7], 16)) {
                    result[0]++;
                } else {
                    wrong.add(line.substring(0, line.lastIndexOf(' ')) + difference(f, placed));
                }
            }
        }
        StringBuilder text = new StringBuilder();
        results.forEach(
            (name, r) -> text.append(name)
                .append(' ')
                .append(r[0])
                .append('/')
                .append(r[1])
                .append('\n'));
        System.out.println(text);
        wrong.forEach(System.out::println);
        assertTrue(wrong.isEmpty(), "Not the blocks of 26.4.1: " + wrong.size());
    }

    private static UndergroundFeatures.Feature find(List<UndergroundFeatures.Feature> features, String name) {
        for (UndergroundFeatures.Feature feature : features) if (feature.name.equals(name)) return feature;
        throw new AssertionError("no feature " + name);
    }

    private static long hash(TreeMap<String, String> blocks) {
        long hash = 0xcbf29ce484222325L;
        for (Map.Entry<String, String> e : blocks.entrySet()) {
            hash = (hash ^ (e.getKey() + " " + e.getValue()).hashCode()) * 0x100000001b3L;
            hash ^= hash >>> 32;
        }
        return hash;
    }

    /** What is other than in the game, if {@code parity.sh --values} left its blocks. */
    private static String difference(String[] f, TreeMap<String, String> placed) throws IOException {
        String name = "cave_" + String.join("_", f[0], f[1], f[2], f[3], f[4], f[5]) + ".txt";
        Path file = Paths.get("build/parity/values", name);
        if (!Files.exists(file)) return ": " + placed.size() + " blocks";
        Map<String, String> game = new TreeMap<>();
        for (String line : Files.readAllLines(file)) {
            int at = line.lastIndexOf(' ');
            game.put(line.substring(0, at), line.substring(at + 1));
        }
        Set<String> all = new HashSet<>(game.keySet());
        all.addAll(placed.keySet());
        Map<String, Integer> kinds = new TreeMap<>();
        int same = 0;
        for (String at : all) {
            String a = game.get(at);
            String b = placed.get(at);
            if (a != null && a.equals(b)) same++;
            else kinds.merge(a + ">" + b, 1, Integer::sum);
        }
        return ": " + same + " same, " + kinds;
    }
}
