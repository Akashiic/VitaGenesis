package com.akashiic.vitagenesis.overworld.feature;

import static com.akashiic.vitagenesis.overworld.feature.BlockRule.BAMBOO;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.CACTUS;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.CACTUS_FLOWER;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.CARPET;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.COCOA;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.CORAL;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.DOUBLE_PLANT;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.DRY_VEGETATION;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.HANGING_MOSS;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.HUGE_MUSHROOM;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.KELP;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.KELP_PLANT;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.LEAF_LITTER;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.LILY_PAD;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.MOSSY_CARPET;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.MUSHROOM;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.NONE;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.PROPAGULE;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.SEAGRASS;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.SEA_PICKLE;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.SHELF_MUSHROOM;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.SNOW;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.SUGAR_CANE;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.TALL_SEAGRASS;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.VEGETATION;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.VINE;
import static com.akashiic.vitagenesis.overworld.feature.BlockRule.WALL_FAN;
import static com.akashiic.vitagenesis.overworld.feature.Traits.AIR;
import static com.akashiic.vitagenesis.overworld.feature.Traits.ANY_TOP;
import static com.akashiic.vitagenesis.overworld.feature.Traits.CANNOT_REPLACE_BELOW_TREE_TRUNK;
import static com.akashiic.vitagenesis.overworld.feature.Traits.CANNOT_SUPPORT_KELP;
import static com.akashiic.vitagenesis.overworld.feature.Traits.CANNOT_SUPPORT_SEAGRASS;
import static com.akashiic.vitagenesis.overworld.feature.Traits.CANNOT_SUPPORT_SNOW_LAYER;
import static com.akashiic.vitagenesis.overworld.feature.Traits.COLLISION_TOP;
import static com.akashiic.vitagenesis.overworld.feature.Traits.CORALS;
import static com.akashiic.vitagenesis.overworld.feature.Traits.FULL;
import static com.akashiic.vitagenesis.overworld.feature.Traits.FULL_BOTTOM;
import static com.akashiic.vitagenesis.overworld.feature.Traits.FULL_SIDES;
import static com.akashiic.vitagenesis.overworld.feature.Traits.FULL_TOP;
import static com.akashiic.vitagenesis.overworld.feature.Traits.ICE_SPIKE_REPLACEABLE;
import static com.akashiic.vitagenesis.overworld.feature.Traits.IN_HEIGHTMAP;
import static com.akashiic.vitagenesis.overworld.feature.Traits.LAVA;
import static com.akashiic.vitagenesis.overworld.feature.Traits.LEAF;
import static com.akashiic.vitagenesis.overworld.feature.Traits.LIQUID;
import static com.akashiic.vitagenesis.overworld.feature.Traits.LOGS;
import static com.akashiic.vitagenesis.overworld.feature.Traits.MANGROVE_LOGS_CAN_GROW_THROUGH;
import static com.akashiic.vitagenesis.overworld.feature.Traits.MANGROVE_ROOTS_CAN_GROW_THROUGH;
import static com.akashiic.vitagenesis.overworld.feature.Traits.OPAQUE;
import static com.akashiic.vitagenesis.overworld.feature.Traits.OVERRIDES_MUSHROOM_LIGHT_REQUIREMENT;
import static com.akashiic.vitagenesis.overworld.feature.Traits.PLANT;
import static com.akashiic.vitagenesis.overworld.feature.Traits.PROTECTED;
import static com.akashiic.vitagenesis.overworld.feature.Traits.REPLACEABLE;
import static com.akashiic.vitagenesis.overworld.feature.Traits.SOIL;
import static com.akashiic.vitagenesis.overworld.feature.Traits.SOLID;
import static com.akashiic.vitagenesis.overworld.feature.Traits.STONE;
import static com.akashiic.vitagenesis.overworld.feature.Traits.STURDY_CENTER;
import static com.akashiic.vitagenesis.overworld.feature.Traits.STURDY_SIDES;
import static com.akashiic.vitagenesis.overworld.feature.Traits.STURDY_TOP;
import static com.akashiic.vitagenesis.overworld.feature.Traits.SUPPORTS_BAMBOO;
import static com.akashiic.vitagenesis.overworld.feature.Traits.SUPPORTS_CACTUS;
import static com.akashiic.vitagenesis.overworld.feature.Traits.SUPPORTS_COCOA;
import static com.akashiic.vitagenesis.overworld.feature.Traits.SUPPORTS_DRY_VEGETATION;
import static com.akashiic.vitagenesis.overworld.feature.Traits.SUPPORTS_HANGING_MANGROVE_PROPAGULE;
import static com.akashiic.vitagenesis.overworld.feature.Traits.SUPPORTS_LILY_PAD;
import static com.akashiic.vitagenesis.overworld.feature.Traits.SUPPORTS_MANGROVE_PROPAGULE;
import static com.akashiic.vitagenesis.overworld.feature.Traits.SUPPORTS_SUGAR_CANE;
import static com.akashiic.vitagenesis.overworld.feature.Traits.SUPPORT_OVERRIDE_CACTUS_FLOWER;
import static com.akashiic.vitagenesis.overworld.feature.Traits.SUPPORT_OVERRIDE_SNOW_LAYER;
import static com.akashiic.vitagenesis.overworld.feature.Traits.WATER;
import static com.akashiic.vitagenesis.overworld.feature.Traits.YIELDS_TO_MUSHROOMS;
import static com.akashiic.vitagenesis.overworld.feature.Traits.YIELDS_TO_TREES;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The blocks that the features of the surface place, stand on or look for, with the properties, shapes and tags they
 * have in 26.4.1.
 */
final class Kinds {

    private static final Map<String, Kind> ALL = new ConcurrentHashMap<>();

    static {
        add("acacia_leaves", "distance=7,persistent=false,waterlogged=false", NONE, LEAF);
        add("acacia_log", "axis=y", NONE, FULL, LOGS);
        add("acacia_sapling", "stage=0", VEGETATION);
        add("air", "", NONE, REPLACEABLE, AIR);
        add("allium", "", VEGETATION, PLANT);
        add("andesite", "", NONE, FULL, STONE);
        add("azalea", "", VEGETATION, STURDY_CENTER, ANY_TOP, COLLISION_TOP, STURDY_TOP, FULL_TOP);
        add("azalea_leaves", "distance=7,persistent=false,waterlogged=false", NONE, LEAF);
        add("azure_bluet", "", VEGETATION, PLANT);
        add("bamboo", "age=0,leaves=none,stage=0", BAMBOO, IN_HEIGHTMAP, SOLID, ANY_TOP, SUPPORTS_BAMBOO);
        add("bedrock", "", NONE, FULL);
        add("bee_nest", "facing=north,honey_level=0", NONE, FULL);
        add("birch_leaves", "distance=7,persistent=false,waterlogged=false", NONE, LEAF);
        add("birch_log", "axis=y", NONE, FULL, LOGS);
        add("birch_sapling", "stage=0", VEGETATION);
        add("blue_ice", "", NONE, FULL);
        add("blue_orchid", "", VEGETATION, PLANT);
        add("brain_coral", "waterlogged=true", CORAL, WATER, CORALS);
        add("brain_coral_block", "", NONE, FULL);
        add("brain_coral_fan", "waterlogged=true", CORAL, WATER, CORALS);
        add("brain_coral_wall_fan", "facing=north,waterlogged=true", WALL_FAN, WATER);
        add("brown_mushroom", "", MUSHROOM, YIELDS_TO_MUSHROOMS);
        add(
            "brown_mushroom_block",
            "down=true,east=true,north=true,south=true,up=true,west=true",
            HUGE_MUSHROOM,
            FULL,
            YIELDS_TO_MUSHROOMS);
        add("brown_terracotta", "", NONE, FULL, SUPPORTS_DRY_VEGETATION);
        add("bubble_coral", "waterlogged=true", CORAL, WATER, CORALS);
        add("bubble_coral_block", "", NONE, FULL);
        add("bubble_coral_fan", "waterlogged=true", CORAL, WATER, CORALS);
        add("bubble_coral_wall_fan", "facing=north,waterlogged=true", WALL_FAN, WATER);
        add("bush", "", VEGETATION, PLANT, REPLACEABLE);
        add("cactus", "age=0", CACTUS, IN_HEIGHTMAP, SOLID, SUPPORT_OVERRIDE_CACTUS_FLOWER);
        add("cactus_flower", "", CACTUS_FLOWER);
        add("calcite", "", NONE, FULL);
        add("cherry_leaves", "distance=7,persistent=false,waterlogged=false", NONE, LEAF);
        add("cherry_log", "axis=y", NONE, FULL, LOGS);
        add("cherry_sapling", "stage=0", VEGETATION);
        add("cinnabar", "", NONE, FULL);
        add("clay", "", NONE, FULL, SUPPORTS_MANGROVE_PROPAGULE);
        add("closed_eyeblossom", "", VEGETATION, PLANT);
        add("coarse_dirt", "", NONE, FULL, SOIL, CANNOT_REPLACE_BELOW_TREE_TRUNK);
        add("cocoa", "age=0,facing=north", COCOA);
        add("copper_ore", "", NONE, FULL);
        add("cornflower", "", VEGETATION, PLANT);
        add("creaking_heart", "axis=y,creaking_heart_state=uprooted,natural=false", NONE, FULL);
        add("dandelion", "", VEGETATION, PLANT);
        add("dark_oak_leaves", "distance=7,persistent=false,waterlogged=false", NONE, LEAF);
        add("dark_oak_log", "axis=y", NONE, FULL, LOGS);
        add("dark_oak_sapling", "stage=0", VEGETATION);
        add("dead_bush", "", DRY_VEGETATION, PLANT, REPLACEABLE);
        add("deepslate", "axis=y", NONE, FULL, STONE);
        add("deepslate_iron_ore", "", NONE, FULL);
        add("diorite", "", NONE, FULL, STONE);
        add("dirt", "", NONE, FULL, SOIL, CANNOT_REPLACE_BELOW_TREE_TRUNK);
        add("dirt_path", "", NONE, SOLID, OPAQUE, STURDY_SIDES, FULL_BOTTOM, ANY_TOP, IN_HEIGHTMAP, PROTECTED);
        add("fern", "", VEGETATION, PLANT, REPLACEABLE);
        add("fire_coral", "waterlogged=true", CORAL, WATER, CORALS);
        add("fire_coral_block", "", NONE, FULL);
        add("fire_coral_fan", "waterlogged=true", CORAL, WATER, CORALS);
        add("fire_coral_wall_fan", "facing=north,waterlogged=true", WALL_FAN, WATER);
        add("firefly_bush", "", VEGETATION, PLANT);
        add("flowering_azalea", "", VEGETATION, STURDY_CENTER, ANY_TOP, COLLISION_TOP, STURDY_TOP, FULL_TOP);
        add("flowering_azalea_leaves", "distance=7,persistent=false,waterlogged=false", NONE, LEAF);
        add("granite", "", NONE, FULL, STONE);
        add("grass_block", "", NONE, FULL, SOIL);
        add("gravel", "", NONE, FULL, SUPPORTS_BAMBOO);
        add("hay_block", "axis=y", NONE, FULL);
        add("horn_coral", "waterlogged=true", CORAL, WATER, CORALS);
        add("horn_coral_block", "", NONE, FULL);
        add("horn_coral_fan", "waterlogged=true", CORAL, WATER, CORALS);
        add("horn_coral_wall_fan", "facing=north,waterlogged=true", WALL_FAN, WATER);
        add(
            "ice",
            "",
            NONE,
            STURDY_SIDES,
            STURDY_CENTER,
            ANY_TOP,
            COLLISION_TOP,
            FULL_SIDES,
            IN_HEIGHTMAP,
            STURDY_TOP,
            FULL_BOTTOM,
            FULL_TOP,
            SOLID,
            CANNOT_SUPPORT_SNOW_LAYER,
            ICE_SPIKE_REPLACEABLE,
            SUPPORTS_LILY_PAD);
        add("jack_o_lantern", "facing=north", NONE, FULL);
        add("jungle_leaves", "distance=7,persistent=false,waterlogged=false", NONE, LEAF);
        add("jungle_log", "axis=y", NONE, FULL, LOGS, SUPPORTS_COCOA);
        add("jungle_sapling", "stage=0", VEGETATION);
        add("kelp", "age=0", KELP, WATER);
        add("kelp_plant", "", KELP_PLANT, WATER);
        add("large_fern", "half=lower", DOUBLE_PLANT, PLANT, REPLACEABLE);
        add("lava", "level=0", NONE, LAVA, REPLACEABLE, LIQUID);
        add("leaf_litter", "facing=north,segment_amount=1", LEAF_LITTER, PLANT, REPLACEABLE);
        add("light_gray_terracotta", "", NONE, FULL, SUPPORTS_DRY_VEGETATION);
        add("lilac", "half=lower", DOUBLE_PLANT, PLANT);
        add("lily_of_the_valley", "", VEGETATION, PLANT);
        add("lily_pad", "", LILY_PAD);
        add("magma_block", "", NONE, FULL, CANNOT_SUPPORT_KELP, CANNOT_SUPPORT_SEAGRASS);
        add(
            "mangrove_leaves",
            "distance=7,persistent=false,waterlogged=false",
            NONE,
            LEAF,
            MANGROVE_LOGS_CAN_GROW_THROUGH,
            SUPPORTS_HANGING_MANGROVE_PROPAGULE);
        add("mangrove_log", "axis=y", NONE, FULL, LOGS, MANGROVE_LOGS_CAN_GROW_THROUGH);
        add(
            "mangrove_propagule",
            "age=0,hanging=false,stage=0,waterlogged=false",
            PROPAGULE,
            MANGROVE_LOGS_CAN_GROW_THROUGH,
            MANGROVE_ROOTS_CAN_GROW_THROUGH);
        add(
            "mangrove_roots",
            "waterlogged=false",
            NONE,
            STURDY_SIDES,
            STURDY_CENTER,
            ANY_TOP,
            COLLISION_TOP,
            FULL_SIDES,
            IN_HEIGHTMAP,
            STURDY_TOP,
            FULL_BOTTOM,
            FULL_TOP,
            SOLID,
            MANGROVE_LOGS_CAN_GROW_THROUGH,
            MANGROVE_ROOTS_CAN_GROW_THROUGH);
        add("melon", "", NONE, FULL);
        add("moss_block", "", NONE, FULL, SOIL, CANNOT_REPLACE_BELOW_TREE_TRUNK);
        add("moss_carpet", "", CARPET, FULL_BOTTOM, MANGROVE_LOGS_CAN_GROW_THROUGH, MANGROVE_ROOTS_CAN_GROW_THROUGH);
        add("mossy_cobblestone", "", NONE, FULL);
        add(
            "mud",
            "",
            NONE,
            SOIL,
            STURDY_SIDES,
            STURDY_CENTER,
            ANY_TOP,
            FULL_SIDES,
            IN_HEIGHTMAP,
            FULL_TOP,
            STURDY_TOP,
            OPAQUE,
            SOLID,
            FULL_BOTTOM,
            CANNOT_REPLACE_BELOW_TREE_TRUNK,
            MANGROVE_LOGS_CAN_GROW_THROUGH,
            MANGROVE_ROOTS_CAN_GROW_THROUGH,
            SUPPORT_OVERRIDE_SNOW_LAYER);
        add(
            "muddy_mangrove_roots",
            "axis=y",
            NONE,
            FULL,
            SOIL,
            CANNOT_REPLACE_BELOW_TREE_TRUNK,
            MANGROVE_LOGS_CAN_GROW_THROUGH,
            MANGROVE_ROOTS_CAN_GROW_THROUGH);
        add("mushroom_stem", "down=true,east=true,north=true,south=true,up=true,west=true", HUGE_MUSHROOM, FULL);
        add("mycelium", "", NONE, FULL, SOIL, OVERRIDES_MUSHROOM_LIGHT_REQUIREMENT);
        add("oak_leaves", "distance=7,persistent=false,waterlogged=false", NONE, LEAF);
        add("oak_log", "axis=y", NONE, FULL, LOGS);
        add("oak_sapling", "stage=0", VEGETATION);
        add("orange_poplar_leaves", "distance=7,persistent=false,waterlogged=false", NONE, LEAF);
        add("orange_terracotta", "", NONE, FULL, SUPPORTS_DRY_VEGETATION);
        add("orange_tulip", "", VEGETATION, PLANT);
        add("oxeye_daisy", "", VEGETATION, PLANT);
        add("packed_ice", "", NONE, FULL);
        add("pale_hanging_moss", "tip=true", HANGING_MOSS);
        add("pale_moss_block", "", NONE, FULL, SOIL, CANNOT_REPLACE_BELOW_TREE_TRUNK);
        add(
            "pale_moss_carpet",
            "bottom=true,east=none,north=none,south=none,west=none",
            MOSSY_CARPET,
            PLANT,
            FULL_BOTTOM);
        add("pale_oak_leaves", "distance=7,persistent=false,waterlogged=false", NONE, LEAF);
        add("pale_oak_log", "axis=y", NONE, FULL, LOGS);
        add("pale_oak_sapling", "stage=0", VEGETATION);
        add("peony", "half=lower", DOUBLE_PLANT, PLANT);
        add("pink_petals", "facing=north,flower_amount=1", VEGETATION);
        add("pink_tulip", "", VEGETATION, PLANT);
        add("podzol", "", NONE, FULL, SOIL, CANNOT_REPLACE_BELOW_TREE_TRUNK, OVERRIDES_MUSHROOM_LIGHT_REQUIREMENT);
        add("poplar_log", "axis=y", NONE, FULL, LOGS);
        add("poplar_sapling", "stage=0", VEGETATION);
        add("poppy", "", VEGETATION, PLANT);
        add("powder_snow", "", NONE);
        add("pumpkin", "", NONE, FULL);
        add("raw_copper_block", "", NONE, FULL);
        add("raw_iron_block", "", NONE, FULL);
        add("red_mushroom", "", MUSHROOM, YIELDS_TO_MUSHROOMS);
        add(
            "red_mushroom_block",
            "down=true,east=true,north=true,south=true,up=true,west=true",
            HUGE_MUSHROOM,
            FULL,
            YIELDS_TO_MUSHROOMS);
        add("red_poplar_leaves", "distance=7,persistent=false,waterlogged=false", NONE, LEAF);
        add("red_sand", "", NONE, FULL, SUPPORTS_BAMBOO, SUPPORTS_CACTUS, SUPPORTS_DRY_VEGETATION, SUPPORTS_SUGAR_CANE);
        add("red_sandstone", "", NONE, FULL);
        add("red_shrub", "", VEGETATION, REPLACEABLE, YIELDS_TO_MUSHROOMS);
        add("red_terracotta", "", NONE, FULL, SUPPORTS_DRY_VEGETATION);
        add("red_tulip", "", VEGETATION, PLANT);
        add("rooted_dirt", "", NONE, FULL, SOIL, CANNOT_REPLACE_BELOW_TREE_TRUNK);
        add("rose_bush", "half=lower", DOUBLE_PLANT, PLANT);
        add("sand", "", NONE, FULL, SUPPORTS_BAMBOO, SUPPORTS_CACTUS, SUPPORTS_DRY_VEGETATION, SUPPORTS_SUGAR_CANE);
        add("sandstone", "", NONE, FULL);
        add("sandstone_slab", "type=bottom,waterlogged=false", NONE, SOLID, ANY_TOP, FULL_BOTTOM, IN_HEIGHTMAP);
        add("sea_pickle", "pickles=1,waterlogged=true", SEA_PICKLE, WATER);
        add("seagrass", "", SEAGRASS, PLANT, WATER, REPLACEABLE);
        add("shelf_mushroom", "age=0,facing=north", SHELF_MUSHROOM, YIELDS_TO_TREES);
        add("short_dry_grass", "", DRY_VEGETATION, PLANT, REPLACEABLE);
        add("short_grass", "", VEGETATION, PLANT, REPLACEABLE);
        add("snow", "layers=1", SNOW, FULL_BOTTOM, REPLACEABLE, MANGROVE_ROOTS_CAN_GROW_THROUGH);
        add("snow_block", "", NONE, FULL, ICE_SPIKE_REPLACEABLE);
        add("spruce_leaves", "distance=7,persistent=false,waterlogged=false", NONE, LEAF);
        add("spruce_log", "axis=y", NONE, FULL, LOGS);
        add("spruce_sapling", "stage=0", VEGETATION);
        add("stone", "", NONE, FULL, STONE);
        add("sugar_cane", "age=0", SUGAR_CANE);
        add("sulfur", "", NONE, FULL);
        add("sunflower", "half=lower", DOUBLE_PLANT, PLANT);
        add(
            "suspicious_sand",
            "dusted=0",
            NONE,
            FULL,
            SUPPORTS_BAMBOO,
            SUPPORTS_CACTUS,
            SUPPORTS_DRY_VEGETATION,
            SUPPORTS_SUGAR_CANE);
        add("sweet_berry_bush", "age=0", VEGETATION);
        add("tall_dry_grass", "", DRY_VEGETATION, PLANT, REPLACEABLE);
        add("tall_grass", "half=lower", DOUBLE_PLANT, PLANT, REPLACEABLE);
        add("tall_seagrass", "half=lower", TALL_SEAGRASS, PLANT, WATER, REPLACEABLE);
        add("terracotta", "", NONE, FULL, SUPPORTS_DRY_VEGETATION);
        add("tube_coral", "waterlogged=true", CORAL, WATER, CORALS);
        add("tube_coral_block", "", NONE, FULL);
        add("tube_coral_fan", "waterlogged=true", CORAL, WATER, CORALS);
        add("tube_coral_wall_fan", "facing=north,waterlogged=true", WALL_FAN, WATER);
        add("tuff", "", NONE, FULL, STONE);
        add(
            "vine",
            "east=false,north=false,south=false,up=false,west=false",
            VINE,
            PLANT,
            REPLACEABLE,
            MANGROVE_LOGS_CAN_GROW_THROUGH,
            MANGROVE_ROOTS_CAN_GROW_THROUGH);
        add("water", "level=0", NONE, PLANT, LIQUID, REPLACEABLE, WATER);
        add("white_terracotta", "", NONE, FULL, SUPPORTS_DRY_VEGETATION);
        add("white_tulip", "", VEGETATION, PLANT);
        add("wildflowers", "facing=north,flower_amount=1", VEGETATION);
        add("yellow_poplar_leaves", "distance=7,persistent=false,waterlogged=false", NONE, LEAF);
        add("yellow_terracotta", "", NONE, FULL, SUPPORTS_DRY_VEGETATION);
        // everything else that a world may hold
        add("foreign", "", NONE, FULL, PROTECTED);
        add("foreign_open", "", NONE, PROTECTED);
    }

    private Kinds() {}

    private static void add(String name, String properties, BlockRule rule, long... traits) {
        long all = 0L;
        for (long trait : traits) all |= trait;
        ALL.put(name, new Kind(name, properties, rule, all));
    }

    static Kind get(String name) {
        Kind kind = ALL.get(name);
        if (kind == null) throw new IllegalArgumentException("Unknown block " + name);
        return kind;
    }

    static Iterable<Kind> all() {
        return ALL.values();
    }
}
