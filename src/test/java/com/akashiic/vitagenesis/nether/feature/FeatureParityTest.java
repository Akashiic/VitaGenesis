package com.akashiic.vitagenesis.nether.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.nether.Parity;
import com.akashiic.vitagenesis.nether.noise.SampleGrid;
import com.akashiic.vitagenesis.nether.terrain.NetherChunk;
import com.akashiic.vitagenesis.nether.terrain.NetherTerrainGenerator;

/** The features of the Nether against those of 26.4.1 (see tools/parity/parity.sh). */
class FeatureParityTest {

    private final long[] seen = new long[FeatureBlocks.COUNT];

    @Test
    void everyBlockOfADecoratedAreaIsThatOfTheGame() throws IOException {
        Parity.check("features.txt", this::values);
        // the comparison is worth nothing for a block that is in none of the areas
        for (int code = 0; code < this.seen.length; code++) {
            boolean foreign = code == FeatureBlocks.FOREIGN || code == FeatureBlocks.FOREIGN_SOLID;
            assertEquals(!foreign, this.seen[code] > 0, "blocks with the code " + code);
        }
    }

    @Test
    void whatIsForeignStays() {
        int size = 3;
        for (int chunk = 0; chunk < 40; chunk++) {
            NetherTerrainGenerator generator = new NetherTerrainGenerator(chunk);
            TestWorld world = new TestWorld(generator, 0, 0, size);
            for (int i = 0; i < world.blocks.length; i += 7) {
                if (world.blocks[i] != NetherChunk.AIR) world.blocks[i] = FeatureBlocks.FOREIGN_SOLID;
            }
            byte[] before = world.blocks.clone();
            world.decorate(new NetherFeatures(chunk), new FeatureArea(), 1, 1, 0);
            int changed = 0;
            for (int i = 0; i < before.length; i++) {
                if (before[i] == FeatureBlocks.FOREIGN_SOLID) assertEquals(before[i], world.blocks[i]);
                if (before[i] != world.blocks[i]) changed++;
            }
            assertTrue(changed > 0);
        }
    }

    @Test
    void whatAModForbidsIsNotThere() {
        NetherTerrainGenerator generator = new NetherTerrainGenerator(0L);
        int[] flags = { NetherFeatures.FIRES, NetherFeatures.GLOWSTONES, NetherFeatures.MUSHROOMS,
            NetherFeatures.QUARTZ };
        byte[][] blocks = { { FeatureBlocks.FIRE, FeatureBlocks.SOUL_FIRE }, { FeatureBlocks.GLOWSTONE },
            { FeatureBlocks.BROWN_MUSHROOM, FeatureBlocks.RED_MUSHROOM }, { FeatureBlocks.QUARTZ_ORE } };
        for (int i = 0; i < flags.length; i++) {
            long without = 0;
            long with = 0;
            for (int denied : new int[] { 0, flags[i] }) {
                TestWorld world = new TestWorld(generator, 0, 0, 6);
                world.decorateAll(new NetherFeatures(0L), denied);
                for (byte block : world.blocks) {
                    for (byte wanted : blocks[i]) {
                        if (block == wanted && denied == 0) with++;
                        else if (block == wanted) without++;
                    }
                }
            }
            assertTrue(with > 0);
            assertEquals(0, without);
        }
    }

    private int[] values(String kind, long seed, SampleGrid grid) {
        TestWorld world = new TestWorld(
            new NetherTerrainGenerator(seed),
            grid.minX >> 4,
            grid.minZ >> 4,
            grid.sizeX >> 4);
        world.decorateAll(new NetherFeatures(seed), 0);
        return Parity.each(grid, (x, y, z) -> {
            byte block = world.block(x, y, z);
            this.seen[block]++;
            return block < FeatureBlocks.WEEPING_VINES ? block
                : FeatureBlocks.WEEPING_VINES + (block < FeatureBlocks.TWISTING_VINES ? 0 : 9)
                    + FeatureBlocks.age(block)
                    - FeatureBlocks.MIN_AGE;
        });
    }

    /** A square of chunks with the terrain of the Nether. */
    private static final class TestWorld implements FeatureArea.Source {

        private static final int HEIGHT = 256;

        final byte[] blocks;
        private final NetherTerrainGenerator generator;
        private final int minChunkX;
        private final int minChunkZ;
        private final int size;

        TestWorld(NetherTerrainGenerator generator, int minChunkX, int minChunkZ, int size) {
            this.generator = generator;
            this.minChunkX = minChunkX;
            this.minChunkZ = minChunkZ;
            this.size = size;
            this.blocks = new byte[size * size << 16];
            byte[] chunk = new byte[NetherChunk.SIZE];
            for (int cx = 0; cx < size; cx++) {
                for (int cz = 0; cz < size; cz++) {
                    generator.generate(minChunkX + cx, minChunkZ + cz, null, chunk);
                    for (int column = 0; column < 256; column++) {
                        int x = (minChunkX + cx << 4) + (column >> 4);
                        int z = (minChunkZ + cz << 4) + (column & 15);
                        System.arraycopy(
                            chunk,
                            column * NetherChunk.HEIGHT,
                            this.blocks,
                            this.index(x, 0, z),
                            NetherChunk.HEIGHT);
                    }
                }
            }
        }

        /** All but the outermost chunks, in the order of the reference. */
        void decorateAll(NetherFeatures features, int denied) {
            FeatureArea area = new FeatureArea();
            for (int x = 1; x < this.size - 1; x++) {
                for (int z = 1; z < this.size - 1; z++) {
                    this.decorate(features, area, this.minChunkX + x, this.minChunkZ + z, denied);
                }
            }
        }

        void decorate(NetherFeatures features, FeatureArea area, int chunkX, int chunkZ, int denied) {
            area.reset(chunkX, chunkZ, this);
            features.decorate(
                area,
                this.generator.biomes()
                    .chunk(chunkX, chunkZ),
                chunkX,
                chunkZ,
                denied);
            area.changes((x, y, z, block) -> this.blocks[this.index(x, y, z)] = block);
        }

        @Override
        public byte block(int x, int y, int z) {
            return this.blocks[this.index(x, y, z)];
        }

        private int index(int x, int y, int z) {
            return ((x - (this.minChunkX << 4)) * this.size * 16 + z - (this.minChunkZ << 4)) * HEIGHT + y;
        }
    }
}
