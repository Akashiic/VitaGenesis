package com.akashiic.vitagenesis.overworld.feature;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/** One tree while it grows, with what it placed. The order of the sets is part of the result, as in the game. */
final class Growth {

    private static final int LEAF_REACH = 7;

    final SurfaceArea area;
    final Random random;
    final Tree tree;
    final Set<Pos> roots = new HashSet<>();
    final Set<Pos> logs = new HashSet<>();
    final Set<Pos> leaves = new HashSet<>();
    final Set<Pos> decorations = new HashSet<>();

    Growth(SurfaceArea area, Random random, Tree tree) {
        this.area = area;
        this.random = random;
        this.tree = tree;
    }

    /** {@code TreeFeature.validTreePos}. */
    static boolean yields(SurfaceArea area, Pos pos) {
        return area.has(Traits.AIR | Traits.YIELDS_TO_TREES, pos);
    }

    boolean isFree(Pos pos) {
        return this.area.has(Traits.AIR | Traits.YIELDS_TO_TREES | Traits.LOGS | this.tree.throughLogs, pos);
    }

    void placeSoil(Pos pos) {
        State soil = Tree.soil(this.area, pos);
        if (soil != null) this.set(this.logs, pos, soil);
    }

    boolean placeLog(Pos pos) {
        return this.placeLog(pos, "y");
    }

    boolean placeLog(Pos pos, String axis) {
        if (!this.area.has(Traits.AIR | Traits.YIELDS_TO_TREES | this.tree.throughLogs, pos)) return false;
        this.set(this.logs, pos, this.tree.log.with("axis", axis));
        return true;
    }

    boolean placeLeaf(Pos pos) {
        if (!yields(this.area, pos)) return false;
        this.set(this.leaves, pos, this.inFluid(pos, this.tree.leaves));
        return true;
    }

    /** The state with water in it where there is some. */
    State inFluid(Pos pos, State state) {
        if (!state.hasProperty("waterlogged")) return state;
        return state.with("waterlogged", this.area.has(Traits.WATER, pos));
    }

    void set(Set<Pos> part, Pos pos, State state) {
        part.add(pos);
        this.area.set(pos, state);
    }

    /** The distance of the leaves to the trunk, and what the tree changes of the blocks around it. */
    void finish() {
        Shape shape = Shape.around(this.roots, this.logs, this.leaves, this.decorations);
        if (shape == null) return;
        this.logs.forEach(shape::fill);
        this.decorations.forEach(shape::fill);
        this.roots.forEach(shape::fill);
        this.measureLeaves(shape);
        this.leaves.forEach(shape::fill);
        shape.updateEdges(this.area);
    }

    private void measureLeaves(Shape shape) {
        Deque<Pos> next = new ArrayDeque<>(this.logs);
        for (int distance = 1; distance < LEAF_REACH && !next.isEmpty(); distance++) {
            String value = Integer.toString(distance);
            for (int left = next.size(); left > 0; left--) {
                Pos from = next.poll();
                for (Dir dir : Dir.ALL) {
                    Pos pos = from.step(dir);
                    if (!shape.contains(pos) || shape.isFull(pos)) continue;
                    State state = this.area.get(pos);
                    if (!state.hasProperty("distance") || state.get("distance")
                        .compareTo(value) < 0) continue;
                    this.area.set(pos, state.with("distance", value));
                    shape.fill(pos);
                    next.add(pos);
                }
            }
        }
    }
}
