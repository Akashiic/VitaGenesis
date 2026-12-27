package com.akashiic.vitagenesis.overworld.feature;

import java.util.Random;

/** {@code fallen_tree}: a stump and the log beside it. */
final class FallenTree implements Feature {

    private final State log;
    private final Ints length;
    private final TreeDecoration onStump;
    private final TreeDecoration[] onLog;

    /** @param onStump may be null */
    FallenTree(String log, Ints length, TreeDecoration onStump, TreeDecoration... onLog) {
        this.log = State.of(log);
        this.length = length;
        this.onStump = onStump;
        this.onLog = onLog;
    }

    @Override
    public boolean place(SurfaceArea area, Random random, Pos origin) {
        Growth stump = new Growth(area, random, null);
        stump.set(stump.logs, origin, this.log);
        if (this.onStump != null) this.onStump.place(new Decorating(stump));
        Dir side = Dir.randomHorizontal(random);
        int length = this.length.draw(random) - 2;
        Pos start = lower(area, origin.step(side, 2 + random.nextInt(2)));
        if (!fits(area, start, side, length)) return true;
        Growth fallen = new Growth(area, random, null);
        State log = this.log.with("axis", side.axis());
        for (int i = 0; i < length; i++) fallen.set(fallen.logs, start.step(side, i), log);
        for (TreeDecoration decoration : this.onLog) decoration.place(new Decorating(fallen));
        return true;
    }

    /** To the ground, if it is near. */
    private static Pos lower(SurfaceArea area, Pos from) {
        for (int y = 1; y >= -4; y--) {
            Pos pos = from.up(y);
            if (Growth.yields(area, pos) && area.has(Traits.STURDY_TOP, pos.down())) return pos;
        }
        return from.up(-5);
    }

    private static boolean fits(SurfaceArea area, Pos start, Dir side, int length) {
        int gap = 0;
        for (int i = 0; i < length; i++) {
            Pos pos = start.step(side, i);
            if (!Growth.yields(area, pos)) return false;
            gap = area.has(Traits.STURDY_TOP, pos.down()) ? 0 : gap + 1;
            if (gap > 2) return false;
        }
        return true;
    }
}
