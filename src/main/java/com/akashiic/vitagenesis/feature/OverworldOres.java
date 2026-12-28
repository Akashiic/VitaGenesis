package com.akashiic.vitagenesis.feature;

import static com.akashiic.vitagenesis.overworld.biome.OverworldBiome.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.feature.OreVein.Host;
import com.akashiic.vitagenesis.layer.DeepLayer;
import com.akashiic.vitagenesis.layer.Ores;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;

import cpw.mods.fml.common.registry.GameRegistry;

/** The ores and the other rock in the rock of the overworld of 26.4, in the order of its {@code UNDERGROUND_ORES}. */
final class OverworldOres {

    /** The floor of 26.4, from which some heights are counted. */
    private static final int BOTTOM = -64;
    private static final int TOP = 319;

    private static final long ICE = OverworldBiomes.mask(ICE_CAVES);
    private static final long NOT_ICE = ~ICE;
    private static final long NOT_DRIPSTONE = NOT_ICE & ~OverworldBiomes.mask(DRIPSTONE_CAVES);
    static final long MOUNTAINS = OverworldBiomes.mask(
        MEADOW,
        CHERRY_GROVE,
        GROVE,
        SNOWY_SLOPES,
        FROZEN_PEAKS,
        JAGGED_PEAKS,
        STONY_PEAKS,
        WINDSWEPT_HILLS,
        WINDSWEPT_GRAVELLY_HILLS,
        WINDSWEPT_FOREST);

    /** The ores that a server can have from another mod or from 1.7.10 instead. */
    enum Kind {
        DIRT,
        GRAVEL,
        COAL,
        IRON,
        GOLD,
        REDSTONE,
        DIAMOND,
        LAPIS,
        /** What 1.7.10 has no event for. */
        OTHER
    }

    /** A placed feature. */
    static final class Ore {

        final String name;
        final int index;
        final Kind kind;
        final long biomes;
        private final OreVein vein;
        /** Rock in the ice first, for the ore to go into. */
        private final OreVein rock;
        private final int countMin;
        private final int countMax;
        private final int rarity;
        private final boolean triangle;
        private final int min;
        private final int max;

        private Ore(String name, int index, Kind kind, long biomes, OreVein vein, OreVein rock, int countMin,
            int countMax, int rarity, boolean triangle, int min, int max) {
            this.name = name;
            this.index = index;
            this.kind = kind;
            this.biomes = biomes;
            this.vein = vein;
            this.rock = rock;
            this.countMin = countMin;
            this.countMax = countMax;
            this.rarity = rarity;
            this.triangle = triangle;
            this.min = min;
            this.max = max;
        }

        private int height(Random r) {
            if (!this.triangle) return Placement.uniform(r, this.min, this.max);
            int range = this.max - this.min;
            int half = range / 2;
            return this.min + r.nextInt(range - half + 1) + r.nextInt(half + 1);
        }

        /**
         * Whether it starts above 0 only. A large one still goes on below, where no ore of {@link Ores} is the same.
         */
        boolean isOfAbove() {
            return this.min >= 0;
        }

        /** @param from the lowest height that it may change */
        void place(Level lv, Random r, int from) {
            if (this.rarity > 0 && r.nextFloat() >= 1.0F / this.rarity) return;
            int count = this.countMin == this.countMax ? this.countMin
                : Placement.uniform(r, this.countMin, this.countMax);
            int bx = lv.region.centerChunkX() << 4;
            int bz = lv.region.centerChunkZ() << 4;
            for (int i = 0; i < count; i++) {
                int x = bx + r.nextInt(16);
                int z = bz + r.nextInt(16);
                int y = this.height(r);
                if (!UndergroundFeatures.isIn(lv, x, y, z, this.biomes)) continue;
                // without rock there is no ore
                if (this.rock != null && !this.rock.place(lv, r, x, y, z, from)) continue;
                this.vein.place(lv, r, x, y, z, from);
            }
        }
    }

    private static final int ICE_ROCK_SIZE = 20;

    private final List<Ore> ores = new ArrayList<>();

    private OverworldOres() {}

    /** Once the blocks of all mods are there. */
    static List<Ore> create() {
        OverworldOres ores = new OverworldOres();
        ores.blobs();
        ores.common(true);
        ores.common(false);
        ores.rest();
        return ores.ores;
    }

    private void add(String name, int index, Kind kind, long biomes, OreVein vein, OreVein rock, int count, int max,
        int rarity, boolean triangle, int low, int high) {
        this.ores.add(new Ore(name, index, kind, biomes, vein, rock, count, max, rarity, triangle, low, high));
    }

    private void blob(String name, int index, Kind kind, long biomes, Block block, int meta, int size, int count,
        int rarity, int low, int high) {
        if (block == null) return;
        Host host = biomes == ICE ? Host.ROCK_OR_ICE : Host.ROCK;
        OreVein vein = new OreVein(size, 0.0F, host, block, meta, block, meta);
        this.add(name, index, kind, biomes, vein, null, count, count, rarity, false, low, high);
    }

    private void blobs() {
        Block stone = CaveBlocks.efrStone;
        this.blob("ore_dirt", 0, Kind.DIRT, NOT_ICE, Blocks.dirt, 0, 33, 7, 0, 0, 160);
        this.blob("ore_gravel", 1, Kind.GRAVEL, NOT_ICE, Blocks.gravel, 0, 33, 14, 0, BOTTOM, TOP);
        this.blob("ore_granite_upper", 2, Kind.OTHER, NOT_ICE, stone, 1, 64, 1, 6, 64, 128);
        this.blob("ore_granite_lower", 3, Kind.OTHER, NOT_ICE, stone, 1, 64, 2, 0, 0, 60);
        this.blob("ore_diorite_upper", 4, Kind.OTHER, NOT_ICE, stone, 3, 64, 1, 6, 64, 128);
        this.blob("ore_diorite_lower", 5, Kind.OTHER, NOT_ICE, stone, 3, 64, 2, 0, 0, 60);
        this.blob("ore_andesite_upper", 6, Kind.OTHER, NOT_ICE, stone, 5, 64, 1, 6, 64, 128);
        this.blob("ore_andesite_lower", 7, Kind.OTHER, NOT_ICE, stone, 5, 64, 2, 0, 0, 60);
        this.blob("ore_tuff", 8, Kind.OTHER, -1L, CaveBlocks.tuff, 0, 64, 2, 0, BOTTOM, 0);
    }

    private boolean ice;
    private int first;

    /** The index is that among the ores of one kind of rock, which come in the same order for both. */
    private void ore(String name, int index, Kind kind, Block block, int size, float discard, int count, int max,
        int rarity, boolean triangle, int low, int high) {
        if (block == null) return;
        int[] meta = { 0 };
        Block deep = Ores.inDeepslate(block, meta);
        OreVein vein = new OreVein(size, discard, Host.ORE, block, 0, deep, meta[0]);
        OreVein rock = !this.ice ? null
            : new OreVein(ICE_ROCK_SIZE, 0.0F, Host.ORE_OR_ICE, Blocks.stone, 0, DeepLayer.fill, DeepLayer.fillMeta);
        this.add(
            (this.ice ? "ice_cave_" : "") + name,
            this.first + index,
            kind,
            this.ice ? ICE : NOT_ICE,
            vein,
            rock,
            count,
            max,
            rarity,
            triangle,
            low,
            high);
    }

    private void common(boolean ice) {
        this.ice = ice;
        this.first = ice ? 9 : 30;
        this.ore("ore_coal_upper", 0, Kind.COAL, Blocks.coal_ore, 17, 0.0F, 30, 30, 0, false, 136, TOP);
        this.ore("ore_coal_lower", 1, Kind.COAL, Blocks.coal_ore, 17, 0.5F, 20, 20, 0, true, 0, 192);
        this.ore("ore_iron_upper", 2, Kind.IRON, Blocks.iron_ore, 9, 0.0F, 90, 90, 0, true, 80, 384);
        this.ore("ore_iron_middle", 3, Kind.IRON, Blocks.iron_ore, 9, 0.0F, 10, 10, 0, true, -24, 56);
        this.ore("ore_iron_small", 4, Kind.IRON, Blocks.iron_ore, 4, 0.0F, 10, 10, 0, false, BOTTOM, 72);
        this.ore("ore_gold", 5, Kind.GOLD, Blocks.gold_ore, 9, 0.5F, 4, 4, 0, true, -64, 32);
        this.ore("ore_gold_lower", 6, Kind.GOLD, Blocks.gold_ore, 9, 0.5F, 0, 1, 0, false, -64, -48);
        this.ore("ore_redstone", 7, Kind.REDSTONE, Blocks.redstone_ore, 8, 0.0F, 4, 4, 0, false, BOTTOM, 15);
        this.ore(
            "ore_redstone_lower",
            8,
            Kind.REDSTONE,
            Blocks.redstone_ore,
            8,
            0.0F,
            8,
            8,
            0,
            true,
            BOTTOM - 32,
            BOTTOM + 32);
        int low = BOTTOM - 80;
        int high = BOTTOM + 80;
        this.ore("ore_diamond", 9, Kind.DIAMOND, Blocks.diamond_ore, 4, 0.5F, 7, 7, 0, true, low, high);
        this.ore("ore_diamond_medium", 10, Kind.DIAMOND, Blocks.diamond_ore, 8, 0.5F, 2, 2, 0, false, -64, -4);
        this.ore("ore_diamond_large", 11, Kind.DIAMOND, Blocks.diamond_ore, 12, 0.7F, 1, 1, 9, true, low, high);
        this.ore("ore_diamond_buried", 12, Kind.DIAMOND, Blocks.diamond_ore, 8, 1.0F, 4, 4, 0, true, low, high);
        this.ore("ore_lapis", 13, Kind.LAPIS, Blocks.lapis_ore, 7, 0.0F, 2, 2, 0, true, -32, 32);
        this.ore("ore_lapis_buried", 14, Kind.LAPIS, Blocks.lapis_ore, 7, 1.0F, 4, 4, 0, false, BOTTOM, 64);
        Block copper = GameRegistry.findBlock("etfuturum", "copper_ore");
        if (ice) {
            this.ore("ore_copper", 15, Kind.OTHER, copper, 10, 0.0F, 16, 16, 0, true, -16, 112);
            Block stone = CaveBlocks.efrStone;
            this.blob("ice_cave_ore_gravel", 25, Kind.GRAVEL, ICE, Blocks.gravel, 0, 33, 14, 0, BOTTOM, TOP);
            this.blob("ice_cave_ore_diorite_upper", 26, Kind.OTHER, ICE, stone, 3, 64, 1, 6, 64, 128);
            this.blob("ice_cave_ore_diorite_lower", 27, Kind.OTHER, ICE, stone, 3, 64, 2, 0, 0, 60);
            this.blob("ice_cave_ore_andesite_upper", 28, Kind.OTHER, ICE, stone, 5, 64, 1, 6, 64, 128);
            this.blob("ice_cave_ore_andesite_lower", 29, Kind.OTHER, ICE, stone, 5, 64, 2, 0, 0, 60);
        } else if (copper != null) {
            int[] meta = { 0 };
            Block deep = Ores.inDeepslate(copper, meta);
            long large = OverworldBiomes.mask(DRIPSTONE_CAVES);
            OreVein vein = new OreVein(20, 0.0F, Host.ORE, copper, 0, deep, meta[0]);
            this.add("ore_copper_large", 45, Kind.OTHER, large, vein, null, 16, 16, 0, true, -16, 112);
            vein = new OreVein(10, 0.0F, Host.ORE, copper, 0, deep, meta[0]);
            this.add("ore_copper", 46, Kind.OTHER, NOT_DRIPSTONE, vein, null, 16, 16, 0, true, -16, 112);
        }
    }

    private void rest() {
        long badlands = OverworldBiomes.mask(BADLANDS, ERODED_BADLANDS, WOODED_BADLANDS);
        int[] meta = { 0 };
        Block deep = Ores.inDeepslate(Blocks.gold_ore, meta);
        OreVein gold = new OreVein(9, 0.0F, Host.ORE, Blocks.gold_ore, 0, deep, meta[0]);
        this.add("ore_gold_extra", 49, Kind.GOLD, badlands, gold, null, 50, 50, 0, false, 32, 256);
        meta[0] = 0;
        deep = Ores.inDeepslate(Blocks.emerald_ore, meta);
        OreVein emerald = new OreVein(3, 0.0F, Host.ORE, Blocks.emerald_ore, 0, deep, meta[0]);
        this.add("ore_emerald", 54, Kind.OTHER, MOUNTAINS, emerald, null, 100, 100, 0, true, -16, 480);
    }

    /** {@code ore_clay} of the lush caves, which is not an ore to choose about. */
    static Ore clay() {
        OreVein vein = new OreVein(33, 0.0F, Host.ROCK, Blocks.clay, 0, Blocks.clay, 0);
        long lush = OverworldBiomes.mask(LUSH_CAVES);
        return new Ore("ore_clay", 48, Kind.OTHER, lush, vein, null, 46, 46, 0, false, BOTTOM, 256);
    }

    /** {@code ore_infested}, of the step after the ores. */
    static Ore infested() {
        Block deep = GameRegistry.findBlock("etfuturum", "infested_deepslate");
        if (deep == null) deep = Blocks.monster_egg;
        OreVein vein = new OreVein(9, 0.0F, Host.ORE, Blocks.monster_egg, 0, deep, 0);
        return new Ore("ore_infested", 10, Kind.OTHER, MOUNTAINS, vein, null, 14, 14, 0, false, BOTTOM, 63);
    }
}
