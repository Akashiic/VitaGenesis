package com.akashiic.vitagenesis.end;

import java.util.Arrays;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityEnderCrystal;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.feature.WorldGenSpikes;

import com.akashiic.vitagenesis.ChunkResend;
import com.akashiic.vitagenesis.ColumnHeights;
import com.akashiic.vitagenesis.end.feature.EndArea;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameRegistry;

/**
 * The loaded 3 x 3 chunks around one that gets its features. Blocks go straight to the storage of the chunks: no
 * neighbour is told. In chunks that are older than the generator everything is foreign, so nothing changes there.
 */
final class LoadedEnd implements EndArea {

    private static final int SIZE = 3;
    private static final int WORLD_HEIGHT = 256;
    private static final int DEAD_FLOWER = 5;
    private static final int UNKNOWN_RAIN_HEIGHT = -999;
    /** What the return gateways of 26.4 have as their exit. */
    private static final int[] ARRIVAL = { 100, 50, 0 };

    private final World world;
    private final Block chorusPlant = GameRegistry.findBlock("etfuturum", "chorus_plant");
    private final Block chorusFlower = GameRegistry.findBlock("etfuturum", "chorus_flower");
    private final Block gateway = GameRegistry.findBlock("etfuturum", "end_gateway");
    private final Chunk[] chunks = new Chunk[SIZE * SIZE];
    /** By chunk, the sections that a client that has the chunk needs again. */
    private final int[] changed = new int[SIZE * SIZE];
    private final boolean[] newHeights = new boolean[SIZE * SIZE];
    private int minChunkX;
    private int minChunkZ;
    private boolean shining;

    LoadedEnd(World world) {
        this.world = world;
    }

    void moveTo(int chunkX, int chunkZ) {
        this.minChunkX = chunkX - 1;
        this.minChunkZ = chunkZ - 1;
        this.shining = false;
        for (int i = 0; i < this.chunks.length; i++) {
            this.chunks[i] = this.world.getChunkFromChunkCoords(this.minChunkX + i / SIZE, this.minChunkZ + i % SIZE);
            this.changed[i] = 0;
            this.newHeights[i] = false;
        }
    }

    /** Saves the chunks that changed and sends them, and forgets all, so that they can be unloaded. */
    void release() {
        for (int i = 0; i < this.chunks.length; i++) {
            if (this.newHeights[i]) ColumnHeights.changed(this.chunks[i]);
            if (this.changed[i] != 0) ChunkResend.sections(this.world, this.chunks[i], this.changed[i]);
        }
        Arrays.fill(this.chunks, null);
    }

    /** Whether something with light was built, always in the chunk in the middle. */
    boolean isShining() {
        return this.shining;
    }

    private int index(int x, int z) {
        return ((x >> 4) - this.minChunkX) * SIZE + (z >> 4) - this.minChunkZ;
    }

    @Override
    public byte block(int x, int y, int z) {
        Chunk chunk = this.chunks[this.index(x, z)];
        if (!EndChunks.isGenerated(chunk)) return FOREIGN;
        Block block = chunk.getBlock(x & 15, y, z & 15);
        if (block == Blocks.air) return AIR;
        if (block == Blocks.end_stone) return END_STONE;
        if (block == this.chorusPlant) return CHORUS_PLANT;
        if (block == this.chorusFlower) return CHORUS_FLOWER;
        if (block == Blocks.obsidian) return OBSIDIAN;
        if (block == Blocks.bedrock) return BEDROCK;
        return block == this.gateway ? GATEWAY : FOREIGN;
    }

    @Override
    public void set(int x, int y, int z, byte code) {
        Block block = this.block(code);
        byte old = this.block(x, y, z);
        if (block == null || old == code || old == FOREIGN || y < 0 || y >= WORLD_HEIGHT) return;
        int i = this.index(x, z);
        Chunk chunk = this.chunks[i];
        ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
        ExtendedBlockStorage section = sections[y >> 4];
        if (section == null) {
            section = sections[y >> 4] = new ExtendedBlockStorage(y >> 4 << 4, !this.world.provider.hasNoSky);
        }
        section.func_150818_a(x & 15, y & 15, z & 15, block);
        section.setExtBlockMetadata(x & 15, y & 15, z & 15, code == CHORUS_FLOWER ? DEAD_FLOWER : 0);
        this.newHeights[i] |= this.updateHeight(chunk, x & 15, y, z & 15, block);
        this.changed[i] |= 1 << (y >> 4);
    }

    /** @return null for a block that is disabled */
    private Block block(byte code) {
        return switch (code) {
            case AIR -> Blocks.air;
            case END_STONE -> Blocks.end_stone;
            case CHORUS_PLANT -> this.chorusPlant;
            case CHORUS_FLOWER -> this.chorusFlower;
            case OBSIDIAN -> Blocks.obsidian;
            default -> throw new IllegalArgumentException("Not a block of the features: " + code);
        };
    }

    /** @return whether the column sees the sky from another height now */
    private boolean updateHeight(Chunk chunk, int x, int y, int z, Block block) {
        int column = z << 4 | x;
        chunk.precipitationHeightMap[column] = UNKNOWN_RAIN_HEIGHT;
        int old = chunk.heightMap[column];
        int height = old;
        if (block.getLightOpacity() > 0) height = Math.max(height, y + 1);
        else if (y == height - 1) while (height > 0 && chunk.func_150808_b(x, height - 1, z) == 0) height--;
        chunk.heightMap[column] = height;
        chunk.heightMapMinimum = Math.min(chunk.heightMapMinimum, height);
        return height != old;
    }

    @Override
    public int height(int x, int z) {
        Chunk chunk = this.chunks[this.index(x, z)];
        int y = chunk.getTopFilledSegment() + 15;
        for (; y >= 0; y--) {
            Block block = chunk.getBlock(x & 15, y, z & 15);
            if (block != Blocks.air && (block.getMaterial()
                .blocksMovement()
                || block.getMaterial()
                    .isLiquid()))
                break;
        }
        return y + 1;
    }

    @Override
    public void returnGateway(int x, int y, int z) {
        this.shining |= EndFight.placeGateway(this.world, x, y, z, ARRIVAL[0], ARRIVAL[1], ARRIVAL[2]);
    }

    @Override
    public void pillars(int chunkX, int chunkZ, Random random) {
        int[][] pillars = EndFight.pillars(this.world);
        for (int i = 0; i < pillars.length; i++) {
            int x = pillars[i][0];
            int z = pillars[i][1];
            if (x >> 4 != chunkX || z >> 4 != chunkZ || !this.isNew(x, z, pillars[i][2])) continue;
            EndFight.placePillar(this.world, i, random);
            this.shining = true;
            if (Loader.isModLoaded("waystones")) this.addWaystone(x, z);
        }
    }

    private boolean isNew(int x, int z, int radius) {
        return EndChunks.isGenerated(this.chunks[this.index(x - radius, z - radius)])
            && EndChunks.isGenerated(this.chunks[this.index(x - radius, z + radius)])
            && EndChunks.isGenerated(this.chunks[this.index(x + radius, z - radius)])
            && EndChunks.isGenerated(this.chunks[this.index(x + radius, z + radius)]);
    }

    /**
     * The mod Waystones puts the one of the End next to the first pillar that the game builds, at the end of its
     * generator. It gets a pillar on top of the world, where no block can be, so that only its crystal is left to
     * remove.
     */
    private void addWaystone(int x, int z) {
        new WorldGenSpikes(Blocks.air).generate(this.world, this.world.rand, x, WORLD_HEIGHT, z);
        AxisAlignedBB above = AxisAlignedBB.getBoundingBox(x - 1, WORLD_HEIGHT, z - 1, x + 2, WORLD_HEIGHT + 64, z + 2);
        for (Object crystal : this.world.getEntitiesWithinAABB(EntityEnderCrystal.class, above)) {
            ((EntityEnderCrystal) crystal).setDead();
        }
    }
}
