package com.akashiic.vitagenesis.structure;

import com.akashiic.vitagenesis.HeldWater;
import net.minecraft.world.chunk.Chunk;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.feature.TileData;

/** A part of the world of the running game that structures are written to. */
abstract class WorldLevel implements StructureLevel {

    /** The other blocks whose loot the game seeds. */
    private static final Set<String> LOOT = new HashSet<>(
        Arrays.asList("barrel", "dispenser", "dropper", "hopper", "decorated_pot", "crafter"));

    final BlockWriter writer;
    final Box area;
    final long seed;
    /** Written since their loot was drawn. */
    private int containers;

    /** @param area what may be written */
    WorldLevel(BlockWriter writer, Box area, long seed) {
        this.writer = writer;
        this.area = area;
        this.seed = seed;
    }

    @Override
    public final long seed() {
        return this.seed;
    }

    /** The chunk of a position that may be written. */
    abstract Chunk chunk(int x, int z);

    /** Whether the blocks of a structure keep the water in whose place they come. */
    boolean waterlogging() {
        return true;
    }

    /** {@code RandomizableContainer}. */
    private static boolean hasLoot(String block) {
        return block.endsWith("chest") && !block.equals("ender_chest") || block.endsWith("shulker_box")
            || LOOT.contains(block);
    }

    /** Draws the seeds of the loot of what was written since the last time, as the game does for each of them. */
    final void drawLoot(Random random) {
        for (; this.containers > 0; this.containers--) random.nextLong();
    }

    abstract Block block(int x, int y, int z);

    abstract int meta(int x, int y, int z);

    abstract void put(int x, int y, int z, Block block, int meta);

    /** What 26.4 calls the biome of a column, or null for one of another mod. */
    String biome(int x, int z) {
        return null;
    }

    /** The tile entity of a block that was put there. */
    abstract TileEntity tile(int x, int y, int z);

    @Override
    public final boolean contains(int x, int y, int z) {
        return this.area.contains(x, y, z);
    }

    @Override
    public final boolean containsColumn(int x, int z) {
        return this.area.intersects(x, z, x, z);
    }

    @Override
    public final boolean isBlock(int x, int y, int z, String block) {
        if (!this.contains(x, y, z)) return false;
        BlockWriter.Placed p = this.writer.resolve(ModernState.parse(block));
        return p != null && this.block(x, y, z) == p.block;
    }

    @Override
    public final boolean isProtected(int x, int y, int z) {
        Block b = this.block(x, y, z);
        return b == Blocks.bedrock || b == Blocks.mob_spawner
            || b == Blocks.chest
            || b == Blocks.end_portal_frame
            || b == CaveBlocks.reinforcedDeepslate
            || b == CaveBlocks.trialSpawner
            || b == CaveBlocks.vault;
    }

    @Override
    public final void set(int x, int y, int z, ModernState state, Map<String, Object> nbt) {
        if (!this.contains(x, y, z)) return;
        // also if there is no such block in this game
        if (hasLoot(state.id)) this.containers++;
        BlockWriter.Placed p = this.writer.resolve(state);
        if (p == null) return;
        Chunk chunk = this.chunk(x, z);
        boolean held = HeldWater.isFull(chunk, x, y, z);
        boolean water = HeldWater.canHold(p.block) && (state.on("waterlogged")
            || this.waterlogging() && (held || this.block(x, y, z) == Blocks.water && this.meta(x, y, z) == 0));
        if (held) HeldWater.set(chunk, x, y, z, false);
        this.put(x, y, z, p.block, p.meta);
        if (water) HeldWater.set(chunk, x, y, z, true);
        if (!p.block.hasTileEntity(p.meta)) return;
        this.writer.loot.enter(this.biome(x, z));
        NBTTagCompound data = this.writer.tile(state, nbt, random(this.seed, x, y, z));
        if (!data.hasNoTags()) TileData.merge(this.tile(x, y, z), data);
    }

    /** The same contents whatever order the chunks come in. */
    static Random random(long seed, int x, int y, int z) {
        return new Random(Mth.seed(x, y, z) ^ seed * 0x9E3779B97F4A7C15L);
    }
}
