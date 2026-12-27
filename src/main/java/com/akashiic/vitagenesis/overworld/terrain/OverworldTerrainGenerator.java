package com.akashiic.vitagenesis.overworld.terrain;

import java.util.BitSet;

import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;

/**
 * The terrain of the overworld of 26.4 for one world seed ({@code NoiseBasedChunkGenerator} and
 * {@code ChunkTerrainBuilder}): ground, water, ore veins, surface and caves from -64 to 319, equal to the game block by
 * block ({@code tools/parity}). It does not know the world. For one thread, as it keeps what it works with.
 */
public final class OverworldTerrainGenerator {

    private final long seed;
    private final OverworldBiomes biomes;
    private final ColumnCache columns;
    private final OverworldDensity density;
    private final Aquifer aquifer;
    private final OverworldCaves caves = new OverworldCaves();
    private final OverworldSurface surface;
    private final SurfacePillars pillars;

    private final float[] densities = new float[OverworldChunk.SIZE];
    /** One more than the index of the highest block of each column that is not air. */
    private final int[] tops = new int[256];

    public OverworldTerrainGenerator(long seed) {
        OverworldNoises noises = new OverworldNoises(seed);
        this.seed = seed;
        this.biomes = new OverworldBiomes(seed, noises);
        this.columns = new ColumnCache(noises);
        this.density = new OverworldDensity(noises, this.columns);
        this.aquifer = new Aquifer(noises, this.columns);
        this.surface = new OverworldSurface(noises, this.columns);
        this.pillars = new SurfacePillars(noises);
    }

    public OverworldBiomes.Area biomes(int chunkX, int chunkZ) {
        return this.biomes.chunk(this.columns, chunkX, chunkZ);
    }

    /**
     * Fills {@code out}, in the order of {@link OverworldChunk#index}, with the constants of {@link OverworldChunk}.
     *
     * @param area    the {@link #biomes} of the chunk
     * @param flowing gets the indices of the fluids that have to move once they are in a world
     */
    public void generate(int chunkX, int chunkZ, OverworldBiomes.Area area, byte[] out, BitSet flowing) {
        flowing.clear();
        this.caves.carve(this.seed, chunkX, chunkZ);
        this.surface.start(chunkX, chunkZ, area);
        this.fillGround(chunkX << 4, chunkZ << 4, out, flowing);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int gradientX = this.top(Math.min(x + 1, 15), z) - this.top(Math.max(x - 1, 0), z);
                int gradientZ = this.top(x, Math.min(z + 1, 15)) - this.top(x, Math.max(z - 1, 0));
                this.surface.column(x, z, gradientX, gradientZ);
                int blockX = (chunkX << 4) + x;
                int blockZ = (chunkZ << 4) + z;
                int start = OverworldChunk.index(x, OverworldChunk.MIN_Y, z);
                int height = this.top(x, z) + OverworldChunk.MIN_Y;
                int highest = OverworldChunk.MIN_Y + OverworldChunk.HEIGHT - 1;
                OverworldBiome biome = area.at(blockX, Math.min(height, highest), blockZ);
                int top = this.top(x, z) - 1;
                if (biome == OverworldBiome.ERODED_BADLANDS) {
                    this.pillars.raiseBadlands(blockX, blockZ, top, out, start);
                    while (top < OverworldChunk.HEIGHT - 1 && out[start + top + 1] != OverworldChunk.AIR) top++;
                }
                this.fillSurface(blockX, blockZ, top, start, out, flowing);
                if (biome == OverworldBiome.FROZEN_OCEAN || biome == OverworldBiome.DEEP_FROZEN_OCEAN) {
                    boolean deep = biome == OverworldBiome.DEEP_FROZEN_OCEAN;
                    int bottom = this.surface.minSurface();
                    this.pillars.raiseIceberg(blockX, blockZ, deep, bottom, height, this.caves, out, start);
                }
            }
        }
    }

    private int top(int x, int z) {
        return this.tops[x << 4 | z];
    }

    /** Stone, fluids and air, before the caves of the carvers. */
    private void fillGround(int minX, int minZ, byte[] out, BitSet flowing) {
        Aquifer aquifer = this.aquifer;
        aquifer.start(minX >> 4, minZ >> 4);
        int known = this.density.fill(minX >> 4, minZ >> 4, aquifer.highest(), this.densities);
        int sea = OverworldChunk.SEA_LEVEL - OverworldChunk.MIN_Y;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int start = OverworldChunk.index(x, OverworldChunk.MIN_Y, z);
                int top = 0;
                for (int i = 0; i < OverworldChunk.HEIGHT; i++) {
                    int y = OverworldChunk.MIN_Y + i;
                    byte block;
                    if (i >= known) {
                        block = i < sea ? OverworldChunk.WATER : OverworldChunk.AIR;
                    } else {
                        block = aquifer.at(minX + x, y, minZ + z, this.densities[start + i]);
                        if (aquifer.isFlowing() && block != OverworldChunk.AIR) flowing.set(start + i);
                    }
                    out[start + i] = block;
                    if (block != OverworldChunk.AIR) top = i + 1;
                }
                this.tops[x << 4 | z] = top;
            }
        }
    }

    /** {@code ChunkTerrainBuilder.fillColumn}. */
    private void fillSurface(int x, int z, int top, int start, byte[] out, BitSet flowing) {
        int above = 0;
        int water = OverworldSurface.NO_WATER;
        int bottom = Integer.MAX_VALUE;
        boolean opened = false;
        for (int i = top; i >= 0; i--) {
            int y = OverworldChunk.MIN_Y + i;
            boolean carved = this.caves.isCarved(x & 15, y, z & 15);
            byte ground = out[start + i];
            if (ground != OverworldChunk.STONE) {
                if (ground == OverworldChunk.AIR) {
                    above = 0;
                    water = OverworldSurface.NO_WATER;
                } else if (water == OverworldSurface.NO_WATER) water = y + 1;
                opened &= carved;
                continue;
            }
            if (i <= bottom) {
                // the lowest block of the rock that starts here
                bottom = i;
                while (bottom > 0 && out[start + bottom - 1] == OverworldChunk.STONE) bottom--;
                if (bottom == 0) bottom = Short.MIN_VALUE;
            }
            above++;
            int below = i - bottom + 1;
            byte block = this.surface.at(y, above, below, water);
            if (carved && block != OverworldChunk.BEDROCK) {
                byte open = this.aquifer.at(x, y, z, 0.0F);
                if (open != OverworldChunk.STONE) {
                    opened |= above == 1;
                    out[start + i] = open;
                    if (this.aquifer.isFlowing() && open != OverworldChunk.AIR) flowing.set(start + i);
                    continue;
                }
            }
            if (opened) {
                // the soil under the floor that a cave took becomes a floor itself
                if (block == OverworldChunk.DIRT) block = this.surface.at(y, 1, below, water);
                opened = false;
            }
            out[start + i] = block;
            if (block == OverworldChunk.WATER) flowing.set(start + i);
        }
    }
}
