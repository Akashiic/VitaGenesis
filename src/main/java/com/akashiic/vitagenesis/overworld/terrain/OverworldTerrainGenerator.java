package com.akashiic.vitagenesis.overworld.terrain;

import java.util.BitSet;

import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;
import com.akashiic.vitagenesis.overworld.blend.Blender;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;

/**
 * The terrain of the overworld of 26.4 for one world seed ({@code NoiseBasedChunkGenerator} and
 * {@code ChunkTerrainBuilder}): ground, water, ore veins, surface and caves from -64 to 319, equal to the game block by
 * block ({@code tools/parity}). It does not know the world. For one thread, as it keeps what it works with.
 */
public final class OverworldTerrainGenerator {

    /** What structures do to the ground around them. */
    public interface Shaper {

        /** Above this height they leave the ground as it is. */
        int top();

        /** What is added to the density of a block, which is ground above 0. */
        double density(int x, int y, int z);
    }

    private final long seed;
    private final int minY;
    private final int height;
    private final OverworldBiomes biomes;
    private final ColumnCache columns;
    private final OverworldDensity density;
    private final Aquifer aquifer;
    private final OverworldCaves caves;
    private final OverworldSurface surface;
    private final SurfacePillars pillars;

    private final float[] densities;
    /** One more than the index of the highest block of each column that is not air. */
    private final int[] tops = new int[256];

    /**
     * @param minY the floor, a multiple of 16. Above -64 a deeper floor changes nothing but what closed the caves just
     *             above it, the lava there and the caves that come up from below.
     */
    public OverworldTerrainGenerator(long seed, OverworldNoises noises, OverworldBiomes biomes, int minY) {
        this.seed = seed;
        this.minY = minY;
        this.height = OverworldChunk.TOP - minY;
        this.densities = new float[OverworldChunk.size(minY)];
        this.caves = new OverworldCaves(minY);
        this.biomes = biomes;
        this.columns = new ColumnCache(noises);
        this.density = new OverworldDensity(noises, this.columns, minY);
        this.aquifer = new Aquifer(noises, this.columns, minY);
        this.surface = new OverworldSurface(noises, this.columns, minY);
        this.pillars = new SurfacePillars(noises, minY);
    }

    public OverworldBiomes.Area biomes(int chunkX, int chunkZ, Blender blender, OverworldBiomes.OldBiomes oldBiomes) {
        return this.biomes.chunk(this.columns, chunkX, chunkZ, blender, oldBiomes);
    }

    /**
     * Fills {@code out}, in the order of {@link OverworldChunk#index}, with the constants of {@link OverworldChunk}.
     *
     * @param area    the {@link #biomes} of the chunk
     * @param shaper  what the structures do, or null
     * @param flowing gets the indices of the fluids that have to move once they are in a world
     */
    public void generate(OverworldBiomes.Area area, Shaper shaper, byte[] out, BitSet flowing) {
        int chunkX = area.chunkX;
        int chunkZ = area.chunkZ;
        flowing.clear();
        this.columns.start(area.blender);
        this.caves.carve(this.seed, chunkX, chunkZ);
        this.surface.start(chunkX, chunkZ, area);
        this.fillGround(area, shaper, out, flowing);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int gradientX = this.top(Math.min(x + 1, 15), z) - this.top(Math.max(x - 1, 0), z);
                int gradientZ = this.top(x, Math.min(z + 1, 15)) - this.top(x, Math.max(z - 1, 0));
                this.surface.column(x, z, gradientX, gradientZ);
                int blockX = (chunkX << 4) + x;
                int blockZ = (chunkZ << 4) + z;
                int start = (x << 4 | z) * this.height;
                int height = this.height(x, z);
                OverworldBiome biome = area.at(blockX, Math.min(height, OverworldChunk.TOP - 1), blockZ);
                int top = this.top(x, z) - 1;
                if (biome == OverworldBiome.ERODED_BADLANDS) {
                    this.pillars.raiseBadlands(blockX, blockZ, top, out, start);
                    while (top < this.height - 1 && out[start + top + 1] != OverworldChunk.AIR) top++;
                }
                this.fillSurface(area.blender, blockX, blockZ, top, start, out, flowing);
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

    /** The first height above the ground and the water of a column of the last chunk, x and z from 0 to 15. */
    public int height(int x, int z) {
        return this.top(x, z) + this.minY;
    }

    /** About where the ground of a column is, for a chunk with this blender. */
    public int surface(Blender blender, int x, int z) {
        this.columns.start(blender);
        return this.columns.smoothSurface(x, z);
    }

    /** Stone, fluids and air, before the caves of the carvers. */
    private void fillGround(OverworldBiomes.Area area, Shaper shaper, byte[] out, BitSet flowing) {
        int minX = area.chunkX << 4;
        int minZ = area.chunkZ << 4;
        Aquifer aquifer = this.aquifer;
        aquifer.start(area.chunkX, area.chunkZ);
        int atLeastY = shaper == null ? aquifer.highest() : Math.max(aquifer.highest(), shaper.top());
        int known = this.density.fill(area.chunkX, area.chunkZ, atLeastY, area.blender, this.densities);
        int shaped = shaper == null ? 0 : shaper.top() - this.minY + 1;
        int sea = OverworldChunk.SEA_LEVEL - this.minY;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int start = (x << 4 | z) * this.height;
                int top = 0;
                for (int i = 0; i < this.height; i++) {
                    int y = this.minY + i;
                    byte block;
                    if (i >= known) {
                        block = i < sea ? OverworldChunk.WATER : OverworldChunk.AIR;
                    } else {
                        float density = this.densities[start + i];
                        if (i < shaped) density += (float) shaper.density(minX + x, y, minZ + z);
                        block = aquifer.at(minX + x, y, minZ + z, density);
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
    private void fillSurface(Blender blender, int x, int z, int top, int start, byte[] out, BitSet flowing) {
        int above = 0;
        int water = OverworldSurface.NO_WATER;
        int bottom = Integer.MAX_VALUE;
        boolean opened = false;
        for (int i = top; i >= 0; i--) {
            int y = this.minY + i;
            boolean carved = this.caves.isCarved(x & 15, y, z & 15) && !blender.blocksCarver(x & 15, y, z & 15);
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
