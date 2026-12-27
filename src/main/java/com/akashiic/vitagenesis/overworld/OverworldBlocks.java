package com.akashiic.vitagenesis.overworld;

import static com.akashiic.vitagenesis.overworld.terrain.OverworldChunk.*;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.layer.DeepLayer;

import cpw.mods.fml.common.registry.GameRegistry;

/** The blocks of 1.7.10 and Et Futurum for the constants of {@code OverworldChunk}. */
public final class OverworldBlocks {

    private static final Block[] BLOCKS = new Block[COUNT];
    private static final byte[] META = new byte[COUNT];

    private OverworldBlocks() {}

    /** After {@link CaveBlocks#resolve} and {@link DeepLayer#resolve}. */
    public static void resolve() {
        List<String> missing = new ArrayList<>();
        set(AIR, Blocks.air, 0);
        set(WATER, Blocks.water, 0);
        set(LAVA, Blocks.lava, 0);
        set(STONE, Blocks.stone, 0);
        set(DEEPSLATE, DeepLayer.fill, DeepLayer.fillMeta);
        set(BEDROCK, Blocks.bedrock, 0);
        find(GRANITE, "stone", 1, STONE, missing);
        find(TUFF, "tuff", 0, DEEPSLATE, missing);
        find(COPPER_ORE, "copper_ore", 0, GRANITE, missing);
        find(RAW_COPPER_BLOCK, "raw_ore_block", 0, COPPER_ORE, missing);
        set(DEEPSLATE_IRON_ORE, CaveBlocks.ironOre, 0);
        find(RAW_IRON_BLOCK, "raw_ore_block", CaveBlocks.RAW_IRON_META, DEEPSLATE_IRON_ORE, missing);
        set(GRASS_BLOCK, Blocks.grass, 0);
        set(DIRT, Blocks.dirt, 0);
        Block coarseDirt = GameRegistry.findBlock("etfuturum", "coarse_dirt");
        if (coarseDirt == null) set(COARSE_DIRT, Blocks.dirt, 1);
        else set(COARSE_DIRT, coarseDirt, 0);
        set(PODZOL, Blocks.dirt, 2);
        set(MYCELIUM, Blocks.mycelium, 0);
        find(MUD, "mud", 0, DIRT, missing);
        set(SAND, Blocks.sand, 0);
        set(RED_SAND, Blocks.sand, 1);
        set(SANDSTONE, Blocks.sandstone, 0);
        find(RED_SANDSTONE, "red_sandstone", 0, SANDSTONE, missing);
        set(GRAVEL, Blocks.gravel, 0);
        set(SNOW_BLOCK, Blocks.snow, 0);
        find(POWDER_SNOW, "powder_snow", 0, SNOW_BLOCK, missing);
        set(ICE, Blocks.ice, 0);
        set(PACKED_ICE, Blocks.packed_ice, 0);
        find(CALCITE, "calcite", 0, STONE, missing);
        find(CINNABAR, "cinnabar", 0, STONE, missing);
        find(SULFUR, "sulfur", 0, STONE, missing);
        set(TERRACOTTA, Blocks.hardened_clay, 0);
        set(WHITE_TERRACOTTA, Blocks.stained_hardened_clay, 0);
        set(ORANGE_TERRACOTTA, Blocks.stained_hardened_clay, 1);
        set(YELLOW_TERRACOTTA, Blocks.stained_hardened_clay, 4);
        set(BROWN_TERRACOTTA, Blocks.stained_hardened_clay, 12);
        set(RED_TERRACOTTA, Blocks.stained_hardened_clay, 14);
        set(LIGHT_GRAY_TERRACOTTA, Blocks.stained_hardened_clay, 8);
        if (!missing.isEmpty()) {
            VitaGenesis.LOG.warn("The new surface has other blocks in place of these of Et Futurum: {}", missing);
        }
    }

    private static void set(byte code, Block block, int meta) {
        BLOCKS[code] = block;
        META[code] = (byte) meta;
    }

    private static void find(byte code, String name, int meta, byte otherwise, List<String> missing) {
        Block block = GameRegistry.findBlock("etfuturum", name);
        if (block != null) {
            set(code, block, meta);
            return;
        }
        set(code, BLOCKS[otherwise], META[otherwise]);
        missing.add(name);
    }

    public static Block block(byte code) {
        return BLOCKS[code];
    }

    public static byte meta(byte code) {
        return META[code];
    }

    /** Whether the ground of 26.4 has a block, whatever its metadata. */
    public static boolean isGround(Block block) {
        for (int i = STONE; i < BLOCKS.length; i++) if (BLOCKS[i] == block) return true;
        return false;
    }

    /** Whether a block only is where the ground meets the open: the soil of a biome. */
    static boolean isSoil(byte code) {
        return code >= GRASS_BLOCK && code != CINNABAR && code != SULFUR;
    }
}
