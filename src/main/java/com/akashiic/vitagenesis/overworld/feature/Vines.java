package com.akashiic.vitagenesis.overworld.feature;

/** The faces of {@code VineBlock}. */
final class Vines {

    static final State VINE = State.of("vine");

    private Vines() {}

    /** A vine on the side {@code side} of its own block. */
    static State on(Dir side) {
        return VINE.with(side.id, true);
    }

    /** Whether the block at {@code pos}, which lies at {@code side} of a vine, can hold it. */
    static boolean holds(SurfaceArea area, Pos pos, Dir side) {
        return area
            .has(side == Dir.UP ? Traits.FULL_BOTTOM : side == Dir.DOWN ? Traits.FULL_TOP : Traits.FULL_SIDES, pos);
    }

    /** Takes away the faces that nothing holds. */
    static State update(State state, SurfaceArea area, Pos pos) {
        Pos up = pos.up();
        // the game asks for the top of the block above, not for its bottom
        if (state.isTrue("up")) state = state.with("up", holds(area, up, Dir.DOWN));
        State above = area.get(up);
        for (Dir dir : Dir.HORIZONTAL) {
            if (!state.isTrue(dir.id)) continue;
            boolean held = holds(area, pos.step(dir), dir) || above.is(VINE) && above.isTrue(dir.id);
            state = state.with(dir.id, held);
        }
        return state;
    }
}
