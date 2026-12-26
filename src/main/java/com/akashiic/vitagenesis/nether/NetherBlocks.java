package com.akashiic.vitagenesis.nether;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.akashiic.vitagenesis.nether.terrain.NetherChunk;

import cpw.mods.fml.common.registry.GameRegistry;

/** The blocks of 1.7.10 and Et Futurum Chrono for the codes of {@link NetherChunk}. */
final class NetherBlocks {

    private static final Block[] BLOCKS = new Block[NetherChunk.COUNT];
    private static final byte[] META = new byte[NetherChunk.COUNT];

    private NetherBlocks() {}

    /** @return the names of the blocks that are not there; the Nether cannot be made without them */
    static List<String> resolve() {
        List<String> missing = new ArrayList<>();
        BLOCKS[NetherChunk.LAVA] = Blocks.lava;
        BLOCKS[NetherChunk.BEDROCK] = Blocks.bedrock;
        BLOCKS[NetherChunk.NETHERRACK] = Blocks.netherrack;
        BLOCKS[NetherChunk.SOUL_SAND] = Blocks.soul_sand;
        BLOCKS[NetherChunk.GRAVEL] = Blocks.gravel;
        find(NetherChunk.BASALT, "basalt", 0, missing);
        find(NetherChunk.BLACKSTONE, "blackstone", 0, missing);
        find(NetherChunk.SOUL_SOIL, "soul_soil", 0, missing);
        find(NetherChunk.CRIMSON_NYLIUM, "nylium", 0, missing);
        find(NetherChunk.WARPED_NYLIUM, "nylium", 1, missing);
        find(NetherChunk.NETHER_WART, "nether_wart", 0, missing);
        find(NetherChunk.WARPED_WART, "nether_wart", 1, missing);
        return missing;
    }

    private static void find(byte code, String name, int meta, List<String> missing) {
        Block block = GameRegistry.findBlock("etfuturum", name);
        if (block == null && !missing.contains(name)) missing.add(name);
        BLOCKS[code] = block;
        META[code] = (byte) meta;
    }

    /** @return null for air, as in the arrays of a generator of 1.7.10 */
    static Block block(byte code) {
        return BLOCKS[code];
    }

    static byte meta(byte code) {
        return META[code];
    }
}
