package com.akashiic.vitagenesis.overworld.feature;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** A block of 26.4, by its name there. */
public final class Kind {

    public final String name;
    final BlockRule rule;
    final long traits;
    /** The names of the properties, sorted. */
    final String[] properties;
    private final Map<List<String>, State> states = new ConcurrentHashMap<>();
    private final String[] defaults;
    /** Made at its first use: {@link State} needs the table of the kinds. */
    private State defaultState;

    Kind(String name, String properties, BlockRule rule, long traits) {
        this.name = name;
        this.rule = rule;
        this.traits = traits;
        String[] pairs = properties.isEmpty() ? new String[0] : properties.split(",");
        this.properties = new String[pairs.length];
        this.defaults = new String[pairs.length];
        for (int i = 0; i < pairs.length; i++) {
            int at = pairs[i].indexOf('=');
            this.properties[i] = pairs[i].substring(0, at);
            this.defaults[i] = pairs[i].substring(at + 1)
                .intern();
        }
    }

    public State state() {
        State state = this.defaultState;
        return state == null ? this.defaultState = this.state(this.defaults) : state;
    }

    State state(String[] values) {
        return this.states.computeIfAbsent(Arrays.asList(values), key -> new State(this, values));
    }

    /** @return -1 if the block has no such property */
    int indexOf(String property) {
        for (int i = 0; i < this.properties.length; i++) if (this.properties[i].equals(property)) return i;
        return -1;
    }

    @Override
    public String toString() {
        return this.name;
    }
}
