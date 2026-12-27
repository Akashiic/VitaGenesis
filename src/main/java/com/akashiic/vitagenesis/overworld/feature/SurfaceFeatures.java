package com.akashiic.vitagenesis.overworld.feature;

import java.util.ArrayList;
import java.util.List;

import com.akashiic.vitagenesis.nether.noise.FeatureRandom;

/**
 * The trees and plants of the biomes of 26.4.1, and the boulders, icebergs, wells, disks of the river beds and snow. What belongs
 * to
 * the underground is not here.
 */
public final class SurfaceFeatures {

    /** What other mods know the features as, from the events of the population of 1.7.10. */
    public enum Group {

        TREES("trees_", "birch_tall", "bamboo", "dark_forest_vegetation", "pale_garden_vegetation"),
        HUGE_MUSHROOMS("mushroom_island_vegetation"),
        MUSHROOMS("brown_mushroom_", "red_mushroom_"),
        FLOWERS("flower_", "forest_flowers", "wildflowers_", "pale_garden_flowers", "patch_sunflower"),
        GRASS("patch_grass_", "patch_tall_grass", "patch_large_fern", "patch_bush", "patch_dry_grass_",
            "patch_leaf_litter", "patch_red_shrub", "patch_firefly_bush_", "patch_berry_"),
        DEAD_BUSHES("patch_dead_bush"),
        LILY_PADS("patch_waterlily"),
        SUGAR_CANE("patch_sugar_cane"),
        PUMPKINS("patch_pumpkin", "patch_melon"),
        CACTI("patch_cactus_"),
        SAND("disk_sand"),
        CLAY("disk_clay"),
        GRAVEL("disk_gravel"),
        SNOW_AND_ICE("freeze_top_layer"),
        /** 1.7.10 has nothing like it. */
        OTHER("");

        private final String[] names;

        /** @param names what the names of the features start with */
        Group(String... names) {
            this.names = names;
        }

        static Group of(String feature) {
            for (Group group : values()) for (String name : group.names) if (feature.startsWith(name)) return group;
            throw new IllegalArgumentException(feature);
        }
    }

    /** In the order in which the game places them. */
    private static final List<Entry> ALL = new ArrayList<>();

    private SurfaceFeatures() {}

    /**
     * Places all of them in the middle chunk of {@code area}.
     *
     * @param biomes the ordinals of the biomes in the area, one bit each: the features of others are not even tried
     * @param denied the ordinals of each {@link Group} to leave out, one bit each
     */
    public static void place(SurfaceArea area, long seed, int chunkX, int chunkZ, long biomes, int denied) {
        FeatureRandom random = new FeatureRandom();
        long decoration = random.setDecorationSeed(seed, chunkX << 4, chunkZ << 4);
        Pos origin = new Pos(chunkX << 4, area.minY, chunkZ << 4);
        for (Entry entry : ALL) {
            if ((entry.biomes & biomes) == 0L || (denied >> entry.group.ordinal() & 1) != 0) continue;
            random.setFeatureSeed(decoration, entry.index, entry.step);
            entry.feature.place(area, random, origin, entry.biomes);
        }
    }

    /**
     * @param step   the {@code GenerationStep.Decoration}, and {@code index} the number of the feature among all of
     *               that
     *               step in the overworld of the game: its random numbers come from them
     * @param biomes the ordinals of those that have it, one bit each
     */
    private static void add(int step, int index, String name, long biomes, Feature feature, Step... steps) {
        ALL.add(new Entry(step, index, name, biomes, feature.at(steps)));
    }

    static final class Entry {

        final int step;
        final int index;
        final String name;
        final long biomes;
        final Group group;
        private final Placed feature;

        private Entry(int step, int index, String name, long biomes, Placed feature) {
            this.step = step;
            this.index = index;
            this.name = name;
            this.biomes = biomes;
            this.group = Group.of(name);
            this.feature = feature;
        }
    }

    static List<Entry> all() {
        return ALL;
    }

    static {
        add(
            2,
            0,
            "iceberg_packed",
            0x22L,
            Plants.ICEBERG_PACKED,
            Step.oneIn(16),
            Step.SPREAD,
            Step.BIOME);
        add(
            2,
            1,
            "iceberg_blue",
            0x22L,
            Plants.ICEBERG_BLUE,
            Step.oneIn(200),
            Step.SPREAD,
            Step.BIOME);
        add(
            2,
            5,
            "forest_rock",
            0x180000000L,
            Plants.FOREST_ROCK,
            Step.count(2),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME);
        add(
            4,
            0,
            "ice_spike",
            0x100000L,
            Plants.ICE_SPIKE,
            Step.count(3),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME);
        add(
            4,
            1,
            "ice_patch",
            0x100000L,
            Plants.ICE_PATCH,
            Step.count(2),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.offset(0, -1, 0),
            Step.where(Check.is("snow_block")),
            Step.BIOME);
        add(
            4,
            2,
            "desert_well",
            0x200000L,
            Plants.DESERT_WELL,
            Step.oneIn(1000),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.offset(0, -1, 0),
            Step.where(Plants.FOR_WELL),
            Step.BIOME);
        add(
            4,
            3,
            "blue_ice",
            0x22L,
            Plants.BLUE_ICE,
            Step.count(Ints.uniform(0, 19)),
            Step.SPREAD,
            Step.heights(Ints.uniform(30, 61)),
            Step.BIOME);
        add(
            6,
            50,
            "disk_grass",
            0x10000L,
            Plants.DISK_GRASS,
            Step.count(1),
            Step.SPREAD,
            Step.on(Surface.OCEAN_FLOOR_WG),
            Step.offset(0, -1, 0),
            Step.where(Check.is("mud")),
            Step.BIOME);
        add(
            6,
            51,
            "disk_sand",
            0x1FFFFFFFFFE7FFFL,
            Plants.DISK_SAND,
            Step.count(3),
            Step.SPREAD,
            Step.on(Surface.OCEAN_FLOOR_WG),
            Step.where(Plants.IN_WATER_SOURCE),
            Step.BIOME);
        add(
            6,
            52,
            "disk_clay",
            0x1FFFFFFFFFFFFFFL,
            Plants.DISK_CLAY,
            Step.SPREAD,
            Step.on(Surface.OCEAN_FLOOR_WG),
            Step.where(Plants.IN_WATER_SOURCE),
            Step.BIOME);
        add(
            6,
            53,
            "disk_gravel",
            0x1FFFFFFFFFE7FFFL,
            Plants.DISK_GRAVEL,
            Step.SPREAD,
            Step.on(Surface.OCEAN_FLOOR_WG),
            Step.where(Plants.IN_WATER_SOURCE),
            Step.BIOME);
        add(
            9,
            1,
            "trees_windswept_savanna",
            0x800000000L,
            Plants.TREES_SAVANNA,
            Step.orOneMore(2, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            2,
            "bamboo",
            0x4000000000L,
            Plants.BAMBOO_SOME_PODZOL,
            Step.countByNoise(160, 80.0D, 0.3D),
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME);
        add(
            9,
            3,
            "bamboo_vegetation",
            0x4000000000L,
            Plants.BAMBOO_VEGETATION,
            Step.orOneMore(30, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            4,
            "trees_sparse_jungle",
            0x2000000000L,
            Plants.TREES_SPARSE_JUNGLE,
            Step.orOneMore(2, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            5,
            "trees_dappled_forest",
            0x10000000L,
            Plants.TREES_DAPPLED_FOREST,
            Step.count(6),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            6,
            "brown_mushroom_dappled_forest",
            0x10000000L,
            Plants.BROWN_MUSHROOM,
            Step.oneIn(2),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.FOR_MUSHROOM));
        add(
            9,
            7,
            "patch_red_shrub",
            0x10000000L,
            Plants.RED_SHRUB,
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(8),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            8,
            "trees_badlands",
            0x20000000000L,
            Plants.TREES_BADLANDS,
            Step.orOneMore(5, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME,
            Step.where(Check.canHold("oak_sapling")));
        add(
            9,
            9,
            "bamboo_light",
            0x1000000000L,
            Plants.BAMBOO_NO_PODZOL,
            Step.oneIn(4),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME);
        add(
            9,
            10,
            "trees_jungle",
            0x1000000000L,
            Plants.TREES_JUNGLE,
            Step.orOneMore(50, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            11,
            "patch_tall_grass",
            0x600000000L,
            Plants.TALL_GRASS,
            Step.oneIn(5),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            12,
            "trees_savanna",
            0x600000000L,
            Plants.TREES_SAVANNA,
            Step.orOneMore(1, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            13,
            "flower_warm",
            0x7600000000L,
            Plants.FLOWER_DEFAULT,
            Step.oneIn(16),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(64),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            14,
            "patch_grass_jungle",
            0x7000000000L,
            Plants.GRASS_JUNGLE,
            Step.count(25),
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(32),
            Step.scatter(7, 3),
            Step.where(Plants.NOT_ON_PODZOL));
        add(
            9,
            15,
            "patch_grass_savanna",
            0x600000000L,
            Plants.GRASS,
            Step.count(20),
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(32),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            16,
            "pale_garden_vegetation",
            0x8000000L,
            Plants.PALE_GARDEN_VEGETATION,
            Step.count(16),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            17,
            "pale_moss_patch",
            0x8000000L,
            Plants.PALE_MOSS_PATCH,
            Step.count(1),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING_NO_LEAVES),
            Step.BIOME);
        add(
            9,
            18,
            "pale_garden_flowers",
            0x8000000L,
            Plants.FLOWER_PALE_GARDEN,
            Step.oneIn(8),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING_NO_LEAVES),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            19,
            "flower_pale_garden",
            0x8000000L,
            Plants.FLOWER_PALE_GARDEN,
            Step.oneIn(32),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME);
        add(
            9,
            20,
            "dark_forest_vegetation",
            0x4000000L,
            Plants.DARK_FOREST_VEGETATION,
            Step.count(16),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            21,
            "flower_forest_flowers",
            0x800000L,
            Plants.FOREST_FLOWERS,
            Step.oneIn(7),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.count(Ints.clamped(0, 3, Ints.uniform(-1, 3))),
            Step.BIOME);
        add(
            9,
            22,
            "trees_flower_forest",
            0x800000L,
            Plants.TREES_FLOWER_FOREST,
            Step.orOneMore(6, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            23,
            "flower_flower_forest",
            0x800000L,
            Plants.FLOWER_FLOWER_FOREST,
            Step.count(3),
            Step.oneIn(2),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(6, 2),
            Step.where(Plants.AIR));
        add(
            9,
            24,
            "forest_flowers",
            0x7400000L,
            Plants.FOREST_FLOWERS,
            Step.oneIn(7),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.count(Ints.clamped(0, 1, Ints.uniform(-3, 1))),
            Step.BIOME);
        add(
            9,
            25,
            "wildflowers_birch_forest",
            0x3000000L,
            Plants.WILDFLOWER,
            Step.count(3),
            Step.oneIn(2),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(64),
            Step.scatter(6, 2),
            Step.where(Plants.AIR));
        add(
            9,
            26,
            "birch_tall",
            0x2000000L,
            Plants.BIRCH_TALL,
            Step.orOneMore(10, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            27,
            "trees_birch",
            0x1000000L,
            Plants.TREES_BIRCH,
            Step.orOneMore(10, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME,
            Step.where(Check.canHold("birch_sapling")));
        add(
            9,
            28,
            "trees_birch_and_oak_leaf_litter",
            0x400000L,
            Plants.TREES_BIRCH_AND_OAK_LEAF_LITTER,
            Step.orOneMore(10, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            29,
            "patch_tall_grass_2",
            0x1700C0000060000L,
            Plants.TALL_GRASS,
            Step.countByThreshold(-0.8D, 0, 7),
            Step.oneIn(32),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            37,
            "patch_sunflower",
            0x40000L,
            Plants.SUNFLOWER,
            Step.oneIn(3),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            38,
            "patch_grass_meadow",
            0x40000000000L,
            Plants.GRASS,
            Step.countByThreshold(-0.8D, 5, 10),
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(16),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            39,
            "flower_meadow",
            0x40000000000L,
            Plants.FLOWER_MEADOW,
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(6, 2),
            Step.where(Plants.AIR));
        add(
            9,
            40,
            "trees_meadow",
            0x40000000000L,
            Plants.MEADOW_TREES,
            Step.oneIn(100),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            41,
            "wildflowers_meadow",
            0x40000000000L,
            Plants.WILDFLOWER,
            Step.countByThreshold(-0.8D, 5, 10),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(8),
            Step.scatter(6, 2),
            Step.where(Plants.AIR));
        add(
            9,
            42,
            "trees_windswept_forest",
            0x8000000000000L,
            Plants.TREES_WINDSWEPT_HILLS,
            Step.orOneMore(3, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            43,
            "patch_large_fern",
            0x1E0000000L,
            Plants.LARGE_FERN,
            Step.oneIn(5),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            44,
            "trees_old_growth_pine_taiga",
            0x80000000L,
            Plants.TREES_OLD_GROWTH_PINE_TAIGA,
            Step.orOneMore(10, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            45,
            "trees_old_growth_spruce_taiga",
            0x100000000L,
            Plants.TREES_OLD_GROWTH_SPRUCE_TAIGA,
            Step.orOneMore(10, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            46,
            "trees_taiga",
            0x60000000L,
            Plants.TREES_TAIGA,
            Step.orOneMore(10, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            47,
            "trees_grove",
            0x100000000000L,
            Plants.TREES_GROVE,
            Step.orOneMore(10, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            48,
            "trees_windswept_hills",
            0x6000000000000L,
            Plants.TREES_WINDSWEPT_HILLS,
            Step.orOneMore(0, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            49,
            "trees_snowy",
            0x180000L,
            Plants.TREES_SNOWY,
            Step.orOneMore(0, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME,
            Step.where(Check.canHold("spruce_sapling")));
        add(
            9,
            50,
            "trees_mangrove",
            0x10000L,
            Plants.MANGROVE_VEGETATION,
            Step.count(25),
            Step.SPREAD,
            Step.waterUpTo(5),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            51,
            "trees_swamp",
            0x8000L,
            Trees.SWAMP_OAK,
            Step.orOneMore(2, 10),
            Step.SPREAD,
            Step.waterUpTo(2),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME,
            Step.where(Check.canHold("oak_sapling")));
        add(
            9,
            52,
            "flower_swamp",
            0x8000L,
            Plants.FLOWER_SWAMP,
            Step.oneIn(32),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(64),
            Step.scatter(6, 2),
            Step.where(Plants.AIR));
        add(
            9,
            53,
            "trees_water",
            0x63FEL,
            Plants.TREES_WATER,
            Step.orOneMore(0, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME);
        add(
            9,
            54,
            "patch_bush",
            0xE000003426000L,
            Plants.BUSH,
            Step.oneIn(4),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(24),
            Step.scatter(5, 3),
            Step.where(Plants.AIR));
        add(
            9,
            55,
            "trees_plains",
            0x110000000060000L,
            Plants.TREES_PLAINS,
            Step.orOneMore(0, 20),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.where(Check.canHold("oak_sapling")),
            Step.BIOME);
        add(
            9,
            56,
            "flower_plains",
            0x110000000060000L,
            Plants.FLOWER_PLAIN,
            Step.countByThreshold(-0.8D, 15, 4),
            Step.oneIn(32),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(64),
            Step.scatter(6, 2),
            Step.where(Plants.AIR));
        add(
            9,
            57,
            "patch_grass_plain",
            0x110080000060000L,
            Plants.GRASS,
            Step.countByThreshold(-0.8D, 5, 10),
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(32),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            58,
            "flower_cherry",
            0x80000000000L,
            Plants.FLOWER_CHERRY,
            Step.countByThreshold(-0.8D, 5, 10),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(6, 2),
            Step.where(Plants.AIR));
        add(
            9,
            59,
            "trees_cherry",
            0x80000000000L,
            Trees.CHERRY_BEES_005,
            Step.orOneMore(10, 10),
            Step.SPREAD,
            Step.waterUpTo(0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.BIOME,
            Step.where(Check.canHold("cherry_sapling")));
        add(
            9,
            60,
            "flower_default",
            0xE0009E7787FFEL,
            Plants.FLOWER_DEFAULT,
            Step.oneIn(32),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(64),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            61,
            "patch_grass_taiga",
            0x180000000L,
            Plants.TAIGA_GRASS,
            Step.count(7),
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(32),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            62,
            "patch_grass_forest",
            0x1F400000L,
            Plants.GRASS,
            Step.count(2),
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(32),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            63,
            "patch_grass_taiga_2",
            0x60000000L,
            Plants.TAIGA_GRASS,
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(32),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            64,
            "patch_grass_normal",
            0x800018000L,
            Plants.GRASS,
            Step.count(5),
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(32),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            65,
            "patch_dead_bush",
            0x180018000L,
            Plants.DEAD_BUSH,
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(4),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            66,
            "brown_mushroom_old_growth",
            0x180000000L,
            Plants.BROWN_MUSHROOM,
            Step.count(3),
            Step.oneIn(4),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.FOR_MUSHROOM));
        add(
            9,
            67,
            "red_mushroom_old_growth",
            0x180000000L,
            Plants.RED_MUSHROOM,
            Step.oneIn(171),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.FOR_MUSHROOM));
        add(
            9,
            68,
            "patch_waterlily",
            0x18000L,
            Plants.WATERLILY,
            Step.count(4),
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(10),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            69,
            "brown_mushroom_swamp",
            0x8000L,
            Plants.BROWN_MUSHROOM,
            Step.count(2),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.FOR_MUSHROOM));
        add(
            9,
            70,
            "red_mushroom_swamp",
            0x8000L,
            Plants.RED_MUSHROOM,
            Step.oneIn(64),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.FOR_MUSHROOM));
        add(
            9,
            71,
            "patch_grass_badlands",
            0xE038000B87FFEL,
            Plants.GRASS,
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(32),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            72,
            "patch_dry_grass_desert",
            0x200000L,
            Plants.DRY_GRASS,
            Step.oneIn(3),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(64),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            73,
            "patch_dead_bush_2",
            0x200000L,
            Plants.DEAD_BUSH,
            Step.count(2),
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(4),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            74,
            "patch_dry_grass_badlands",
            0x38000000000L,
            Plants.DRY_GRASS,
            Step.oneIn(6),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(64),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            75,
            "patch_dead_bush_badlands",
            0x38000000000L,
            Plants.DEAD_BUSH,
            Step.count(20),
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(4),
            Step.scatter(7, 3),
            Step.where(Plants.AIR));
        add(
            9,
            76,
            "brown_mushroom_normal",
            0x11E03FF87FEFFFEL,
            Plants.BROWN_MUSHROOM,
            Step.oneIn(256),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.FOR_MUSHROOM));
        add(
            9,
            77,
            "red_mushroom_normal",
            0x11E03FF87FEFFFEL,
            Plants.RED_MUSHROOM,
            Step.oneIn(512),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.FOR_MUSHROOM));
        add(
            9,
            78,
            "patch_sugar_cane_desert",
            0x200000L,
            Plants.SUGAR_CANE,
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(20),
            Step.scatter(4, 0),
            Step.where(Plants.FOR_SUGAR_CANE));
        add(
            9,
            79,
            "patch_sugar_cane_badlands",
            0x38000000000L,
            Plants.SUGAR_CANE,
            Step.oneIn(5),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(20),
            Step.scatter(4, 0),
            Step.where(Plants.FOR_SUGAR_CANE));
        add(
            9,
            80,
            "patch_leaf_litter",
            0x4000000L,
            Plants.LEAF_LITTER,
            Step.count(2),
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(32),
            Step.scatter(7, 3),
            Step.where(Plants.IN_AIR_ON_GRASS));
        add(
            9,
            81,
            "patch_sugar_cane_swamp",
            0x8000L,
            Plants.SUGAR_CANE,
            Step.oneIn(3),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(20),
            Step.scatter(4, 0),
            Step.where(Plants.FOR_SUGAR_CANE));
        add(
            9,
            82,
            "mushroom_island_vegetation",
            0x1L,
            Plants.MUSHROOM_ISLAND_VEGETATION,
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME);
        add(
            9,
            83,
            "brown_mushroom_taiga",
            0x60000001L,
            Plants.BROWN_MUSHROOM,
            Step.oneIn(4),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.FOR_MUSHROOM));
        add(
            9,
            84,
            "red_mushroom_taiga",
            0x60000001L,
            Plants.RED_MUSHROOM,
            Step.oneIn(256),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.FOR_MUSHROOM));
        add(
            9,
            85,
            "patch_pumpkin",
            0x11E33FFEFFEFFFEL,
            Plants.PUMPKIN,
            Step.oneIn(300),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.IN_AIR_ON_GRASS));
        add(
            9,
            86,
            "patch_cactus_desert",
            0x200000L,
            Plants.CACTUS,
            Step.oneIn(6),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(10),
            Step.scatter(7, 3),
            Step.where(Plants.FOR_CACTUS));
        add(
            9,
            87,
            "patch_cactus_decorated",
            0x38000000000L,
            Plants.CACTUS,
            Step.oneIn(13),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(10),
            Step.scatter(7, 3),
            Step.where(Plants.FOR_CACTUS));
        add(
            9,
            88,
            "patch_firefly_bush_swamp",
            0x8000L,
            Plants.FIREFLY_BUSH,
            Step.oneIn(8),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(20),
            Step.scatter(4, 3),
            Step.where(Plants.AIR));
        add(
            9,
            89,
            "patch_firefly_bush_near_water_swamp",
            0x8000L,
            Plants.FIREFLY_BUSH,
            Step.count(3),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.where(Plants.FOR_FIREFLIES),
            Step.count(20),
            Step.scatter(4, 3),
            Step.where(Plants.AIR));
        add(
            9,
            90,
            "seagrass_swamp",
            0x18000L,
            Plants.SEAGRASS_MID,
            Step.SPREAD,
            Step.count(64),
            Step.scatter(7, 0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.where(Plants.IN_WATER),
            Step.BIOME);
        add(
            9,
            91,
            "patch_sugar_cane",
            0xE007FEFDE7FFFL,
            Plants.SUGAR_CANE,
            Step.oneIn(6),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(20),
            Step.scatter(4, 0),
            Step.where(Plants.FOR_SUGAR_CANE));
        add(
            9,
            92,
            "patch_firefly_bush_near_water",
            0xE03FFEFDF7FFFL,
            Plants.FIREFLY_BUSH,
            Step.count(2),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING_NO_LEAVES),
            Step.BIOME,
            Step.where(Plants.FOR_FIREFLIES),
            Step.count(20),
            Step.scatter(4, 3),
            Step.where(Plants.AIR));
        add(
            9,
            93,
            "seagrass_river",
            0x2000L,
            Plants.SEAGRASS_SLIGHTLY_LESS_SHORT,
            Step.SPREAD,
            Step.count(48),
            Step.scatter(7, 0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.where(Plants.IN_WATER),
            Step.BIOME);
        add(
            9,
            94,
            "vines",
            0x7000000000L,
            Plants.VINES,
            Step.count(127),
            Step.SPREAD,
            Step.heights(Ints.uniform(64, 100)),
            Step.BIOME);
        add(
            9,
            95,
            "patch_melon_sparse",
            0x2000000000L,
            Plants.MELON,
            Step.oneIn(64),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(64),
            Step.scatter(7, 3),
            Step.where(Plants.FOR_MELON));
        add(
            9,
            96,
            "patch_melon",
            0x5000000000L,
            Plants.MELON,
            Step.oneIn(6),
            Step.SPREAD,
            Step.on(Surface.MOTION_BLOCKING),
            Step.BIOME,
            Step.count(64),
            Step.scatter(7, 3),
            Step.where(Plants.FOR_MELON));
        add(
            9,
            97,
            "patch_berry_common",
            0x1A0000000L,
            Plants.BERRY_BUSH,
            Step.oneIn(32),
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.IN_AIR_ON_GRASS));
        add(
            9,
            98,
            "patch_berry_rare",
            0x40000000L,
            Plants.BERRY_BUSH,
            Step.oneIn(384),
            Step.SPREAD,
            Step.on(Surface.WORLD_SURFACE_WG),
            Step.BIOME,
            Step.count(96),
            Step.scatter(7, 3),
            Step.where(Plants.IN_AIR_ON_GRASS));
        add(
            9,
            99,
            "warm_ocean_vegetation",
            0x200L,
            Plants.WARM_OCEAN_VEGETATION,
            Step.countByNoise(20, 400.0D, 0.0D),
            Step.SPREAD,
            Step.on(Surface.OCEAN_FLOOR_WG),
            Step.BIOME);
        add(
            9,
            100,
            "seagrass_warm",
            0x300L,
            Plants.SEAGRASS_SHORT,
            Step.SPREAD,
            Step.count(80),
            Step.scatter(7, 0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.where(Plants.IN_WATER),
            Step.BIOME);
        add(
            9,
            101,
            "sea_pickle",
            0x200L,
            Plants.SEA_PICKLE,
            Step.oneIn(16),
            Step.SPREAD,
            Step.count(20),
            Step.scatter(7, 0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.where(Plants.IN_WATER),
            Step.BIOME);
        add(
            9,
            102,
            "seagrass_deep_warm",
            0x10L,
            Plants.SEAGRASS_TALL,
            Step.SPREAD,
            Step.count(80),
            Step.scatter(7, 0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.where(Plants.IN_WATER),
            Step.BIOME);
        add(
            9,
            103,
            "kelp_warm",
            0x110L,
            Plants.KELP,
            Step.countByNoise(80, 80.0D, 0.0D),
            Step.SPREAD,
            Step.on(Surface.OCEAN_FLOOR),
            Step.where(Plants.FOR_KELP),
            Step.BIOME);
        add(
            9,
            104,
            "seagrass_normal",
            0x80L,
            Plants.SEAGRASS_SHORT,
            Step.SPREAD,
            Step.count(48),
            Step.scatter(7, 0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.where(Plants.IN_WATER),
            Step.BIOME);
        add(
            9,
            105,
            "seagrass_deep",
            0x8L,
            Plants.SEAGRASS_TALL,
            Step.SPREAD,
            Step.count(48),
            Step.scatter(7, 0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.where(Plants.IN_WATER),
            Step.BIOME);
        add(
            9,
            106,
            "seagrass_cold",
            0x40L,
            Plants.SEAGRASS_SHORT,
            Step.SPREAD,
            Step.count(32),
            Step.scatter(7, 0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.where(Plants.IN_WATER),
            Step.BIOME);
        add(
            9,
            107,
            "seagrass_deep_cold",
            0x4L,
            Plants.SEAGRASS_TALL,
            Step.SPREAD,
            Step.count(40),
            Step.scatter(7, 0),
            Step.on(Surface.OCEAN_FLOOR),
            Step.where(Plants.IN_WATER),
            Step.BIOME);
        add(
            9,
            108,
            "kelp_cold",
            0xCCL,
            Plants.KELP,
            Step.countByNoise(120, 80.0D, 0.0D),
            Step.SPREAD,
            Step.on(Surface.OCEAN_FLOOR),
            Step.where(Plants.FOR_KELP),
            Step.BIOME);
        add(10, 0, "freeze_top_layer", 0x1FFFFFFFFFFFFFFL, Plants.FREEZE_TOP_LAYER);
    }
}
