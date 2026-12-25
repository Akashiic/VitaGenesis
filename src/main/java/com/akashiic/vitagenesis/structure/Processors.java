package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** The processors of a structure: they age, replace and protect single blocks while a piece is written. */
final class Processors {

    /** One block on its way into the world. */
    static final class Block {

        final int x;
        final int y;
        final int z;
        /** Not rotated yet. */
        ModernState state;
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

    static final Processors NONE = new Processors(Collections.emptyList());

    private final List<Processor> list;

    private Processors(List<Processor> list) {
        this.list = list;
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
        for (JsonElement e : array) list.add(processor(data, e.getAsJsonObject()));
        return list.isEmpty() ? NONE : new Processors(list);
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
                return (level, b) -> rottable != null && !rottable.contains(b.state.id)
                    || new Random(Mth.seed(b.x, b.y, b.z)).nextFloat() <= integrity;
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
                    new com.google.gson.JsonPrimitive(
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
