package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/**
 * Which enchantments 26.4 gives to what is in its loot. 1.7.10 has other costs for some of them, does not enchant hoes,
 * and knows no enchantments that are only found.
 */
final class Enchanting {

    /**
     * The name of each, its weight, highest level, least cost at level 1 and more for each level, highest cost and more
     * for each level, the items it fits, those that get it by levels, and those it excludes.
     */
    private static final String[] ALL = { "aqua_affinity 2 1 1 0 41 0 head_armor head_armor -",
        "bane_of_arthropods 5 5 5 8 25 8 weapon melee_weapon damage",
        "binding_curse 1 1 25 0 50 0 equippable equippable -", "blast_protection 2 4 5 8 13 8 armor armor armor",
        "breach 2 4 15 9 65 9 mace mace damage", "channeling 1 1 25 0 50 0 trident trident -",
        "density 5 5 5 8 25 8 mace mace damage", "depth_strider 2 3 10 10 25 10 foot_armor foot_armor boots",
        "efficiency 10 5 1 10 51 10 mining mining -", "feather_falling 5 4 5 6 11 6 foot_armor foot_armor -",
        "fire_aspect 2 2 10 20 60 20 fire_aspect melee_weapon -", "fire_protection 5 4 10 8 18 8 armor armor armor",
        "flame 2 1 20 0 50 0 bow bow -", "fortune 2 3 15 9 65 9 mining_loot mining_loot mining",
        "frost_walker 2 2 10 10 25 10 foot_armor foot_armor boots", "impaling 2 5 1 8 21 8 trident trident damage",
        "infinity 1 1 20 0 50 0 bow bow bow", "knockback 5 2 5 20 55 20 melee_weapon melee_weapon -",
        "looting 2 3 15 9 65 9 melee_weapon melee_weapon -", "loyalty 5 3 12 7 50 0 trident trident -",
        "luck_of_the_sea 2 3 15 9 65 9 fishing fishing -", "lunge 5 3 5 8 25 8 lunge lunge -",
        "lure 2 3 15 9 65 9 fishing fishing -", "mending 2 1 25 25 75 25 durability durability -",
        "multishot 2 1 20 0 50 0 crossbow crossbow crossbow", "piercing 10 4 1 10 50 0 crossbow crossbow crossbow",
        "power 10 5 1 10 16 10 bow bow -", "projectile_protection 5 4 3 6 9 6 armor armor armor",
        "protection 10 4 1 11 12 11 armor armor armor", "punch 2 2 12 20 37 20 bow bow -",
        "quick_charge 5 3 12 20 50 0 crossbow crossbow -", "respiration 2 3 10 10 40 10 head_armor head_armor -",
        "riptide 2 3 17 7 50 0 trident trident riptide", "sharpness 10 5 1 11 21 11 sharp_weapon melee_weapon damage",
        "silk_touch 1 1 15 0 65 0 mining_loot mining_loot mining", "smite 5 5 5 8 25 8 weapon melee_weapon damage",
        "soul_speed 1 3 10 10 25 10 foot_armor foot_armor -", "sweeping_edge 2 3 5 9 20 9 sweeping sweeping -",
        "swift_sneak 1 3 25 25 75 25 leg_armor leg_armor -", "thorns 1 3 10 20 60 20 armor chest_armor -",
        "unbreaking 5 3 5 8 55 8 durability durability -", "vanishing_curse 1 1 25 0 50 0 vanishing vanishing -",
        "wind_burst 2 3 15 9 65 9 mace mace -" };
    /** Materials with how easily tools and armor of them are enchanted. */
    private static final String[] MATERIALS = { "wooden 15 0", "stone 5 0", "copper 13 8", "iron 14 9", "golden 22 25",
        "diamond 10 10", "netherite 15 15", "leather 0 15", "chainmail 0 12", "turtle 0 9" };

    private static final Map<String, Enchanting> BY_NAME = new HashMap<>();

    static {
        for (String line : ALL) {
            Enchanting e = new Enchanting(line.split(" "));
            BY_NAME.put(e.name, e);
        }
    }

    final String name;
    private final int weight;
    private final int levels;
    private final int[] costs = new int[4];
    private final String fits;
    private final String primary;
    private final String excludes;

    private Enchanting(String[] line) {
        this.name = line[0];
        this.weight = Integer.parseInt(line[1]);
        this.levels = Integer.parseInt(line[2]);
        for (int i = 0; i < this.costs.length; i++) this.costs[i] = Integer.parseInt(line[3 + i]);
        this.fits = line[7];
        this.primary = line[8];
        this.excludes = line[9];
    }

    /** An enchantment with its level. */
    static final class Pick {

        final String name;
        final int level;

        Pick(String name, int level) {
            this.name = name;
            this.level = level;
        }
    }

    /**
     * One of some enchantments that fits an item, at any level.
     *
     * @param item   what 26.4 calls it
     * @param exists tells whether the game has an enchantment
     * @return null if none fits
     */
    static Pick randomly(GameData data, String item, JsonElement options, Predicate<String> exists, Random random) {
        List<Enchanting> possible = new ArrayList<>();
        for (String name : data.members("enchantment", options)) {
            Enchanting e = BY_NAME.get(name);
            if (e != null && exists.test(name) && (isBook(item) || in(data, "item", "enchantable/" + e.fits, item)))
                possible.add(e);
        }
        if (possible.isEmpty()) return null;
        Enchanting e = possible.get(random.nextInt(possible.size()));
        return new Pick(e.name, 1 + random.nextInt(e.levels));
    }

    /** As {@code EnchantmentHelper.selectEnchantment}: what an enchanting table would give for some levels. */
    static List<Pick> withLevels(GameData data, String item, int levels, JsonElement options, Predicate<String> exists,
        Random random) {
        int bonus = enchantability(item) / 4 + 1;
        int cost = levels + 1 + random.nextInt(bonus) + random.nextInt(bonus);
        float span = (random.nextFloat() + random.nextFloat() - 1.0F) * 0.15F;
        cost = Math.max(Math.round(cost + cost * span), 1);
        List<Pick> possible = new ArrayList<>();
        for (String name : data.members("enchantment", options)) {
            Enchanting e = BY_NAME.get(name);
            if (e == null || !exists.test(name) || !isBook(item) && !in(data, "item", "enchantable/" + e.primary, item))
                continue;
            for (int level = e.levels; level > 0; level--) {
                if (cost < e.costs[0] + e.costs[1] * (level - 1) || cost > e.costs[2] + e.costs[3] * (level - 1))
                    continue;
                possible.add(new Pick(name, level));
                break;
            }
        }
        List<Pick> result = new ArrayList<>();
        if (possible.isEmpty()) return result;
        Pick last = weighted(possible, random);
        result.add(last);
        while (random.nextInt(50) <= cost) {
            String name = last.name;
            possible.removeIf(other -> !together(data, name, other.name));
            if (possible.isEmpty()) break;
            last = weighted(possible, random);
            result.add(last);
            cost /= 2;
        }
        return result;
    }

    private static Pick weighted(List<Pick> picks, Random random) {
        int total = 0;
        for (Pick pick : picks) total += BY_NAME.get(pick.name).weight;
        int at = random.nextInt(total);
        for (Pick pick : picks) {
            at -= BY_NAME.get(pick.name).weight;
            if (at < 0) return pick;
        }
        throw new AssertionError();
    }

    private static boolean together(GameData data, String a, String b) {
        return !a.equals(b) && !excludes(data, a, b) && !excludes(data, b, a);
    }

    private static boolean excludes(GameData data, String a, String b) {
        String set = BY_NAME.get(a).excludes;
        return !set.equals("-") && in(data, "enchantment", "exclusive_set/" + set, b);
    }

    private static boolean in(GameData data, String kind, String tag, String name) {
        return data.members(kind, new JsonPrimitive("#" + tag))
            .contains(name);
    }

    private static boolean isBook(String item) {
        return item.equals("book");
    }

    private static int enchantability(String item) {
        boolean armor = item.endsWith("_helmet") || item.endsWith("_chestplate")
            || item.endsWith("_leggings")
            || item.endsWith("_boots");
        for (String line : MATERIALS) {
            String[] material = line.split(" ");
            if (item.startsWith(material[0] + "_")) return Integer.parseInt(material[armor ? 2 : 1]);
        }
        return item.equals("mace") ? 15 : 1;
    }
}
