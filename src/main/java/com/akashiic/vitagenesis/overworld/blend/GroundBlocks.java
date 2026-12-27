package com.akashiic.vitagenesis.overworld.blend;

import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLeavesBase;
import net.minecraft.block.BlockLog;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.oredict.OreDictionary;

/**
 * Which blocks are the ground of an old chunk, by id and without a world: asking a block for its collision box would
 * load the chunk. For the server thread, once all blocks and biomes are registered.
 */
final class GroundBlocks implements SavedChunk.Kinds {

    static final int SURFACE = 1;
    static final int GROUND = 1 << 1;
    /** Ground from the second layer on. */
    private static final int LAYERS = 1 << 2;
    private static final int KNOWN = 1 << 3;
    private static final int MOST_KEPT = 1 << 16;

    private final Set<Block> surface = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Block> trees = Collections.newSetFromMap(new IdentityHashMap<>());
    private byte[] flags = new byte[4096];

    GroundBlocks() {
        // {@code BlendingData.SURFACE_BLOCKS}; podzol and coarse dirt are dirt here
        Collections.addAll(
            this.surface,
            Blocks.gravel,
            Blocks.grass,
            Blocks.stone,
            Blocks.sand,
            Blocks.mycelium,
            Blocks.snow,
            Blocks.hardened_clay,
            Blocks.dirt);
        for (BiomeGenBase biome : BiomeGenBase.getBiomeGenArray()) {
            // the ground of the biomes of other mods
            if (biome != null && biome.topBlock != null && biome.topBlock.isOpaqueCube()) {
                this.surface.add(biome.topBlock);
            }
        }
        this.trees.add(Blocks.brown_mushroom_block);
        this.trees.add(Blocks.red_mushroom_block);
        for (String name : new String[] { "logWood", "treeLeaves" }) {
            for (ItemStack stack : OreDictionary.getOres(name)) {
                if (stack != null && stack.getItem() != null) this.trees.add(Block.getBlockFromItem(stack.getItem()));
            }
        }
        this.surface.removeAll(this.trees);
    }

    /** {@link #SURFACE} and {@link #GROUND}. */
    @Override
    public int of(int id, int meta) {
        if (id == 0) return 0;
        int flags = id < this.flags.length ? this.flags[id] : 0;
        if (flags == 0) {
            flags = this.find(Block.getBlockById(id)) | KNOWN;
            if (id < MOST_KEPT) {
                if (id >= this.flags.length)
                    this.flags = Arrays.copyOf(this.flags, Math.max(id + 1, 2 * this.flags.length));
                this.flags[id] = (byte) flags;
            }
        }
        if ((flags & LAYERS) != 0) return (meta & 7) > 0 ? GROUND : 0;
        return flags & (SURFACE | GROUND);
    }

    private int find(Block block) {
        if (block == Blocks.snow_layer) return LAYERS;
        Material material = block.getMaterial();
        if (material == Material.leaves || block instanceof BlockLeavesBase
            || block instanceof BlockLog
            || this.trees.contains(block)) return 0;
        int surface = this.surface.contains(block) ? SURFACE : 0;
        return surface | (block.isOpaqueCube() || material.blocksMovement() ? GROUND : 0);
    }
}
