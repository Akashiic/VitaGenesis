package com.akashiic.vitagenesis.overworld.feature;

import java.util.List;
import java.util.Random;

/** The {@code PlacementModifier}s of 26.4. */
interface Step {

    /** Keeps the positions whose biome has the feature; {@link Placed} does it. */
    Step BIOME = (area, random, pos, out) -> {
        throw new IllegalStateException();
    };

    /** {@code in_square}: anywhere in the chunk. */
    Step SPREAD = (area, random, pos, out) -> {
        int x = random.nextInt(16) + pos.x;
        int z = random.nextInt(16) + pos.z;
        out.add(new Pos(x, pos.y, z));
    };

    void apply(SurfaceArea area, Random random, Pos pos, List<Pos> out);

    static Step count(Ints count) {
        return (area, random, pos, out) -> {
            for (int left = count.draw(random); left > 0; left--) out.add(pos);
        };
    }

    static Step count(int count) {
        return count(Ints.constant(count));
    }

    /** As the trees of most biomes have it. */
    static Step orOneMore(int count, int oneIn) {
        return count(Ints.orOneMore(count, oneIn));
    }

    /** {@code noise_based_count}. */
    static Step countByNoise(int ratio, double scale, double offset) {
        return (area, random, pos, out) -> {
            double noise = PatchNoise.BIOME_INFO.get(pos.x / scale, pos.z / scale);
            for (int left = (int) Math.ceil((noise + offset) * ratio); left > 0; left--) out.add(pos);
        };
    }

    /** {@code noise_threshold_count}. */
    static Step countByThreshold(double threshold, int below, int above) {
        return (area, random, pos, out) -> {
            double noise = PatchNoise.BIOME_INFO.get(pos.x / 200.0D, pos.z / 200.0D);
            for (int left = noise < threshold ? below : above; left > 0; left--) out.add(pos);
        };
    }

    /** {@code rarity_filter}. */
    static Step oneIn(int chance) {
        return (area, random, pos, out) -> {
            if (random.nextFloat() < 1.0F / chance) out.add(pos);
        };
    }

    /** {@code random_chance}. */
    static Step chance(float chance) {
        return (area, random, pos, out) -> {
            if (random.nextFloat() < chance) out.add(pos);
        };
    }

    static Step offset(Ints x, Ints y, Ints z) {
        return (area, random, pos, out) -> {
            int dx = x.draw(random);
            int dy = y.draw(random);
            out.add(pos.add(dx, dy, z.draw(random)));
        };
    }

    static Step offset(int x, int y, int z) {
        return offset(Ints.constant(x), Ints.constant(y), Ints.constant(z));
    }

    /** What the patches of small plants are made of: so many tries around a point, more of them near it. */
    static Step scatter(int sides, int height) {
        Ints side = Ints.triangle(sides);
        return offset(side, Ints.triangle(height), side);
    }

    /** {@code heightmap}. */
    static Step on(Surface surface) {
        return (area, random, pos, out) -> {
            int y = area.height(surface, pos.x, pos.z);
            if (y > area.minY) out.add(new Pos(pos.x, y, pos.z));
        };
    }

    /** {@code height_range}. */
    static Step heights(Ints height) {
        return (area, random, pos, out) -> out.add(new Pos(pos.x, height.draw(random), pos.z));
    }

    /** {@code surface_water_depth_filter}. */
    static Step waterUpTo(int depth) {
        return (area, random, pos, out) -> {
            int floor = area.height(Surface.OCEAN_FLOOR, pos.x, pos.z);
            if (area.height(Surface.WORLD_SURFACE, pos.x, pos.z) - floor <= depth) out.add(pos);
        };
    }

    /** {@code block_predicate_filter}. */
    static Step where(Check check) {
        return (area, random, pos, out) -> {
            if (check.test(area, pos)) out.add(pos);
        };
    }

    /** {@code environment_scan} upwards: the first of the next blocks that passes. */
    static Step upTo(int steps, Check check) {
        return (area, random, pos, out) -> {
            Pos at = pos;
            for (int i = 0; i <= steps; i++, at = at.up()) {
                if (at.y >= area.maxY && i > 0) return;
                if (check.test(area, at)) {
                    out.add(at);
                    return;
                }
            }
        };
    }

    /** {@code cuboid} without its inside and its edges: the six faces of a box. */
    static Step faces(Ints sides, Ints height) {
        return (area, random, pos, out) -> {
            int sizeY = height.draw(random);
            int sizeX = sides.draw(random);
            int sizeZ = sides.draw(random);
            for (int x = 0; x < sizeX; x++) for (int y = 0; y < sizeY; y++) for (int z = 0; z < sizeZ; z++) {
                boolean faceX = x == 0 || x == sizeX - 1;
                boolean faceY = y == 0 || y == sizeY - 1;
                boolean faceZ = z == 0 || z == sizeZ - 1;
                boolean edge = faceX && faceY || faceY && faceZ || faceX && faceZ;
                if (!edge && (faceX || faceY || faceZ)) out.add(pos.add(x, y, z));
            }
        };
    }
}
