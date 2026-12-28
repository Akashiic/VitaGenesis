package com.akashiic.vitagenesis.structure;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * A block state of the current version of the game: the name of the block without {@code minecraft:}, and the
 * properties
 * that were written down (a missing one has its default value).
 */
final class ModernState {

    /** What the names of blocks end with that do not fill their place. */
    private static final String[] PARTIAL = { "air", "_stairs", "_wall", "_bars", "ladder", "campfire", "cauldron",
        "composter", "anvil", "grindstone", "chest" };
    private static final String[] SIDES = { "north", "east", "south", "west" };

    static final ModernState AIR = new ModernState("air", Collections.emptyMap());

    final String id;
    private final Map<String, String> properties;

    ModernState(String id, Map<String, String> properties) {
        this.id = plain(id);
        this.properties = properties;
    }

    /** The name without the namespace of the game. */
    static String plain(String id) {
        return id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
    }

    /** {@code minecraft:oak_log[axis=y]}. */
    static ModernState parse(String text) {
        int open = text.indexOf('[');
        if (open < 0) return new ModernState(text, Collections.emptyMap());
        Map<String, String> properties = new TreeMap<>();
        for (String pair : text.substring(open + 1, text.length() - 1)
            .split(",")) {
            int equals = pair.indexOf('=');
            if (equals > 0) properties.put(
                pair.substring(0, equals)
                    .trim(),
                pair.substring(equals + 1)
                    .trim());
        }
        return new ModernState(text.substring(0, open), properties);
    }

    /** A state in the worldgen files: the name, or an object with {@code id} and {@code properties}. */
    static ModernState parse(JsonElement json) {
        if (json.isJsonPrimitive()) return parse(json.getAsString());
        JsonObject object = json.getAsJsonObject();
        Map<String, String> properties = new TreeMap<>();
        if (object.has("properties")) {
            for (Map.Entry<String, JsonElement> e : object.getAsJsonObject("properties")
                .entrySet())
                properties.put(
                    e.getKey(),
                    e.getValue()
                        .getAsString());
        }
        return new ModernState(
            object.get("id")
                .getAsString(),
            properties);
    }

    /** A state in the palette of a structure file. */
    static ModernState parse(Map<String, Object> tag) {
        Map<String, String> properties = new TreeMap<>();
        Map<String, Object> written = Nbt.map(tag, "properties");
        if (written != null) for (Map.Entry<String, Object> e : written.entrySet())
            properties.put(e.getKey(), String.valueOf(e.getValue()));
        return new ModernState(Nbt.string(tag, "id", "air"), properties);
    }

    boolean is(String block) {
        return this.id.equals(block);
    }

    /** Whether it fills its place, for the blocks of the files with a {@code capped} processor. */
    boolean isWhole() {
        if (this.id.endsWith("_slab")) return this.get("type", "")
            .equals("double");
        if (this.id.equals("mud")) return false;
        for (String part : PARTIAL) if (this.id.endsWith(part)) return false;
        return true;
    }

    boolean air() {
        return this.id.equals("air") || this.id.equals("cave_air");
    }

    String get(String property, String fallback) {
        String v = this.properties.get(property);
        return v == null ? fallback : v;
    }

    boolean on(String property) {
        return "true".equals(this.properties.get(property));
    }

    int integer(String property, int fallback) {
        String v = this.properties.get(property);
        return v == null ? fallback : Integer.parseInt(v);
    }

    Dir facing() {
        return this.facing(Dir.NORTH);
    }

    Dir facing(Dir fallback) {
        Dir d = Dir.of(this.get("facing", ""));
        return d == null ? fallback : d;
    }

    /** Whether this state has at least the block and the properties of another one. */
    boolean matches(ModernState test) {
        return this.id.equals(test.id) && this.properties.entrySet()
            .containsAll(test.properties.entrySet());
    }

    ModernState with(String property, String value) {
        Map<String, String> map = new TreeMap<>(this.properties);
        map.put(property, value);
        return new ModernState(this.id, map);
    }

    ModernState rotate(Rotation rotation) {
        if (rotation == Rotation.NONE || this.properties.isEmpty()) return this;
        Map<String, String> map = new TreeMap<>(this.properties);
        this.turn(map, rotation::rotate);
        if (map.containsKey("axis") && rotation != Rotation.CLOCKWISE_180) {
            String axis = map.get("axis");
            map.put("axis", "x".equals(axis) ? "z" : "z".equals(axis) ? "x" : axis);
        }
        if (map.containsKey("rotation"))
            map.put("rotation", String.valueOf(this.integer("rotation", 0) + 4 * rotation.ordinal() & 15));
        return new ModernState(this.id, map);
    }

    ModernState mirror(Mirror mirror) {
        if (mirror == Mirror.NONE || this.properties.isEmpty()) return this;
        Map<String, String> map = new TreeMap<>(this.properties);
        this.turn(map, mirror::mirror);
        if (map.containsKey("rotation")) {
            int r = this.integer("rotation", 0);
            map.put("rotation", String.valueOf((mirror == Mirror.FRONT_BACK ? 16 - r : 24 - r) & 15));
        }
        if (map.containsKey("hinge")) map.put("hinge", "left".equals(map.get("hinge")) ? "right" : "left");
        return new ModernState(this.id, map);
    }

    private interface Turn {

        Dir apply(Dir dir);
    }

    /** The properties that name directions. */
    private void turn(Map<String, String> map, Turn turn) {
        Dir facing = Dir.of(this.get("facing", ""));
        if (facing != null) map.put("facing", turn.apply(facing).id);
        String orientation = map.get("orientation");
        if (orientation != null) map.put("orientation", turnNames(orientation, turn));
        for (String side : SIDES) {
            String v = this.properties.get(side);
            if (v != null) map.put(turn.apply(Dir.of(side)).id, v);
        }
        String shape = map.get("shape");
        if (shape != null) map.put("shape", rail(shape, turn));
    }

    /** {@code front_top} of a jigsaw. */
    private static String turnNames(String names, Turn turn) {
        int split = names.indexOf('_');
        return turn.apply(Dir.of(names.substring(0, split))).id + "_"
            + turn.apply(Dir.of(names.substring(split + 1))).id;
    }

    /** The shape of a rail; that of stairs follows from the blocks around them in 1.7.10 and stays. */
    private static String rail(String shape, Turn turn) {
        if (shape.startsWith("ascending_"))
            return "ascending_" + turn.apply(Dir.of(shape.substring("ascending_".length()))).id;
        int split = shape.indexOf('_');
        Dir a = split < 0 ? null : Dir.of(shape.substring(0, split));
        Dir b = split < 0 ? null : Dir.of(shape.substring(split + 1));
        if (a == null || b == null) return shape;
        a = turn.apply(a);
        b = turn.apply(b);
        if (a.dx != 0 && b.dx != 0) return "east_west";
        if (a.dz != 0 && b.dz != 0) return "north_south";
        return a.dz != 0 ? a.id + "_" + b.id : b.id + "_" + a.id;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ModernState && this.id.equals(((ModernState) o).id)
            && this.properties.equals(((ModernState) o).properties);
    }

    @Override
    public int hashCode() {
        return this.id.hashCode() * 31 + this.properties.hashCode();
    }

    @Override
    public String toString() {
        return this.properties.isEmpty() ? this.id
            : this.id + this.properties.toString()
                .replace('{', '[')
                .replace('}', ']')
                .replace(" ", "");
    }
}
