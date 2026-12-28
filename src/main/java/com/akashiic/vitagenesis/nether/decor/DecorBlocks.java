package com.akashiic.vitagenesis.nether.decor;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.nether.feature.FeatureBlocks;
import com.akashiic.vitagenesis.nether.terrain.NetherChunk;

import cpw.mods.fml.common.registry.GameRegistry;

/** The blocks of 1.7.10 and Et Futurum Chrono for the codes of {@link FeatureBlocks}, and the other way round. */
public final class DecorBlocks {

    /** The middle of a vine, as {@code BaseNetherVines} has it. */
    private static final int VINE_BODY = 14;
    private static final int VINE_FULLY_GROWN = 1;

    private static final Block[] BLOCKS = new Block[FeatureBlocks.COUNT];
    private static final byte[] META = new byte[FeatureBlocks.COUNT];
    /** By block, the code of each metadata. */
    private static final Map<Block, byte[]> CODES = new IdentityHashMap<>();

    private DecorBlocks() {}

    /** @return the names of the blocks that are not there and without which the Nether cannot be made */
    public static List<String> resolve() {
        List<String> missing = new ArrayList<>();
        CODES.clear();
        set(NetherChunk.AIR, Blocks.air);
        set(NetherChunk.LAVA, Blocks.lava);
        set(NetherChunk.BEDROCK, Blocks.bedrock);
        set(NetherChunk.NETHERRACK, Blocks.netherrack);
        set(NetherChunk.SOUL_SAND, Blocks.soul_sand);
        set(NetherChunk.GRAVEL, Blocks.gravel);
        set(FeatureBlocks.QUARTZ_ORE, Blocks.quartz_ore);
        set(FeatureBlocks.GLOWSTONE, Blocks.glowstone);
        set(FeatureBlocks.BROWN_MUSHROOM, Blocks.brown_mushroom);
        set(FeatureBlocks.RED_MUSHROOM, Blocks.red_mushroom);
        find(NetherChunk.BASALT, "basalt", missing);
        find(NetherChunk.BLACKSTONE, "blackstone", missing);
        // the walls of bastions are not the ground: no glowstone hangs under them
        worked(NetherChunk.BASALT, 1, 5, 9);
        worked(NetherChunk.BLACKSTONE, 1, 2, 3, 4);
        find(NetherChunk.SOUL_SOIL, "soul_soil", missing);
        find(NetherChunk.CRIMSON_NYLIUM, "nylium", missing);
        find(NetherChunk.WARPED_NYLIUM, "nylium", 1, missing);
        find(NetherChunk.NETHER_WART, "nether_wart", missing);
        find(NetherChunk.WARPED_WART, "nether_wart", 1, missing);
        find(FeatureBlocks.SHROOMLIGHT, "shroomlight", missing);
        find(FeatureBlocks.CRIMSON_STEM, "crimson_stem", missing);
        find(FeatureBlocks.WARPED_STEM, "warped_stem", missing);
        find(FeatureBlocks.CRIMSON_ROOTS, "nether_roots", missing);
        find(FeatureBlocks.WARPED_ROOTS, "nether_roots", 1, missing);
        find(FeatureBlocks.NETHER_SPROUTS, "nether_sprouts", missing);
        find(FeatureBlocks.CRIMSON_FUNGUS, "nether_fungus", missing);
        find(FeatureBlocks.WARPED_FUNGUS, "nether_fungus", 1, missing);
        vines(FeatureBlocks.WEEPING_VINES_PLANT, FeatureBlocks.WEEPING_VINES, "weeping_vines", missing);
        vines(FeatureBlocks.TWISTING_VINES_PLANT, FeatureBlocks.TWISTING_VINES, "twisting_vines", missing);

        // of a switch of their own in Et Futurum: without them there is only what they would replace
        List<String> optional = new ArrayList<>();
        find(FeatureBlocks.MAGMA, "magma", optional);
        find(FeatureBlocks.ANCIENT_DEBRIS, "ancient_debris", optional);
        find(FeatureBlocks.GOLD_ORE, "nether_gold_ore", optional);
        if (!optional.isEmpty()) {
            VitaGenesis.LOG.warn("The Nether is without these blocks, which are off in Et Futurum: {}", optional);
        }

        // both kinds of fire are one block, which looks at what it stands on; falling lava is lava too
        BLOCKS[FeatureBlocks.FIRE] = BLOCKS[FeatureBlocks.SOUL_FIRE] = Blocks.fire;
        CODES.put(Blocks.fire, filled(FeatureBlocks.FIRE));
        CODES.put(Blocks.flowing_lava, filled(NetherChunk.LAVA));
        return missing;
    }

    private static void find(byte code, String name, List<String> missing) {
        find(code, name, 0, missing);
    }

    private static void find(byte code, String name, int meta, List<String> missing) {
        Block block = GameRegistry.findBlock("etfuturum", name);
        if (block == null) {
            if (!missing.contains(name)) missing.add(name);
            return;
        }
        BLOCKS[code] = block;
        META[code] = (byte) meta;
        // any other metadata is a variant of the first, such as a stem that lies
        byte[] codes = CODES.get(block);
        if (codes == null) CODES.put(block, codes = filled(code));
        codes[meta] = code;
    }

    /** Polished blocks and bricks that Et Futurum has as metadata of the raw stone. */
    private static void worked(byte code, int... metas) {
        byte[] codes = CODES.get(BLOCKS[code]);
        if (codes != null) for (int meta : metas) codes[meta] = FeatureBlocks.FOREIGN_SOLID;
    }

    private static void set(byte code, Block block) {
        BLOCKS[code] = block;
        CODES.put(block, filled(code));
    }

    private static void vines(byte body, byte firstTip, String name, List<String> missing) {
        find(body, name, VINE_BODY, missing);
        for (int i = 0; i <= FeatureBlocks.MAX_AGE - FeatureBlocks.MIN_AGE; i++) {
            byte code = (byte) (firstTip + i);
            BLOCKS[code] = BLOCKS[body];
            // half the age: the block takes the missing bit from the height, so an age may become the one next to it
            int age = FeatureBlocks.age(code);
            META[code] = (byte) (age == FeatureBlocks.MAX_AGE ? VINE_FULLY_GROWN : age / 2 + 1);
        }
    }

    private static byte[] filled(byte code) {
        byte[] codes = new byte[16];
        java.util.Arrays.fill(codes, code);
        return codes;
    }

    /** @return null if Et Futurum has the block switched off */
    public static Block block(byte code) {
        return BLOCKS[code];
    }

    public static byte meta(byte code) {
        return META[code];
    }

    static byte code(Block block, int meta) {
        byte[] codes = CODES.get(block);
        if (codes != null) return codes[meta & 15];
        return block.isOpaqueCube() ? FeatureBlocks.FOREIGN_SOLID : FeatureBlocks.FOREIGN;
    }
}
