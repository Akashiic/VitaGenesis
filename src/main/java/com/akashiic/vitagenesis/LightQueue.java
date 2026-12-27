package com.akashiic.vitagenesis;

import java.util.Arrays;

/** First in, first out, for light that spreads: each block gets its light from the nearest source at once. */
public final class LightQueue {

    private int[] values = new int[1 << 14];
    private int head;
    private int tail;

    public void clear() {
        this.head = this.tail = 0;
    }

    public boolean isEmpty() {
        return this.head == this.tail;
    }

    public void add(int value) {
        if (this.tail == this.values.length) this.values = Arrays.copyOf(this.values, this.tail * 2);
        this.values[this.tail++] = value;
    }

    public int next() {
        return this.values[this.head++];
    }
}
