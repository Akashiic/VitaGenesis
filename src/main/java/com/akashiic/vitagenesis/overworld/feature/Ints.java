package com.akashiic.vitagenesis.overworld.feature;

import java.util.Random;

/** The {@code IntProvider}s of 26.4. */
interface Ints {

    int draw(Random random);

    static Ints constant(int value) {
        return random -> value;
    }

    static Ints uniform(int min, int max) {
        return random -> min + random.nextInt(max - min + 1);
    }

    /** {@code trapezoid} without a plateau and centered on 0, the only kind that features use. */
    static Ints triangle(int max) {
        return random -> random.nextInt(max + 1) - random.nextInt(max + 1);
    }

    static Ints biasedToBottom(int min, int max) {
        return random -> min + random.nextInt(random.nextInt(max - min + 1) + 1);
    }

    static Ints clamped(int min, int max, Ints source) {
        return random -> Math.max(min, Math.min(max, source.draw(random)));
    }

    /** {@code weighted_list}. */
    static Ints weighted(Weighted<Integer> values) {
        return values::draw;
    }

    /** {@code count} with a chance of one more, as the trees of most biomes have it. */
    static Ints orOneMore(int count, int oneIn) {
        return weighted(
            new Weighted<Integer>().add(count, oneIn - 1)
                .add(count + 1, 1));
    }
}
