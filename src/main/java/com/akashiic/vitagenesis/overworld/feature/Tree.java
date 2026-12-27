package com.akashiic.vitagenesis.overworld.feature;

import java.util.List;
import java.util.Random;

/** {@code tree}: roots, a trunk, a crown of leaves on each of its tips and the decorations. */
final class Tree implements Feature {

    private static final State DIRT = State.of("dirt");

    final State log;
    final State leaves;
    private final int[] height;
    private final Trunk trunk;
    private final Crown crown;
    private Roots roots;
    private Space space = Space.layers(1, 0, 1);
    private boolean stoppedByVines;
    /** What the trunk goes through besides what every tree does. */
    long throughLogs;
    private TreeDecoration[] decorations = {};

    /** @param height the least one and the two numbers of which up to as much is added */
    Tree(String log, String leaves, int[] height, Trunk trunk, Crown crown) {
        this.log = State.of(log);
        this.leaves = State.of(leaves);
        this.height = height;
        this.trunk = trunk;
        this.crown = crown;
    }

    static int[] height(int base, int first, int second) {
        return new int[] { base, first, second };
    }

    Tree space(Space space) {
        this.space = space;
        return this;
    }

    Tree on(Roots roots, long throughLogs) {
        this.roots = roots;
        this.throughLogs = throughLogs;
        return this;
    }

    Tree stoppedByVines() {
        this.stoppedByVines = true;
        return this;
    }

    Tree with(TreeDecoration... decorations) {
        this.decorations = decorations;
        return this;
    }

    @Override
    public boolean place(SurfaceArea area, Random random, Pos origin) {
        Growth growth = new Growth(area, random, this);
        if (!this.grow(growth, origin) || growth.logs.isEmpty() && growth.leaves.isEmpty()) return false;
        if (this.decorations.length > 0) {
            Decorating decorating = new Decorating(growth);
            for (TreeDecoration decoration : this.decorations) decoration.place(decorating);
        }
        growth.finish();
        return true;
    }

    private boolean grow(Growth growth, Pos origin) {
        SurfaceArea area = growth.area;
        Random random = growth.random;
        int height = this.height[0] + random.nextInt(this.height[1] + 1) + random.nextInt(this.height[2] + 1);
        int crownHeight = this.crown.height(random, height);
        int radius = this.crown.radius(random, height - crownHeight);
        Pos foot = this.roots == null ? origin : origin.up(this.roots.above.draw(random));
        if (origin.y < area.minY + 1 || foot.y + height + 1 > area.maxY) return false;
        int free = this.freeHeight(growth, height, foot);
        if (free < height && (this.space.leastHeight == 0 || free < this.space.leastHeight)) return false;
        if (this.roots != null && !this.roots.place(growth, origin, foot)) return false;
        List<Tip> tips = this.trunk.grow(growth, free, foot);
        for (Tip tip : tips) this.crown.grow(growth, tip, crownHeight, radius, this.crown.offset.draw(random));
        return true;
    }

    /** How high the tree can be in the space there is. */
    private int freeHeight(Growth growth, int height, Pos foot) {
        for (int y = 0; y <= height + 1; y++) {
            int r = this.space.at(height, y);
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                Pos pos = foot.add(x, y, z);
                boolean free = growth.isFree(pos);
                if (!free || this.stoppedByVines && growth.area.get(pos).kind.rule == BlockRule.VINE) return y - 2;
            }
        }
        return height;
    }

    /** {@code soil_beneath_tree}, which all of the trees have. */
    static State soil(SurfaceArea area, Pos pos) {
        return area.has(Traits.CANNOT_REPLACE_BELOW_TREE_TRUNK, pos) ? null : DIRT;
    }

    /** {@code FeatureSize}: how far from the trunk nothing may stand. */
    static final class Space {

        private final int limit;
        private final int lower;
        private final int middle;
        private final int upperLimit;
        private final int upper;
        /** A tree that does not fit is cut down to no less than this, 0 if it does not grow then. */
        private int leastHeight;

        private Space(int limit, int lower, int middle, int upperLimit, int upper) {
            this.limit = limit;
            this.lower = lower;
            this.middle = middle;
            this.upperLimit = upperLimit;
            this.upper = upper;
        }

        /** @param limit the height from which {@code upper} counts */
        static Space layers(int limit, int lower, int upper) {
            return new Space(limit, lower, upper, 0, upper);
        }

        static Space layers(int limit, int lower, int middle, int upperLimit, int upper) {
            return new Space(limit, lower, middle, upperLimit, upper);
        }

        Space cutTo(int leastHeight) {
            this.leastHeight = leastHeight;
            return this;
        }

        private int at(int height, int y) {
            if (y < this.limit) return this.lower;
            return y >= height - this.upperLimit ? this.upper : this.middle;
        }
    }

    /** {@code FoliageAttachment}: where leaves grow. */
    static final class Tip {

        final Pos pos;
        /** What is added to the radius of the crown. */
        final int radius;
        /** On a trunk of 2 x 2, whose corner is the position. */
        final boolean isWide;

        Tip(Pos pos, int radius, boolean isWide) {
            this.pos = pos;
            this.radius = radius;
            this.isWide = isWide;
        }

        Tip(Pos pos) {
            this(pos, 0, false);
        }
    }

    interface Trunk {

        List<Tip> grow(Growth growth, int height, Pos foot);
    }
}
