package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagDouble;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.world.World;

import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.structure.LegacyBlocks.Legacy;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Turns the blocks, block entities and entities of the structure files into those of the installed mods. */
final class BlockWriter {

    static final class Placed {

        final Block block;
        final int meta;

        Placed(Block block, int meta) {
            this.block = block;
            this.meta = meta;
        }
    }

    private static final String[] PATTERNS = { "square_bottom_left", "bl", "square_bottom_right", "br",
        "square_top_left", "tl", "square_top_right", "tr", "stripe_bottom", "bs", "stripe_top", "ts", "stripe_left",
        "ls", "stripe_right", "rs", "stripe_center", "cs", "stripe_middle", "ms", "stripe_downright", "drs",
        "stripe_downleft", "dls", "small_stripes", "ss", "cross", "cr", "straight_cross", "sc", "triangle_bottom", "bt",
        "triangle_top", "tt", "triangles_bottom", "bts", "triangles_top", "tts", "diagonal_left", "ld",
        "diagonal_up_right", "rd", "diagonal_up_left", "lud", "diagonal_right", "rud", "circle", "mc", "rhombus", "mr",
        "half_vertical", "vh", "half_horizontal", "hh", "half_vertical_right", "vhr", "half_horizontal_bottom", "hhb",
        "border", "bo", "curly_border", "cbo", "creeper", "cre", "gradient", "gra", "gradient_up", "gru", "bricks",
        "bri", "skull", "sku", "flower", "flo", "mojang", "moj", "globe", "glb", "piglin", "pig", "flow", "flw",
        "guster", "gus" };
    /** Order of the sherds in Et Futurum. */
    private static final String[] POT_SIDES = { "back", "left", "right", "front" };
    /** Data of the entities in the files that means the same in 1.7.10 and Et Futurum. */
    private static final String[] ENTITY_DATA = { "CannotHunt", "CannotBeHunted", "PlayerCreated" };
    /** Profession of the villagers of 1.7.10 that clerics were. */
    private static final int PRIEST = 2;
    private static final int CHEST_SLOTS = 27;
    private static final int DISPENSER_SLOTS = 9;
    private static final int HOPPER_SLOTS = 5;

    private final GameData data;
    private final LegacyBlocks blocks = new LegacyBlocks(name -> Block.blockRegistry.containsKey(name));
    private final LegacyItems items = new LegacyItems(name -> Item.itemRegistry.containsKey(name), this.blocks);
    final Loot loot;
    private final Map<ModernState, Placed> resolved = new HashMap<>();
    private final Set<String> missing = new HashSet<>();

    BlockWriter(GameData data) {
        this.data = data;
        this.loot = new Loot(data, this.items);
    }

    /** @return null if nothing is to be placed */
    Placed resolve(ModernState state) {
        if (this.resolved.containsKey(state)) return this.resolved.get(state);
        Legacy legacy = this.blocks.get(state);
        Placed placed = null;
        if (legacy != null) placed = new Placed((Block) Block.blockRegistry.getObject(legacy.name), legacy.meta);
        else if (this.missing.add(state.id)) VitaGenesis.LOG.warn("Structures without {}: no such block", state.id);
        this.resolved.put(state, placed);
        return placed;
    }

    /** What the tile entity of a placed block gets; empty for most. */
    NBTTagCompound tile(ModernState state, Map<String, Object> nbt, Random random) {
        NBTTagCompound tag = new NBTTagCompound();
        String id = state.id;
        if (id.equals("sculk_vein") || id.equals("glow_lichen")) {
            int faces = 0;
            for (Dir d : Dir.values()) if (state.on(d.id)) faces |= 1 << d.ordinal();
            tag.setInteger("State", faces);
        } else if (id.equals("sculk_shrieker")) {
            tag.setBoolean("can_summon", state.on("can_summon"));
        } else if (id.startsWith("potted_")) {
            this.flowerPot(id.substring("potted_".length()), tag);
        } else if (id.endsWith("_banner")) {
            this.banner(state, nbt, tag);
        } else if (id.endsWith("_skull") || id.endsWith("_head")) {
            tag.setByte("SkullType", (byte) skull(id));
            tag.setByte("Rot", (byte) state.integer("rotation", 0));
        } else if (id.equals("vault")) {
            tag.setBoolean("ominous", state.on("ominous"));
        }
        if (nbt == null) return tag;
        if (id.endsWith("copper_chest")) this.items(nbt, CHEST_SLOTS, random, tag);
        switch (id) {
            case "chest":
            case "trapped_chest":
            case "barrel":
                this.items(nbt, CHEST_SLOTS, random, tag);
                break;
            case "dispenser":
            case "dropper":
                this.items(nbt, DISPENSER_SLOTS, random, tag);
                break;
            case "hopper":
                this.items(nbt, HOPPER_SLOTS, random, tag);
                break;
            case "furnace":
            case "blast_furnace":
            case "smoker":
                this.items(nbt, 3, random, tag);
                break;
            case "brewing_stand":
                this.items(nbt, 4, random, tag);
                break;
            case "suspicious_sand":
            case "suspicious_gravel":
                this.buried(nbt, random, tag);
                break;
            case "oak_wall_sign":
            case "spruce_wall_sign":
                sign(nbt, tag);
                break;
            case "decorated_pot":
                this.pot(nbt, random, tag);
                break;
            case "spawner":
                spawner(nbt, tag);
                break;
            case "trial_spawner":
                this.trialSpawner(nbt, tag);
                break;
            default:
                break;
        }
        return tag;
    }

    private void items(Map<String, Object> nbt, int slots, Random random, NBTTagCompound tag) {
        String table = Nbt.string(nbt, "LootTable", "");
        if (!table.isEmpty()) {
            tag.setTag("Items", this.loot.fill(table, slots, random));
            return;
        }
        NBTTagList list = new NBTTagList();
        for (Object o : Nbt.list(nbt, "Items")) {
            Map<String, Object> item = map(o);
            ItemStack stack = this.stack(item);
            if (stack != null) list.appendTag(Loot.slot(stack, Nbt.integer(item, "Slot", 0)));
        }
        tag.setTag("Items", list);
    }

    private ItemStack stack(Map<String, Object> item) {
        ItemStack stack = this.loot.stack(Nbt.string(item, "id", "air"));
        if (stack == null) return null;
        stack.stackSize = Nbt.integer(item, "count", 1);
        Map<String, Object> components = Nbt.map(item, "components");
        Map<String, Object> potion = components == null ? null : Nbt.map(components, "minecraft:potion_contents");
        if (potion != null) Loot.potion(stack, ModernState.plain(Nbt.string(potion, "potion", "water")));
        return stack;
    }

    /** What comes out of a suspicious block. */
    private void buried(Map<String, Object> nbt, Random random, NBTTagCompound tag) {
        String table = Nbt.string(nbt, "LootTable", "");
        List<ItemStack> rolled = table.isEmpty() ? new ArrayList<>() : this.loot.roll(table, random);
        if (!rolled.isEmpty()) tag.setTag(
            "item",
            rolled.get(0)
                .writeToNBT(new NBTTagCompound()));
    }

    private static void sign(Map<String, Object> nbt, NBTTagCompound tag) {
        Map<String, Object> front = Nbt.map(nbt, "front_text");
        if (front == null) return;
        List<Object> lines = Nbt.list(front, "messages");
        for (int i = 0; i < lines.size(); i++) {
            Object line = lines.get(i);
            tag.setString("Text" + (i + 1), line instanceof Map ? Nbt.string(map(line), "text", "") : line.toString());
        }
    }

    private void pot(Map<String, Object> nbt, Random random, NBTTagCompound tag) {
        Map<String, Object> sherds = Nbt.map(nbt, "sherds");
        if (sherds != null) {
            NBTTagList list = new NBTTagList();
            for (String side : POT_SIDES) {
                Map<String, Object> sherd = Nbt.map(sherds, side);
                String name = sherd == null ? "brick" : ModernState.plain(Nbt.string(sherd, "id", "brick"));
                list.appendTag(new NBTTagString(name.replace("_pottery_sherd", "")));
            }
            tag.setTag("sherds", list);
        }
        ItemStack stack = null;
        String table = Nbt.string(nbt, "LootTable", "");
        if (!table.isEmpty()) {
            List<ItemStack> rolled = this.loot.roll(table, random);
            if (!rolled.isEmpty()) stack = rolled.get(0);
        } else if (Nbt.map(nbt, "item") != null) {
            stack = this.stack(Nbt.map(nbt, "item"));
        }
        if (stack == null) return;
        NBTTagList list = new NBTTagList();
        list.appendTag(Loot.slot(stack, 0));
        tag.setTag("Items", list);
    }

    private void flowerPot(String plant, NBTTagCompound tag) {
        Placed placed = this.resolve(ModernState.parse(plant));
        Item item = placed == null ? null : Item.getItemFromBlock(placed.block);
        if (item == null) return;
        tag.setInteger("Item", Item.getIdFromItem(item));
        tag.setInteger("Data", placed.meta);
    }

    private void banner(ModernState state, Map<String, Object> nbt, NBTTagCompound tag) {
        boolean wall = state.id.endsWith("_wall_banner");
        String color = state.id.substring(0, state.id.length() - (wall ? "_wall_banner" : "_banner").length());
        tag.setInteger("Base", wool(color));
        tag.setBoolean("IsStanding", !wall);
        NBTTagList patterns = new NBTTagList();
        if (nbt != null) for (Object o : Nbt.list(nbt, "patterns")) {
            Map<String, Object> written = map(o);
            String code = pattern(ModernState.plain(Nbt.string(written, "pattern", "")));
            if (code == null) continue;
            NBTTagCompound pattern = new NBTTagCompound();
            pattern.setString("Pattern", code);
            pattern.setInteger("Color", wool(Nbt.string(written, "color", "white")));
            patterns.appendTag(pattern);
        }
        tag.setTag("Patterns", patterns);
    }

    /** Banners count the colors like wool too, not like dyes. */
    private static int wool(String color) {
        return Math.max(
            Arrays.asList(LegacyBlocks.COLORS)
                .indexOf(color),
            0);
    }

    static String pattern(String name) {
        for (int i = 0; i < PATTERNS.length; i += 2) if (PATTERNS[i].equals(name)) return PATTERNS[i + 1];
        return null;
    }

    private static int skull(String id) {
        return id.startsWith("wither_skeleton") ? 1
            : id.startsWith("zombie") ? 2 : id.startsWith("player") ? 3 : id.startsWith("creeper") ? 4 : 0;
    }

    private static void spawner(Map<String, Object> nbt, NBTTagCompound tag) {
        Map<String, Object> data = Nbt.map(nbt, "SpawnData");
        Map<String, Object> entity = data == null ? null : Nbt.map(data, "entity");
        String name = entity == null ? null : entityName(Nbt.string(entity, "id", ""));
        if (name != null) tag.setString("EntityId", name);
    }

    /** Et Futurum's trial spawner has one configuration: the normal one. */
    private void trialSpawner(Map<String, Object> nbt, NBTTagCompound tag) {
        String name = Nbt.string(nbt, "normal_config", "");
        if (name.isEmpty()) return;
        JsonObject config = this.data.object("trial_spawner/" + ModernState.plain(name));
        for (Map.Entry<String, JsonElement> e : config.entrySet()) {
            if (!e.getValue()
                .isJsonPrimitive()) continue;
            if (e.getValue()
                .getAsJsonPrimitive()
                .isNumber())
                tag.setFloat(
                    e.getKey(),
                    e.getValue()
                        .getAsFloat());
        }
        NBTTagList potentials = new NBTTagList();
        if (config.has("spawn_potentials")) for (JsonElement e : config.getAsJsonArray("spawn_potentials")) {
            JsonObject entity = e.getAsJsonObject()
                .getAsJsonObject("data")
                .getAsJsonObject("entity");
            String id = entityName(
                entity.get("id")
                    .getAsString());
            if (id == null) continue;
            NBTTagCompound mob = new NBTTagCompound();
            mob.setString("id", id);
            if (entity.has("IsBaby")) mob.setBoolean("IsBaby", true);
            if (entity.has("Size")) mob.setInteger(
                "Size",
                entity.get("Size")
                    .getAsInt());
            NBTTagCompound entry = new NBTTagCompound();
            entry.setInteger(
                "weight",
                e.getAsJsonObject()
                    .get("weight")
                    .getAsInt());
            entry.setTag("entity", mob);
            potentials.appendTag(entry);
        }
        tag.setTag("spawn_potentials", potentials);
    }

    /** The name in the {@code EntityList} of an entity of the game, or null if it does not exist. */
    static String entityName(String id) {
        String plain = ModernState.plain(id);
        String modern = "etfuturum." + plain;
        if (EntityList.stringToClassMapping.containsKey(modern)) return modern;
        if (plain.equals("armor_stand")) return entityName("wooden_armorstand");
        if (plain.equals("zombie_villager")) return entityName("villager_zombie");
        String old = switch (plain) {
            case "iron_golem" -> "villagergolem";
            case "snow_golem" -> "snowman";
            case "magma_cube" -> "lavaslime";
            case "zombified_piglin" -> "pigzombie";
            case "mooshroom" -> "mushroomcow";
            case "ocelot" -> "ozelot";
            case "horse" -> "entityhorse";
            default -> plain.replace("_", "");
        };
        for (Object name : EntityList.stringToClassMapping.keySet()) if (((String) name).toLowerCase(Locale.ROOT)
            .equals(old)) return (String) name;
        return null;
    }

    /** An entity of a structure file as it spawns: with its equipment, and staying where it is. */
    Entity entity(World world, double x, double y, double z, float yaw, Map<String, Object> nbt) {
        String id = Nbt.string(nbt, "id", "");
        String name = entityName(id);
        Entity entity = name == null ? null : EntityList.createEntityByName(name, world);
        if (entity == null) {
            if (this.missing.add(id)) VitaGenesis.LOG.warn("Structures without {}: no such entity", id);
            return null;
        }
        if (ModernState.plain(id)
            .equals("shulker")) return shulker(entity, x, y, z);
        entity.setLocationAndAngles(x, y, z, yaw, 0.0F);
        if (!(entity instanceof EntityLiving)) {
            if (nbt.containsKey("color")) {
                NBTTagCompound tag = new NBTTagCompound();
                entity.writeToNBT(tag);
                tag.setByte("Color", (byte) wool(Nbt.string(nbt, "color", "white")));
                entity.readFromNBT(tag);
            }
            return entity;
        }
        EntityLiving living = (EntityLiving) entity;
        living.onSpawnWithEgg(null);
        NBTTagCompound tag = new NBTTagCompound();
        entity.writeToNBT(tag);
        for (String key : ENTITY_DATA) if (nbt.containsKey(key)) tag.setBoolean(key, Nbt.integer(nbt, key, 0) != 0);
        if (tag.hasKey("IsBaby")) tag.setBoolean("IsBaby", false);
        Map<String, Object> job = Nbt.map(nbt, "VillagerData");
        if (job != null && Nbt.string(job, "profession", "")
            .endsWith("cleric")) tag.setInteger(tag.hasKey("VillagerType") ? "VillagerType" : "Profession", PRIEST);
        if (id.endsWith(":villager") && (job == null || Nbt.string(job, "profession", "none")
            .endsWith("none"))) unemployed(tag);
        if (nbt.containsKey("Age")) tag.setInteger("Age", Nbt.integer(nbt, "Age", 0));
        entity.readFromNBT(tag);
        Map<String, Object> equipment = Nbt.map(nbt, "equipment");
        Map<String, Object> hand = equipment == null ? null : Nbt.map(equipment, "mainhand");
        ItemStack held = hand == null ? null : this.stack(hand);
        if (held != null) living.setCurrentItemOrArmor(0, held);
        living.func_110163_bv(); // persistence required
        return entity;
    }

    /**
     * On the block below, as the game leaves it: it looks for another side with its first tick. Et Futurum looks for
     * one as soon as the shulker gets a position, which would load the chunks beside the one that is being made.
     */
    private static Entity shulker(Entity entity, double x, double y, double z) {
        NBTTagCompound tag = new NBTTagCompound();
        entity.writeToNBT(tag);
        NBTTagList pos = new NBTTagList();
        for (double d : new double[] { x, y, z }) pos.appendTag(new NBTTagDouble(d));
        tag.setTag("Pos", pos);
        tag.setInteger("APX", (int) Math.floor(x));
        tag.setInteger("APY", (int) Math.floor(y));
        tag.setInteger("APZ", (int) Math.floor(z));
        tag.setByte("AttachFace", (byte) Dir.DOWN.ordinal());
        tag.setBoolean("PersistenceRequired", true);
        entity.readFromNBT(tag);
        return entity;
    }

    /** @return null if the item does not exist */
    Entity itemFrame(World world, int x, int y, int z, Dir facing, String item) {
        ItemStack stack = this.loot.stack(item);
        if (stack == null) return null;
        // 1.7.10 has the frame in the block that it hangs on
        EntityItemFrame frame = new EntityItemFrame(
            world,
            x - facing.dx,
            y,
            z - facing.dz,
            LegacyBlocks.horizontal(facing));
        frame.setDisplayedItem(stack);
        return frame;
    }

    /** Without a job until it finds a place to work, if Et Futurum has the jobs; it keeps its profession otherwise. */
    private static void unemployed(NBTTagCompound villager) {
        NBTTagCompound data = new NBTTagCompound();
        data.setString("Job", "none");
        data.setInteger("Level", 1);
        villager.setTag("EtFuturumVillager", data);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) {
        return (Map<String, Object>) o;
    }
}
