package com.akashiic.vitagenesis.structure;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The blocks of 1.7.10 and Et Futurum for the block states of the current version of the game. Names and metadata only,
 * so that it can be checked without the game.
 */
public final class LegacyBlocks {

    /** A block by its registry name, and its metadata. */
    public static final class Legacy {

        public final String name;
        public final int meta;

        Legacy(String name, int meta) {
            this.name = name;
            this.meta = meta;
        }

        @Override
        public String toString() {
            return this.name + ":" + this.meta;
        }
    }

    static final String[] COLORS = { "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
        "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black" };
    private static final String[] CORALS = { "tube", "brain", "bubble", "fire", "horn" };
    private static final String[] OXIDATION = { "", "exposed_", "weathered_", "oxidized_" };
    private static final String MC = "minecraft:";
    private static final String EF = "etfuturum:";

    /**
     * By the name without {@code minecraft:}: blocks with the lowest bits of their metadata, the best first. The ones
     * after it replace blocks that are switched off in Et Futurum.
     */
    private static final Map<String, String[]> BLOCKS = new HashMap<>();

    static {
        for (String same : new String[] { "bookshelf", "brown_mushroom", "end_portal", "end_portal_frame", "cactus",
            "cauldron", "chest", "cobblestone", "crafting_table", "diamond_block", "dirt", "dispenser", "dropper",
            "emerald_block", "farmland", "fire", "flower_pot", "furnace", "glass", "glass_pane", "glowstone",
            "gold_block", "gravel", "hay_block", "hopper", "ice", "iron_bars", "iron_block", "iron_door", "ladder",
            "lapis_block", "lava", "lever", "mossy_cobblestone", "nether_brick_fence", "nether_wart", "netherrack",
            "obsidian", "packed_ice", "piston_head", "quartz_block", "rail", "red_mushroom", "redstone_block",
            "redstone_wire", "sand", "sandstone", "soul_sand", "sticky_piston", "piston", "stone", "stone_button",
            "stone_pressure_plate", "tnt", "torch", "trapped_chest", "tripwire", "tripwire_hook", "vine", "water",
            "wheat", "clay", "bedrock", "sandstone_stairs", "quartz_stairs", "brick_stairs", "stone_brick_stairs",
            "nether_brick_stairs", "coal_block", "coal_ore", "iron_ore", "brewing_stand", "carrots", "potatoes",
            "cocoa", "birch_stairs", "dark_oak_stairs", "spruce_stairs", "acacia_stairs", "jungle_stairs",
            "oak_stairs" }) add(same, MC + same);
        add("stone_bricks", MC + "stonebrick");
        add("mossy_stone_bricks", MC + "stonebrick@1");
        add("cracked_stone_bricks", MC + "stonebrick@2");
        add("chiseled_stone_bricks", MC + "stonebrick@3");
        add("bricks", MC + "brick_block");
        add("nether_bricks", MC + "nether_brick");
        add("chiseled_sandstone", MC + "sandstone@1");
        add("cut_sandstone", MC + "sandstone@2");
        add("grass_block", MC + "grass");
        add("podzol", MC + "dirt@2");
        add("coarse_dirt", EF + "coarse_dirt", MC + "dirt@1");
        String[] infested = { "stone", "cobblestone", "stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks",
            "chiseled_stone_bricks" };
        for (int i = 0; i < infested.length; i++) add("infested_" + infested[i], MC + "monster_egg@" + i);
        add("lily_pad", MC + "waterlily");
        add("melon", MC + "melon_block");
        add("cobweb", MC + "web");
        add("dead_bush", MC + "deadbush");
        add("note_block", MC + "noteblock");
        add("snow_block", MC + "snow");
        add("snow", MC + "snow_layer");
        add("spawner", MC + "mob_spawner");
        add("soul_fire", MC + "fire");
        String[] saplings = { "oak", "spruce", "birch", "jungle", "acacia", "dark_oak" };
        for (int i = 0; i < saplings.length; i++) add(saplings[i] + "_sapling", MC + "sapling@" + i);
        String[] flowers = { "poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip",
            "white_tulip", "pink_tulip", "oxeye_daisy" };
        for (int i = 0; i < flowers.length; i++) add(flowers[i], MC + "red_flower@" + i);
        add("dandelion", MC + "yellow_flower");
        add("carved_pumpkin", MC + "pumpkin");
        add("pumpkin", EF + "pumpkin", MC + "pumpkin");
        add("wall_torch", MC + "torch");
        add("skeleton_skull", MC + "skull@1");
        add("damaged_anvil", MC + "anvil@8");
        add("oak_button", MC + "wooden_button");
        add("oak_pressure_plate", MC + "wooden_pressure_plate");
        add("oak_door", MC + "wooden_door");
        add("oak_trapdoor", MC + "trapdoor");
        add("oak_fence", MC + "fence");
        add("oak_fence_gate", MC + "fence_gate");
        add("cobblestone_stairs", MC + "stone_stairs");
        add("water_cauldron", MC + "cauldron");
        add("cobblestone_wall", MC + "cobblestone_wall");
        add("mossy_cobblestone_wall", MC + "cobblestone_wall@1");
        add("attached_melon_stem", MC + "melon_stem@7");
        add("attached_pumpkin_stem", MC + "pumpkin_stem@7");

        add("oak_wall_sign", MC + "wall_sign");
        add("spruce_wall_sign", EF + "wall_sign_spruce", MC + "wall_sign");
        add("jack_o_lantern", MC + "lit_pumpkin");
        add("melon_stem", MC + "melon_stem");
        add("pumpkin_stem", MC + "pumpkin_stem");
        add("beetroots", EF + "beetroots", MC + "wheat");
        add("smoker", EF + "smoker", MC + "furnace");
        add("red_sand", MC + "sand@1");
        add("terracotta", MC + "hardened_clay");
        add("sugar_cane", MC + "reeds");
        add("dirt_path", EF + "grass_path", MC + "dirt@1");
        add("short_grass", MC + "tallgrass@1");
        add("fern", MC + "tallgrass@2");
        String[] tall = { "sunflower", "lilac", "tall_grass", "large_fern", "rose_bush", "peony" };
        for (int i = 0; i < tall.length; i++) add(tall[i], MC + "double_plant@" + i);
        add("brown_mushroom_block", MC + "brown_mushroom_block");
        add("red_mushroom_block", MC + "red_mushroom_block");
        add("mushroom_stem", MC + "brown_mushroom_block");

        String[] woods = { "oak", "spruce", "birch", "jungle", "acacia", "dark_oak" };
        for (int i = 0; i < woods.length; i++) {
            add(woods[i] + "_planks", MC + "planks@" + i);
            add(woods[i] + "_slab", MC + "wooden_slab@" + i);
            add(woods[i] + "_log", MC + (i < 4 ? "log@" + i : "log2@" + (i - 4)));
            add(woods[i] + "_leaves", MC + (i < 4 ? "leaves@" + i : "leaves2@" + (i - 4)));
            if (i == 0) continue;
            for (String part : new String[] { "door", "fence", "fence_gate", "trapdoor", "button", "pressure_plate" }) {
                String oak = part.equals("door") ? "wooden_door"
                    : part.equals("button") || part.equals("pressure_plate") ? "wooden_" + part : part;
                add(woods[i] + "_" + part, EF + part + "_" + woods[i], MC + oak);
            }
        }
        String[] newWoods = { "crimson", "warped", "mangrove", "cherry", "bamboo", "pale_oak", "poplar" };
        for (int i = 0; i < newWoods.length; i++) {
            add(newWoods[i] + "_planks", EF + "wood_planks@" + i, MC + "planks");
            add(newWoods[i] + "_fence", EF + "wood_fence@" + i, MC + "fence");
        }
        String[] strippedWoods = { "oak", "spruce", "birch", "jungle" };
        for (int i = 0; i < strippedWoods.length; i++) {
            add("stripped_" + strippedWoods[i] + "_log", EF + "log_stripped@" + i, MC + "log@" + i);
            add("stripped_" + strippedWoods[i] + "_wood", EF + "wood_stripped@" + i, MC + "log@" + i);
            add(strippedWoods[i] + "_wood", EF + "bark@" + i, MC + "log@" + i);
        }
        add("acacia_wood", EF + "bark2", MC + "log2");
        add("stripped_acacia_log", EF + "log2_stripped", MC + "log2");
        for (String wood : new String[] { "cherry", "pale_oak", "poplar" })
            add(wood + "_log", EF + wood + "_log", MC + "log");
        add("cherry_leaves", EF + "leaves@1", MC + "leaves");
        add("pale_oak_leaves", EF + "leaves@2", MC + "leaves");
        add("orange_poplar_leaves", EF + "poplar_leaves", MC + "leaves");
        add("red_poplar_leaves", EF + "poplar_leaves@1", MC + "leaves");
        add("yellow_poplar_leaves", EF + "poplar_leaves@2", MC + "leaves");
        add("cherry_sapling", EF + "sapling@1");
        add("pale_oak_sapling", EF + "sapling@2");
        add("poplar_sapling", EF + "sapling@3");
        add("mangrove_log", EF + "mangrove_log", MC + "log");
        add("mangrove_wood", EF + "mangrove_log@1", MC + "log");
        add("mangrove_leaves", EF + "leaves", MC + "leaves");
        add("mangrove_roots", EF + "mangrove_roots", MC + "leaves");
        add("muddy_mangrove_roots", EF + "muddy_mangrove_roots", MC + "dirt");
        add("mud", EF + "mud", MC + "dirt");
        add("packed_mud", EF + "packed_mud", MC + "hardened_clay");
        add("mud_bricks", EF + "packed_mud@1", MC + "brick_block");
        add("mud_brick_stairs", EF + "mud_brick_stairs", MC + "brick_stairs");
        add("mud_brick_slab", EF + "mud_brick_slab", MC + "stone_slab@4");
        add("mud_brick_wall", EF + "mud_brick_wall", MC + "cobblestone_wall");
        add("brick_wall", EF + "stone_wall@3", MC + "cobblestone_wall");

        for (int i = 0; i < COLORS.length; i++) {
            String c = COLORS[i];
            add(c + "_wool", MC + "wool@" + i);
            add(c + "_carpet", MC + "carpet@" + i);
            add(c + "_stained_glass", MC + "stained_glass@" + i);
            add(c + "_stained_glass_pane", MC + "stained_glass_pane@" + i);
            add(c + "_terracotta", MC + "stained_hardened_clay@" + i);
            add(c + "_concrete", EF + "concrete@" + i, MC + "stained_hardened_clay@" + i);
            add(c + "_glazed_terracotta", EF + c + "_glazed_terracotta", MC + "stained_hardened_clay@" + i);
            add(c + "_wool_stairs", EF + c + "_wool_stairs", MC + "wool@" + i);
            add(c + "_candle", EF + c + "_candle");
            add(c + "_wall_banner", EF + "banner");
            if (c.equals("red")) add("red_bed", MC + "bed");
            else add(c + "_bed", EF + c + "_bed", MC + "bed");
        }

        add("smooth_stone_slab", MC + "stone_slab");
        add("sandstone_slab", MC + "stone_slab@1");
        add("cobblestone_slab", MC + "stone_slab@3");
        add("brick_slab", MC + "stone_slab@4");
        add("stone_slab", EF + "stone_slab", MC + "stone_slab");
        add("stone_brick_slab", MC + "stone_slab@5");
        add("nether_brick_slab", MC + "stone_slab@6");
        add("quartz_slab", MC + "stone_slab@7");
        add("smooth_sandstone", EF + "smooth_sandstone", MC + "sandstone@2");
        add("smooth_sandstone_stairs", EF + "smooth_sandstone_stairs", MC + "sandstone_stairs");
        add("smooth_sandstone_slab", EF + "smooth_sandstone_slab", MC + "stone_slab@1");
        add("sandstone_wall", EF + "stone_wall@2", MC + "cobblestone_wall");
        add("granite_wall", EF + "stone_wall_2", MC + "cobblestone_wall");
        add("diorite_wall", EF + "stone_wall_2@1", MC + "cobblestone_wall");
        add("granite_stairs", EF + "granite_stairs", MC + "stone_stairs");
        add("diorite_stairs", EF + "diorite_stairs", MC + "stone_stairs");
        add("diorite_slab", EF + "stone_slab_2@2", MC + "stone_slab");
        add("mossy_cobblestone_slab", EF + "stone_slab@1", MC + "stone_slab@3");
        add("mossy_stone_brick_slab", EF + "stone_slab@2", MC + "stone_slab@5");
        add("mossy_stone_brick_stairs", EF + "mossy_stone_brick_stairs", MC + "stone_brick_stairs");
        add("stone_brick_wall", EF + "stone_wall", MC + "cobblestone_wall");
        add("mossy_stone_brick_wall", EF + "stone_wall@1", MC + "cobblestone_wall@1");
        add("mossy_cobblestone_stairs", EF + "mossy_cobblestone_stairs", MC + "stone_stairs");
        add("granite", EF + "stone@1", MC + "stone");
        add("polished_granite", EF + "stone@2", MC + "stone");
        add("diorite", EF + "stone@3", MC + "stone");
        add("polished_diorite", EF + "stone@4", MC + "stone");
        add("andesite", EF + "stone@5", MC + "stone");
        add("polished_andesite", EF + "stone@6", MC + "stone");

        add("deepslate", EF + "deepslate", MC + "stone");
        deepslate("cobbled_deepslate", EF + "cobbled_deepslate", "deepslate_slab@0", "deepslate_wall@0");
        deepslate("polished_deepslate", EF + "polished_deepslate", "deepslate_slab@1", "deepslate_wall@1");
        deepslate("deepslate_brick", EF + "deepslate_bricks@0", "deepslate_brick_slab@0", "deepslate_brick_wall@0");
        deepslate("deepslate_tile", EF + "deepslate_bricks@2", "deepslate_brick_slab@1", "deepslate_brick_wall@1");
        add("cracked_deepslate_bricks", EF + "deepslate_bricks@1", MC + "stonebrick@2");
        add("cracked_deepslate_tiles", EF + "deepslate_bricks@3", MC + "stonebrick@2");
        add("chiseled_deepslate", EF + "deepslate_bricks@4", MC + "stonebrick@3");
        add("reinforced_deepslate", EF + "reinforced_deepslate", MC + "obsidian");

        add("tuff", EF + "tuff", MC + "stone");
        add("polished_tuff", EF + "tuff@1", MC + "stonebrick");
        add("tuff_bricks", EF + "tuff@2", MC + "stonebrick");
        add("chiseled_tuff", EF + "tuff@3", MC + "stonebrick@3");
        add("chiseled_tuff_bricks", EF + "tuff@4", MC + "stonebrick@3");
        String[] tuffs = { "tuff", "polished_tuff", "tuff_brick" };
        for (int i = 0; i < tuffs.length; i++) {
            add(tuffs[i] + "_stairs", EF + tuffs[i] + "_stairs", MC + "stone_brick_stairs");
            add(tuffs[i] + "_slab", EF + "tuff_slab@" + i, MC + "stone_slab@5");
            add(tuffs[i] + "_wall", EF + "tuff_wall@" + i, MC + "cobblestone_wall");
        }

        add("blackstone", EF + "blackstone", MC + "nether_brick");
        add("polished_blackstone", EF + "blackstone@1", MC + "nether_brick");
        add("polished_blackstone_bricks", EF + "blackstone@2", MC + "nether_brick");
        add("cracked_polished_blackstone_bricks", EF + "blackstone@3", MC + "nether_brick");
        add("chiseled_polished_blackstone", EF + "blackstone@4", MC + "nether_brick");
        add("gilded_blackstone", EF + "gilded_blackstone", MC + "gold_ore");
        String[] blackstones = { "blackstone", "polished_blackstone", "polished_blackstone_brick" };
        for (int i = 0; i < blackstones.length; i++) {
            add(blackstones[i] + "_stairs", EF + blackstones[i] + "_stairs", MC + "nether_brick_stairs");
            add(blackstones[i] + "_slab", EF + "blackstone_slab@" + i, MC + "stone_slab@6");
            add(blackstones[i] + "_wall", EF + "blackstone_wall@" + i, MC + "nether_brick_fence");
        }
        add("basalt", EF + "basalt", MC + "nether_brick");
        add("polished_basalt", EF + "basalt@1", MC + "nether_brick");
        add("smooth_basalt", EF + "smooth_basalt", MC + "stone");
        add("smooth_quartz", EF + "smooth_quartz", MC + "quartz_block");
        add("smooth_quartz_slab", EF + "smooth_quartz_slab", MC + "stone_slab@7");
        add("magma_block", EF + "magma", MC + "netherrack");
        add("crying_obsidian", EF + "crying_obsidian", MC + "obsidian");

        for (int i = 0; i < OXIDATION.length; i++) {
            String o = OXIDATION[i];
            for (int waxed = 0; waxed < 2; waxed++) {
                String w = waxed == 0 ? "" : "waxed_";
                int bit4 = i + 4 * waxed;
                add(w + o + (i == 0 ? "copper_block" : "copper"), EF + "copper_block@" + (i + 8 * waxed));
                add(w + o + "cut_copper", EF + "copper_block@" + (i + 4 + 8 * waxed));
                add(w + o + "copper_grate", EF + "copper_grate@" + bit4);
                add(w + o + "chiseled_copper", EF + "chiseled_copper@" + bit4);
                add(w + o + "cut_copper_slab", EF + "cut_copper_slab@" + bit4);
                add(w + o + "copper_bulb", EF + "copper_bulb@" + (i + 8 * waxed));
                for (String part : new String[] { "copper_door", "copper_trapdoor", "cut_copper_stairs", "copper_chain",
                    "copper_bars", "copper_lantern", "copper_chest", "copper_golem_statue" })
                    add(w + o + part, EF + w + o + part);
            }
        }

        add("iron_trapdoor", EF + "iron_trapdoor", MC + "trapdoor");
        add("iron_chain", EF + "chain", MC + "iron_bars");
        add("lantern", EF + "lantern", MC + "torch@5");
        add("soul_lantern", EF + "soul_lantern", MC + "torch@5");
        add("soul_torch", EF + "soul_torch", MC + "torch");
        add("soul_wall_torch", EF + "soul_torch", MC + "torch");
        add("target", EF + "target", MC + "hay_block");
        add("blue_ice", EF + "blue_ice", MC + "packed_ice");
        add("bone_block", EF + "bone", MC + "quartz_block");
        add("moss_block", EF + "moss_block", MC + "grass");
        add("smooth_stone", EF + "smooth_stone", MC + "double_stone_slab@8");
        add("prismarine", EF + "prismarine_block", MC + "stonebrick@1");
        add("prismarine_bricks", EF + "prismarine_block@1", MC + "stonebrick");
        add("dark_prismarine", EF + "prismarine_block@2", MC + "stonebrick@3");
        add("wet_sponge", EF + "sponge@1", MC + "sponge");
        add("sea_lantern", EF + "sea_lantern", MC + "glowstone");
        add("red_sandstone", EF + "red_sandstone", MC + "sandstone");
        add("blast_furnace", EF + "blast_furnace", MC + "furnace");
        add("suspicious_sand", EF + "suspicious_sand", MC + "sand");
        add("suspicious_gravel", EF + "suspicious_gravel", MC + "gravel");
        add("pale_moss_block", EF + "pale_moss_block", MC + "grass");
        add("gold_ore", MC + "gold_ore");
        add("ender_chest", MC + "ender_chest");
        add("purpur_block", EF + "purpur_block", MC + "quartz_block");
        add("purpur_pillar", EF + "purpur_pillar", MC + "quartz_block");
        add("purpur_slab", EF + "purpur_slab", MC + "stone_slab@7");
        add("purpur_stairs", EF + "purpur_stairs", MC + "quartz_stairs");
        add("end_stone_bricks", EF + "end_bricks", MC + "end_stone");
        add("end_rod", EF + "end_rod", MC + "torch");
        add("dragon_wall_head", EF + "dragon_head");
        // without these the place stays empty
        for (String own : new String[] { "barrel", "bell", "campfire", "candle", "decorated_pot", "lectern",
            "hanging_roots", "potent_sulfur", "sulfur_spike", "moss_carpet", "pointed_dripstone", "powder_snow",
            "sculk", "sculk_vein", "sculk_sensor", "sculk_catalyst", "sculk_shrieker", "trial_spawner", "vault",
            "heavy_core", "lodestone", "bush", "cactus_flower", "cartography_table", "closed_eyeblossom", "composter",
            "cornflower", "creaking_heart", "dried_ghast", "firefly_bush", "fletching_table", "grindstone",
            "leaf_litter", "lily_of_the_valley", "loom", "pale_hanging_moss", "pale_moss_carpet", "pink_petals",
            "resin_block", "sea_pickle", "seagrass", "short_dry_grass", "smithing_table", "stonecutter", "straw_bed",
            "sweet_berry_bush", "tall_dry_grass", "wildflowers", "bamboo", "bee_nest", "kelp", "red_shrub",
            "shelf_mushroom", "tall_seagrass" }) add(own, EF + own);
        add("kelp_plant", EF + "kelp");
        add("azalea", EF + "azalea");
        add("flowering_azalea", EF + "azalea@1");
        add("azalea_leaves", EF + "azalea_leaves", MC + "leaves");
        add("flowering_azalea_leaves", EF + "azalea_leaves@1", MC + "leaves");
        add("mangrove_propagule", EF + "sapling");
        for (int i = 0; i < CORALS.length; i++) {
            add(CORALS[i] + "_coral", EF + "coral@" + i);
            add(CORALS[i] + "_coral_block", EF + "coral_block@" + i);
            add(CORALS[i] + "_coral_fan", EF + CORALS[i] + "_coral_fan");
            add(CORALS[i] + "_coral_wall_fan", EF + CORALS[i] + "_coral_fan");
        }
        add("mycelium", MC + "mycelium");
        add("rooted_dirt", EF + "rooted_dirt", MC + "dirt");
        for (String stone : new String[] { "calcite", "cinnabar", "sulfur" }) add(stone, EF + stone, MC + "stone");
        add("copper_ore", EF + "copper_ore", MC + "stone");
        add("deepslate_diamond_ore", EF + "deepslate_diamond_ore", MC + "diamond_ore");
        add("deepslate_iron_ore", EF + "deepslate_iron_ore", MC + "iron_ore");
        add("raw_copper_block", EF + "raw_ore_block", MC + "stone");
        add("raw_iron_block", EF + "raw_ore_block@1", MC + "iron_ore");
    }

    private static void deepslate(String name, String full, String slab, String wall) {
        add(name.endsWith("deepslate") ? name : name + "s", full, MC + "stonebrick");
        add(name + "_stairs", EF + name + "_stairs", MC + "stone_brick_stairs");
        add(name + "_slab", EF + slab, MC + "stone_slab@5");
        add(name + "_wall", EF + wall, MC + "cobblestone_wall");
    }

    private static void add(String id, String... blocks) {
        BLOCKS.put(id, blocks);
    }

    private final Predicate<String> registered;

    /** @param registered tells whether a block of that registry name exists */
    public LegacyBlocks(Predicate<String> registered) {
        this.registered = registered;
    }

    /**
     * @param state such as {@code oak_log[axis=x]}
     * @return null if there is nothing like that block
     */
    public Legacy get(String state) {
        return this.get(ModernState.parse(state));
    }

    /** @return null if there is nothing like that block, or if it is a part of the structure file only */
    Legacy get(ModernState state) {
        if (state.air()) return new Legacy(MC + "air", 0);
        if (state.id.startsWith("potted_")) return new Legacy(MC + "flower_pot", 0);
        Legacy redstone = redstone(state);
        if (redstone != null) return redstone;
        // only walls have buttons in 1.7.10
        if (state.id.endsWith("_button") && !"wall".equals(state.get("face", "wall"))) return new Legacy(MC + "air", 0);
        if (state.is("mangrove_propagule") && state.on("hanging")) {
            String hanging = EF + "hanging_propagule";
            return this.registered.test(hanging) ? new Legacy(hanging, state.integer("age", 0)) : null;
        }
        // there is no water in blocks, and these are the floor of a pool
        if (state.is("sulfur_spike") && state.on("waterlogged")) return new Legacy(MC + "water", 0);
        String[] blocks = BLOCKS.get(state.id);
        if (blocks == null) return null;
        for (String block : blocks) {
            int at = block.indexOf('@');
            String name = at < 0 ? block : block.substring(0, at);
            if (this.registered.test(name))
                return shape(state, name, at < 0 ? 0 : Integer.parseInt(block.substring(at + 1)));
        }
        return null;
    }

    private static Legacy shape(ModernState s, String name, int meta) {
        String id = s.id;
        if (id.endsWith("_slab")) {
            if ("double".equals(s.get("type", "bottom"))) return new Legacy(
                name.substring(0, name.indexOf(':') + 1) + "double_" + name.substring(name.indexOf(':') + 1),
                meta);
            return new Legacy(name, "top".equals(s.get("type", "bottom")) ? meta + 8 : meta);
        }
        return new Legacy(name, meta(s, name, meta));
    }

    /** What is another block when it is on. */
    private static Legacy redstone(ModernState s) {
        boolean lit = "true".equals(s.get("lit", "true"));
        boolean powered = s.on("powered");
        switch (s.id) {
            case "redstone_torch":
                return new Legacy(MC + (lit ? "redstone_torch" : "unlit_redstone_torch"), 5);
            case "redstone_wall_torch":
                return new Legacy(MC + (lit ? "redstone_torch" : "unlit_redstone_torch"), torch(s.facing()));
            case "redstone_lamp":
                return new Legacy(MC + (s.on("lit") ? "lit_redstone_lamp" : "redstone_lamp"), 0);
            case "comparator":
                return new Legacy(
                    MC + (powered ? "powered_comparator" : "unpowered_comparator"),
                    horizontal(s.facing()) + ("subtract".equals(s.get("mode", "compare")) ? 4 : 0) + (powered ? 8 : 0));
            case "repeater":
                return new Legacy(
                    MC + (powered ? "powered_repeater" : "unpowered_repeater"),
                    horizontal(s.facing()) + 4 * (s.integer("delay", 1) - 1));
            default:
                return null;
        }
    }

    private static int meta(ModernState s, String name, int meta) {
        String id = s.id;
        if (id.endsWith("_stairs")) return stairs(s.facing()) + (top(s) ? 4 : 0);
        if (id.endsWith("_trapdoor")) return trapdoor(s.facing()) + (s.on("open") ? 4 : 0) + (top(s) ? 8 : 0);
        if (id.endsWith("_door")) {
            if ("upper".equals(s.get("half", "lower"))) return 8 + ("right".equals(s.get("hinge", "left")) ? 1 : 0);
            return door(s.facing()) + (s.on("open") ? 4 : 0);
        }
        if (id.endsWith("_bed")) return horizontal(s.facing()) + ("head".equals(s.get("part", "foot")) ? 8 : 0);
        if (id.endsWith("_fence_gate")) return horizontal(s.facing()) + (s.on("open") ? 4 : 0);
        if (id.endsWith("candle"))
            return name.startsWith(MC) ? meta : s.integer("candles", 1) - 1 + (s.on("lit") ? 4 : 0);
        if (id.endsWith("_leaves")) return meta + (s.on("persistent") ? 4 : 0);
        if (id.endsWith("_button")) return torch(s.facing());
        if (id.endsWith("_wall_banner")) return side(s.facing());
        if (id.endsWith("_coral_wall_fan")) return north(s.facing()) + 1;
        if (id.endsWith("_glazed_terracotta")) return name.startsWith(MC) ? meta : horizontal(s.facing());
        if (id.endsWith("_copper_bulb") || id.equals("copper_bulb")) return meta + (s.on("lit") ? 4 : 0);
        if (id.endsWith("chain")) return chain(s, name);
        if (id.endsWith("copper_lantern")) return s.on("hanging") ? 1 : 0;
        if (id.endsWith("copper_chest") || id.endsWith("_wall_sign")) return side(s.facing());
        if (id.endsWith("copper_golem_statue"))
            return north(s.facing()) + 4 * pose(s.get("copper_golem_pose", "standing"));
        switch (id) {
            case "wall_torch":
            case "soul_wall_torch":
                return torch(s.facing());
            case "torch":
            case "soul_torch":
                return 5;
            case "lantern":
            case "soul_lantern":
                return name.startsWith(MC) ? meta : s.on("hanging") ? 1 : 0;
            case "chest":
            case "trapped_chest":
            case "furnace":
            case "blast_furnace":
            case "smoker":
            case "ladder":
            case "ender_chest":
                return side(s.facing());
            case "dispenser":
            case "dropper":
            case "barrel":
                return side(s.facing());
            case "hopper":
                return side(s.facing(Dir.DOWN));
            case "sticky_piston":
            case "piston":
                return side(s.facing()) + (s.on("extended") ? 8 : 0);
            case "piston_head":
                return side(s.facing()) + ("sticky".equals(s.get("type", "normal")) ? 8 : 0);
            case "carved_pumpkin":
                return horizontal(s.facing());
            case "campfire":
                return north(s.facing()) + (s.on("lit") ? 4 : 0);
            case "lectern":
            case "dried_ghast":
                return north(s.facing());
            case "grindstone":
                return north(s.facing())
                    + ("wall".equals(s.get("face", "wall")) ? 4 : "ceiling".equals(s.get("face", "wall")) ? 8 : 0);
            case "loom":
            case "stonecutter":
                return side(s.facing()) - 2;
            case "bell":
                return north(s.facing()) + 4 * attachment(s.get("attachment", "floor"));
            case "sea_pickle":
                return s.integer("pickles", 1) - 1 + (s.on("waterlogged") ? 4 : 0);
            case "beetroots":
                return s.integer("age", 0) * 7 / 3;
            case "leaf_litter":
                return 4 * north(s.facing()) + s.integer("segment_amount", 1) - 1;
            case "pink_petals":
            case "wildflowers":
                return 4 * petals(s.facing()) + s.integer("flower_amount", 1) - 1;
            case "pale_hanging_moss":
                return s.on("tip") ? 0 : 1;
            case "creaking_heart":
                return creakingHeart(s.get("creaking_heart_state", "uprooted")) + axis(s, name);
            case "bamboo":
                return s.integer("age", 0) + 2 * bambooLeaves(s.get("leaves", "none")) + 8 * s.integer("stage", 0);
            case "bee_nest":
                return side(s.facing()) + (s.integer("honey_level", 0) == 5 ? 6 : 0);
            case "kelp":
                // the end of generated kelp has almost stopped growing
                return 8;
            case "pale_moss_carpet":
                return (s.get("north", "none")
                    .equals("none") ? 0 : 1)
                    + (s.get("east", "none")
                        .equals("none") ? 0 : 2)
                    + (s.get("south", "none")
                        .equals("none") ? 0 : 4)
                    + (s.get("west", "none")
                        .equals("none") ? 0 : 8);
            case "shelf_mushroom":
                return north(s.facing()) + 4 * s.integer("age", 0);
            case "composter":
                return s.integer("level", 0);
            case "cocoa":
                return horizontal(s.facing()) + 4 * s.integer("age", 0);
            case "brown_mushroom_block":
            case "red_mushroom_block":
                return mushroom(s);
            case "mushroom_stem":
                return s.on("up") ? 15 : 10;
            case "sunflower":
            case "lilac":
            case "tall_grass":
            case "large_fern":
            case "rose_bush":
            case "peony":
                return "upper".equals(s.get("half", "lower")) ? 8 : meta;
            case "end_rod":
                return name.startsWith(MC) ? torch(s.facing(Dir.UP)) : side(s.facing(Dir.UP));
            case "dragon_wall_head":
                return north(s.facing()) + 1;
            case "vault":
                return north(s.facing());
            case "decorated_pot":
                // the front looks where the pot faces, and the metadata is the back
                return north(
                    s.facing()
                        .opposite());
            case "trial_spawner":
                return s.on("ominous") ? 8 : 0;
            case "damaged_anvil":
                return meta + anvil(s.facing());
            case "melon_stem":
            case "pumpkin_stem":
            case "carrots":
            case "potatoes":
            case "sweet_berry_bush":
            case "cactus":
            case "wheat":
            case "nether_wart":
                return s.integer("age", 0);
            case "farmland":
                return s.integer("moisture", 0);
            case "snow":
                return s.integer("layers", 1) - 1;
            case "water":
            case "lava":
                return s.integer("level", 0);
            case "redstone_wire":
                return s.integer("power", 0);
            case "water_cauldron":
                return s.integer("level", 3);
            case "end_portal_frame":
                return horizontal(s.facing()) + (s.on("eye") ? 4 : 0);
            case "rail":
                return rail(s.get("shape", "north_south"));
            case "vine":
                return (s.on("south") ? 1 : 0) + (s.on("west") ? 2 : 0)
                    + (s.on("north") ? 4 : 0)
                    + (s.on("east") ? 8 : 0);
            case "lever":
                return lever(s);
            case "tripwire":
                return s.on("attached") ? 4 : 0;
            case "tripwire_hook":
                return horizontal(s.facing()) + (s.on("attached") ? 4 : 0);
            case "potent_sulfur":
                return Arrays.asList("dry", "wet", "dormant", "erupting")
                    .indexOf(s.get("potent_sulfur_state", "dry"));
            case "sulfur_spike":
            case "pointed_dripstone":
                return ("up".equals(s.get("vertical_direction", "up")) ? 5 : 0) + thickness(s.get("thickness", "tip"));
            case "sculk_shrieker":
                return s.on("can_summon") ? 2 : 0;
            default:
                return meta + axis(s, name);
        }
    }

    private static boolean top(ModernState s) {
        return "top".equals(s.get("half", "bottom"));
    }

    /** Pillars; blocks that replace them have no direction. */
    private static int axis(ModernState s, String name) {
        String axis = s.get("axis", "y");
        if (axis.equals("y") || name.equals(MC + "nether_brick")
            || name.equals(MC + "stone")
            || name.equals(MC + "dirt")
            || name.equals(MC + "quartz_block")) return 0;
        return axis.equals("x") ? 4 : 8;
    }

    private static int chain(ModernState s, String name) {
        String axis = s.get("axis", "y");
        return name.startsWith(MC) || axis.equals("y") ? 0 : axis.equals("x") ? 1 : 2;
    }

    /** Order of ForgeDirection. */
    private static int side(Dir d) {
        return d.ordinal();
    }

    static int horizontal(Dir d) {
        return d == Dir.SOUTH ? 0 : d == Dir.WEST ? 1 : d == Dir.NORTH ? 2 : 3;
    }

    /** Order of the newer blocks of Et Futurum. */
    private static int north(Dir d) {
        return d == Dir.NORTH ? 0 : d == Dir.EAST ? 1 : d == Dir.SOUTH ? 2 : 3;
    }

    private static int petals(Dir d) {
        return d == Dir.NORTH ? 0 : d == Dir.EAST ? 1 : d == Dir.WEST ? 2 : 3;
    }

    private static int attachment(String name) {
        return name.equals("ceiling") ? 1 : name.equals("single_wall") ? 2 : name.equals("double_wall") ? 3 : 0;
    }

    private static int pose(String name) {
        return name.equals("sitting") ? 1 : name.equals("running") ? 2 : name.equals("star") ? 3 : 0;
    }

    private static int bambooLeaves(String size) {
        return size.equals("large") ? 2 : size.equals("small") ? 1 : 0;
    }

    private static int creakingHeart(String state) {
        return state.equals("dormant") ? 1 : state.equals("awake") ? 2 : 0;
    }

    /** The sides with a cap; 1.7.10 has the combinations that a giant mushroom is made of. */
    private static int mushroom(ModernState s) {
        boolean north = s.on("north");
        boolean south = s.on("south");
        boolean west = s.on("west");
        boolean east = s.on("east");
        if (north && south && west && east) return 14;
        if (!s.on("up") && !north && !south && !west && !east) return 0;
        int column = west ? 0 : east ? 2 : 1;
        int row = north ? 0 : south ? 2 : 1;
        return 1 + column + 3 * row;
    }

    private static int stairs(Dir d) {
        return d == Dir.EAST ? 0 : d == Dir.WEST ? 1 : d == Dir.SOUTH ? 2 : 3;
    }

    private static int door(Dir d) {
        return d == Dir.EAST ? 0 : d == Dir.SOUTH ? 1 : d == Dir.WEST ? 2 : 3;
    }

    private static int trapdoor(Dir d) {
        return d == Dir.NORTH ? 0 : d == Dir.SOUTH ? 1 : d == Dir.WEST ? 2 : 3;
    }

    private static int torch(Dir d) {
        return d == Dir.EAST ? 1 : d == Dir.WEST ? 2 : d == Dir.SOUTH ? 3 : 4;
    }

    private static int anvil(Dir d) {
        return d == Dir.NORTH || d == Dir.SOUTH ? 0 : 1;
    }

    private static int lever(ModernState s) {
        int powered = s.on("powered") ? 8 : 0;
        boolean alongX = s.facing().dx != 0;
        switch (s.get("face", "wall")) {
            case "floor":
                return powered + (alongX ? 6 : 5);
            case "ceiling":
                return powered + (alongX ? 0 : 7);
            default:
                return powered + torch(s.facing());
        }
    }

    private static int rail(String shape) {
        switch (shape) {
            case "east_west":
                return 1;
            case "ascending_east":
                return 2;
            case "ascending_west":
                return 3;
            case "ascending_north":
                return 4;
            case "ascending_south":
                return 5;
            case "south_east":
                return 6;
            case "south_west":
                return 7;
            case "north_west":
                return 8;
            case "north_east":
                return 9;
            default:
                return 0;
        }
    }

    private static int thickness(String name) {
        switch (name) {
            case "frustum":
                return 1;
            case "middle":
                return 2;
            case "base":
                return 3;
            case "tip_merge":
                return 4;
            default:
                return 0;
        }
    }
}
