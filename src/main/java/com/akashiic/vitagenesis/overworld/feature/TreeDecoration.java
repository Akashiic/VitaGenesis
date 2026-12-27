package com.akashiic.vitagenesis.overworld.feature;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** The {@code TreeDecorator}s of 26.4. */
interface TreeDecoration {

    void place(Decorating tree);

    /** The sides in the order in which vines are tried. */
    Dir[] VINE_SIDES = { Dir.WEST, Dir.EAST, Dir.NORTH, Dir.SOUTH };

    TreeDecoration TRUNK_VINES = tree -> {
        for (Pos log : tree.logs) for (Dir side : VINE_SIDES) {
            if (tree.random.nextInt(3) == 0) continue;
            Pos pos = log.step(side);
            if (tree.area.isAir(pos)) tree.set(pos, Vines.on(side.opposite()));
        }
    };

    static TreeDecoration leafVines(float chance) {
        return tree -> {
            for (Pos leaf : tree.leaves) for (Dir side : VINE_SIDES) {
                if (tree.random.nextFloat() >= chance) continue;
                Pos pos = leaf.step(side);
                for (int left = 5; left > 0 && tree.area.isAir(pos); left--, pos = pos.down())
                    tree.set(pos, Vines.on(side.opposite()));
            }
        };
    }

    /** {@code place_on_ground}. */
    static TreeDecoration around(int tries, int radius, int height, Pick pick) {
        return tree -> {
            List<Pos> base = tree.base();
            if (base.isEmpty()) return;
            Pos first = base.get(0);
            int minX = first.x;
            int maxX = first.x;
            int minZ = first.z;
            int maxZ = first.z;
            for (Pos pos : base) {
                minX = Math.min(minX, pos.x);
                maxX = Math.max(maxX, pos.x);
                minZ = Math.min(minZ, pos.z);
                maxZ = Math.max(maxZ, pos.z);
            }
            Ints x = Ints.uniform(minX - radius, maxX + radius);
            Ints y = Ints.uniform(first.y - height, first.y + height);
            Ints z = Ints.uniform(minZ - radius, maxZ + radius);
            for (int i = 0; i < tries; i++) {
                int atX = x.draw(tree.random);
                int atY = y.draw(tree.random);
                Pos above = new Pos(atX, atY + 1, z.draw(tree.random));
                State old = tree.area.get(above);
                if (!old.isAir() && old.kind.rule != BlockRule.VINE) continue;
                if (!tree.area.has(Traits.OPAQUE, above.down())) continue;
                if (tree.area.height(Surface.MOTION_BLOCKING_NO_LEAVES, above.x, above.z) > above.y) continue;
                tree.set(above, pick.pick(tree.area, tree.random, above));
            }
        };
    }

    /** {@code alter_ground}, which spreads podzol. */
    static TreeDecoration podzol() {
        State podzol = State.of("podzol");
        return tree -> {
            for (Pos pos : tree.base()) {
                spread(tree, pos.add(-1, 0, -1), podzol);
                spread(tree, pos.add(2, 0, -1), podzol);
                spread(tree, pos.add(-1, 0, 2), podzol);
                spread(tree, pos.add(2, 0, 2), podzol);
                for (int i = 0; i < 5; i++) {
                    int at = tree.random.nextInt(64);
                    int x = at % 8;
                    int z = at / 8;
                    if (x == 0 || x == 7 || z == 0 || z == 7) spread(tree, pos.add(x - 3, 0, z - 3), podzol);
                }
            }
        };
    }

    static void spread(Decorating tree, Pos center, State state) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            if (Math.abs(x) == 2 && Math.abs(z) == 2) continue;
            for (int y = 2; y >= -3; y--) {
                Pos pos = center.add(x, y, z);
                if (tree.area.has(Traits.BENEATH_TREE_PODZOL_REPLACEABLE, pos)) {
                    tree.set(pos, state);
                    break;
                }
                if (y < 0 && !tree.area.isAir(pos)) break;
            }
        }
    }

    /** {@code attached_to_leaves}, below them and with space around each. */
    static TreeDecoration hanging(float chance, int apart, int space, Pick pick) {
        return tree -> {
            Set<Pos> taken = new HashSet<>();
            for (Pos leaf : Features.shuffled(tree.random, tree.leaves.toArray(new Pos[0]))) {
                // the game draws one of the directions, of which there is one
                tree.random.nextInt(1);
                Pos pos = leaf.down();
                if (taken.contains(pos) || tree.random.nextFloat() >= chance) continue;
                boolean isFree = true;
                for (int i = 0; i < space && isFree; i++) isFree = tree.area.isAir(pos.up(-i));
                if (!isFree) continue;
                taken.addAll(Pos.box(pos.add(-apart, 0, -apart), pos.add(apart, 0, apart)));
                tree.set(pos, pick.pick(tree.area, tree.random, pos));
            }
        };
    }

    /** {@code attached_to_logs}, on top of them. */
    static TreeDecoration onTop(float chance, Pick pick) {
        return tree -> {
            for (Pos log : Features.shuffled(tree.random, tree.logs.toArray(new Pos[0]))) {
                tree.random.nextInt(1);
                Pos pos = log.up();
                if (tree.random.nextFloat() <= chance && tree.area.isAir(pos))
                    tree.set(pos, pick.pick(tree.area, tree.random, pos));
            }
        };
    }

    /** A nest that faces south, below the leaves. */
    static TreeDecoration beeNest(float chance) {
        State nest = State.of("bee_nest[facing=south]");
        Dir[] sides = { Dir.EAST, Dir.SOUTH, Dir.WEST };
        return tree -> {
            Random random = tree.random;
            if (tree.logs.isEmpty() || random.nextFloat() >= chance) return;
            int lowest = tree.logs.get(0).y;
            int highest = tree.logs.get(tree.logs.size() - 1).y;
            int y = tree.leaves.isEmpty() ? Math.min(lowest + 1 + random.nextInt(3), highest)
                : Math.max(tree.leaves.get(0).y - 1, lowest + 1);
            List<Pos> places = new ArrayList<>();
            for (Pos log : tree.logs) if (log.y == y) for (Dir side : sides) places.add(log.step(side));
            if (places.isEmpty()) return;
            Features.shuffle(random, places);
            for (Pos pos : places) {
                if (!tree.area.isAir(pos) || !tree.area.isAir(pos.step(Dir.SOUTH))) continue;
                tree.set(pos, nest);
                // how long each of the bees has been inside, which the world decides again
                if (tree.area.get(pos) == nest)
                    for (int bees = 2 + random.nextInt(2); bees > 0; bees--) random.nextInt(599);
                return;
            }
        };
    }

    static TreeDecoration cocoa(float chance) {
        State cocoa = State.of("cocoa");
        return tree -> {
            Random random = tree.random;
            if (random.nextFloat() >= chance || tree.logs.isEmpty()) return;
            int lowest = tree.logs.get(0).y;
            for (Pos log : tree.logs) {
                if (log.y - lowest > 2) break;
                for (Dir facing : Dir.HORIZONTAL) {
                    if (random.nextFloat() > 0.25F) continue;
                    Pos pos = log.step(facing.opposite());
                    if (tree.area.isAir(pos)) tree.set(
                        pos,
                        cocoa.with("age", Integer.toString(random.nextInt(3)))
                            .with("facing", facing.id));
                }
            }
        };
    }

    /** One log that has logs on all of its sides. */
    static TreeDecoration creakingHeart() {
        State heart = State.of("creaking_heart[creaking_heart_state=dormant,natural=true]");
        return tree -> {
            if (tree.logs.isEmpty()) return;
            // the chance is 1, but it is drawn
            tree.random.nextFloat();
            for (Pos log : Features.shuffled(tree.random, tree.logs.toArray(new Pos[0]))) {
                boolean isInside = true;
                for (Dir dir : Dir.ALL) isInside &= tree.area.has(Traits.LOGS, log.step(dir));
                if (!isInside) continue;
                tree.set(log, heart);
                return;
            }
        };
    }

    static TreeDecoration paleMoss(float onLeaves, float onLogs, float onGround, Feature patch) {
        return tree -> {
            List<Pos> logs = Features.shuffled(tree.random, tree.logs.toArray(new Pos[0]));
            if (logs.isEmpty()) return;
            Pos lowest = logs.get(0);
            for (Pos log : logs) if (log.y < lowest.y) lowest = log;
            if (tree.random.nextFloat() < onGround) patch.place(tree.area, tree.random, lowest.up());
            for (Pos log : tree.logs) if (tree.random.nextFloat() < onLogs) hangMoss(tree, log.down());
            for (Pos leaf : tree.leaves) if (tree.random.nextFloat() < onLeaves) hangMoss(tree, leaf.down());
        };
    }

    static void hangMoss(Decorating tree, Pos from) {
        if (!tree.area.isAir(from)) return;
        State moss = State.of("pale_hanging_moss[tip=false]");
        Pos pos = from;
        for (; tree.area.isAir(pos.down()) && tree.random.nextFloat() >= 0.5F; pos = pos.down()) tree.set(pos, moss);
        tree.set(pos, moss.with("tip", true));
    }

    /** On the lower logs of a standing tree, or along a fallen one. */
    static TreeDecoration shelfMushrooms(float chance) {
        return tree -> {
            Random random = tree.random;
            if (random.nextFloat() >= chance || tree.logs.isEmpty()) return;
            Pos first = tree.logs.get(0);
            Pos last = tree.logs.get(tree.logs.size() - 1);
            if (first.y == last.y) {
                Dir[] sides = first.x != last.x ? new Dir[] { Dir.NORTH, Dir.SOUTH } : new Dir[] { Dir.EAST, Dir.WEST };
                for (Pos log : tree.logs) for (Dir side : sides) {
                    if (random.nextFloat() > 0.25F) continue;
                    Pos pos = log.step(side);
                    if (canHoldShelf(tree, pos) && !hasShelfBeside(tree, pos) && !hasShelfBeside(tree, log))
                        placeShelf(tree, pos, side);
                }
                return;
            }
            Dir one = Dir.randomHorizontal(random);
            Dir[] sides = { one, one.clockwise() };
            for (Pos log : tree.logs) {
                if (log.y <= first.y || log.y > first.y + 4) continue;
                for (Dir side : sides) {
                    if (random.nextFloat() > 0.25F) continue;
                    Pos pos = log.step(side);
                    if (!canHoldShelf(tree, pos) || isShelf(tree, pos.down())) continue;
                    placeShelf(tree, pos, side);
                    break;
                }
            }
        };
    }

    static void placeShelf(Decorating tree, Pos pos, Dir facing) {
        tree.set(
            pos,
            State.of("shelf_mushroom")
                .with("age", Integer.toString(tree.random.nextInt(2)))
                .with("facing", facing.id));
    }

    static boolean canHoldShelf(Decorating tree, Pos pos) {
        if (!tree.area.has(Traits.REPLACEABLE, pos) || isWater(tree, pos)) return false;
        for (Dir dir : Dir.HORIZONTAL) if (isWater(tree, pos.step(dir))) return false;
        return true;
    }

    static boolean isWater(Decorating tree, Pos pos) {
        return tree.area.get(pos).kind.name.equals("water");
    }

    static boolean isShelf(Decorating tree, Pos pos) {
        return tree.area.get(pos).kind.rule == BlockRule.SHELF_MUSHROOM;
    }

    static boolean hasShelfBeside(Decorating tree, Pos pos) {
        for (Dir dir : Dir.HORIZONTAL) if (isShelf(tree, pos.step(dir))) return true;
        return false;
    }
}
