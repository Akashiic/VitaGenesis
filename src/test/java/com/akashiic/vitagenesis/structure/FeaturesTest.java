package com.akashiic.vitagenesis.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;

class FeaturesTest {

    private static final int GROUND = 64;
    private static final String[] TREES = { "oak", "spruce", "pine", "acacia", "birch_checked", "red_poplar" };

    /** Flat grass; only a part of it can be written and is known. */
    private static final class Meadow implements StructureLevel {

        final Map<String, String> blocks = new HashMap<>();
        final Box area;

        Meadow(Box area) {
            this.area = area;
        }

        @Override
        public long seed() {
            return 0L;
        }

        @Override
        public boolean contains(int x, int y, int z) {
            return this.area.contains(x, y, z);
        }

        @Override
        public boolean containsColumn(int x, int z) {
            return this.area.intersects(x, z, x, z);
        }

        @Override
        public boolean isBlock(int x, int y, int z, String block) {
            return this.contains(x, y, z)
                && this.blocks.getOrDefault(x + " " + y + " " + z, y < GROUND ? "grass_block" : "air")
                    .equals(block);
        }

        @Override
        public boolean isProtected(int x, int y, int z) {
            return false;
        }

        @Override
        public int surface(int x, int z) {
            assertTrue(this.containsColumn(x, z), "asked for the surface of another chunk");
            return GROUND;
        }

        @Override
        public void set(int x, int y, int z, ModernState state, Map<String, Object> nbt) {
            assertTrue(this.contains(x, y, z), "written to another chunk");
            this.blocks.put(x + " " + y + " " + z, state.id);
        }

        @Override
        public void entity(double x, double y, double z, Rotation rotation, Mirror mirror, Map<String, Object> nbt) {}

        @Override
        public void itemFrame(int x, int y, int z, Dir facing, String item) {}

        @Override
        public void feature(String feature, int x, int y, int z, Random random) {}
    }

    /** Chunk by chunk the same tree or pile comes out as in one go, within the reach. */
    @Test
    void everyChunkWritesItsPartOfTheSameFeature() {
        for (String feature : new String[] { "oak", "spruce", "pine", "acacia", "birch_checked", "red_poplar",
            "pile_hay", "pile_melon", "flower_plain", "patch_berry_bush", "patch_taiga_grass" }) {
            assertTrue(Features.known(feature), feature);
            for (int i = 0; i < 40; i++) {
                int x = 14 + i % 4;
                int z = 15 + i / 20;
                Meadow whole = new Meadow(new Box(0, 0, 0, 31, 255, 31));
                Features.place(whole, feature, x, GROUND, z, i);
                Map<String, String> parts = new HashMap<>();
                for (int c = 0; c < 4; c++) {
                    Meadow chunk = new Meadow(Box.chunk(c & 1, c >> 1, 0, 255));
                    Features.place(chunk, feature, x, GROUND, z, i);
                    parts.putAll(chunk.blocks);
                }
                assertEquals(whole.blocks, parts, feature + " " + i);
                assertFalse(whole.blocks.isEmpty(), feature);
                for (String at : whole.blocks.keySet()) {
                    String[] p = at.split(" ");
                    assertTrue(Math.abs(Integer.parseInt(p[0]) - x) <= Features.REACH, feature);
                    assertTrue(Math.abs(Integer.parseInt(p[2]) - z) <= Features.REACH, feature);
                }
            }
        }
    }

    @Test
    void treesHaveATrunkFromTheGroundAndLeavesAbove() {
        for (String tree : TREES) for (int i = 0; i < 20; i++) {
            Meadow meadow = new Meadow(new Box(-16, 0, -16, 15, 255, 15));
            Features.place(meadow, tree, 0, GROUND, 0, i);
            assertTrue(
                meadow.blocks.getOrDefault("0 " + GROUND + " 0", "")
                    .endsWith("_log"),
                tree);
            assertTrue(
                meadow.blocks.values()
                    .stream()
                    .filter(b -> b.endsWith("_log"))
                    .count() > 3,
                tree);
            assertTrue(
                meadow.blocks.values()
                    .stream()
                    .filter(b -> b.endsWith("_leaves"))
                    .count() > 8,
                tree);
        }
    }
}
