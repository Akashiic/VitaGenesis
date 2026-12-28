package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.structure.LegacyBlocks.Legacy;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Rolls the loot tables of the game. What 1.7.10 and Et Futurum do not have leaves its place empty. */
final class Loot {

    private static final int DRINKABLE = 1 << 13;
    private static final int SPLASH = 1 << 14;
    private static final int LONG = 64;
    private static final int STRONG = 32;
    /** The potions with a number instead of ingredients in Et Futurum ({@code ModernPotion}), by that number. */
    private static final String[] NUMBERED = { "", "wind_charged", "weaving", "oozing", "infested" };
    private static final int NUMBER_SHIFT = 7;

    private final GameData data;
    private final LegacyItems items;
    /** What 26.4 calls the biome the loot is in, or null. */
    private String biome;
    /** What was missing before: said once. */
    private final Set<String> missing = new HashSet<>();

    Loot(GameData data, LegacyItems items) {
        this.data = data;
        this.items = items;
    }

    /** @param biome what 26.4 calls the one that the next tables are rolled in, or null */
    void enter(String biome) {
        this.biome = biome;
    }

    /** The {@code Items} of a container that was filled as the game does it: spread over random slots. */
    NBTTagList fill(String table, int slots, Random random) {
        List<ItemStack> stacks = this.roll(table, random);
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < slots; i++) free.add(i);
        Collections.shuffle(free, random);
        List<ItemStack> large = new ArrayList<>();
        for (int i = stacks.size() - 1; i >= 0; i--) if (stacks.get(i).stackSize > 1) large.add(stacks.remove(i));
        while (slots - stacks.size() - large.size() > 0 && !large.isEmpty()) {
            ItemStack stack = large.remove(random.nextInt(large.size()));
            int half = 1 + random.nextInt(stack.stackSize / 2);
            ItemStack other = stack.splitStack(half);
            for (ItemStack part : new ItemStack[] { stack, other })
                (part.stackSize > 1 && random.nextBoolean() ? large : stacks).add(part);
        }
        stacks.addAll(large);
        Collections.shuffle(stacks, random);
        NBTTagList list = new NBTTagList();
        for (int i = 0; i < stacks.size() && i < slots; i++) list.appendTag(slot(stacks.get(i), free.get(i)));
        return list;
    }

    static NBTTagCompound slot(ItemStack stack, int slot) {
        NBTTagCompound tag = stack.writeToNBT(new NBTTagCompound());
        tag.setByte("Slot", (byte) slot);
        return tag;
    }

    List<ItemStack> roll(String table, Random random) {
        List<ItemStack> result = new ArrayList<>();
        this.table(this.data.object("loot_table/" + ModernState.plain(table)), random, result);
        return result;
    }

    /** The items of a table that neither 1.7.10 nor Et Futurum has. */
    Set<String> missing(String table) {
        Set<String> names = new TreeSet<>();
        this.names(this.data.object("loot_table/" + ModernState.plain(table)), names);
        names.removeIf(name -> this.items.get(name) != null);
        return names;
    }

    private void names(JsonObject table, Set<String> names) {
        if (table.has("pools"))
            for (JsonElement pool : table.getAsJsonArray("pools")) for (JsonElement e : pool.getAsJsonObject()
                .getAsJsonArray("entries")) {
                    JsonObject entry = e.getAsJsonObject();
                    if (type(entry).equals("item") && map(entry) == null) names.add(
                        entry.get("name")
                            .getAsString());
                }
    }

    private void table(JsonObject table, Random random, List<ItemStack> result) {
        if (!table.has("pools")) return;
        for (JsonElement e : table.getAsJsonArray("pools")) {
            JsonObject pool = e.getAsJsonObject();
            if (!this.conditions(pool, random)) continue;
            int rolls = integer(pool.get("rolls"), random);
            for (int i = 0; i < rolls; i++) this.entry(pool, random, result);
        }
    }

    private void entry(JsonObject pool, Random random, List<ItemStack> result) {
        List<JsonObject> possible = new ArrayList<>();
        int total = 0;
        for (JsonElement e : pool.getAsJsonArray("entries")) {
            JsonObject entry = e.getAsJsonObject();
            if (!this.conditions(entry, random)) continue;
            possible.add(entry);
            total += weight(entry);
        }
        if (total == 0) return;
        int at = random.nextInt(total);
        for (JsonObject entry : possible) {
            at -= weight(entry);
            if (at >= 0) continue;
            List<ItemStack> stacks = new ArrayList<>();
            switch (type(entry)) {
                case "item": {
                    String name = entry.get("name")
                        .getAsString();
                    JsonObject map = map(entry);
                    ItemStack stack = map == null ? this.stack(name)
                        : ExplorationMaps.item(ModernState.plain(name), map, name(entry));
                    if (stack != null) stacks.add(stack);
                    break;
                }
                case "loot_table": {
                    JsonElement table = entry.has("value") ? entry.get("value") : entry.get("name");
                    if (table.isJsonObject()) this.table(table.getAsJsonObject(), random, stacks);
                    else stacks.addAll(this.roll(table.getAsString(), random));
                    break;
                }
                default:
                    break;
            }
            for (ItemStack stack : stacks) {
                String item = type(entry).equals("item") ? ModernState.plain(
                    entry.get("name")
                        .getAsString())
                    : "";
                ItemStack changed = this.modify(this.modify(stack, item, entry, random), item, pool, random);
                // stacks that are too large are split
                while (changed.stackSize > changed.getMaxStackSize())
                    result.add(changed.splitStack(changed.getMaxStackSize()));
                if (changed.stackSize > 0) result.add(changed);
            }
            return;
        }
    }

    private static int weight(JsonObject entry) {
        return entry.has("weight") ? entry.get("weight")
            .getAsInt() : 1;
    }

    private static String type(JsonObject json) {
        return ModernState.plain(
            json.get("type")
                .getAsString());
    }

    private boolean conditions(JsonObject json, Random random) {
        for (JsonObject condition : objects(json.get("condition")))
            if (!this.condition(condition, random)) return false;
        return true;
    }

    private boolean condition(JsonObject condition, Random random) {
        switch (type(condition)) {
            case "random_chance":
                return random.nextFloat() < number(condition.get("chance"), random);
            case "inverted":
                return !this.condition(condition.getAsJsonObject("term"), random);
            case "location_check":
                JsonElement biomes = condition.getAsJsonObject("predicate")
                    .get("biomes");
                return biomes == null || this.data.members("worldgen/biome", biomes)
                    .contains(this.biome);
            default:
                return true;
        }
    }

    /** What makes an item a map to a structure, or null. */
    private static JsonObject map(JsonObject entry) {
        return modifier(entry, "exploration_map");
    }

    private static JsonObject modifier(JsonObject entry, String type) {
        for (JsonObject modifier : objects(entry.get("modifier"))) if (type(modifier).equals(type)) return modifier;
        return null;
    }

    /** The key of the name that an item gets, or null. */
    private static String name(JsonObject entry) {
        JsonObject modifier = modifier(entry, "set_name");
        return modifier == null ? null
            : modifier.getAsJsonObject("name")
                .get("translate")
                .getAsString();
    }

    /** One object or a list of them. */
    private static List<JsonObject> objects(JsonElement json) {
        List<JsonObject> list = new ArrayList<>();
        if (json == null) return list;
        if (json.isJsonArray()) for (JsonElement e : json.getAsJsonArray()) list.add(e.getAsJsonObject());
        else if (json.isJsonObject()) list.add(json.getAsJsonObject());
        return list;
    }

    private static float number(JsonElement json, Random random) {
        if (json == null) return 1.0F;
        if (json.isJsonPrimitive()) return json.getAsFloat();
        JsonObject object = json.getAsJsonObject();
        if (!object.has("min")) return number(object.get("value"), random);
        float min = number(object.get("min"), random);
        float max = number(object.get("max"), random);
        return min + random.nextFloat() * (max - min);
    }

    /** A whole number of a range, both ends included. */
    private static int integer(JsonElement json, Random random) {
        if (json == null) return 1;
        if (json.isJsonPrimitive()) return json.getAsInt();
        JsonObject object = json.getAsJsonObject();
        if (!object.has("min")) return Math.round(number(json, random));
        int min = Math.round(number(object.get("min"), random));
        int max = Math.round(number(object.get("max"), random));
        return min + random.nextInt(Math.max(max - min, 0) + 1);
    }

    /** One item, or null if there is none like it. */
    ItemStack stack(String id) {
        Legacy item = this.items.get(id);
        if (item == null) {
            if (this.missing.add(id)) VitaGenesis.LOG.info("Loot of structures without {}: no such item", id);
            return null;
        }
        ItemStack stack = new ItemStack((Item) Item.itemRegistry.getObject(item.name), 1, item.meta);
        if (ModernState.plain(id)
            .equals("splash_potion")) stack.setItemDamage(SPLASH);
        return stack;
    }

    /** @param item what 26.4 calls it */
    private ItemStack modify(ItemStack stack, String item, JsonObject entry, Random random) {
        for (JsonObject modifier : objects(entry.get("modifier"))) {
            if (!this.conditions(modifier, random)) continue;
            switch (type(modifier)) {
                case "set_count":
                    stack.stackSize = integer(modifier.get("count"), random);
                    break;
                case "set_damage":
                    if (stack.isItemStackDamageable()) stack.setItemDamage(
                        (int) ((1.0F - Math.min(number(modifier.get("damage"), random), 1.0F)) * stack.getMaxDamage()));
                    break;
                case "set_ominous_bottle_amplifier":
                    stack.setItemDamage(integer(modifier.get("amplifier"), random));
                    break;
                case "set_instrument":
                    stack.setItemDamage(random.nextInt(4)); // those of goats that do not scream
                    break;
                case "set_potion":
                    potion(
                        stack,
                        ModernState.plain(
                            modifier.get("id")
                                .getAsString()));
                    break;
                case "set_stew_effect":
                    stew(stack, modifier.getAsJsonArray("effects"), random);
                    break;
                case "enchant_with_levels":
                    for (Enchanting.Pick pick : Enchanting.withLevels(
                        this.data,
                        item,
                        integer(modifier.get("levels"), random),
                        modifier.get("options"),
                        name -> enchantment(name) != null,
                        random)) stack = add(stack, enchantment(pick.name), pick.level);
                    break;
                case "enchant_randomly": {
                    Enchanting.Pick pick = Enchanting
                        .randomly(this.data, item, modifier.get("options"), name -> enchantment(name) != null, random);
                    if (pick != null) stack = add(stack, enchantment(pick.name), pick.level);
                    break;
                }
                case "set_enchantments":
                    for (Map.Entry<String, JsonElement> e : modifier.getAsJsonObject("enchantments")
                        .entrySet())
                        stack = add(
                            stack,
                            enchantment(ModernState.plain(e.getKey())),
                            e.getValue()
                                .getAsInt());
                    break;
                default:
                    break;
            }
        }
        return stack;
    }

    private static ItemStack add(ItemStack stack, Enchantment enchantment, int level) {
        if (enchantment == null) return stack;
        EnchantmentData data = new EnchantmentData(enchantment, level);
        if (stack.getItem() == Items.book) return Items.enchanted_book.getEnchantedItemStack(data);
        if (stack.getItem() == Items.enchanted_book) {
            Items.enchanted_book.addEnchantment(stack, data);
            return stack;
        }
        stack.addEnchantment(enchantment, level);
        return stack;
    }

    private static Enchantment enchantment(String name) {
        switch (name) {
            case "protection":
                return Enchantment.protection;
            case "fire_protection":
                return Enchantment.fireProtection;
            case "feather_falling":
                return Enchantment.featherFalling;
            case "blast_protection":
                return Enchantment.blastProtection;
            case "projectile_protection":
                return Enchantment.projectileProtection;
            case "respiration":
                return Enchantment.respiration;
            case "aqua_affinity":
                return Enchantment.aquaAffinity;
            case "thorns":
                return Enchantment.thorns;
            case "sharpness":
                return Enchantment.sharpness;
            case "smite":
                return Enchantment.smite;
            case "bane_of_arthropods":
                return Enchantment.baneOfArthropods;
            case "knockback":
                return Enchantment.knockback;
            case "fire_aspect":
                return Enchantment.fireAspect;
            case "looting":
                return Enchantment.looting;
            case "efficiency":
                return Enchantment.efficiency;
            case "silk_touch":
                return Enchantment.silkTouch;
            case "unbreaking":
                return Enchantment.unbreaking;
            case "fortune":
                return Enchantment.fortune;
            case "power":
                return Enchantment.power;
            case "punch":
                return Enchantment.punch;
            case "flame":
                return Enchantment.flame;
            case "infinity":
                return Enchantment.infinity;
            case "luck_of_the_sea":
                return Enchantment.field_151370_z;
            case "lure":
                return Enchantment.field_151369_A;
            default:
                break;
        }
        // those of Et Futurum have the names of the game, but for depth strider
        String key = "enchantment." + (name.equals("depth_strider") ? "waterWalker" : name);
        for (Enchantment e : Enchantment.enchantmentsList) if (e != null && key.equals(e.getName())) return e;
        return null;
    }

    /** Potions, splash and lingering ones and tipped arrows have the same metadata. */
    static void potion(ItemStack stack, String name) {
        int splash = stack.getItem() == Items.potionitem && (stack.getItemDamage() & SPLASH) != 0 ? SPLASH : DRINKABLE;
        for (int i = 1; i < NUMBERED.length; i++) if (NUMBERED[i].equals(name)) {
            stack.setItemDamage(splash | i << NUMBER_SHIFT);
            return;
        }
        String kind = name.startsWith("strong_") || name.startsWith("long_") ? name.substring(name.indexOf('_') + 1)
            : name;
        int effect = effect(kind);
        if (effect > 0) {
            int modifier = name.startsWith("strong_") ? STRONG : name.startsWith("long_") ? LONG : 0;
            stack.setItemDamage(splash | effect | modifier);
        }
        if (name.equals("strong_slowness")) {
            // 1.7.10 has no potion of that strength, and an arrow has an eighth of the time
            int time = stack.getItem() == Items.potionitem ? 400 : 50;
            NBTTagList effects = new NBTTagList();
            effects.appendTag(
                new PotionEffect(Potion.moveSlowdown.id, time, 3).writeCustomPotionEffectToNBT(new NBTTagCompound()));
            stack.setTagInfo("CustomPotionEffects", effects);
        }
    }

    /** The lowest bits of the metadata of a potion. */
    private static int effect(String potion) {
        switch (potion) {
            case "regeneration":
                return 1;
            case "swiftness":
                return 2;
            case "fire_resistance":
                return 3;
            case "poison":
                return 4;
            case "healing":
                return 5;
            case "night_vision":
                return 6;
            case "slow_falling":
                return 7;
            case "weakness":
                return 8;
            case "strength":
                return 9;
            case "slowness":
                return 10;
            case "leaping":
                return 11;
            case "harming":
                return 12;
            case "water_breathing":
                return 13;
            case "invisibility":
                return 14;
            default:
                return 0;
        }
    }

    private static void stew(ItemStack stack, JsonArray effects, Random random) {
        JsonObject effect = effects.get(random.nextInt(effects.size()))
            .getAsJsonObject();
        Potion potion = potion(type(effect));
        NBTTagCompound tag = new NBTTagCompound();
        tag.setByte("EffectId", (byte) potion.id);
        tag.setInteger("EffectDuration", 20 * integer(effect.get("duration"), random));
        NBTTagList list = new NBTTagList();
        list.appendTag(tag);
        stack.setTagInfo("Effects", list);
    }

    /** One of those that the stews of the loot have. */
    private static Potion potion(String name) {
        switch (name) {
            case "night_vision":
                return Potion.nightVision;
            case "jump_boost":
                return Potion.jump;
            case "weakness":
                return Potion.weakness;
            case "blindness":
                return Potion.blindness;
            case "poison":
                return Potion.poison;
            default:
                return Potion.field_76443_y; // saturation
        }
    }
}
