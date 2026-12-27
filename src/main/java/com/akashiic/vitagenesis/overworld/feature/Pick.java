package com.akashiic.vitagenesis.overworld.feature;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.akashiic.vitagenesis.noise.Mth;

/** The {@code BlockStateProvider}s of 26.4. */
interface Pick {

    /** Null to leave the block that is there. */
    State pick(SurfaceArea area, Random random, Pos pos);

    static Pick just(String state) {
        State only = State.of(state);
        return (area, random, pos) -> only;
    }

    static Pick weighted(Weighted<State> states) {
        return (area, random, pos) -> states.draw(random);
    }

    /** Plants that lie on the ground, in any direction and with 1 to {@code max} leaves or flowers. */
    static Pick scattered(String name, String amount, int max) {
        Weighted<State> states = new Weighted<>();
        for (int n = 1; n <= max; n++) for (Dir dir : Dir.HORIZONTAL) states.add(
            State.of(name)
                .with("facing", dir.id)
                .with(amount, Integer.toString(n)),
            1);
        return weighted(states);
    }

    /** {@code random_block}. */
    static Pick oneOf(String... names) {
        List<State> states = states(names);
        return (area, random, pos) -> states.get(random.nextInt(states.size()));
    }

    /** {@code randomized_int}. */
    static Pick numbered(String state, String property, Ints values) {
        State source = State.of(state);
        return (area, random, pos) -> source.with(property, Integer.toString(values.draw(random)));
    }

    /** {@code rotated}. */
    default Pick facing(Dir dir) {
        return (area, random, pos) -> this.pick(area, random, pos)
            .withIfPresent("facing", dir.id);
    }

    /** {@code rule_based} with one rule. */
    static Pick when(Check check, String then, String otherwise) {
        State yes = State.of(then);
        State no = otherwise == null ? null : State.of(otherwise);
        return (area, random, pos) -> check.test(area, pos) ? yes : no;
    }

    /** {@code noise}: the flowers of a region change with a noise. */
    static Pick byNoise(float scale, String... names) {
        PatchNoise noise = new PatchNoise(2345L, 0);
        List<State> states = states(names);
        return (area, random, pos) -> pick(states, noise.get(pos, scale));
    }

    /** {@code noise_threshold}: {@code low} where the noise is, and elsewhere {@code common} with some {@code high}. */
    static Pick byThreshold(float scale, float threshold, float highChance, String common, String[] low,
        String[] high) {
        PatchNoise noise = new PatchNoise(2345L, 0);
        State usual = State.of(common);
        List<State> lows = states(low);
        List<State> highs = states(high);
        return (area, random, pos) -> {
            if (noise.get(pos, scale) < threshold) return lows.get(random.nextInt(lows.size()));
            return random.nextFloat() < highChance ? highs.get(random.nextInt(highs.size())) : usual;
        };
    }

    /** {@code dual_noise}: a slow noise chooses how many kinds a region has, and which. */
    static Pick byTwoNoises(int minKinds, int maxKinds, String... names) {
        PatchNoise fast = new PatchNoise(2345L, -3);
        PatchNoise slow = new PatchNoise(2345L, -10);
        List<State> states = states(names);
        return (area, random, pos) -> {
            int kinds = (int) Mth.clampedMap(slow.get(pos, 1.0D), -1.0D, 1.0D, minKinds, maxKinds + 1);
            List<State> chosen = new ArrayList<>(kinds);
            for (int i = 0; i < kinds; i++)
                chosen.add(pick(states, slow.get(pos.add(i * 54545, 0, i * 34234), 1.0D)));
            return pick(chosen, fast.get(pos, 1.0D));
        };
    }

    static State pick(List<State> states, float noise) {
        float at = Math.max(0.0F, Math.min(0.9999F, (1.0F + noise) / 2.0F));
        return states.get((int) (at * states.size()));
    }

    static List<State> states(String... names) {
        List<State> states = new ArrayList<>();
        for (String name : names) states.add(State.of(name));
        return states;
    }
}
