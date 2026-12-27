package com.akashiic.vitagenesis.overworld.feature;

import java.util.Random;

import com.akashiic.vitagenesis.noise.Mth;
import com.akashiic.vitagenesis.overworld.feature.Tree.Tip;

/** The {@code FoliagePlacer}s of 26.4: the leaves around the tips of a trunk. */
abstract class Crown {

    private final Ints radius;
    final Ints offset;
    private final Ints height;

    Crown(Ints radius, Ints offset, Ints height) {
        this.radius = radius;
        this.offset = offset;
        this.height = height;
    }

    int height(Random random, int treeHeight) {
        return this.height.draw(random);
    }

    int radius(Random random, int trunkHeight) {
        return this.radius.draw(random);
    }

    abstract void grow(Growth growth, Tip tip, int height, int radius, int offset);

    /** Whether a layer has no leaf there; the distances are to the nearest log of the trunk. */
    abstract boolean isGap(Random random, int dx, int y, int dz, int radius, boolean isWide);

    boolean isGapAt(Random random, int x, int y, int z, int radius, boolean isWide) {
        int dx = isWide ? Math.min(Math.abs(x), Math.abs(x - 1)) : Math.abs(x);
        int dz = isWide ? Math.min(Math.abs(z), Math.abs(z - 1)) : Math.abs(z);
        return this.isGap(random, dx, y, dz, radius, isWide);
    }

    final void placeLayer(Growth growth, Pos center, int radius, int y, boolean isWide) {
        int end = isWide ? radius + 1 : radius;
        for (int x = -radius; x <= end; x++) for (int z = -radius; z <= end; z++)
            if (!this.isGapAt(growth.random, x, y, z, radius, isWide)) growth.placeLeaf(center.add(x, y, z));
    }

    private static boolean isCorner(int dx, int dz, int radius) {
        return dx == radius && dz == radius;
    }

    /** {@code blob_foliage_placer}, of the small oak and the birch. */
    static class Blob extends Crown {

        Blob(int radius, int offset, int height) {
            super(Ints.constant(radius), Ints.constant(offset), Ints.constant(height));
        }

        @Override
        void grow(Growth growth, Tip tip, int height, int radius, int offset) {
            for (int y = offset; y >= offset - height; y--)
                this.placeLayer(growth, tip.pos, Math.max(radius + tip.radius - 1 - y / 2, 0), y, tip.isWide);
        }

        @Override
        boolean isGap(Random random, int dx, int y, int dz, int radius, boolean isWide) {
            return isCorner(dx, dz, radius) && (random.nextInt(2) == 0 || y == 0);
        }
    }

    static final class Bush extends Blob {

        Bush(int radius, int offset, int height) {
            super(radius, offset, height);
        }

        @Override
        void grow(Growth growth, Tip tip, int height, int radius, int offset) {
            for (int y = offset; y >= offset - height; y--)
                this.placeLayer(growth, tip.pos, radius + tip.radius - 1 - y, y, tip.isWide);
        }

        @Override
        boolean isGap(Random random, int dx, int y, int dz, int radius, boolean isWide) {
            return isCorner(dx, dz, radius) && random.nextInt(2) == 0;
        }
    }

    /** The balls of leaves of the big oak. */
    static final class Fancy extends Blob {

        Fancy(int radius, int offset, int height) {
            super(radius, offset, height);
        }

        @Override
        void grow(Growth growth, Tip tip, int height, int radius, int offset) {
            for (int y = offset; y >= offset - height; y--) {
                boolean isEnd = y == offset || y == offset - height;
                this.placeLayer(growth, tip.pos, isEnd ? radius : radius + 1, y, tip.isWide);
            }
        }

        @Override
        boolean isGap(Random random, int dx, int y, int dz, int radius, boolean isWide) {
            return (dx + 0.5F) * (dx + 0.5F) + (dz + 0.5F) * (dz + 0.5F) > radius * radius;
        }
    }

    static final class Acacia extends Crown {

        Acacia(int radius) {
            super(Ints.constant(radius), Ints.constant(0), Ints.constant(0));
        }

        @Override
        void grow(Growth growth, Tip tip, int height, int radius, int offset) {
            Pos center = tip.pos.up(offset);
            this.placeLayer(growth, center, radius + tip.radius, -1 - height, tip.isWide);
            this.placeLayer(growth, center, radius - 1, -height, tip.isWide);
            this.placeLayer(growth, center, radius + tip.radius - 1, 0, tip.isWide);
        }

        @Override
        boolean isGap(Random random, int dx, int y, int dz, int radius, boolean isWide) {
            return y == 0 ? (dx > 1 || dz > 1) && dx != 0 && dz != 0 : isCorner(dx, dz, radius) && radius > 0;
        }
    }

    static final class DarkOak extends Crown {

        DarkOak() {
            super(Ints.constant(0), Ints.constant(0), Ints.constant(4));
        }

        @Override
        void grow(Growth growth, Tip tip, int height, int radius, int offset) {
            Pos center = tip.pos.up(offset);
            this.placeLayer(growth, center, radius + 2, -1, tip.isWide);
            this.placeLayer(growth, center, tip.isWide ? radius + 3 : radius + 1, 0, tip.isWide);
            if (!tip.isWide) return;
            this.placeLayer(growth, center, radius + 2, 1, true);
            if (growth.random.nextBoolean()) this.placeLayer(growth, center, radius, 2, true);
        }

        @Override
        boolean isGapAt(Random random, int x, int y, int z, int radius, boolean isWide) {
            boolean isEdge = (x == -radius || x >= radius) && (z == -radius || z >= radius);
            return y == 0 && isWide && isEdge || super.isGapAt(random, x, y, z, radius, isWide);
        }

        @Override
        boolean isGap(Random random, int dx, int y, int dz, int radius, boolean isWide) {
            if (y == -1 && !isWide) return isCorner(dx, dz, radius);
            return y == 1 && dx + dz > radius * 2 - 2;
        }
    }

    /** The rounded layers of the giant trees. */
    abstract static class Giant extends Crown {

        Giant(int radius, Ints height) {
            super(Ints.constant(radius), Ints.constant(0), height);
        }

        @Override
        boolean isGap(Random random, int dx, int y, int dz, int radius, boolean isWide) {
            return dx + dz >= 7 || dx * dx + dz * dz > radius * radius;
        }
    }

    static final class GiantJungle extends Giant {

        GiantJungle(int radius, int height) {
            super(radius, Ints.constant(height));
        }

        @Override
        void grow(Growth growth, Tip tip, int height, int radius, int offset) {
            int layers = tip.isWide ? height : 1 + growth.random.nextInt(2);
            for (int y = offset; y >= offset - layers; y--)
                this.placeLayer(growth, tip.pos, radius + tip.radius + 1 - y, y, tip.isWide);
        }
    }

    static final class GiantPine extends Giant {

        GiantPine(Ints height) {
            super(0, height);
        }

        @Override
        void grow(Growth growth, Tip tip, int height, int radius, int offset) {
            int last = 0;
            for (int y = offset - height; y <= offset; y++) {
                int smooth = radius + tip.radius + Mth.floor((float) -y / height * 3.5F);
                boolean isJagged = y < 0 && smooth == last && (tip.pos.y + y & 1) == 0;
                this.placeLayer(growth, tip.pos.up(y), isJagged ? smooth + 1 : smooth, 0, tip.isWide);
                last = smooth;
            }
        }
    }

    /** {@code spruce_foliage_placer}: layers that get wider and start over. */
    static final class Spruce extends Crown {

        private final Ints bareTrunk;

        Spruce(Ints radius, Ints offset, Ints bareTrunk) {
            super(radius, offset, null);
            this.bareTrunk = bareTrunk;
        }

        @Override
        int height(Random random, int treeHeight) {
            return Math.max(4, treeHeight - this.bareTrunk.draw(random));
        }

        @Override
        void grow(Growth growth, Tip tip, int height, int radius, int offset) {
            int current = growth.random.nextInt(2);
            int widest = 1;
            int narrowest = 0;
            for (int y = offset; y >= -height; y--) {
                this.placeLayer(growth, tip.pos, current, y, tip.isWide);
                if (current < widest) {
                    current++;
                    continue;
                }
                current = narrowest;
                narrowest = 1;
                widest = Math.min(widest + 1, radius + tip.radius);
            }
        }

        @Override
        boolean isGap(Random random, int dx, int y, int dz, int radius, boolean isWide) {
            return isCorner(dx, dz, radius) && radius > 0;
        }
    }

    /** {@code pine_foliage_placer}: only the top of the trunk has leaves. */
    static final class Pine extends Crown {

        Pine(int radius, int offset, Ints height) {
            super(Ints.constant(radius), Ints.constant(offset), height);
        }

        @Override
        int radius(Random random, int trunkHeight) {
            return super.radius(random, trunkHeight) + random.nextInt(Math.max(trunkHeight + 1, 1));
        }

        @Override
        void grow(Growth growth, Tip tip, int height, int radius, int offset) {
            int current = 0;
            for (int y = offset; y >= offset - height; y--) {
                this.placeLayer(growth, tip.pos, current, y, tip.isWide);
                if (current >= 1 && y == offset - height + 1) current--;
                else if (current < radius + tip.radius) current++;
            }
        }

        @Override
        boolean isGap(Random random, int dx, int y, int dz, int radius, boolean isWide) {
            return isCorner(dx, dz, radius) && radius > 0;
        }
    }

    /** {@code random_spread_foliage_placer}: so many tries around the tip. */
    static final class Scattered extends Crown {

        private final int tries;

        Scattered(int radius, int height, int tries) {
            super(Ints.constant(radius), Ints.constant(0), Ints.constant(height));
            this.tries = tries;
        }

        @Override
        void grow(Growth growth, Tip tip, int height, int radius, int offset) {
            Random random = growth.random;
            for (int i = 0; i < this.tries; i++) {
                int x = random.nextInt(radius) - random.nextInt(radius);
                int y = random.nextInt(height) - random.nextInt(height);
                growth.placeLeaf(tip.pos.add(x, y, random.nextInt(radius) - random.nextInt(radius)));
            }
        }

        @Override
        boolean isGap(Random random, int dx, int y, int dz, int radius, boolean isWide) {
            return false;
        }
    }

    /** A wide crown with leaves that hang from its edge. */
    static final class Cherry extends Crown {

        private static final float HOLE = 0.25F;
        private static final float HANGING = 0.16666667F;
        private static final float HANGING_LONGER = 0.33333334F;

        Cherry(int radius, int height) {
            super(Ints.constant(radius), Ints.constant(0), Ints.constant(height));
        }

        @Override
        void grow(Growth growth, Tip tip, int height, int radius, int offset) {
            Pos center = tip.pos.up(offset);
            int widest = radius + tip.radius - 1;
            this.placeLayer(growth, center, widest - 2, height - 3, tip.isWide);
            this.placeLayer(growth, center, widest - 1, height - 4, tip.isWide);
            for (int y = height - 5; y >= 0; y--) this.placeLayer(growth, center, widest, y, tip.isWide);
            this.placeHangingLayer(growth, center, widest, -1, tip.isWide);
            this.placeHangingLayer(growth, center, widest - 1, -2, tip.isWide);
        }

        private void placeHangingLayer(Growth growth, Pos center, int radius, int y, boolean isWide) {
            this.placeLayer(growth, center, radius, y, isWide);
            int wider = isWide ? 1 : 0;
            Pos log = center.down();
            for (Dir along : Dir.HORIZONTAL) {
                Dir edge = along.clockwise();
                int toEdge = edge.x + edge.z > 0 ? radius + wider : radius;
                Pos pos = center.up(y - 1)
                    .step(edge, toEdge)
                    .step(along, -radius);
                for (int i = -radius; i < radius + wider; i++, pos = pos.step(along)) {
                    boolean isHanging = growth.leaves.contains(pos.up()) && placeHanging(growth, log, pos, HANGING);
                    if (isHanging) placeHanging(growth, log, pos.down(), HANGING_LONGER);
                }
            }
        }

        private static boolean placeHanging(Growth growth, Pos log, Pos pos, float chance) {
            return pos.manhattan(log) < 7 && growth.random.nextFloat() <= chance && growth.placeLeaf(pos);
        }

        @Override
        boolean isGap(Random random, int dx, int y, int dz, int radius, boolean isWide) {
            if (y == -1 && (dx == radius || dz == radius) && random.nextFloat() < HOLE) return true;
            boolean isCorner = isCorner(dx, dz, radius);
            if (radius <= 2) return isCorner && random.nextFloat() < HOLE;
            return isCorner || dx + dz > radius * 2 - 2 && random.nextFloat() < HOLE;
        }
    }

    /** {@code poplar_foliage_placer}: layers in the shape of a rhombus, with logs inside of one of them. */
    static final class Poplar extends Crown {

        private final float holeChance;

        Poplar(Ints radius, Ints height, float holeChance) {
            super(radius, Ints.constant(0), height);
            this.holeChance = holeChance;
        }

        @Override
        void grow(Growth growth, Tip tip, int height, int radius, int offset) {
            Pos center = tip.pos.up(offset);
            int widest = radius + tip.radius - 1;
            boolean isFlipped = growth.random.nextBoolean();
            this.placeLayer(growth, center, widest - 2, height - 1, height, isFlipped);
            this.placeLayer(growth, center, widest - 1, height - 2, height, isFlipped);
            this.placeLayer(growth, center, widest - 1, height - 3, height, isFlipped);
            for (int y = height - 4; y >= 1; y--) this.placeLayer(growth, center, widest, y, height, isFlipped);
            this.placeLogs(growth, center, widest, height - 4, height, isFlipped);
            this.placeLayer(growth, center, widest - 1, 0, height, isFlipped);
            this.placeLayer(growth, center, Mth.clamp(widest - 2, 1, 2), -1, height, isFlipped);
        }

        private void placeLayer(Growth growth, Pos center, int radius, int y, int height, boolean isFlipped) {
            boolean isTop = isTop(y, height);
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
                if (isTop && (Math.abs(x) == radius || Math.abs(z) == radius)) continue;
                int hole = growth.random.nextFloat() <= this.holeChance ? 1 : 0;
                if (isInRhombus(x, z, radius, isTop, isFlipped, hole)) growth.placeLeaf(center.add(x, y, z));
            }
        }

        private void placeLogs(Growth growth, Pos center, int radius, int y, int height, boolean isFlipped) {
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
                boolean isInside = z == 0 && radius - Math.abs(x) >= 4 || x == 0 && radius - Math.abs(z) >= 4;
                if (!isInside || !isInRhombus(x, z, radius, isTop(y, height), isFlipped, 2)) continue;
                Pos pos = center.add(x, y, z);
                if (growth.area.get(pos) != growth.tree.leaves) continue;
                growth.set(growth.leaves, pos, growth.tree.log.with("axis", z == 0 ? "x" : "z"));
            }
        }

        private static boolean isTop(int y, int height) {
            return y == height - 1 || y == height - 2;
        }

        private static boolean isInRhombus(int x, int z, int radius, boolean isTop, boolean isFlipped, int hole) {
            boolean isNarrow = isFlipped ? x > 0 && z > 0 || x < 0 && z < 0 : x > 0 && z < 0 || x < 0 && z > 0;
            int cut = isNarrow ? radius - 1 : isTop ? radius + 1 : radius;
            return Math.abs(x) + Math.abs(z) <= radius * 2 - cut - hole;
        }

        @Override
        boolean isGap(Random random, int dx, int y, int dz, int radius, boolean isWide) {
            throw new IllegalStateException();
        }
    }
}
