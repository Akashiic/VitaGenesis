package com.akashiic.vitagenesis.overworld.feature;

import java.util.ArrayList;
import java.util.List;

/** The states that a world of 1.7.10 can tell apart, to read its blocks. */
public final class StateList {

    private StateList() {}

    /** Those of a block one after the other, the one with the default properties first. */
    public static List<State> all() {
        List<State> all = new ArrayList<>();
        for (Kind kind : Kinds.all()) {
            int from = all.size();
            all.add(kind.state());
            for (String property : kind.properties) {
                int to = all.size();
                for (String value : values(kind, property)) {
                    for (int i = from; i < to; i++) {
                        State state = all.get(i)
                            .with(property, value);
                        if (state != all.get(i)) all.add(state);
                    }
                }
            }
        }
        return all;
    }

    private static String[] values(Kind kind, String property) {
        return switch (property) {
            case "age" -> numbers(0, switch (kind.name) {
                    case "bamboo", "shelf_mushroom" -> 1;
                    case "cocoa" -> 2;
                    case "sweet_berry_bush" -> 3;
                    case "mangrove_propagule" -> 4;
                    default -> 15;
                });
            case "level" -> numbers(0, 15);
            case "layers" -> numbers(1, 8);
            case "stage" -> numbers(0, 1);
            case "honey_level" -> new String[] { "0", "5" };
            case "pickles", "flower_amount", "segment_amount" -> numbers(1, 4);
            case "axis" -> new String[] { "x", "y", "z" };
            case "facing" -> new String[] { "north", "east", "south", "west" };
            case "half" -> new String[] { "lower", "upper" };
            case "leaves" -> new String[] { "none", "small", "large" };
            case "north", "east", "south", "west" -> kind.state()
                .is(property, "none") ? new String[] { "none", "low" } : new String[] { "false", "true" };
            case "up", "down", "bottom", "hanging", "tip", "persistent" -> new String[] { "false", "true" };
            // nothing of these is left in the metadata
            default -> new String[0];
        };
    }

    private static String[] numbers(int from, int to) {
        String[] numbers = new String[to - from + 1];
        for (int i = 0; i < numbers.length; i++) numbers[i] = Integer.toString(from + i);
        return numbers;
    }
}
