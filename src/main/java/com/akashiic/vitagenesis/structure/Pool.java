package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** A template pool: the pieces that may follow a jigsaw, each as often as its weight. */
final class Pool {

    static final String EMPTY = "empty";

    private final GameData data;
    final String name;
    final String fallback;
    private final List<Element> elements = new ArrayList<>();
    private int maxSize = -1;

    Pool(GameData data, String name, JsonObject json) {
        this.data = data;
        this.name = name;
        this.fallback = ModernState.plain(
            json.get("fallback")
                .getAsString());
        for (JsonElement e : json.getAsJsonArray("elements")) {
            JsonObject entry = e.getAsJsonObject();
            Element element = Element.parse(data, entry.getAsJsonObject("element"));
            for (int i = entry.get("weight")
                .getAsInt(); i > 0; i--) this.elements.add(element);
        }
    }

    boolean empty() {
        return this.elements.isEmpty();
    }

    Pool fallback() {
        return this.data.pool(this.fallback);
    }

    Element random(Random random) {
        return this.elements.isEmpty() ? Element.EMPTY : this.elements.get(random.nextInt(this.elements.size()));
    }

    List<Element> shuffled(Random random) {
        List<Element> list = new ArrayList<>(this.elements);
        Rotation.shuffle(list, random);
        return list;
    }

    /** Height of the tallest piece. */
    int maxSize() {
        if (this.maxSize < 0) {
            this.maxSize = 0;
            for (Element e : this.elements) {
                if (e != Element.EMPTY) this.maxSize = Math.max(
                    this.maxSize,
                    e.box(0, 0, 0, Rotation.NONE)
                        .spanY());
            }
        }
        return this.maxSize;
    }
}
