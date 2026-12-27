package com.akashiic.vitagenesis.overworld.feature;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** A block with its properties. There is one instance of each, so {@code ==} compares them. */
public final class State {

    private static volatile State[] all = new State[0];

    public static final State AIR = of("air");
    static final State FOREIGN = of("foreign");

    public final Kind kind;
    /** Small and dense, for arrays. */
    public final short id;
    final long traits;
    private final String[] values;
    private final Map<String, State>[] siblings;

    @SuppressWarnings("unchecked")
    State(Kind kind, String[] values) {
        this.kind = kind;
        this.values = values;
        this.siblings = new Map[values.length];
        for (int i = 0; i < values.length; i++) this.siblings[i] = new ConcurrentHashMap<>(4);
        this.traits = this.traits();
        synchronized (State.class) {
            State[] grown = Arrays.copyOf(all, all.length + 1);
            grown[all.length] = this;
            this.id = (short) all.length;
            all = grown;
        }
    }

    /** Reads {@code name} or {@code name[property=value,...]}; the properties left out have their default. */
    public static State of(String text) {
        int bracket = text.indexOf('[');
        State state = Kinds.get(bracket < 0 ? text : text.substring(0, bracket))
            .state();
        if (bracket < 0) return state;
        for (String pair : text.substring(bracket + 1, text.length() - 1)
            .split(",")) {
            int at = pair.indexOf('=');
            state = state.with(pair.substring(0, at), pair.substring(at + 1));
        }
        return state;
    }

    static State of(int id) {
        return all[id];
    }

    /** The traits that depend on the properties. */
    private long traits() {
        long traits = this.kind.traits;
        switch (this.kind.name) {
            case "water" -> {
                if (!this.is("level", "0")) traits &= ~Traits.WATER;
            }
            case "pale_moss_carpet" -> {
                if (!this.is("bottom", "true")) traits &= ~Traits.FULL_BOTTOM;
            }
            case "snow" -> {
                if (this.is("layers", "8")) traits |= Traits.FULL & ~(Traits.SOLID | Traits.COLLISION_TOP
                    | Traits.IN_HEIGHTMAP);
            }
            default -> {
                int i = this.kind.indexOf("waterlogged");
                if (i >= 0) traits = this.values[i].equals("true") ? traits | Traits.WATER : traits & ~Traits.WATER;
            }
        }
        return traits;
    }

    boolean has(long trait) {
        return (this.traits & trait) != 0L;
    }

    boolean isAir() {
        return this.has(Traits.AIR);
    }

    boolean is(State other) {
        return this.kind == other.kind;
    }

    public boolean hasProperty(String property) {
        return this.kind.indexOf(property) >= 0;
    }

    public String get(String property) {
        int i = this.kind.indexOf(property);
        if (i < 0) throw new IllegalArgumentException(this.kind + " has no " + property);
        return this.values[i];
    }

    boolean is(String property, String value) {
        return this.get(property)
            .equals(value);
    }

    boolean isTrue(String property) {
        return this.is(property, "true");
    }

    State with(String property, String value) {
        int i = this.kind.indexOf(property);
        if (i < 0) throw new IllegalArgumentException(this.kind + " has no " + property);
        if (this.values[i].equals(value)) return this;
        State sibling = this.siblings[i].get(value);
        if (sibling == null) {
            String[] values = this.values.clone();
            values[i] = value;
            sibling = this.kind.state(values);
            this.siblings[i].put(value, sibling);
        }
        return sibling;
    }

    State with(String property, boolean value) {
        return this.with(property, value ? "true" : "false");
    }

    /** {@code trySetValue}: unchanged without the property. */
    State withIfPresent(String property, String value) {
        return this.hasProperty(property) ? this.with(property, value) : this;
    }

    @Override
    public String toString() {
        if (this.values.length == 0) return this.kind.name;
        StringBuilder text = new StringBuilder(this.kind.name).append('[');
        for (int i = 0; i < this.values.length; i++) text.append(i == 0 ? "" : ",")
            .append(this.kind.properties[i])
            .append('=')
            .append(this.values[i]);
        return text.append(']')
            .toString();
    }
}
