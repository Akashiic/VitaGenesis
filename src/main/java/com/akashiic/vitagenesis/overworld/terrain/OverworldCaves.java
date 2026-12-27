package com.akashiic.vitagenesis.overworld.terrain;

import java.util.Arrays;

import com.akashiic.vitagenesis.noise.LegacyRandom;
import com.akashiic.vitagenesis.noise.Mth;
import com.akashiic.vitagenesis.noise.Sine;

/**
 * {@code CaveWorldCarver} and {@code CanyonWorldCarver} with the numbers of {@code cave},
 * {@code cave_extra_underground}
 * and {@code canyon}, which every biome has. Marks what those that start up to 8 chunks away open in one chunk. For one
 * thread.
 */
final class OverworldCaves {

    private static final int RANGE = 8;
    private static final int MAX_LENGTH = 112;
    private static final int MAX_Y = OverworldChunk.TOP - 1 - 7;
    /** The lowest height at which a cave of 26.4 starts. */
    private static final int MIN_START = OverworldChunk.MIN_Y + 8;

    private final int minY;
    private final int words;
    /** One bit per block, ordered by x, then z, then y. */
    private final long[] mask;
    private final LegacyRandom random = new LegacyRandom(0L);
    /** As many as in 26.4, whose random numbers go on after them. */
    private final float[] widths = new float[OverworldChunk.TOP - OverworldChunk.MIN_Y];
    private int minX;
    private int minZ;
    // Of the cave that is being carved
    private double radiusFactor;
    private double heightFactor;
    private double floorLevel;

    OverworldCaves(int minY) {
        this.minY = minY;
        this.words = OverworldChunk.TOP - minY + 63 >> 6;
        this.mask = new long[16 * 16 * this.words];
    }

    void carve(long seed, int chunkX, int chunkZ) {
        this.minX = chunkX << 4;
        this.minZ = chunkZ << 4;
        Arrays.fill(this.mask, 0L);
        // Those of 26.4 stay where they are in a deeper world, and as many more are below them
        int minStart = this.minY + 8;
        float deeper = 0.15F * (MIN_START - minStart) / (180 - MIN_START + 1);
        for (int x = chunkX - RANGE; x <= chunkX + RANGE; x++) {
            for (int z = chunkZ - RANGE; z <= chunkZ + RANGE; z++) {
                if (this.starts(seed, x, z, 0.15F)) this.caves(x << 4, z << 4, MIN_START, 180);
                if (this.starts(seed + 1L, x, z, 0.07F)) this.caves(x << 4, z << 4, MIN_START, 47);
                if (this.starts(seed + 2L, x, z, 0.01F)) this.canyon(x << 4, z << 4);
                if (deeper > 0.0F && this.starts(seed + 3L, x, z, deeper)) {
                    this.caves(x << 4, z << 4, minStart, MIN_START - 1);
                }
            }
        }
    }

    private boolean starts(long seed, int chunkX, int chunkZ, float probability) {
        this.random.setLargeFeatureSeed(seed, chunkX, chunkZ);
        return this.random.nextFloat() <= probability;
    }

    boolean isCarved(int x, int y, int z) {
        int bit = y - this.minY;
        return (this.mask[(x << 4 | z) * this.words + (bit >> 6)] >>> (bit & 63) & 1L) != 0L;
    }

    private static float uniform(LegacyRandom random, float min, float max) {
        return random.nextFloat() * (max - min) + min;
    }

    private void caves(int fromX, int fromZ, int minY, int maxY) {
        LegacyRandom random = this.random;
        int count = random.nextInt(random.nextInt(random.nextInt(15) + 1) + 1);
        for (int i = 0; i < count; i++) {
            double x = fromX + random.nextInt(16);
            double y = random.nextInt(maxY - minY + 1) + minY;
            double z = fromZ + random.nextInt(16);
            this.radiusFactor = uniform(random, 0.7F, 1.4F);
            this.heightFactor = uniform(random, 0.8F, 1.3F);
            this.floorLevel = uniform(random, -1.0F, -0.4F);
            int tunnels = 1;
            if (random.nextInt(4) == 0) {
                double roomHeight = uniform(random, 0.1F, 0.9F);
                float thickness = 1.0F + random.nextFloat() * 6.0F;
                double radius = 1.5D + Sine.sin((float) (Math.PI / 2.0D)) * thickness;
                this.carveEllipsoid(x + 1.0D, y, z, radius, radius * roomHeight, null);
                tunnels += random.nextInt(4);
            }
            for (int j = 0; j < tunnels; j++) {
                float yaw = random.nextFloat() * (float) (Math.PI * 2.0D);
                float pitch = (random.nextFloat() - 0.5F) / 4.0F;
                float thickness = random.nextFloat() * 2.0F + random.nextFloat();
                if (random.nextInt(10) == 0) thickness *= random.nextFloat() * random.nextFloat() * 3.0F + 1.0F;
                int length = MAX_LENGTH - random.nextInt(MAX_LENGTH / 4);
                this.tunnel(random.nextLong(), x, y, z, thickness, yaw, pitch, 0, length);
            }
        }
    }

    private void tunnel(long seed, double x, double y, double z, float thickness, float yaw, float pitch, int from,
        int length) {
        LegacyRandom random = new LegacyRandom(seed);
        int split = random.nextInt(length / 2) + length / 4;
        boolean steep = random.nextInt(6) == 0;
        float yawChange = 0.0F;
        float pitchChange = 0.0F;
        for (int step = from; step < length; step++) {
            double radius = 1.5D + Sine.sin((float) Math.PI * step / length) * thickness;
            float cosPitch = Sine.cos(pitch);
            x += Sine.cos(yaw) * cosPitch;
            y += Sine.sin(pitch);
            z += Sine.sin(yaw) * cosPitch;
            pitch *= steep ? 0.92F : 0.7F;
            pitch += pitchChange * 0.1F;
            yaw += yawChange * 0.1F;
            pitchChange *= 0.9F;
            yawChange *= 0.75F;
            pitchChange += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 2.0F;
            yawChange += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 4.0F;
            if (step == split && thickness > 1.0F) {
                for (int side = -1; side <= 1; side += 2) {
                    long branch = random.nextLong();
                    float branchThickness = random.nextFloat() * 0.5F + 0.5F;
                    float branchYaw = yaw + side * (float) (Math.PI / 2.0D);
                    this.tunnel(branch, x, y, z, branchThickness, branchYaw, pitch / 3.0F, step, length);
                }
                return;
            }
            if (random.nextInt(4) != 0) {
                if (!this.canReach(x, z, length - step, thickness)) return;
                this.carveEllipsoid(x, y, z, radius * this.radiusFactor, radius * this.heightFactor, null);
            }
        }
    }

    private void canyon(int fromX, int fromZ) {
        LegacyRandom start = this.random;
        double x = fromX + start.nextInt(16);
        double y = start.nextInt(67 - 10 + 1) + 10;
        double z = fromZ + start.nextInt(16);
        float yaw = start.nextFloat() * (float) (Math.PI * 2.0D);
        float pitch = uniform(start, -0.125F, 0.125F);
        float thickness = start.nextFloat() * 4.0F + start.nextFloat() * 2.0F;
        int length = (int) (MAX_LENGTH * uniform(start, 0.75F, 1.0F));

        LegacyRandom random = new LegacyRandom(start.nextLong());
        float width = 1.0F;
        for (int i = 0; i < this.widths.length; i++) {
            if (i == 0 || random.nextInt(3) == 0) width = 1.0F + random.nextFloat() * random.nextFloat();
            this.widths[i] = width * width;
        }
        float yawChange = 0.0F;
        float pitchChange = 0.0F;
        for (int step = 0; step < length; step++) {
            double radius = 1.5D + Sine.sin(step * (float) Math.PI / length) * thickness;
            double height = radius * 3.0D;
            radius *= uniform(random, 0.75F, 1.0F);
            height *= uniform(random, 0.75F, 1.0F);
            float cosPitch = Sine.cos(pitch);
            x += Sine.cos(yaw) * cosPitch;
            y += Sine.sin(pitch);
            z += Sine.sin(yaw) * cosPitch;
            pitch *= 0.7F;
            pitch += pitchChange * 0.05F;
            yaw += yawChange * 0.05F;
            pitchChange *= 0.8F;
            yawChange *= 0.5F;
            pitchChange += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 2.0F;
            yawChange += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 4.0F;
            if (random.nextInt(4) != 0) {
                if (!this.canReach(x, z, length - step, thickness)) return;
                this.carveEllipsoid(x, y, z, radius, height, this.widths);
            }
        }
    }

    private boolean canReach(double x, double z, int remaining, float thickness) {
        double dx = x - (this.minX + 8);
        double dz = z - (this.minZ + 8);
        double reach = thickness + 2.0F + 16.0F;
        return dx * dx + dz * dz - (double) remaining * remaining <= reach * reach;
    }

    /** @param widths how narrow a canyon is at each height, or null for a cave */
    private void carveEllipsoid(double x, double y, double z, double radius, double height, float[] widths) {
        double maxDelta = 16.0D + radius * 2.0D;
        if (Math.abs(x - (this.minX + 8)) > maxDelta || Math.abs(z - (this.minZ + 8)) > maxDelta) return;
        int x0 = Math.max(Mth.floor(x - radius) - this.minX - 1, 0);
        int x1 = Math.min(Mth.floor(x + radius) - this.minX, 15);
        int z0 = Math.max(Mth.floor(z - radius) - this.minZ - 1, 0);
        int z1 = Math.min(Mth.floor(z + radius) - this.minZ, 15);
        int y0 = Math.max(Mth.floor(y - height) - 1, this.minY + 1);
        int y1 = Math.min(Mth.floor(y + height) + 1, MAX_Y);
        for (int cx = x0; cx <= x1; cx++) {
            double dx = (this.minX + cx + 0.5D - x) / radius;
            for (int cz = z0; cz <= z1; cz++) {
                double dz = (this.minZ + cz + 0.5D - z) / radius;
                if (dx * dx + dz * dz >= 1.0D) continue;
                int column = (cx << 4 | cz) * this.words;
                for (int cy = y1; cy > y0; cy--) {
                    double dy = (cy - 0.5D - y) / height;
                    int bit = cy - this.minY;
                    boolean outside = widths == null ? dy <= this.floorLevel || dx * dx + dy * dy + dz * dz >= 1.0D
                        : (dx * dx + dz * dz) * widths[Math.max(cy - 1 - OverworldChunk.MIN_Y, 0)] + dy * dy / 6.0D
                            >= 1.0D;
                    if (!outside) this.mask[column + (bit >> 6)] |= 1L << (bit & 63);
                }
            }
        }
    }
}
