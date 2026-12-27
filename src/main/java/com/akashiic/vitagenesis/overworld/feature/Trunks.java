package com.akashiic.vitagenesis.overworld.feature;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.akashiic.vitagenesis.noise.Mth;
import com.akashiic.vitagenesis.noise.Sine;
import com.akashiic.vitagenesis.overworld.feature.Tree.Tip;
import com.akashiic.vitagenesis.overworld.feature.Tree.Trunk;

/** The {@code TrunkPlacer}s of 26.4. */
final class Trunks {

    private Trunks() {}

    static final Trunk STRAIGHT = (growth, height, foot) -> {
        growth.placeSoil(foot.down());
        for (int y = 0; y < height; y++) growth.placeLog(foot.up(y));
        return Collections.singletonList(new Tip(foot.up(height)));
    };

    /** Of 2 x 2. */
    static final Trunk GIANT = (growth, height, foot) -> {
        placeWideSoil(growth, foot.down());
        for (int y = 0; y < height; y++) {
            placeThickLog(growth, foot.up(y));
            if (y == height - 1) continue;
            placeThickLog(growth, foot.add(1, y, 0));
            placeThickLog(growth, foot.add(1, y, 1));
            placeThickLog(growth, foot.add(0, y, 1));
        }
        return Collections.singletonList(new Tip(foot.up(height), 0, true));
    };

    /** The giant one with branches. */
    static final Trunk JUNGLE = (growth, height, foot) -> {
        Random random = growth.random;
        List<Tip> tips = new ArrayList<>(GIANT.grow(growth, height, foot));
        for (int y = height - 2 - random.nextInt(4); y > height / 2; y -= 2 + random.nextInt(4)) {
            float angle = random.nextFloat() * (float) (Math.PI * 2);
            int x = 0;
            int z = 0;
            for (int n = 0; n < 5; n++) {
                x = (int) (1.5F + Sine.cos(angle) * n);
                z = (int) (1.5F + Sine.sin(angle) * n);
                growth.placeLog(foot.add(x, y - 3 + n / 2, z));
            }
            tips.add(new Tip(foot.add(x, y, z), -2, false));
        }
        return tips;
    };

    /** Leans to a side near the top, with short logs around it that hold leaves. */
    static final Trunk DARK_OAK = (growth, height, foot) -> {
        Random random = growth.random;
        placeWideSoil(growth, foot.down());
        Dir lean = Dir.randomHorizontal(random);
        int leanFrom = height - random.nextInt(4);
        int leanSteps = 2 - random.nextInt(3);
        Pos corner = foot;
        for (int y = 0; y < height; y++) {
            if (y >= leanFrom && leanSteps > 0) {
                corner = corner.step(lean);
                leanSteps--;
            }
            Pos pos = corner.up(y);
            if (!growth.area.has(Traits.AIR | Traits.LEAVES, pos)) continue;
            growth.placeLog(pos);
            growth.placeLog(pos.add(1, 0, 0));
            growth.placeLog(pos.add(0, 0, 1));
            growth.placeLog(pos.add(1, 0, 1));
        }
        List<Tip> tips = new ArrayList<>();
        tips.add(new Tip(corner.up(height - 1), 0, true));
        for (int x = -1; x <= 2; x++) for (int z = -1; z <= 2; z++) {
            boolean inTrunk = x >= 0 && x <= 1 && z >= 0 && z <= 1;
            if (inTrunk || random.nextInt(3) > 0) continue;
            int length = random.nextInt(3) + 2;
            Pos top = foot.add(x, height - 1, z);
            for (int n = 1; n <= length; n++) growth.placeLog(top.up(-n));
            tips.add(new Tip(top));
        }
        return tips;
    };

    /** The acacia, which leans and may have a branch to another side. */
    static final Trunk FORKING = (growth, height, foot) -> {
        Random random = growth.random;
        growth.placeSoil(foot.down());
        List<Tip> tips = new ArrayList<>();
        Dir lean = Dir.randomHorizontal(random);
        int leanFrom = height - random.nextInt(4) - 1;
        int leanSteps = 3 - random.nextInt(3);
        Pos column = foot;
        Pos top = null;
        for (int y = 0; y < height; y++) {
            if (y >= leanFrom && leanSteps > 0) {
                column = column.step(lean);
                leanSteps--;
            }
            if (growth.placeLog(column.up(y))) top = column.up(y + 1);
        }
        // the crown is over the last column, even if the last log is not
        if (top != null) tips.add(new Tip(new Pos(column.x, top.y, column.z), 1, false));
        Dir branch = Dir.randomHorizontal(random);
        if (branch == lean) return tips;
        int y = leanFrom - random.nextInt(2) - 1;
        column = foot;
        top = null;
        for (int steps = 1 + random.nextInt(3); y < height && steps > 0; steps--, y++) {
            if (y < 1) continue;
            column = column.step(branch);
            if (growth.placeLog(column.up(y))) top = column.up(y + 1);
        }
        if (top != null) tips.add(new Tip(new Pos(column.x, top.y, column.z)));
        return tips;
    };

    static Trunk poplar(int above, Ints branches) {
        return (growth, height, foot) -> {
            Random random = growth.random;
            growth.placeSoil(foot.down());
            int crownFrom = height - above;
            for (int y = 0; y < height; y++) {
                growth.placeLog(foot.up(y));
                // the game shuffles them at every height
                List<Dir> sides = Features.shuffled(random, Dir.ALL);
                if (y != crownFrom - 1) continue;
                sides.removeIf(side -> !side.isHorizontal());
                for (Dir side : sides.subList(0, branches.draw(random))) growth.placeLog(
                    foot.up(y)
                        .step(side),
                    side.axis());
            }
            return Collections.singletonList(new Tip(foot.up(crownFrom)));
        };
    }

    /**
     * One, two or three branches that rise to the same height.
     *
     * @param start the height at which the branches leave, and {@code end} that of their ends, both from the top
     */
    static Trunk cherry(Ints count, Ints length, int startMin, int startMax, Ints end) {
        Ints firstStart = Ints.uniform(startMin, startMax);
        Ints secondStart = Ints.uniform(startMin, startMax - 1);
        return (growth, height, foot) -> {
            Random random = growth.random;
            growth.placeSoil(foot.down());
            int first = Math.max(0, height - 1 + firstStart.draw(random));
            int second = Math.max(0, height - 1 + secondStart.draw(random));
            if (second >= first) second++;
            int branches = count.draw(random);
            int trunk = branches == 3 ? height : (branches == 2 ? Math.max(first, second) : first) + 1;
            for (int y = 0; y < trunk; y++) growth.placeLog(foot.up(y));
            List<Tip> tips = new ArrayList<>();
            if (branches == 3) tips.add(new Tip(foot.up(trunk)));
            Dir side = Dir.randomHorizontal(random);
            tips.add(placeBranch(growth, height, foot, side, first, first < trunk - 1, length, end));
            if (branches >= 2)
                tips.add(placeBranch(growth, height, foot, side.opposite(), second, second < trunk - 1, length, end));
            return tips;
        };
    }

    private static Tip placeBranch(Growth growth, int height, Pos foot, Dir side, int start, boolean trunkGoesOn,
        Ints lengths, Ints ends) {
        Random random = growth.random;
        int endY = height - 1 + ends.draw(random);
        boolean isLonger = trunkGoesOn || endY < start;
        int length = lengths.draw(random) + (isLonger ? 1 : 0);
        Pos end = foot.step(side, length)
            .up(endY);
        Pos pos = foot.up(start);
        for (int i = 0; i < (isLonger ? 2 : 1); i++) {
            pos = pos.step(side);
            growth.placeLog(pos, side.axis());
        }
        Dir vertical = end.y > pos.y ? Dir.UP : Dir.DOWN;
        for (int left = pos.manhattan(end); left != 0; left = pos.manhattan(end)) {
            boolean goesUp = random.nextFloat() < (float) Math.abs(end.y - pos.y) / left;
            pos = pos.step(goesUp ? vertical : side);
            growth.placeLog(pos, goesUp ? "y" : side.axis());
        }
        return new Tip(end.up());
    }

    /** The mangrove, with branches that rise as they go out. */
    static Trunk branching(Ints steps, float chance, Ints length) {
        return (growth, height, foot) -> {
            Random random = growth.random;
            List<Tip> tips = new ArrayList<>();
            for (int y = 0; y < height; y++) {
                if (growth.placeLog(foot.up(y)) && y < height - 1 && random.nextFloat() < chance) {
                    Dir side = Dir.randomHorizontal(random);
                    int first = length.draw(random);
                    int start = Math.max(0, first - length.draw(random) - 1);
                    placeRisingBranch(growth, height, foot.up(y), side, start, steps.draw(random), tips);
                }
                if (y == height - 1) tips.add(new Tip(foot.up(height)));
            }
            return tips;
        };
    }

    private static void placeRisingBranch(Growth growth, int height, Pos from, Dir side, int start, int steps,
        List<Tip> tips) {
        Pos column = from;
        int top = start;
        for (int y = start, left = steps; y < height && left > 0; y++, left--) {
            if (y < 1) continue;
            column = column.step(side);
            top = growth.placeLog(column.up(y)) ? y + 1 : y;
            tips.add(new Tip(column.up(y)));
        }
        if (top <= 1) return;
        tips.add(new Tip(column.up(top)));
        tips.add(new Tip(column.up(top - 2)));
    }

    private static void placeWideSoil(Growth growth, Pos corner) {
        growth.placeSoil(corner);
        growth.placeSoil(corner.add(1, 0, 0));
        growth.placeSoil(corner.add(0, 0, 1));
        growth.placeSoil(corner.add(1, 0, 1));
    }

    private static void placeThickLog(Growth growth, Pos pos) {
        if (growth.isFree(pos)) growth.placeLog(pos);
    }

    /** {@code fancy_trunk_placer}: the big oak, with branches all around it. */
    static final Trunk FANCY = (growth, treeHeight, foot) -> {
        Random random = growth.random;
        int height = treeHeight + 2;
        int trunk = Mth.floor(height * 0.618D);
        growth.placeSoil(foot.down());
        List<Pos> ends = new ArrayList<>();
        List<Pos> starts = new ArrayList<>();
        ends.add(foot.up(height - 5));
        starts.add(foot.up(trunk));
        for (int y = height - 5; y >= 0; y--) {
            float shape = fancyRadius(height, y);
            if (shape < 0.0F) continue;
            double radius = shape * (random.nextFloat() + 0.328D);
            double angle = random.nextFloat() * 2.0F * Math.PI;
            Pos end = foot
                .add(Mth.floor(radius * Math.sin(angle) + 0.5D), y - 1, Mth.floor(radius * Math.cos(angle) + 0.5D));
            if (!isLineFree(growth, end, end.up(5))) continue;
            int dx = foot.x - end.x;
            int dz = foot.z - end.z;
            double startY = end.y - Math.sqrt(dx * dx + dz * dz) * 0.381D;
            int top = foot.y + trunk;
            Pos start = new Pos(foot.x, startY > top ? top : (int) startY, foot.z);
            if (!isLineFree(growth, start, end)) continue;
            ends.add(end);
            starts.add(start);
        }
        placeLine(growth, foot, foot.up(trunk));
        List<Tip> tips = new ArrayList<>();
        for (int i = 0; i < ends.size(); i++) {
            Pos start = starts.get(i);
            if (start.y - foot.y < height * 0.2D) continue;
            if (!start.equals(ends.get(i))) placeLine(growth, start, ends.get(i));
            tips.add(new Tip(ends.get(i)));
        }
        return tips;
    };

    private static float fancyRadius(int height, int y) {
        if (y < height * 0.3F) return -1.0F;
        float radius = height / 2.0F;
        float adjacent = radius - y;
        if (adjacent == 0.0F) return radius * 0.5F;
        if (Math.abs(adjacent) >= radius) return 0.0F;
        return (float) Math.sqrt(radius * radius - adjacent * adjacent) * 0.5F;
    }

    private static boolean isLineFree(Growth growth, Pos from, Pos to) {
        for (Pos pos : line(from, to)) if (!growth.isFree(pos)) return false;
        return true;
    }

    private static void placeLine(Growth growth, Pos from, Pos to) {
        for (Pos pos : line(from, to)) {
            int dx = Math.abs(pos.x - from.x);
            int dz = Math.abs(pos.z - from.z);
            growth.placeLog(pos, dx == 0 && dz == 0 ? "y" : dx >= dz ? "x" : "z");
        }
    }

    private static List<Pos> line(Pos from, Pos to) {
        int x = to.x - from.x;
        int y = to.y - from.y;
        int z = to.z - from.z;
        int steps = Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));
        if (steps == 0) return Collections.emptyList();
        float dx = (float) x / steps;
        float dy = (float) y / steps;
        float dz = (float) z / steps;
        List<Pos> line = new ArrayList<>(steps + 1);
        for (int i = 0; i <= steps; i++)
            line.add(from.add(Mth.floor(0.5F + i * dx), Mth.floor(0.5F + i * dy), Mth.floor(0.5F + i * dz)));
        return line;
    }
}
