package com.akashiic.vitagenesis.overworld.feature;

import java.util.Random;

/** {@code blue_ice}: a lump below the water, next to packed ice. */
final class BlueIce implements Feature {

    private static final int TOP = 62;
    private static final int TRIES = 200;
    private static final State ICE = State.of("blue_ice");
    private static final Check WATER = Check.is("water");
    private static final Check PACKED_ICE = Check.is("packed_ice");
    private static final Check REPLACEABLE = Check.any(Check.has(Traits.AIR), Check.is("water", "packed_ice", "ice"));

    @Override
    public boolean place(SurfaceArea area, Random random, Pos origin) {
        if (origin.y > TOP || !WATER.test(area, origin) && !WATER.test(area, origin.down())) return false;
        boolean found = false;
        for (Dir dir : Dir.ALL) found |= dir != Dir.DOWN && PACKED_ICE.test(area, origin.step(dir));
        if (!found) return false;
        area.set(origin, ICE);
        for (int i = 0; i < TRIES; i++) {
            int y = random.nextInt(5) - random.nextInt(6);
            int r = y < 2 ? 3 + y / 2 : 3;
            if (r < 1) continue;
            int x = random.nextInt(r) - random.nextInt(r);
            Pos pos = origin.add(x, y, random.nextInt(r) - random.nextInt(r));
            if (REPLACEABLE.test(area, pos) && touches(area, pos)) area.set(pos, ICE);
        }
        return true;
    }

    private static boolean touches(SurfaceArea area, Pos pos) {
        for (Dir dir : Dir.ALL) if (area.get(pos.step(dir)) == ICE) return true;
        return false;
    }
}
