package com.akashiic.vitagenesis.overworld.feature;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** {@code mangrove_root_placer}. */
final class Roots {

    private static final int MAX_LENGTH = 15;
    private static final int MAX_WIDTH = 8;
    private static final float SKEW = 0.2F;
    private static final State ROOTS = State.of("mangrove_roots");
    private static final State MUDDY = State.of("muddy_mangrove_roots");
    private static final State MOSS = State.of("moss_carpet");
    private static final Check MUD = Check.is("mud", "muddy_mangrove_roots");

    /** How high above the ground the trunk starts. */
    final Ints above;

    Roots(Ints above) {
        this.above = above;
    }

    /** @return whether there was space for them */
    boolean place(Growth growth, Pos origin, Pos foot) {
        for (Pos pos = origin; pos.y < foot.y; pos = pos.up()) if (!canPass(growth, pos)) return false;
        List<Pos> roots = new ArrayList<>();
        roots.add(foot.down());
        for (Dir side : Dir.HORIZONTAL) {
            List<Pos> branch = new ArrayList<>();
            if (!this.plan(growth, foot.step(side), side, foot, branch, 0)) return false;
            roots.addAll(branch);
            roots.add(foot.step(side));
        }
        for (Pos pos : roots) this.placeRoot(growth, pos);
        return true;
    }

    private boolean plan(Growth growth, Pos from, Dir side, Pos foot, List<Pos> branch, int length) {
        if (length == MAX_LENGTH || branch.size() > MAX_LENGTH) return false;
        for (Pos pos : next(growth.random, from, side, foot)) {
            if (!canPass(growth, pos)) continue;
            branch.add(pos);
            if (!this.plan(growth, pos, side, foot, branch, length + 1)) return false;
        }
        return true;
    }

    private static Pos[] next(Random random, Pos from, Dir side, Pos foot) {
        Pos below = from.down();
        Pos beside = from.step(side);
        int width = from.manhattan(foot);
        if (width > MAX_WIDTH) return new Pos[] { below };
        if (width > MAX_WIDTH - 3)
            return random.nextFloat() < SKEW ? new Pos[] { below, beside.down() } : new Pos[] { below };
        if (random.nextFloat() < SKEW) return new Pos[] { below };
        return new Pos[] { random.nextBoolean() ? beside : below };
    }

    private static boolean canPass(Growth growth, Pos pos) {
        return growth.area
            .has(Traits.AIR | Traits.YIELDS_TO_TREES | Traits.MANGROVE_ROOTS_CAN_GROW_THROUGH, pos);
    }

    private void placeRoot(Growth growth, Pos pos) {
        if (MUD.test(growth.area, pos)) {
            growth.set(growth.roots, pos, MUDDY);
            return;
        }
        if (!canPass(growth, pos)) return;
        growth.set(growth.roots, pos, growth.inFluid(pos, ROOTS));
        Pos above = pos.up();
        if (growth.random.nextFloat() < 0.5F && growth.area.isAir(above)) growth.set(growth.roots, above, MOSS);
    }
}
