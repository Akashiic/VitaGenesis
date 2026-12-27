package com.akashiic.vitagenesis.overworld.feature;

import java.util.Random;

/** {@code iceberg}: a round or a long mountain of ice at the level of the sea, with as much of it below. */
final class Iceberg implements Feature {

    private static final int SEA_LEVEL = 63;
    private static final int MAX_WIDTH = 11;
    private static final int MAX_DEPTH = 18;
    private static final State WATER = State.of("water");
    private static final State SNOW = State.of("snow_block");
    private static final Kind SNOW_LAYER = Kinds.get("snow");
    private static final Check ICEBERG = Check.is("packed_ice", "snow_block", "blue_ice");
    private static final Check REPLACEABLE = Check.any(Check.has(Traits.AIR), Check.is("snow_block", "ice", "water"));

    private final State ice;

    Iceberg(String ice) {
        this.ice = State.of(ice);
    }

    @Override
    public boolean place(SurfaceArea area, Random random, Pos pos) {
        new Shape(area, random, new Pos(pos.x, SEA_LEVEL, pos.z)).place();
        return true;
    }

    /** One of them, with what is drawn for it. */
    private final class Shape {

        private final SurfaceArea area;
        private final Random random;
        private final Pos origin;
        private final boolean snowy;
        private final double angle;
        private final int length;
        private final int breadth;
        private final boolean isLong;

        private Shape(SurfaceArea area, Random random, Pos origin) {
            this.area = area;
            this.random = random;
            this.origin = origin;
            this.snowy = random.nextDouble() > 0.7D;
            this.angle = random.nextDouble() * 2.0D * Math.PI;
            this.length = 11 - random.nextInt(5);
            this.breadth = 3 + random.nextInt(3);
            this.isLong = random.nextDouble() > 0.7D;
        }

        private void place() {
            Random random = this.random;
            int height = this.isLong ? random.nextInt(6) + 6 : random.nextInt(15) + 3;
            if (!this.isLong && random.nextDouble() > 0.9D) height += random.nextInt(19) + 7;
            int depth = Math.min(height + random.nextInt(11), MAX_DEPTH);
            int width = Math.min(height + random.nextInt(7) - random.nextInt(5), MAX_WIDTH);
            int r = this.isLong ? this.length : MAX_WIDTH;
            for (int x = -r; x < r; x++) for (int z = -r; z < r; z++) for (int y = 0; y < height; y++) {
                int radius = this.isLong ? longRadius(y, height, width) : this.roundRadius(y, height, width);
                if (this.isLong || x < radius) this.placeBlock(height, x, y, z, radius, r);
            }
            this.smooth(width, height);
            for (int x = -r; x < r; x++) for (int z = -r; z < r; z++) for (int y = -1; y > -depth; y--) {
                int length = this.isLong ? ceil(r * (1.0F - (float) Math.pow(y, 2.0D) / (depth * 8.0F))) : r;
                int radius = this.steepRadius(-y, depth, width);
                if (x < radius) this.placeBlock(depth, x, y, z, radius, length);
            }
            if (this.isLong ? random.nextDouble() > 0.1D : random.nextDouble() > 0.7D) this.cutOut(width, height);
        }

        private void placeBlock(int height, int x, int y, int z, int radius, int length) {
            double distance = this.isLong
                ? ellipse(x, z, 0, 0, length, breadthAt(y, height, this.breadth), this.angle)
                : circle(x, z, radius, this.random);
            if (!(distance < 0.0D)) return;
            double edge = this.isLong ? -0.5D : -6 - this.random.nextInt(3);
            if (distance > edge && this.random.nextDouble() > 0.9D) return;
            Pos pos = this.origin.add(x, y, z);
            if (!REPLACEABLE.test(this.area, pos)) return;
            boolean mayBeSnow = !this.isLong || this.random.nextDouble() > 0.05D;
            int share = this.isLong ? 3 : 2;
            boolean isSnow = this.snowy && this.area.get(pos).kind != WATER.kind
                && height - y <= this.random.nextInt(Math.max(1, height / share)) + height * 0.6D
                && mayBeSnow;
            this.area.set(pos, isSnow ? SNOW : Iceberg.this.ice);
        }

        /** Takes away what floats or stands out. */
        private void smooth(int width, int height) {
            int r = this.isLong ? this.length : width / 2;
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) for (int y = 0; y <= height; y++) {
                Pos pos = this.origin.add(x, y, z);
                boolean isIceberg = ICEBERG.test(this.area, pos);
                if (!isIceberg && this.area.get(pos).kind != SNOW_LAYER) continue;
                if (this.area.isAir(pos.down())) {
                    this.area.set(pos, State.AIR);
                    this.area.set(pos.up(), State.AIR);
                } else if (isIceberg) {
                    int open = 0;
                    for (Dir side : Dir.HORIZONTAL) if (!ICEBERG.test(this.area, pos.step(side))) open++;
                    if (open >= 3) this.area.set(pos, State.AIR);
                }
            }
        }

        private void cutOut(int width, int height) {
            Random random = this.random;
            int signX = random.nextBoolean() ? -1 : 1;
            int signZ = random.nextBoolean() ? -1 : 1;
            int x = this.offset(width);
            int z = this.offset(width);
            if (this.isLong) x = z = random.nextInt(Math.max(this.length - 5, 1));
            x *= signX;
            z *= signZ;
            double angle = this.isLong ? this.angle + Math.PI / 2.0D : random.nextDouble() * 2.0D * Math.PI;
            for (int y = 0; y < height - 3; y++) this.carve(this.roundRadius(y, height, width), y, x, z, angle);
            // the end is drawn again before each layer
            for (int y = -1; y > -height + random.nextInt(5); y--)
                this.carve(this.steepRadius(-y, height, width), y, x, z, angle);
        }

        private int offset(int width) {
            int offset = this.random.nextInt(Math.max(width / 2 - 2, 1));
            if (!this.random.nextBoolean()) return offset;
            return width / 2 + 1 - this.random.nextInt(Math.max(width - width / 2 - 1, 1));
        }

        private void carve(int radius, int y, int centerX, int centerZ, double angle) {
            int a = radius + 1 + this.length / 3;
            int c = Math.min(radius - 3, 3) + this.breadth / 2 - 1;
            for (int x = -a; x < a; x++) for (int z = -a; z < a; z++) {
                if (!(ellipse(x, z, centerX, centerZ, a, c, angle) < 0.0D)) continue;
                Pos pos = this.origin.add(x, y, z);
                if (!ICEBERG.test(this.area, pos)) continue;
                this.area.set(pos, y < 0 ? WATER : State.AIR);
                if (y >= 0 && this.area.get(pos.up()).kind == SNOW_LAYER) this.area.set(pos.up(), State.AIR);
            }
        }

        private int roundRadius(int y, int height, int width) {
            float k = 3.5F - this.random.nextFloat();
            float scale = (1.0F - (float) Math.pow(y, 2.0D) / (height * k)) * width;
            if (height > 15 + this.random.nextInt(5)) {
                int slower = y < 3 + this.random.nextInt(6) ? y / 2 : y;
                scale = (1.0F - slower / (height * k * 0.4F)) * width;
            }
            return ceil(scale / 2.0F);
        }

        private int steepRadius(int y, int height, int width) {
            float k = 1.0F + this.random.nextFloat() / 2.0F;
            return ceil((1.0F - y / (height * k)) * width / 2.0F);
        }
    }

    private static int longRadius(int y, int height, int width) {
        return ceil((1.0F - (float) Math.pow(y, 2.0D) / height) * width / 2.0F);
    }

    /** The top three layers of a long one are narrower. */
    private static int breadthAt(int y, int height, int breadth) {
        return y > 0 && height - y <= 3 ? breadth - (4 - (height - y)) : breadth;
    }

    /** Negative inside. */
    private static double circle(int x, int z, int radius, Random random) {
        float ragged = 10.0F * Math.max(0.2F, Math.min(0.8F, random.nextFloat())) / radius;
        return ragged + Math.pow(x, 2.0D) + Math.pow(z, 2.0D) - Math.pow(radius, 2.0D);
    }

    /** Negative inside; not a number in the middle of one without a breadth, which counts as outside. */
    private static double ellipse(int x, int z, int centerX, int centerZ, int a, int c, double angle) {
        int dx = x - centerX;
        int dz = z - centerZ;
        return Math.pow((dx * Math.cos(angle) - dz * Math.sin(angle)) / a, 2.0D)
            + Math.pow((dx * Math.sin(angle) + dz * Math.cos(angle)) / c, 2.0D)
            - 1.0D;
    }

    private static int ceil(float value) {
        return (int) Math.ceil(value);
    }
}
