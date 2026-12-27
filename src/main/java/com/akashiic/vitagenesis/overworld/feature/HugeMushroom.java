package com.akashiic.vitagenesis.overworld.feature;

import java.util.Random;

/** {@code huge_brown_mushroom}, with a flat cap, and {@code huge_red_mushroom}, whose cap has sides. */
final class HugeMushroom implements Feature {

    private static final State STEM = State.of("mushroom_stem[down=false,up=false]");

    private final boolean red;
    private final State cap;
    private final long ground;

    HugeMushroom(boolean red) {
        this.red = red;
        this.cap = State.of(red ? "red_mushroom_block[down=false]" : "brown_mushroom_block[down=false]");
        this.ground = red ? Traits.HUGE_RED_MUSHROOM_CAN_PLACE_ON : Traits.HUGE_BROWN_MUSHROOM_CAN_PLACE_ON;
    }

    @Override
    public boolean place(SurfaceArea area, Random random, Pos origin) {
        int height = random.nextInt(3) + 4;
        if (random.nextInt(12) == 0) height *= 2;
        if (!this.fits(area, origin, height)) return false;
        if (this.red) this.placeRedCap(area, origin, height);
        else this.placeBrownCap(area, origin, height);
        for (int y = 0; y < height; y++) this.replace(area, origin.up(y), STEM);
        return true;
    }

    private boolean fits(SurfaceArea area, Pos origin, int height) {
        if (origin.y < area.minY + 1 || origin.y + height + 1 > area.maxY - 1) return false;
        if (!area.has(this.ground, origin.down())) return false;
        for (int y = 0; y <= height; y++) {
            // the game asks the red one for the radius of a cap that is one block below its foot, which is 0
            int r = this.red || y <= 3 ? 0 : 3;
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++)
                if (!area.has(Traits.AIR | Traits.LEAVES, origin.add(x, y, z))) return false;
        }
        return true;
    }

    private void placeBrownCap(SurfaceArea area, Pos origin, int height) {
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            boolean edgeX = Math.abs(x) == 3;
            boolean edgeZ = Math.abs(z) == 3;
            if (edgeX && edgeZ) continue;
            State state = this.cap.with("west", x == -3 || edgeZ && x == -2)
                .with("east", x == 3 || edgeZ && x == 2)
                .with("north", z == -3 || edgeX && z == -2)
                .with("south", z == 3 || edgeX && z == 2);
            this.replace(area, origin.add(x, height, z), state);
        }
    }

    private void placeRedCap(SurfaceArea area, Pos origin, int height) {
        for (int y = height - 3; y <= height; y++) {
            int r = y < height ? 2 : 1;
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                if (y < height && Math.abs(x) == r == (Math.abs(z) == r)) continue;
                State state = this.cap.with("up", y >= height - 1)
                    .with("west", x < 0)
                    .with("east", x > 0)
                    .with("north", z < 0)
                    .with("south", z > 0);
                this.replace(area, origin.add(x, y, z), state);
            }
        }
    }

    private void replace(SurfaceArea area, Pos pos, State state) {
        if (area.has(Traits.AIR | Traits.YIELDS_TO_MUSHROOMS, pos)) area.set(pos, state);
    }
}
