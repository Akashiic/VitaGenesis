package com.akashiic.vitagenesis.feature;

import java.util.Arrays;
import java.util.BitSet;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLog;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.ChunkResend;
import com.akashiic.vitagenesis.ColumnHeights;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.overworld.OverworldGeneration;
import com.akashiic.vitagenesis.overworld.OverworldGenerator;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;

/**
 * The region of Below Core's decoration stage up to the sky: below 0 it is that region, and from 0 up it writes to the
 * storage of the chunks that have the ground of 26.4. Those of the old ground never change there. No neighbour is told
 * of a block. The light around the changes is made anew in {@link #light}, once the chunks around are there.
 */
final class OverworldRegion implements IDeepRegion, Ground {

    /** In the data of a chunk: its blocks above 0 around which the light has to be looked at. */
    private static final String LIGHT = "L";
    private static final int HEIGHT = 256;
    private static final int SIZE = 48;
    private static final int UNKNOWN = Integer.MIN_VALUE;
    private static final int[][] AROUND = { { 0, 0, 0 }, { 0, -1, 0 }, { 0, 1, 0 }, { -1, 0, 0 }, { 1, 0, 0 },
        { 0, 0, -1 }, { 0, 0, 1 } };

    private final IDeepRegion below;
    private final OverworldGenerator generator;
    private final int minChunkX;
    private final int minChunkZ;
    /** By chunk; null in those with the old ground. */
    private final Chunk[] chunks = new Chunk[9];
    private final OverworldBiomes.Area[] biomes = new OverworldBiomes.Area[9];
    private final int[] changed = new int[9];
    /** By chunk, the blocks whose light may have changed, as y, x and z. */
    private final BitSet[] light = new BitSet[9];
    private final BitSet[] columns = new BitSet[9];
    private final int[] oceanFloor = new int[SIZE * SIZE];
    private final int[] surface = new int[SIZE * SIZE];

    OverworldRegion(IDeepRegion below, OverworldGenerator generator) {
        this.below = below;
        this.generator = generator;
        this.minChunkX = below.centerChunkX() - 1;
        this.minChunkZ = below.centerChunkZ() - 1;
        for (int i = 0; i < 9; i++) {
            int chunkX = this.minChunkX + i / 3;
            int chunkZ = this.minChunkZ + i % 3;
            if (generator.isOld(chunkX, chunkZ)) continue;
            this.chunks[i] = below.chunkAt(chunkX << 4, chunkZ << 4);
            this.biomes[i] = generator.biomes(chunkX, chunkZ);
            this.light[i] = new BitSet();
            this.columns[i] = new BitSet(256);
        }
        Arrays.fill(this.oceanFloor, UNKNOWN);
        Arrays.fill(this.surface, UNKNOWN);
    }

    /** The place of a block's chunk in the arrays, or -1 outside the region. */
    private int index(int x, int z) {
        int i = (x >> 4) - this.minChunkX;
        int j = (z >> 4) - this.minChunkZ;
        return i < 0 || j < 0 || i > 2 || j > 2 ? -1 : i * 3 + j;
    }

    // ----------------------------------------------------------------------------------------------- the region

    @Override
    public WorldServer world() {
        return this.below.world();
    }

    @Override
    public long seed() {
        return this.below.seed();
    }

    @Override
    public int minY() {
        return this.below.minY();
    }

    @Override
    public int centerChunkX() {
        return this.below.centerChunkX();
    }

    @Override
    public int centerChunkZ() {
        return this.below.centerChunkZ();
    }

    @Override
    public Chunk chunkAt(int x, int z) {
        return this.below.chunkAt(x, z);
    }

    @Override
    public byte genStateAt(int x, int z) {
        return this.below.genStateAt(x, z);
    }

    @Override
    public Block getBlock(int x, int y, int z) {
        return this.below.getBlock(x, y, z);
    }

    @Override
    public int getMeta(int x, int y, int z) {
        return this.below.getMeta(x, y, z);
    }

    @Override
    public boolean setBlock(int x, int y, int z, Block block, int meta) {
        if (y < 0) return this.below.setBlock(x, y, z, block, meta);
        int i = this.index(x, z);
        Chunk chunk = i < 0 || y >= HEIGHT ? null : this.chunks[i];
        if (chunk == null) return false;
        // before the first change, as the ground is what the generator made
        this.measure(x, z);
        ExtendedBlockStorage section = chunk.getBlockStorageArray()[y >> 4];
        Block old = section == null ? Blocks.air : section.getBlockByExtId(x & 15, y & 15, z & 15);
        int oldMeta = section == null ? 0 : section.getExtBlockMetadata(x & 15, y & 15, z & 15);
        if (old == block && oldMeta == meta) return true;
        if (section == null || old.hasTileEntity(oldMeta) || block.hasTileEntity(meta)) {
            if (!chunk.func_150807_a(x & 15, y, z & 15, block, meta)) return false;
            // some blocks choose their own metadata when they are placed
            chunk.setBlockMetadata(x & 15, y, z & 15, meta);
        } else {
            section.func_150818_a(x & 15, y & 15, z & 15, block);
            section.setExtBlockMetadata(x & 15, y & 15, z & 15, meta);
        }
        this.changed[i] |= 1 << (y >> 4);
        if (old.getLightOpacity() != block.getLightOpacity() || old.getLightValue() != block.getLightValue()) {
            this.light[i].set(y << 8 | (x & 15) << 4 | z & 15);
            this.columns[i].set((z & 15) << 4 | x & 15);
        }
        return true;
    }

    @Override
    public TileEntity getTileEntity(int x, int y, int z) {
        if (y < 0) return this.below.getTileEntity(x, y, z);
        int i = this.index(x, z);
        return i < 0 || y >= HEIGHT || this.chunks[i] == null ? null : this.chunks[i].func_150806_e(x & 15, y, z & 15);
    }

    @Override
    public int placeOre(Random random, int x, int y, int z, int size, float discardOnAir, Block ore, int meta) {
        return this.below.placeOre(random, x, y, z, size, discardOnAir, ore, meta);
    }

    @Override
    public int placeBlob(Random random, int x, int y, int z, int size, float discardOnAir, Block block, int meta) {
        return this.below.placeBlob(random, x, y, z, size, discardOnAir, block, meta);
    }

    // ----------------------------------------------------------------------------------------------- the ground

    private int column(int x, int z) {
        return (x - (this.minChunkX << 4)) * SIZE + z - (this.minChunkZ << 4);
    }

    @Override
    public int oceanFloor(int x, int z) {
        if (this.index(x, z) < 0) return this.minY();
        this.measure(x, z);
        return this.oceanFloor[this.column(x, z)];
    }

    @Override
    public int surface(int x, int z) {
        if (this.index(x, z) < 0) return this.minY();
        this.measure(x, z);
        return this.surface[this.column(x, z)];
    }

    /** Trees and plants are not ground, wherever the chunk has them already. */
    private static boolean isGround(Block block) {
        Material m = block.getMaterial();
        return m.blocksMovement() && m != Material.leaves
            && m != Material.cactus
            && m != Material.gourd
            && !(block instanceof BlockLog);
    }

    private void measure(int x, int z) {
        int column = this.column(x, z);
        if (this.oceanFloor[column] != UNKNOWN) return;
        int y = this.chunkAt(x, z)
            .getTopFilledSegment() + 15;
        int surface = UNKNOWN;
        for (; y >= this.minY(); y--) {
            Block block = this.getBlock(x, y, z);
            boolean ground = isGround(block);
            if (surface == UNKNOWN && (ground || block.getMaterial()
                .isLiquid())) surface = y + 1;
            if (ground) break;
        }
        this.oceanFloor[column] = y + 1;
        this.surface[column] = surface == UNKNOWN ? this.minY() : surface;
    }

    @Override
    public OverworldBiome biome(int x, int y, int z) {
        int i = this.index(x, z);
        return i < 0 || this.biomes[i] == null ? null : this.biomes[i].at(x, y, z);
    }

    @Override
    public boolean hasAny(long mask) {
        for (OverworldBiomes.Area area : this.biomes) if (area != null && area.hasAny(mask)) return true;
        return false;
    }

    @Override
    public boolean isWritable(int x, int y, int z) {
        int i = this.index(x, z);
        return i >= 0 && (y < 0 || this.chunks[i] != null);
    }

    @Override
    public void flow(int x, int y, int z) {
        int i = this.index(x, z);
        // what is below 0 starts to flow in FluidActivation
        if (y < 0 || i < 0 || this.chunks[i] == null) return;
        Block block = this.getBlock(x, y, z);
        if (block != CaveBlocks.magma && !block.getMaterial()
            .isLiquid() || this.generator.reachesOldTerrain(this.chunks[i], x & 15, z & 15)) return;
        OverworldGeneration.addFluid(BellowAPI.getGeneratorData(this.chunks[i], VitaGenesis.GENERATOR_ID), x, y, z);
        this.chunks[i].setChunkModified();
    }

    // ------------------------------------------------------------------------------------------------ the light

    /** To be called after the last change. */
    void finish() {
        for (int i = 0; i < 9; i++) {
            if (this.changed[i] == 0) continue;
            Chunk chunk = this.chunks[i];
            BitSet light = this.light[i];
            boolean newHeights = false;
            for (int c = this.columns[i].nextSetBit(0); c >= 0; c = this.columns[i].nextSetBit(c + 1)) {
                newHeights |= measureHeight(chunk, c & 15, c >> 4, light);
            }
            if (newHeights) ColumnHeights.changed(chunk);
            if (!light.isEmpty()) {
                NBTTagCompound data = BellowAPI.getGeneratorData(chunk, VitaGenesis.GENERATOR_ID);
                for (int position : data.getIntArray(LIGHT)) light.set(position);
                int[] positions = new int[light.cardinality()];
                int count = 0;
                for (int p = light.nextSetBit(0); p >= 0; p = light.nextSetBit(p + 1)) positions[count++] = p;
                data.setIntArray(LIGHT, positions);
            }
            ChunkResend.sections(this.world(), chunk, this.changed[i]);
        }
    }

    /**
     * The height from which the sky is seen, and the blocks that see it no more or for the first time.
     *
     * @return whether it is another one now
     */
    private static boolean measureHeight(Chunk chunk, int x, int z, BitSet light) {
        int y = chunk.getTopFilledSegment() + 16;
        while (y > 0 && chunk.func_150808_b(x, y - 1, z) == 0) y--;
        int column = z << 4 | x;
        int old = chunk.heightMap[column];
        chunk.precipitationHeightMap[column] = -999;
        if (y == old) return false;
        chunk.heightMap[column] = y;
        chunk.heightMapMinimum = Math.min(chunk.heightMapMinimum, y);
        for (int at = Math.min(y, old); at < Math.max(y, old); at++) light.set(at << 8 | x << 4 | z);
        return true;
    }

    /** Makes the light around the changes of a chunk, once the chunks around it are there. */
    static void light(WorldServer world, Chunk chunk, NBTTagCompound data) {
        if (!data.hasKey(LIGHT)) return;
        int[] positions = data.getIntArray(LIGHT);
        data.removeTag(LIGHT);
        int sections = 0;
        for (int position : positions) {
            int x = chunk.xPosition << 4 | position >> 4 & 15;
            int y = position >> 8;
            int z = chunk.zPosition << 4 | position & 15;
            boolean lit = chunk.getBlock(x & 15, y, z & 15)
                .getLightValue() > 0;
            if (lit || isLit(world, EnumSkyBlock.Block, x, y, z)) {
                world.updateLightByType(EnumSkyBlock.Block, x, y, z);
                sections |= 1 << (y >> 4);
            }
            if (chunk.canBlockSeeTheSky(x & 15, y, z & 15) || isLit(world, EnumSkyBlock.Sky, x, y, z)) {
                world.updateLightByType(EnumSkyBlock.Sky, x, y, z);
                sections |= 1 << (y >> 4);
            }
        }
        ChunkResend.sections(world, chunk, sections);
    }

    private static boolean isLit(WorldServer world, EnumSkyBlock kind, int x, int y, int z) {
        for (int[] d : AROUND) {
            if (y + d[1] >= 0 && y + d[1] < HEIGHT && world.getSavedLightValue(kind, x + d[0], y + d[1], z + d[2]) > 0)
                return true;
        }
        return false;
    }
}
