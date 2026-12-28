package com.akashiic.vitagenesis.structure;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

import com.akashiic.vitagenesis.structure.LegacyBlocks.Legacy;

/** The items of 1.7.10 and Et Futurum for those of the current version of the game, as {@link LegacyBlocks}. */
final class LegacyItems {

    private static final String MC = "minecraft:";
    private static final String EF = "etfuturum:";
    /** In the order of the metadata of Et Futurum's smithing templates, after the netherite upgrade. */
    private static final String[] TRIMS = { "sentry", "dune", "coast", "wild", "ward", "eye", "vex", "tide", "snout",
        "rib", "spire", "wayfinder", "shaper", "silence", "raiser", "host", "flow", "bolt" };
    private static final String[] BANNER_PATTERNS = { "flower", "creeper", "skull", "mojang", "globe", "piglin", "flow",
        "guster" };
    /** In the order of the metadata of Et Futurum's pottery sherds. */
    private static final String[] SHERDS = { "angler", "archer", "arms_up", "blade", "brewer", "burn", "danger",
        "explorer", "flow", "friend", "guster", "heart", "heartbreak", "howl", "miner", "mourner", "plenty", "prize",
        "scrape", "sheaf", "shelter", "skull", "snort" };
    private static final String[] ARMORS = { "copper", "iron", "golden", "diamond", "netherite" };
    private static final String[] DYES = { "black", "red", "green", "brown", "blue", "purple", "cyan", "light_gray",
        "gray", "pink", "lime", "yellow", "light_blue", "magenta", "orange", "white" };

    /** In the order of the metadata of the dyes of Et Futurum, which took the place of other items. */
    private static final String[] NEW_DYES = { "white", "blue", "brown", "black" };

    /** What to take before the items of 1.7.10, if it is there. */
    private static final Map<String, Legacy> NEWER = new HashMap<>();
    /** Only the ones whose names are others now. */
    private static final Map<String, String> ITEMS = new HashMap<>();

    static {
        ITEMS.put("enchanted_golden_apple", MC + "golden_apple@1");
        ITEMS.put("charcoal", MC + "coal@1");
        ITEMS.put("bone_meal", MC + "dye@15");
        ITEMS.put("cocoa_beans", MC + "dye@3");
        ITEMS.put("lapis_lazuli", MC + "dye@4");
        ITEMS.put("ink_sac", MC + "dye@0");
        ITEMS.put("powered_rail", MC + "golden_rail");
        ITEMS.put("melon_slice", MC + "melon");
        ITEMS.put("glistering_melon_slice", MC + "speckled_melon");
        ITEMS.put("cod", MC + "fish");
        ITEMS.put("salmon", MC + "fish@1");
        ITEMS.put("cooked_cod", MC + "cooked_fished");
        ITEMS.put("cooked_salmon", MC + "cooked_fished@1");
        ITEMS.put("splash_potion", MC + "potion");
        ITEMS.put("oak_door", MC + "wooden_door");
        ITEMS.put("oak_boat", MC + "boat");
        ITEMS.put("oak_sign", MC + "sign");
        ITEMS.put("spruce_sign", EF + "item_sign_spruce");
        ITEMS.put("mutton", EF + "mutton_raw");
        ITEMS.put("soul_torch", EF + "soul_torch");
        ITEMS.put("mangrove_planks", EF + "wood_planks@2");
        ITEMS.put("bamboo_planks", EF + "wood_planks@4");
        ITEMS.put("crimson_fungus", EF + "nether_fungus@0");
        ITEMS.put("crimson_nylium", EF + "nylium@0");
        ITEMS.put("crimson_roots", EF + "nether_roots@0");
        ITEMS.put("straw_bed", EF + "straw_bed");
        for (int i = 0; i < ARMORS.length; i++) ITEMS.put(ARMORS[i] + "_nautilus_armor", EF + "nautilus_armor@" + i);
        ITEMS.put("iron_nugget", EF + "nugget_iron");
        ITEMS.put("glow_berries", EF + "glow_berries_item");
        ITEMS.put("music_disc_5", EF + "five_record");
        ITEMS.put("netherite_upgrade_smithing_template", EF + "smithing_template@0");
        for (int i = 0; i < TRIMS.length; i++)
            ITEMS.put(TRIMS[i] + "_armor_trim_smithing_template", EF + "smithing_template@" + (i + 1));
        for (int i = 0; i < BANNER_PATTERNS.length; i++)
            ITEMS.put(BANNER_PATTERNS[i] + "_banner_pattern", EF + "banner_pattern@" + i);
        for (int i = 0; i < SHERDS.length; i++) ITEMS.put(SHERDS[i] + "_pottery_sherd", EF + "pottery_sherd@" + i);
        for (int i = 0; i < LegacyBlocks.COLORS.length; i++)
            ITEMS.put(LegacyBlocks.COLORS[i] + "_cushion", EF + "cushion@" + i);
        for (int i = 0; i < DYES.length; i++) ITEMS.put(DYES[i] + "_dye", MC + "dye@" + i);
        for (int i = 0; i < NEW_DYES.length; i++) NEWER.put(NEW_DYES[i] + "_dye", new Legacy(EF + "dye", i));
        for (String disc : new String[] { "13", "cat", "blocks", "chirp", "far", "mall", "mellohi", "stal", "strad",
            "ward", "11", "wait" }) ITEMS.put("music_disc_" + disc, MC + "record_" + disc);
    }

    private final Predicate<String> registered;
    private final LegacyBlocks blocks;

    /** @param registered tells whether an item of that registry name exists */
    LegacyItems(Predicate<String> registered, LegacyBlocks blocks) {
        this.registered = registered;
        this.blocks = blocks;
    }

    /** @return the item with its damage, or null if there is none */
    Legacy get(String id) {
        String item = ModernState.plain(id);
        Legacy newer = NEWER.get(item);
        if (newer != null && this.registered.test(newer.name)) return newer;
        String other = ITEMS.get(item);
        if (other != null) {
            int at = other.indexOf('@');
            String name = at < 0 ? other : other.substring(0, at);
            return this.registered.test(name) ? new Legacy(name, at < 0 ? 0 : Integer.parseInt(other.substring(at + 1)))
                : null;
        }
        // the blocks know their metadata; what is an item of its own with the name of a block is not
        Legacy block = this.blocks.get(new ModernState(item, java.util.Collections.emptyMap()));
        if (block != null && !block.name.equals(MC + "air")
            && this.registered.test(block.name)
            && !this.registered.test(MC + item)) return new Legacy(block.name, block.meta);
        String record = item.startsWith("music_disc_") ? item.substring("music_disc_".length()) + "_record" : item;
        for (String name : new String[] { MC + item, EF + record })
            if (this.registered.test(name)) return new Legacy(name, 0);
        return null;
    }
}
