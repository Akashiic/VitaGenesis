package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** An entry of a template pool. */
abstract class Element {

    /** Ends a branch of a structure. */
    static final Element EMPTY = new Element(true) {

        @Override
        List<Template.Jigsaw> jigsaws(int x, int y, int z, Rotation rotation) {
            return Collections.emptyList();
        }

        @Override
        Box box(int x, int y, int z, Rotation rotation) {
            throw new IllegalStateException("The empty element has no box");
        }

        @Override
        void place(StructureLevel level, int x, int y, int z, Rotation rotation, int[] reference, Random random) {}
    };

    /** Keeps its shape; the others follow the surface column by column. */
    final boolean rigid;

    Element(boolean rigid) {
        this.rigid = rigid;
    }

    abstract List<Template.Jigsaw> jigsaws(int x, int y, int z, Rotation rotation);

    /** Blocks that it may write around its box. */
    int overhang() {
        return 0;
    }

    abstract Box box(int x, int y, int z, Rotation rotation);

    abstract void place(StructureLevel level, int x, int y, int z, Rotation rotation, int[] reference, Random random);

    /** The jigsaws in random order, those with a higher selection priority first. */
    final List<Template.Jigsaw> shuffledJigsaws(int x, int y, int z, Rotation rotation, Random random) {
        List<Template.Jigsaw> list = this.jigsaws(x, y, z, rotation);
        if (list.isEmpty()) return list;
        Rotation.shuffle(list, random);
        list.sort((a, b) -> Integer.compare(b.selectionPriority, a.selectionPriority));
        return list;
    }

    static Element parse(GameData data, JsonObject json) {
        String type = ModernState.plain(
            json.get("element_type")
                .getAsString());
        boolean rigid = !json.has("projection") || json.get("projection")
            .getAsString()
            .equals("rigid");
        switch (type) {
            case "empty_pool_element":
                return EMPTY;
            case "single_pool_element":
            case "legacy_single_pool_element":
                return new Single(
                    data,
                    json.get("location")
                        .getAsString(),
                    Processors.parse(data, json.get("processors")),
                    rigid,
                    type.startsWith("legacy"));
            case "list_pool_element": {
                List<Element> list = new ArrayList<>();
                for (JsonElement e : json.getAsJsonArray("elements")) list.add(parse(data, e.getAsJsonObject()));
                return new Group(list, rigid);
            }
            case "feature_pool_element":
                return new Feature(
                    ModernState.plain(
                        json.get("feature")
                            .getAsString()),
                    rigid);
            default:
                throw new IllegalArgumentException("Unknown pool element " + type);
        }
    }

    private static final class Single extends Element {

        private final GameData data;
        private final String location;
        private final Processors processors;
        private final boolean ignoreAir;

        Single(GameData data, String location, Processors processors, boolean rigid, boolean ignoreAir) {
            super(rigid);
            this.data = data;
            this.location = location;
            this.processors = processors;
            this.ignoreAir = ignoreAir;
        }

        @Override
        List<Template.Jigsaw> jigsaws(int x, int y, int z, Rotation rotation) {
            List<Template.Jigsaw> list = new ArrayList<>();
            for (Template.Jigsaw j : this.data.template(this.location).jigsaws) list.add(j.at(x, y, z, rotation));
            return list;
        }

        @Override
        Box box(int x, int y, int z, Rotation rotation) {
            return this.data.template(this.location)
                .box(x, y, z, rotation);
        }

        @Override
        void place(StructureLevel level, int x, int y, int z, Rotation rotation, int[] reference, Random random) {
            Template.Settings s = new Template.Settings();
            s.rotation = rotation;
            s.processors = this.processors;
            s.ignoreAir = this.ignoreAir;
            s.terrainMatching = !this.rigid;
            s.reference = reference;
            this.data.template(this.location)
                .place(level, x, y, z, s);
        }

        @Override
        public String toString() {
            return this.location;
        }
    }

    /** Several files at one place; the first one connects. */
    private static final class Group extends Element {

        private final List<Element> elements;

        Group(List<Element> elements, boolean rigid) {
            super(rigid);
            this.elements = elements;
        }

        @Override
        List<Template.Jigsaw> jigsaws(int x, int y, int z, Rotation rotation) {
            return this.elements.get(0)
                .jigsaws(x, y, z, rotation);
        }

        @Override
        Box box(int x, int y, int z, Rotation rotation) {
            Box box = null;
            for (Element e : this.elements) {
                if (e == EMPTY) continue;
                Box b = e.box(x, y, z, rotation);
                box = box == null ? b : box.union(b);
            }
            return box;
        }

        @Override
        void place(StructureLevel level, int x, int y, int z, Rotation rotation, int[] reference, Random random) {
            for (Element e : this.elements) e.place(level, x, y, z, rotation, reference, random);
        }

        @Override
        public String toString() {
            return this.elements.toString();
        }
    }

    private static final class Feature extends Element {

        private final String feature;

        Feature(String feature, boolean rigid) {
            super(rigid);
            this.feature = feature;
        }

        @Override
        List<Template.Jigsaw> jigsaws(int x, int y, int z, Rotation rotation) {
            List<Template.Jigsaw> list = new ArrayList<>();
            list.add(
                new Template.Jigsaw(
                    x,
                    y,
                    z,
                    Dir.DOWN,
                    Dir.SOUTH,
                    null,
                    "minecraft:empty",
                    "minecraft:empty",
                    true,
                    0,
                    0));
            return list;
        }

        @Override
        int overhang() {
            return Features.known(this.feature) ? Features.REACH : 0;
        }

        @Override
        Box box(int x, int y, int z, Rotation rotation) {
            return new Box(x, y, z, x, y, z);
        }

        @Override
        void place(StructureLevel level, int x, int y, int z, Rotation rotation, int[] reference, Random random) {
            level.feature(this.feature, x, y, z, random);
        }

        @Override
        public String toString() {
            return this.feature;
        }
    }
}
