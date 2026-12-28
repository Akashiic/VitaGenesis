package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

import com.akashiic.vitagenesis.noise.LegacyRandom;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/** The processors of a structure: they age, replace and protect single blocks while a piece is written. */
final class Processors {

    /** One block on its way into the world. */
    static final class Block {

        final int x;
        final int y;
        final int z;
        /** Not rotated yet. */
        ModernState state;
        /** Loot table that replaces the data of the structure file, or null. */
        String loot;
        /** Reference position of the structure. */
        final int refX;
        final int refY;
        final int refZ;

        Block(int x, int y, int z, ModernState state, int[] reference) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.state = state;
            this.refX = reference[0];
            this.refY = reference[1];
            this.refZ = reference[2];
        }
    }

    interface Processor {

        /** @return false to leave the block of the world */
        boolean process(StructureLevel level, Block block);
    }

    interface StateTest {

        boolean test(StructureLevel level, Block block, Random random);
    }

    /** Changes a limited number of the matching blocks of a piece, chosen by chance ({@code capped}). */
    static final class Cap {

        final Predicate<ModernState> input;
        final ModernState output;
        final String loot;
        final int limit;

        Cap(Predicate<ModernState> input, ModernState output, String loot, int limit) {
            this.input = input;
            this.output = output;
            this.loot = loot;
            this.limit = limit;
        }
    }

    /** What blocks of the same shape have in common. */
    private static final String[] SHAPES = { "facing", "half", "type", "shape", "waterlogged", "north", "east", "south",
        "west", "up" };
    private static final String[] FACINGS = { "north", "east", "south", "west" };
    private static final Map<String, String> BLACKSTONE = new HashMap<>();

    static {
        for (String stone : new String[] { "cobblestone", "mossy_cobblestone" }) {
            BLACKSTONE.put(stone, "blackstone");
            for (String shape : new String[] { "_stairs", "_slab", "_wall" })
                BLACKSTONE.put(stone + shape, "blackstone" + shape);
        }
        for (String stone : new String[] { "stone_brick", "mossy_stone_brick" }) {
            BLACKSTONE.put(stone + "s", "polished_blackstone_bricks");
            for (String shape : new String[] { "_stairs", "_slab", "_wall" })
                BLACKSTONE.put(stone + shape, "polished_blackstone_brick" + shape);
        }
        BLACKSTONE.put("stone", "polished_blackstone");
        BLACKSTONE.put("stone_stairs", "polished_blackstone_stairs");
        BLACKSTONE.put("stone_slab", "polished_blackstone_slab");
        BLACKSTONE.put("smooth_stone_slab", "polished_blackstone_slab");
        BLACKSTONE.put("chiseled_stone_bricks", "chiseled_polished_blackstone");
        BLACKSTONE.put("cracked_stone_bricks", "cracked_polished_blackstone_bricks");
        BLACKSTONE.put("iron_bars", "iron_chain");
    }

    private static final Processors NETHER_PORTAL = new Processors(
        Arrays.asList(
            Processors::portalRules,
            age(0.0F),
            (level, b) -> !level.isProtected(b.x, b.y, b.z),
            Processors::submerge,
            Processors::blacken),
        Collections.emptyList());
    static final Processors NONE = new Processors(Collections.emptyList(), Collections.emptyList());

    private final List<Processor> list;
    private final List<Cap> caps;

    private Processors(List<Processor> list, List<Cap> caps) {
        this.list = list;
        this.caps = caps;
    }

    /** Those of the pieces of an ocean ruin. */
    static Processors ruin(float integrity, Cap cap) {
        return new Processors(Collections.singletonList(rot(integrity, null)), Collections.singletonList(cap));
    }

    /** Those of the ruined portals in the Nether ({@code RuinedPortalPiece.makeSettings}). */
    static Processors netherPortal() {
        return NETHER_PORTAL;
    }

    /** Those of the ruined portals in the overworld. */
    static Processors portal(boolean cold, boolean underWater, float mossiness) {
        ModernState magma = ModernState.parse("magma_block");
        Processor rules = (level, b) -> {
            if (b.state.is("lava") && (underWater || cold))
                b.state = underWater ? magma : ModernState.parse("netherrack");
            else if (!cold || !b.state.is("netherrack")) return portalRules(level, b);
            return true;
        };
        return new Processors(
            Arrays.asList(rules, age(mossiness), (level, b) -> !level.isProtected(b.x, b.y, b.z), Processors::submerge),
            Collections.emptyList());
    }

    private static boolean portalRules(StructureLevel level, Block b) {
        float draw = new Random(Mth.seed(b.x, b.y, b.z)).nextFloat();
        if (b.state.is("gold_block") && draw < 0.3F) b.state = ModernState.parse("air");
        else if (b.state.is("lava") && draw < 0.2F || b.state.is("netherrack") && draw < 0.07F)
            b.state = ModernState.parse("magma_block");
        return true;
    }

    /** {@code BlockAgeProcessor}. */
    private static Processor age(float mossiness) {
        return (level, b) -> {
            ModernState aged = aged(b.state, new Random(Mth.seed(b.x, b.y, b.z)), mossiness);
            if (aged != null) b.state = aged;
            return true;
        };
    }

    /** @return null if the block stays as it is */
    private static ModernState aged(ModernState state, Random random, float mossiness) {
        String id = state.id;
        if (id.equals("stone_bricks") || id.equals("stone") || id.equals("chiseled_stone_bricks")) {
            if (random.nextFloat() >= 0.5F) return null;
            ModernState stairs = stairs("stone_brick_stairs", random);
            ModernState mossy = stairs("mossy_stone_brick_stairs", random);
            if (random.nextFloat() < mossiness)
                return random.nextInt(2) == 0 ? ModernState.parse("mossy_stone_bricks") : mossy;
            return random.nextInt(2) == 0 ? ModernState.parse("cracked_stone_bricks") : stairs;
        }
        if (id.endsWith("_stairs")) {
            if (random.nextFloat() >= 0.5F) return null;
            if (random.nextFloat() < mossiness)
                return random.nextInt(2) == 0 ? as("mossy_stone_brick_stairs", state, SHAPES)
                    : ModernState.parse("mossy_stone_brick_slab");
            return ModernState.parse(random.nextInt(2) == 0 ? "stone_slab" : "stone_brick_slab");
        }
        if (id.endsWith("_slab"))
            return random.nextFloat() < mossiness ? as("mossy_stone_brick_slab", state, SHAPES) : null;
        if (id.endsWith("_wall"))
            return random.nextFloat() < mossiness ? as("mossy_stone_brick_wall", state, SHAPES) : null;
        return id.equals("obsidian") && random.nextFloat() < 0.15F ? ModernState.parse("crying_obsidian") : null;
    }

    private static ModernState stairs(String id, Random random) {
        return ModernState.parse(id)
            .with("facing", FACINGS[random.nextInt(4)])
            .with("half", random.nextInt(2) == 0 ? "top" : "bottom");
    }

    /** Another block with the same shape. */
    private static ModernState as(String id, ModernState shape, String... properties) {
        ModernState state = ModernState.parse(id);
        for (String property : properties) {
            String value = shape.get(property, null);
            if (value != null) state = state.with(property, value);
        }
        return state;
    }

    /** {@code LavaSubmergedBlockProcessor}: only whole blocks displace lava. */
    private static boolean submerge(StructureLevel level, Block b) {
        String id = b.state.id;
        boolean open = id.equals("air") || id.equals("chest")
            || id.equals("iron_bars")
            || id.endsWith("_stairs")
            || id.endsWith("_wall")
            || id.endsWith("_slab") && !b.state.get("type", "bottom")
                .equals("double");
        if (open && level.isBlock(b.x, b.y, b.z, "lava")) b.state = ModernState.parse("lava");
        return true;
    }

    /** {@code BlackstoneReplaceProcessor}. */
    private static boolean blacken(StructureLevel level, Block b) {
        String to = BLACKSTONE.get(b.state.id);
        if (to == null) return true;
        b.state = as(to, b.state, SHAPES[0], SHAPES[1], SHAPES[2]);
        return true;
    }

    boolean capped() {
        return !this.caps.isEmpty();
    }

    /**
     * Applies the caps to all blocks of a piece that are left after {@link #process}. They must be the same in the same
     * order whichever part of the piece is written.
     *
     * @param seed of the place of the piece: every cap starts over with it
     */
    void cap(List<Block> blocks, long seed) {
        for (Cap cap : this.caps) {
            List<Block> shuffled = new ArrayList<>(blocks);
            Rotation.shuffle(shuffled, new LegacyRandom(seed));
            int left = cap.limit;
            for (Block b : shuffled) {
                if (left == 0) break;
                if (!cap.input.test(b.state)) continue;
                b.state = cap.output;
                b.loot = cap.loot;
                left--;
            }
        }
    }

    private static Processor rot(float integrity, Set<String> rottable) {
        return (level, b) -> rottable != null && !rottable.contains(b.state.id)
            || new Random(Mth.seed(b.x, b.y, b.z)).nextFloat() <= integrity;
    }

    boolean process(StructureLevel level, Block block) {
        for (Processor p : this.list) if (!p.process(level, block)) return false;
        return true;
    }

    /** The name of a processor list, or the list itself. */
    static Processors parse(GameData data, JsonElement json) {
        if (json == null) return NONE;
        if (json.isJsonPrimitive()) return data.processors(json.getAsString());
        JsonArray array = json.isJsonArray() ? json.getAsJsonArray()
            : json.getAsJsonObject()
                .getAsJsonArray("processors");
        List<Processor> list = new ArrayList<>();
        List<Cap> caps = new ArrayList<>();
        for (JsonElement e : array) {
            JsonObject processor = e.getAsJsonObject();
            if (ModernState.plain(
                processor.get("processor_type")
                    .getAsString())
                .equals("capped")) caps.add(cap(data, processor));
            else if (caps.isEmpty()) list.add(processor(data, processor));
            else throw new IllegalArgumentException("A structure processor after a capped one");
        }
        return list.isEmpty() && caps.isEmpty() ? NONE : new Processors(list, caps);
    }

    private static Cap cap(GameData data, JsonObject json) {
        JsonArray rules = json.getAsJsonObject("delegate")
            .getAsJsonArray("rules");
        if (rules.size() != 1) throw new IllegalArgumentException("A capped structure processor with several rules");
        JsonObject rule = rules.get(0)
            .getAsJsonObject();
        JsonObject input = rule.getAsJsonObject("input_predicate");
        if (!input.has("tag")) throw new IllegalArgumentException("Unknown capped structure rule " + input);
        Set<String> blocks = data.blocks(
            new JsonPrimitive(
                "#" + input.get("tag")
                    .getAsString()));
        return new Cap(
            state -> blocks.contains(state.id),
            ModernState.parse(rule.get("output_state")),
            rule.getAsJsonObject("block_entity_modifier")
                .get("loot_table")
                .getAsString(),
            json.get("limit")
                .getAsInt());
    }

    private static Processor processor(GameData data, JsonObject json) {
        String type = ModernState.plain(
            json.get("processor_type")
                .getAsString());
        switch (type) {
            case "block_rot": {
                float integrity = json.get("integrity")
                    .getAsFloat();
                Set<String> rottable = json.has("rottable_blocks") ? data.blocks(json.get("rottable_blocks")) : null;
                return rot(integrity, rottable);
            }
            case "protected_blocks":
                return (level, b) -> !level.isProtected(b.x, b.y, b.z);
            case "rule": {
                List<Rule> rules = new ArrayList<>();
                for (JsonElement e : json.getAsJsonArray("rules")) rules.add(new Rule(data, e.getAsJsonObject()));
                return (level, b) -> {
                    Random random = new Random(Mth.seed(b.x, b.y, b.z));
                    for (Rule rule : rules) {
                        if (rule.input.test(level, b, random) && rule.location.test(level, b, random)
                            && rule.position.test(level, b, random)) {
                            b.state = rule.output;
                            break;
                        }
                    }
                    return true;
                };
            }
            default:
                throw new IllegalArgumentException("Unknown structure processor " + type);
        }
    }

    private static final class Rule {

        final StateTest input;
        final StateTest location;
        final StateTest position;
        final ModernState output;

        Rule(GameData data, JsonObject json) {
            this.input = stateTest(data, json.getAsJsonObject("input_predicate"), false);
            this.location = stateTest(data, json.getAsJsonObject("location_predicate"), true);
            this.position = positionTest(json.getAsJsonObject("position_predicate"));
            this.output = ModernState.parse(json.get("output_state"));
        }
    }

    /** @param world whether the test looks at the block of the world, not at that of the structure */
    private static StateTest stateTest(GameData data, JsonObject json, boolean world) {
        String type = ModernState.plain(
            json.get("predicate_type")
                .getAsString());
        switch (type) {
            case "always_true":
                return (level, b, random) -> true;
            case "block_match":
            case "random_block_match": {
                String block = ModernState.plain(
                    json.get("block")
                        .getAsString());
                float probability = json.has("probability") ? json.get("probability")
                    .getAsFloat() : -1.0F;
                return (level, b, random) -> (world ? level.isBlock(b.x, b.y, b.z, block) : b.state.is(block))
                    && (probability < 0.0F || random.nextFloat() < probability);
            }
            case "tag_match": {
                Set<String> blocks = data.blocks(
                    new JsonPrimitive(
                        "#" + json.get("tag")
                            .getAsString()));
                if (world) break;
                return (level, b, random) -> blocks.contains(b.state.id);
            }
            case "blockstate_match": {
                ModernState state = ModernState.parse(json.get("block_state"));
                if (world) break;
                return (level, b, random) -> b.state.matches(state);
            }
            default:
        }
        throw new IllegalArgumentException("Unknown structure rule " + type);
    }

    private static StateTest positionTest(JsonObject json) {
        String type = json == null ? "always_true"
            : ModernState.plain(
                json.get("predicate_type")
                    .getAsString());
        if (type.equals("always_true")) return (level, b, random) -> true;
        if (!type.equals("axis_aligned_linear_pos"))
            throw new IllegalArgumentException("Unknown structure position rule " + type);
        float minChance = number(json, "min_chance");
        float maxChance = number(json, "max_chance");
        float minDist = number(json, "min_dist");
        float maxDist = number(json, "max_dist");
        String axis = json.has("axis") ? json.get("axis")
            .getAsString() : "y";
        return (level, b, random) -> {
            int distance = Math.abs(axis.equals("x") ? b.x - b.refX : axis.equals("y") ? b.y - b.refY : b.z - b.refZ);
            return random.nextFloat()
                <= Mth.clampedLerp(Mth.inverseLerp(distance, minDist, maxDist), minChance, maxChance);
        };
    }

    private static float number(JsonObject json, String key) {
        return json.has(key) ? json.get(key)
            .getAsFloat() : 0.0F;
    }
}
