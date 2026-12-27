package com.akashiic.vitagenesis.overworld.feature;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** The {@code BlockPredicate}s of 26.4. */
interface Check {

    boolean test(SurfaceArea area, Pos pos);

    default Check at(int x, int y, int z) {
        return (area, pos) -> this.test(area, pos.add(x, y, z));
    }

    static Check all(Check... checks) {
        return (area, pos) -> {
            for (Check check : checks) if (!check.test(area, pos)) return false;
            return true;
        };
    }

    static Check any(Check... checks) {
        return (area, pos) -> {
            for (Check check : checks) if (check.test(area, pos)) return true;
            return false;
        };
    }

    static Check not(Check check) {
        return (area, pos) -> !check.test(area, pos);
    }

    /** {@code matching_block_tag}, {@code replaceable}, {@code solid} and {@code has_sturdy_face}. */
    static Check has(long trait) {
        return (area, pos) -> area.has(trait, pos);
    }

    /** {@code matching_blocks}. */
    static Check is(String... names) {
        if (names.length == 1) {
            Kind kind = Kinds.get(names[0]);
            return (area, pos) -> area.get(pos).kind == kind;
        }
        Set<Kind> kinds = new HashSet<>();
        for (String name : Arrays.asList(names)) kinds.add(Kinds.get(name));
        return (area, pos) -> kinds.contains(area.get(pos).kind);
    }

    static Check below(Surface surface) {
        return (area, pos) -> pos.y < area.height(surface, pos.x, pos.z);
    }

    /** {@code would_survive}. */
    static Check canHold(String name) {
        State state = State.of(name);
        return (area, pos) -> state.kind.rule.survives(state, area, pos);
    }
}
