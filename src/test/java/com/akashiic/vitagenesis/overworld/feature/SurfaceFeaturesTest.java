package com.akashiic.vitagenesis.overworld.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.nether.Parity;
import com.akashiic.vitagenesis.noise.LegacyRandom;
import com.akashiic.vitagenesis.noise.SampleGrid;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;
import com.akashiic.vitagenesis.overworld.blend.Blender;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;
import com.akashiic.vitagenesis.overworld.terrain.OverworldChunk;
import com.akashiic.vitagenesis.overworld.terrain.OverworldTerrainGenerator;

/** The trees and plants of a place of each biome against those of 26.4.1 (see tools/parity/parity.sh). */
class SurfaceFeaturesTest {

    private static final String[] TERRAIN = { "air", "water", "lava", "stone", "deepslate", "bedrock", "granite",
        "tuff", "copper_ore", "raw_copper_block", "deepslate_iron_ore", "raw_iron_block", "grass_block", "dirt",
        "coarse_dirt", "podzol", "mycelium", "mud", "sand", "red_sand", "sandstone", "red_sandstone", "gravel",
        "snow_block", "powder_snow", "ice", "packed_ice", "calcite", "cinnabar", "sulfur", "terracotta",
        "white_terracotta", "orange_terracotta", "yellow_terracotta", "brown_terracotta", "red_terracotta",
        "light_gray_terracotta" };

    @Test
    void everyBlockIsThatOfTheGame() throws IOException {
        Parity.checkInParallel(
            "surface_features.txt",
            (kind, seed, grid) -> kind.equals("surface_feature") ? features(grid) : new Place(seed, grid).blocks());
    }

    private static int[] features(SampleGrid grid) {
        List<SurfaceFeatures.Entry> all = SurfaceFeatures.all();
        assertEquals(grid.sizeX, all.size());
        return Parity.each(grid, (x, y, z) -> {
            SurfaceFeatures.Entry entry = all.get(x);
            return switch (y) {
                case 0 -> entry.step;
                case 1 -> entry.index;
                case 2 -> entry.name.hashCode();
                case 3 -> (int) entry.biomes;
                default -> (int) (entry.biomes >>> 32);
            };
        });
    }

    /** 4 x 4 chunks, of which the ones in the middle are decorated. */
    static final class Place implements SurfaceArea.Source {

        private static final int CHUNKS = 4;
        private static final int SIZE = CHUNKS * 16;
        private static final int HEIGHT = OverworldChunk.TOP - OverworldChunk.MIN_Y;

        private final SampleGrid grid;
        private final State[] states = new State[SIZE * SIZE * HEIGHT];
        private final int[][] terrain = new int[2][SIZE * SIZE];
        private final OverworldBiomes.Area[] biomes = new OverworldBiomes.Area[CHUNKS * CHUNKS];

        Place(long seed, SampleGrid grid) {
            this.grid = grid;
            OverworldNoises noises = new OverworldNoises(seed);
            OverworldTerrainGenerator generator = new OverworldTerrainGenerator(
                seed,
                noises,
                new OverworldBiomes(seed, noises),
                OverworldChunk.MIN_Y);
            State[] codes = Arrays.stream(TERRAIN)
                .map(State::of)
                .toArray(State[]::new);
            byte[] blocks = new byte[OverworldChunk.size(OverworldChunk.MIN_Y)];
            int minChunkX = grid.minX >> 4;
            int minChunkZ = grid.minZ >> 4;
            for (int chunk = 0; chunk < this.biomes.length; chunk++) {
                int chunkX = minChunkX + chunk / CHUNKS;
                int chunkZ = minChunkZ + chunk % CHUNKS;
                this.biomes[chunk] = generator.biomes(chunkX, chunkZ, Blender.EMPTY, id -> null);
                generator.generate(this.biomes[chunk], null, blocks, new BitSet());
                for (int i = 0; i < blocks.length; i++) {
                    int column = i / HEIGHT;
                    int x = (chunk / CHUNKS << 4) + (column >> 4);
                    int z = (chunk % CHUNKS << 4) + (column & 15);
                    this.states[(x * SIZE + z) * HEIGHT + i % HEIGHT] = codes[blocks[i]];
                }
            }
            for (int column = 0; column < SIZE * SIZE; column++) {
                this.terrain[0][column] = this.scan(Surface.WORLD_SURFACE_WG, column);
                this.terrain[1][column] = this.scan(Surface.OCEAN_FLOOR_WG, column);
            }
            SurfaceArea area = new SurfaceArea(OverworldChunk.MIN_Y, OverworldChunk.TOP);
            for (int x = 1; x < CHUNKS - 1; x++) {
                for (int z = 1; z < CHUNKS - 1; z++) {
                    area.reset(minChunkX + x, minChunkZ + z, this, new LegacyRandom(0L));
                    SurfaceFeatures.place(area, seed, minChunkX + x, minChunkZ + z, -1L, 0);
                    area.changes((blockX, y, blockZ, state) -> this.states[this.index(blockX, y, blockZ)] = state);
                }
            }
        }

        private int scan(Surface surface, int column) {
            int y = HEIGHT;
            while (y > 0 && !surface.counts(this.states[column * HEIGHT + y - 1])) y--;
            return y + OverworldChunk.MIN_Y;
        }

        int[] blocks() {
            return Parity.each(
                this.grid,
                (x, y, z) -> this.state(x, y, z)
                    .toString()
                    .hashCode());
        }

        private int column(int x, int z) {
            return (x - this.grid.minX) * SIZE + z - this.grid.minZ;
        }

        private int index(int x, int y, int z) {
            return this.column(x, z) * HEIGHT + y - OverworldChunk.MIN_Y;
        }

        @Override
        public State state(int x, int y, int z) {
            return this.states[this.index(x, y, z)];
        }

        @Override
        public int top(int x, int z) {
            return OverworldChunk.TOP;
        }

        @Override
        public int terrainHeight(boolean floor, int x, int z) {
            return this.terrain[floor ? 1 : 0][this.column(x, z)];
        }

        @Override
        public OverworldBiome biome(int x, int y, int z) {
            int chunkX = x - this.grid.minX >> 4;
            int chunkZ = z - this.grid.minZ >> 4;
            return this.biomes[chunkX * CHUNKS + chunkZ].at(x, y, z);
        }
    }
}
