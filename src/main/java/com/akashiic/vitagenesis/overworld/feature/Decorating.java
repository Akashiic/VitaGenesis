package com.akashiic.vitagenesis.overworld.feature;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/** What a {@link TreeDecoration} sees of the tree, from the lowest block to the highest. */
final class Decorating {

    final Growth growth;
    final SurfaceArea area;
    final Random random;
    final List<Pos> roots;
    final List<Pos> logs;
    final List<Pos> leaves;

    Decorating(Growth growth) {
        this.growth = growth;
        this.area = growth.area;
        this.random = growth.random;
        this.roots = sorted(growth.roots);
        this.logs = sorted(growth.logs);
        this.leaves = sorted(growth.leaves);
    }

    private static List<Pos> sorted(Collection<Pos> positions) {
        List<Pos> sorted = new ArrayList<>(positions);
        sorted.sort(Comparator.comparingInt(pos -> pos.y));
        return sorted;
    }

    void set(Pos pos, State state) {
        this.growth.set(this.growth.decorations, pos, state);
    }

    /** The roots and logs of the lowest layer. */
    List<Pos> base() {
        List<Pos> all = new ArrayList<>();
        boolean areLevel = !this.roots.isEmpty() && !this.logs.isEmpty() && this.roots.get(0).y == this.logs.get(0).y;
        if (this.roots.isEmpty() || areLevel) all.addAll(this.logs);
        all.addAll(this.roots);
        if (all.isEmpty()) return Collections.emptyList();
        int lowest = all.get(0).y;
        all.removeIf(pos -> pos.y != lowest);
        return all;
    }
}
