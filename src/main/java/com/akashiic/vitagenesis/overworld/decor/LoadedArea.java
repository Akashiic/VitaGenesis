package com.akashiic.vitagenesis.overworld.decor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.vitagenesis.overworld.OverworldGeneration;
import com.akashiic.vitagenesis.overworld.OverworldGenerator;
import com.akashiic.vitagenesis.overworld.WorldBiomes;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;
import com.akashiic.vitagenesis.overworld.blend.OldTerrain;
import com.akashiic.vitagenesis.overworld.feature.State;
import com.akashiic.vitagenesis.overworld.feature.SurfaceArea;

/**
 * The chunks around one that are loaded: 3 x 3 for its features, one more on each side for their light. It never loads
 * one, and writes to the storage of the chunks: no neighbour is told, which saves the updates of thousands of blocks.
 * It reads what is below 0 but writes nothing there.
 */
final class LoadedArea implements SurfaceArea.Source {

    static final int RADIUS = 2;
    static final int SIZE = 2 * RADIUS + 1;
    private static final int HEIGHT = 256;
    /** The bottom of the world in 26.4, whatever Below Core has. */
    private static final int UNKNOWN_RAIN_HEIGHT = -999;

    private final WorldServer world;
    private final OldTerrain oldTerrain;
    private final Chunk[] chunks = new Chunk[SIZE * SIZE];
    private final ExtendedBlockStorage[][] sections = new ExtendedBlockStorage[SIZE * SIZE][];
    private final boolean[] writable = new boolean[SIZE * SIZE];
    /** By chunk, the terrain as {@link TerrainHeights} has it, or null if that is not known any more. */
    private final int[][] heights = new int[SIZE * SIZE][];
    /** By chunk, the sections that a client that has the chunk needs again. */
    private final int[] changed = new int[SIZE * SIZE];
    /** By column, what the world says at the surface; null for a biome of another mod. */
    private final OverworldBiome[] biomes = new OverworldBiome[48 * 48];
    /** By chunk, the biomes at all heights, or null for old ground. */
    private final OverworldBiomes.Area[] areas = new OverworldBiomes.Area[SIZE * SIZE];
    /** Where the new block lets other light through, or gives other light, as x, y and z. */
    final List<int[]> relit = new ArrayList<>();
    /** The blocks that need more than their place in the storage. */
    final List<int[]> withTiles = new ArrayList<>();
    final List<int[]> inWater = new ArrayList<>();
    private int minChunkX;
    private int minChunkZ;

    LoadedArea(WorldServer world, OldTerrain oldTerrain) {
        this.world = world;
        this.oldTerrain = oldTerrain;
    }

    void moveTo(int chunkX, int chunkZ) {
        this.minChunkX = chunkX - RADIUS;
        this.minChunkZ = chunkZ - RADIUS;
        this.relit.clear();
        this.withTiles.clear();
        this.inWater.clear();
        IChunkProvider provider = this.world.getChunkProvider();
        OverworldGenerator generator = OverworldGeneration.generator(this.world);
        for (int i = 0; i < this.chunks.length; i++) {
            int cx = this.minChunkX + i / SIZE;
            int cz = this.minChunkZ + i % SIZE;
            Chunk chunk = provider.chunkExists(cx, cz) ? provider.provideChunk(cx, cz) : null;
            this.chunks[i] = chunk;
            this.sections[i] = chunk == null ? null : chunk.getBlockStorageArray();
            this.writable[i] = chunk != null && !this.oldTerrain.isOld(cx, cz);
            this.heights[i] = chunk == null ? null : TerrainHeights.of(chunk);
            this.changed[i] = 0;
            boolean inner = i / SIZE > 0 && i / SIZE < SIZE - 1 && i % SIZE > 0 && i % SIZE < SIZE - 1;
            this.areas[i] = inner && generator != null ? generator.biomes(cx, cz) : null;
        }
        for (int i = 0; i < this.biomes.length; i++) {
            int x = i / 48;
            int z = i % 48;
            Chunk chunk = this.chunks[((x >> 4) + 1) * SIZE + (z >> 4) + 1];
            this.biomes[i] = WorldBiomes
                .official(chunk.getBiomeGenForWorldCoords(x & 15, z & 15, this.world.getWorldChunkManager()).biomeID);
        }
    }

    /** Forgets the chunks, so that they can be unloaded. */
    void release() {
        Arrays.fill(this.chunks, null);
        Arrays.fill(this.sections, null);
        Arrays.fill(this.heights, null);
        Arrays.fill(this.areas, null);
    }

    /** The ordinals of the biomes of 26.4 in the 3 x 3 chunks, one bit each. */
    long presentBiomes() {
        long present = 0L;
        for (OverworldBiome biome : this.biomes) if (biome != null) present |= 1L << biome.ordinal();
        for (OverworldBiomes.Area area : this.areas) if (area != null) present |= area.present();
        return present;
    }

    private int index(int x, int z) {
        return ((x >> 4) - this.minChunkX) * SIZE + (z >> 4) - this.minChunkZ;
    }

    /** @return null if the chunk is not loaded, or too far away */
    Chunk chunk(int x, int z) {
        int cx = (x >> 4) - this.minChunkX;
        int cz = (z >> 4) - this.minChunkZ;
        return cx < 0 || cz < 0 || cx >= SIZE || cz >= SIZE ? null : this.chunks[cx * SIZE + cz];
    }

    /** One from 0 on, or null. */
    ExtendedBlockStorage section(int x, int y, int z) {
        ExtendedBlockStorage[] sections = this.sections[this.index(x, z)];
        return sections == null ? null : sections[y >> 4];
    }

    Block blockAt(int x, int y, int z) {
        ExtendedBlockStorage section = this.section(x, y, z);
        return section == null ? Blocks.air : section.getBlockByExtId(x & 15, y & 15, z & 15);
    }

    @Override
    public State state(int x, int y, int z) {
        ExtendedBlockStorage section = y >= 0 ? this.section(x, y, z)
            : BellowAPI.getDeepSection(this.chunks[this.index(x, z)], y >> 4);
        if (section == null) return State.AIR;
        Block block = section.getBlockByExtId(x & 15, y & 15, z & 15);
        return block == Blocks.air ? State.AIR
            : SurfaceBlocks.state(block, section.getExtBlockMetadata(x & 15, y & 15, z & 15));
    }

    @Override
    public int top(int x, int z) {
        return this.chunks[this.index(x, z)].getTopFilledSegment() + 16;
    }

    @Override
    public int terrainHeight(boolean floor, int x, int z) {
        int[] heights = this.heights[this.index(x, z)];
        if (heights != null) return TerrainHeights.get(heights, floor, x & 15, z & 15);
        int y = this.top(x, z) - 1;
        while (y > 0) {
            Block block = this.blockAt(x, y, z);
            if (floor ? block.getMaterial()
                .blocksMovement() : block != Blocks.air) break;
            y--;
        }
        return y + 1;
    }

    /** On top of a tree or at the foot of a cliff the biome may be another one than on the ground. */
    @Override
    public OverworldBiome biome(int x, int y, int z) {
        OverworldBiome surface = this.biomes[(x - (this.minChunkX + 1 << 4)) * 48 + z - (this.minChunkZ + 1 << 4)];
        OverworldBiomes.Area area = this.areas[this.index(x, z)];
        return surface == null || area == null ? surface : area.at(x, y, z);
    }

    /** Whether the blocks next to a column can be asked for without loading a chunk. */
    boolean isLoadedAround(int x, int z) {
        return this.chunk(x - 1, z) != null && this.chunk(x + 1, z) != null
            && this.chunk(x, z - 1) != null
            && this.chunk(x, z + 1) != null;
    }

    /** Whether a feature may have placed what is there. */
    boolean isKnown(int x, int y, int z) {
        ExtendedBlockStorage section = this.section(x, y, z);
        return section != null
            && !SurfaceBlocks.isForeign(this.blockAt(x, y, z), section.getExtBlockMetadata(x & 15, y & 15, z & 15));
    }

    /** Leaves the place as it is in a chunk with old terrain, and without a block for the state. */
    void set(int x, int y, int z, State state) {
        int i = this.index(x, z);
        SurfaceBlocks.Placed placed = SurfaceBlocks.placed(state);
        Block block = placed.block;
        if (y < 0 || block == null || !this.writable[i]) return;
        ExtendedBlockStorage section = this.sections[i][y >> 4];
        if (section == null) {
            if (block == Blocks.air) return;
            section = this.create(x, y, z);
        }
        Block old = section.getBlockByExtId(x & 15, y & 15, z & 15);
        section.func_150818_a(x & 15, y & 15, z & 15, block);
        section.setExtBlockMetadata(x & 15, y & 15, z & 15, placed.meta);
        this.chunks[i].precipitationHeightMap[(z & 15) << 4 | x & 15] = UNKNOWN_RAIN_HEIGHT;
        this.changed(x, y, z);
        int[] at = { x, y, z };
        if (old.getLightOpacity() != block.getLightOpacity() || old.getLightValue() > 0
            || block.getLightValue(this.world, x, y, z) > 0) this.relit.add(at);
        if (block.hasTileEntity(placed.meta)) this.withTiles.add(at);
        if (placed.inWater) this.inWater.add(at);
    }

    /** With the light that the game gives a place without a section. */
    ExtendedBlockStorage create(int x, int y, int z) {
        int i = this.index(x, z);
        ExtendedBlockStorage section = new ExtendedBlockStorage(y >> 4 << 4, true);
        int[] sky = this.chunks[i].heightMap;
        for (int column = 0; column < 256; column++) {
            for (int dy = Math.max(0, sky[column] - section.getYLocation()); dy < 16; dy++)
                section.setExtSkylightValue(column & 15, dy, column >> 4, 15);
        }
        return this.sections[i][y >> 4] = section;
    }

    void changed(int x, int y, int z) {
        this.changed[this.index(x, z)] |= 1 << (y >> 4);
    }

    /** The chunks that changed, with their sections as bits. */
    void forEachChanged(Changed action) {
        for (int i = 0; i < this.chunks.length; i++) {
            if (this.changed[i] != 0) action.accept(this.chunks[i], this.changed[i]);
        }
    }

    interface Changed {

        void accept(Chunk chunk, int sections);
    }

    static boolean isInWorld(int y) {
        return y >= 0 && y < HEIGHT;
    }
}
