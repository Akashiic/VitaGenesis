package com.akashiic.vitagenesis.structure;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Pools that one structure swaps for others, drawn once per structure: the mobs of a trial chamber. */
final class PoolAliases {

    static final PoolAliases NONE = new PoolAliases();

    private final Map<String, String> targets = new HashMap<>();

    private PoolAliases() {}

    static PoolAliases create(JsonArray bindings, int x, int y, int z, long seed) {
        if (bindings == null || bindings.size() == 0) return NONE;
        PoolAliases aliases = new PoolAliases();
        Random random = new Random(new Random(seed).nextLong() ^ Mth.seed(x, y, z));
        for (JsonElement e : bindings) aliases.add(e.getAsJsonObject(), random);
        return aliases;
    }

    private void add(JsonObject binding, Random random) {
        String type = ModernState.plain(
            binding.get("type")
                .getAsString());
        switch (type) {
            case "direct":
                this.targets.put(text(binding.get("alias")), text(binding.get("target")));
                break;
            case "random":
                this.targets.put(text(binding.get("alias")), text(weighted(binding.getAsJsonArray("targets"), random)));
                break;
            case "random_group":
                for (JsonElement e : weighted(binding.getAsJsonArray("groups"), random).getAsJsonArray())
                    this.add(e.getAsJsonObject(), random);
                break;
            default:
                throw new IllegalArgumentException("Unknown pool alias " + type);
        }
    }

    private static String text(JsonElement json) {
        return ModernState.plain(json.getAsString());
    }

    /** The {@code data} of one entry of a weighted list. */
    static JsonElement weighted(JsonArray list, Random random) {
        int total = 0;
        for (JsonElement e : list) total += e.getAsJsonObject()
            .get("weight")
            .getAsInt();
        int at = random.nextInt(total);
        for (JsonElement e : list) {
            at -= e.getAsJsonObject()
                .get("weight")
                .getAsInt();
            if (at < 0) return e.getAsJsonObject()
                .get("data");
        }
        throw new IllegalStateException();
    }

    String lookup(String pool) {
        String name = ModernState.plain(pool);
        String target = this.targets.get(name);
        return target == null ? name : target;
    }
}
