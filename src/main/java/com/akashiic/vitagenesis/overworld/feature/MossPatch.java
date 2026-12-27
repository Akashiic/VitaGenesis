package com.akashiic.vitagenesis.overworld.feature;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/** {@code vegetation_patch} of pale moss, on the ground and one block deep. */
final class MossPatch implements Feature {

    private static final State MOSS = State.of("pale_moss_block");
    private static final int REACH = 5;

    private final Feature vegetation;

    MossPatch(Feature vegetation) {
        this.vegetation = vegetation;
    }

    @Override
    public boolean place(SurfaceArea area, Random random, Pos origin) {
        int radiusX = random.nextInt(3) + 3;
        int radiusZ = random.nextInt(3) + 3;
        Set<Pos> ground = new HashSet<>();
        for (int x = -radiusX; x <= radiusX; x++) for (int z = -radiusZ; z <= radiusZ; z++) {
            boolean edgeX = Math.abs(x) == radiusX;
            boolean edgeZ = Math.abs(z) == radiusZ;
            if (edgeX && edgeZ || (edgeX || edgeZ) && random.nextFloat() > 0.75F) continue;
            Pos pos = origin.add(x, 0, z);
            for (int i = 0; area.isAir(pos) && i < REACH; i++) pos = pos.down();
            for (int i = 0; !area.isAir(pos) && i < REACH; i++) pos = pos.up();
            Pos below = pos.down();
            State old = area.get(below);
            if (!area.isAir(pos) || !old.has(Traits.STURDY_TOP)) continue;
            if (!old.is(MOSS)) {
                if (!old.has(Traits.MOSS_REPLACEABLE)) continue;
                area.set(below, MOSS);
            }
            ground.add(below);
        }
        // in the order of the set, as the game
        for (Pos pos : ground) if (random.nextFloat() < 0.3F) this.vegetation.place(area, random, pos.up());
        return !ground.isEmpty();
    }
}
