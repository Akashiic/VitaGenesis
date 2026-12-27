package com.akashiic.vitagenesis.overworld.feature;

import java.util.Random;

/** {@code MossyCarpetBlock}, the pale moss carpet that climbs the blocks beside it. */
final class MossyCarpet {

    private static final State CARPET = State.of("pale_moss_carpet");

    private MossyCarpet() {}

    /** Places one, and by chance some of it on the block above. */
    static void place(SurfaceArea area, Pos pos) {
        State carpet = update(CARPET, area, pos, true);
        area.set(pos, carpet);
        State topper = topper(area, pos.up(), area.random());
        if (topper.isAir()) return;
        area.set(pos.up(), topper);
        area.set(pos, update(carpet, area, pos, true));
    }

    private static State topper(SurfaceArea area, Pos pos, Random random) {
        State old = area.get(pos);
        if (old.is(CARPET) ? old.isTrue("bottom") : !old.has(Traits.REPLACEABLE)) return State.AIR;
        State topper = update(CARPET.with("bottom", false), area, pos, true);
        for (Dir dir : Dir.HORIZONTAL)
            if (!topper.is(dir.id, "none") && !random.nextBoolean()) topper = topper.with(dir.id, "none");
        return hasFace(topper) && topper != old ? topper : State.AIR;
    }

    static boolean hasFace(State state) {
        if (state.isTrue("bottom")) return true;
        for (Dir dir : Dir.HORIZONTAL) if (!state.is(dir.id, "none")) return true;
        return false;
    }

    /** @param createSides whether it climbs blocks that it does not climb yet, which the lower part always does */
    static State update(State state, SurfaceArea area, Pos pos, boolean createSides) {
        boolean bottom = state.isTrue("bottom");
        State above = area.get(pos.up());
        State below = area.get(pos.down());
        for (Dir dir : Dir.HORIZONTAL) {
            String side = !Vines.holds(area, pos.step(dir), dir) ? "none"
                : createSides || bottom ? "low" : state.get(dir.id);
            if (side.equals("low")) {
                if (above.is(CARPET) && !above.is(dir.id, "none") && !above.isTrue("bottom")) side = "tall";
                if (!bottom && below.is(CARPET) && below.is(dir.id, "none")) side = "none";
            }
            state = state.with(dir.id, side);
        }
        return state;
    }
}
