package com.akashiic.vitagenesis.overworld.feature;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** The features of 26.4 that are not trees; {@link SurfaceFeatures} has their numbers. */
final class Features {

    private Features() {}

    /** {@code simple_block}: a plant of one block or two. */
    static Feature plant(Pick pick) {
        return (area, random, pos) -> {
            State state = pick.pick(area, random, pos);
            if (state == null || !state.kind.rule.survives(state, area, pos)) return false;
            switch (state.kind.rule) {
                case DOUBLE_PLANT, TALL_SEAGRASS -> {
                    State above = area.get(pos.up());
                    boolean sameFluid = state.has(Traits.WATER) ? above.has(Traits.WATER)
                        : !above.has(Traits.WATER | Traits.LIQUID);
                    if (!above.isAir() && !(sameFluid && above.has(Traits.REPLACEABLE))) return false;
                    area.set(pos, state.with("half", "lower"));
                    area.set(pos.up(), state.with("half", "upper"));
                }
                case MOSSY_CARPET -> MossyCarpet.place(area, pos);
                default -> area.set(pos, state);
            }
            return true;
        };
    }

    static Feature plant(String state) {
        return plant(Pick.just(state));
    }

    /**
     * {@code block_column}: layers on top of each other, as far as there is space.
     *
     * @param keepsTip whether the lowest layer gets shorter first when there is not enough
     */
    static Feature column(Check space, boolean keepsTip, Layer... layers) {
        return (area, random, pos) -> {
            int[] heights = new int[layers.length];
            int total = 0;
            for (int i = 0; i < layers.length; i++) total += heights[i] = layers[i].height.draw(random);
            if (total == 0) return false;
            int free = 0;
            while (free < total && space.test(area, pos.up(free + 1))) free++;
            int excess = total - free;
            for (int n = 0; n < layers.length && excess > 0; n++) {
                int i = keepsTip ? n : layers.length - 1 - n;
                int cut = Math.min(heights[i], excess);
                heights[i] -= cut;
                excess -= cut;
            }
            Pos at = pos;
            for (int i = 0; i < layers.length; i++) for (int n = 0; n < heights[i]; n++) {
                area.set(at, layers[i].pick.pick(area, random, at));
                at = at.up();
            }
            return true;
        };
    }

    static Layer layer(Ints height, Pick pick) {
        return new Layer(height, pick);
    }

    static final class Layer {

        private final Ints height;
        private final Pick pick;

        private Layer(Ints height, Pick pick) {
            this.height = height;
            this.pick = pick;
        }
    }

    /** {@code random_boolean_selector}. */
    static Feature either(Feature yes, Feature no) {
        return (area, random, pos) -> (random.nextBoolean() ? yes : no).place(area, random, pos);
    }

    /** {@code simple_random_selector}. */
    static Feature anyOf(Feature... features) {
        return (area, random, pos) -> features[random.nextInt(features.length)].place(area, random, pos);
    }

    /** {@code weighted_random_selector}. */
    static Feature weighted(Weighted<Feature> features) {
        return (area, random, pos) -> features.draw(random)
            .place(area, random, pos);
    }

    /** {@code overlay}: one after the other, at the same place. */
    static Feature together(Feature... features) {
        return (area, random, pos) -> {
            boolean placed = false;
            for (Feature feature : features) placed |= feature.place(area, random, pos);
            return placed;
        };
    }

    /** {@code random_selector}: each in turn has its chance, and what is left goes to the last. */
    static Chances chance(float chance, Feature feature) {
        return new Chances().chance(chance, feature);
    }

    static final class Chances {

        private final List<Feature> features = new ArrayList<>();
        private float[] chances = new float[0];

        Chances chance(float chance, Feature feature) {
            this.chances = Arrays.copyOf(this.chances, this.chances.length + 1);
            this.chances[this.chances.length - 1] = chance;
            this.features.add(feature);
            return this;
        }

        Feature orElse(Feature last) {
            float[] chances = this.chances;
            return (area, random, pos) -> {
                for (int i = 0; i < chances.length; i++)
                    if (random.nextFloat() < chances[i]) return this.features.get(i)
                        .place(area, random, pos);
                return last.place(area, random, pos);
            };
        }
    }

    /** {@code disk}: replaces the ground in a circle. */
    static Feature disk(Pick pick, Ints radius, int halfHeight, String... ground) {
        Check target = Check.is(ground);
        return (area, random, origin) -> {
            int r = radius.draw(random);
            boolean placed = false;
            for (int z = -r; z <= r; z++) for (int x = -r; x <= r; x++) {
                if (x * x + z * z > r * r) continue;
                for (int y = halfHeight; y >= -halfHeight; y--) {
                    Pos pos = origin.add(x, y, z);
                    if (!target.test(area, pos)) continue;
                    State state = pick.pick(area, random, pos);
                    if (state == null) continue;
                    area.set(pos, state);
                    placed = true;
                }
            }
            return placed;
        };
    }

    /** {@code block_pile}: hay, melons and the like in a village. */
    static Feature pile(Pick pick) {
        State path = State.of("dirt_path");
        return (area, random, origin) -> {
            if (origin.y < area.minY + 5) return false;
            int rx = 2 + random.nextInt(2);
            int rz = 2 + random.nextInt(2);
            for (int z = -rz; z <= rz; z++) for (int y = 0; y <= 1; y++) for (int x = -rx; x <= rx; x++) {
                if (x * x + z * z > random.nextFloat() * 10.0F - random.nextFloat() * 6.0F
                    && random.nextFloat() >= 0.031D) continue;
                Pos pos = origin.add(x, y, z);
                if (!area.isAir(pos)) continue;
                State below = area.get(pos.down());
                if (below == path ? random.nextBoolean() : below.has(Traits.STURDY_TOP))
                    area.set(pos, pick.pick(area, random, pos));
            }
            return true;
        };
    }

    /** {@code block_blob}: a boulder that sinks to the ground. */
    static Feature boulder(String block, long ground) {
        State state = State.of(block);
        return (area, random, pos) -> {
            Pos origin = pos;
            while (origin.y > area.minY + 3 && !area.has(ground, origin.down())) origin = origin.down();
            if (origin.y <= area.minY + 3) return false;
            for (int n = 0; n < 3; n++) {
                int rx = random.nextInt(2);
                int ry = random.nextInt(2);
                int rz = random.nextInt(2);
                float radius = (rx + ry + rz) * 0.333F + 0.5F;
                for (int z = -rz; z <= rz; z++) for (int y = -ry; y <= ry; y++) for (int x = -rx; x <= rx; x++)
                    if ((double) (x * x + y * y + z * z) <= radius * radius) area.set(origin.add(x, y, z), state);
                int dx = random.nextInt(2) - 1;
                int dy = -random.nextInt(2);
                origin = origin.add(dx, dy, random.nextInt(2) - 1);
            }
            return true;
        };
    }

    /** {@code vines}: one on the first side that holds it. */
    static final Feature VINES = (area, random, pos) -> {
        if (!area.isAir(pos)) return false;
        for (Dir side : Dir.ALL) if (side != Dir.DOWN && Vines.holds(area, pos.step(side), side)) {
            area.set(pos, Vines.on(side));
            return true;
        }
        return false;
    };

    /** {@code bamboo}. */
    static Feature bamboo(float podzolChance) {
        State stem = State.of("bamboo[age=1]");
        State podzol = State.of("podzol");
        return (area, random, origin) -> {
            if (!area.isAir(origin)) return false;
            if (!stem.kind.rule.survives(stem, area, origin)) return true;
            int height = random.nextInt(12) + 5;
            if (random.nextFloat() < podzolChance) {
                int r = random.nextInt(4) + 1;
                for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                    if (x * x + z * z > r * r) continue;
                    int y = area.height(Surface.WORLD_SURFACE, origin.x + x, origin.z + z) - 1;
                    Pos pos = new Pos(origin.x + x, y, origin.z + z);
                    if (area.has(Traits.BENEATH_BAMBOO_PODZOL_REPLACEABLE, pos)) area.set(pos, podzol);
                }
            }
            Pos top = origin;
            for (int i = 0; i < height && area.isAir(top); i++, top = top.up()) area.set(top, stem);
            if (top.y - origin.y < 3) return true;
            State leafy = stem.with("leaves", "large");
            area.set(top, leafy.with("stage", "1"));
            area.set(top.down(), leafy);
            area.set(top.up(-2), stem.with("leaves", "small"));
            return true;
        };
    }

    /** {@code coral_tree}. */
    static Feature coralTree(Feature coral) {
        return (area, random, origin) -> {
            Pos top = origin;
            for (int left = random.nextInt(3) + 1; left > 0; left--, top = top.up())
                if (!coral.place(area, random, top)) return true;
            int branches = random.nextInt(3) + 2;
            List<Dir> sides = shuffled(random, Dir.HORIZONTAL);
            for (Dir side : sides.subList(0, branches)) {
                Pos pos = top.step(side);
                int height = random.nextInt(5) + 2;
                int straight = 0;
                for (int i = 0; i < height && coral.place(area, random, pos); i++) {
                    straight++;
                    pos = pos.up();
                    if (i == 0 || straight >= 2 && random.nextFloat() < 0.25F) {
                        pos = pos.step(side);
                        straight = 0;
                    }
                }
            }
            return true;
        };
    }

    /** {@code coral_claw}. */
    static Feature coralClaw(Feature coral) {
        return (area, random, origin) -> {
            if (!coral.place(area, random, origin)) return false;
            Dir claw = Dir.randomHorizontal(random);
            int branches = random.nextInt(2) + 2;
            List<Dir> sides = shuffled(
                random,
                claw,
                claw.clockwise(),
                claw.clockwise()
                    .opposite());
            for (Dir side : sides.subList(0, branches)) {
                int sideways = random.nextInt(2) + 1;
                Pos pos = origin.step(side);
                Dir segment = claw;
                int forward;
                if (side == claw) forward = random.nextInt(3) + 2;
                else {
                    pos = pos.up();
                    segment = random.nextInt(2) == 0 ? side : Dir.UP;
                    forward = random.nextInt(3) + 3;
                }
                for (int i = 0; i < sideways && coral.place(area, random, pos); i++) pos = pos.step(segment);
                pos = pos.step(segment.opposite())
                    .up();
                for (int i = 0; i < forward; i++) {
                    pos = pos.step(claw);
                    if (!coral.place(area, random, pos)) break;
                    if (random.nextFloat() < 0.25F) pos = pos.up();
                }
            }
            return true;
        };
    }

    /** {@code Util.shuffledCopy}, which goes from the end to the start. */
    @SafeVarargs
    static <T> List<T> shuffled(Random random, T... values) {
        List<T> list = new ArrayList<>(Arrays.asList(values));
        shuffle(random, list);
        return list;
    }

    static <T> void shuffle(Random random, List<T> list) {
        for (int i = list.size(); i > 1; i--) {
            int other = random.nextInt(i);
            list.set(i - 1, list.set(other, list.get(i - 1)));
        }
    }
}
