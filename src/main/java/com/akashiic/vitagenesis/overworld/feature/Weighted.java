package com.akashiic.vitagenesis.overworld.feature;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** {@code WeightedList}: one draw picks an entry, in the order in which they were added. */
final class Weighted<T> {

    private final List<T> values = new ArrayList<>();
    private int[] ends = new int[0];
    private int total;

    Weighted<T> add(T value, int weight) {
        this.values.add(value);
        this.total += weight;
        this.ends = Arrays.copyOf(this.ends, this.ends.length + 1);
        this.ends[this.ends.length - 1] = this.total;
        return this;
    }

    T draw(Random random) {
        int at = random.nextInt(this.total);
        int i = 0;
        while (at >= this.ends[i]) i++;
        return this.values.get(i);
    }
}
