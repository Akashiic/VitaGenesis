package com.akashiic.vitagenesis.overworld.feature;

import java.util.Random;

/** {@code spike}: the spikes of packed ice of the ice plains, one in 60 of the wide ones much higher. */
final class IceSpike implements Feature {

    private static final State ICE = State.of("packed_ice");
    private static final Check GROUND = Check.is("snow_block");

    @Override
    public boolean place(SurfaceArea area, Random random, Pos pos) {
        Pos origin = pos;
        while (area.isAir(origin) && origin.y > area.minY + 2) origin = origin.down();
        if (!GROUND.test(area, origin)) return false;
        origin = origin.up(random.nextInt(4));
        int height = random.nextInt(4) + 7;
        int width = height / 4 + random.nextInt(2);
        if (width > 1 && random.nextInt(60) == 0) origin = origin.up(10 + random.nextInt(30));
        for (int y = 0; y < height; y++) this.placeLayer(area, random, origin, y, (1.0F - (float) y / height) * width);
        int r = Math.max(0, Math.min(1, width - 1));
        for (int x = -r; x <= r; x++)
            for (int z = -r; z <= r; z++) this.placeRoot(area, random, origin.add(x, -1, z), x != 0 && z != 0);
        return true;
    }

    /** The same circle above and below the origin. */
    private void placeLayer(SurfaceArea area, Random random, Pos origin, int y, float radius) {
        int r = (int) Math.ceil(radius);
        for (int x = -r; x <= r; x++) {
            float dx = Math.abs(x) - 0.25F;
            for (int z = -r; z <= r; z++) {
                float dz = Math.abs(z) - 0.25F;
                if ((x != 0 || z != 0) && dx * dx + dz * dz > radius * radius) continue;
                boolean edge = x == -r || x == r || z == -r || z == r;
                if (edge && random.nextFloat() > 0.75F) continue;
                this.replace(area, origin.add(x, y, z));
                if (y != 0 && r > 1) this.replace(area, origin.add(x, -y, z));
            }
        }
    }

    private void placeRoot(SurfaceArea area, Random random, Pos top, boolean corner) {
        Pos pos = top;
        int left = corner ? random.nextInt(5) : 50;
        while (pos.y > 50) {
            State state = area.get(pos);
            if (!state.has(Traits.AIR | Traits.ICE_SPIKE_REPLACEABLE) && state != ICE) return;
            area.set(pos, ICE);
            pos = pos.down();
            if (--left <= 0) {
                pos = pos.up(-(random.nextInt(5) + 1));
                left = random.nextInt(5);
            }
        }
    }

    private void replace(SurfaceArea area, Pos pos) {
        if (area.has(Traits.AIR | Traits.ICE_SPIKE_REPLACEABLE, pos)) area.set(pos, ICE);
    }
}
