package com.akashiic.vitagenesis.overworld.feature;

import java.util.Random;

/**
 * {@code desert_well}: the well, and two blocks of suspicious sand under its water. In the game these are templates,
 * whose rotation is drawn although they look the same from all sides.
 */
final class DesertWell implements Feature {

    private static final State SANDSTONE = State.of("sandstone");
    private static final State SLAB = State.of("sandstone_slab");
    private static final State SAND = State.of("sand");
    private static final State WATER = State.of("water");
    private static final State SUSPICIOUS_SAND = State.of("suspicious_sand");
    private static final int ROTATIONS = 4;
    /** From the ground at the origin. */
    private static final int BOTTOM = -2;
    private static final int ROOF = 4;
    /** The places of the suspicious sand below the water: x and z. */
    private static final int[][] CROSS = { { 0, 0 }, { -1, 0 }, { 0, 1 }, { 1, 0 }, { 0, -1 } };

    @Override
    public boolean place(SurfaceArea area, Random random, Pos origin) {
        drawTemplate(random);
        for (int y = BOTTOM; y <= ROOF; y++) for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            State state = at(Math.abs(x), y, Math.abs(z));
            if (state != null) area.set(origin.add(x, y, z), state);
        }
        for (int y = -1; y >= BOTTOM; y--) {
            int[] place = CROSS[random.nextInt(CROSS.length)];
            drawTemplate(random);
            area.set(origin.add(place[0], y, place[1]), SUSPICIOUS_SAND);
        }
        return true;
    }

    /** One of one template, the rotation, and one of one palette. */
    private static void drawTemplate(Random random) {
        random.nextInt(1);
        random.nextInt(ROTATIONS);
        random.nextInt(1);
    }

    /** @return null where the well leaves what is there */
    private static State at(int x, int y, int z) {
        boolean inCross = x + z <= 1;
        boolean corner = x == 1 && z == 1;
        switch (y) {
            case BOTTOM:
                return SANDSTONE;
            case -1:
                return inCross ? SAND : SANDSTONE;
            case 0:
                return inCross ? WATER : SANDSTONE;
            case 1:
                return inCross ? State.AIR : x + z == 2 && !corner ? SLAB : SANDSTONE;
            case ROOF:
                return x > 1 || z > 1 ? null : x + z == 0 ? SANDSTONE : SLAB;
            default:
                return corner ? SANDSTONE : inCross ? State.AIR : null;
        }
    }
}
