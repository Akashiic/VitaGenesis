package com.akashiic.vitagenesis.nether.terrain;

import com.akashiic.vitagenesis.nether.noise.LegacyRandom;
import com.akashiic.vitagenesis.noise.Mth;

/**
 * 26.4 {@code CaveWorldCarver} with the numbers of {@code carver/nether_cave}, the only carver of the five biomes.
 * Marks
 * what the caves that start up to 8 chunks away open in one chunk.
 */
final class NetherCaves {

    private static final int RANGE = 8;
    private static final float PROBABILITY = 0.2F;
    private static final int MAX_COUNT = 9;
    private static final int MAX_LENGTH = 112;
    private static final double ROOM_HEIGHT = 0.5D;
    /** Tunnels start with this height, their branches with 1. */
    private static final double TUNNEL_HEIGHT = 5.0D;
    private static final double FLOOR_LEVEL = -0.7F;
    private static final int MIN_Y = 1;
    private static final int MAX_Y = 120;

    /** The sine of 26.4, which rounds to the nearest entry of its table and not down, as those before it. */
    private static final double SIN_SCALE = 10430.378350470453D;
    private static final float[] SIN = new float[65536];

    static {
        for (int i = 0; i < SIN.length; i++) SIN[i] = (float) Math.sin(i / SIN_SCALE);
        SIN[0] = 0.0F;
        SIN[16384] = 1.0F;
        SIN[32768] = 0.0F;
        SIN[49152] = -1.0F;
    }

    private final int minX;
    private final int minZ;
    /** Two longs per column, ordered by x, then z. */
    private final long[] mask = new long[512];

    private NetherCaves(int chunkX, int chunkZ) {
        this.minX = chunkX << 4;
        this.minZ = chunkZ << 4;
    }

    static NetherCaves carve(long seed, int chunkX, int chunkZ) {
        NetherCaves caves = new NetherCaves(chunkX, chunkZ);
        LegacyRandom random = new LegacyRandom(0L);
        for (int x = chunkX - RANGE; x <= chunkX + RANGE; x++) {
            for (int z = chunkZ - RANGE; z <= chunkZ + RANGE; z++) {
                random.setLargeFeatureSeed(seed, x, z);
                if (random.nextFloat() <= PROBABILITY) caves.start(random, x << 4, z << 4);
            }
        }
        return caves;
    }

    boolean isCarved(int x, int y, int z) {
        return (this.mask[(x << 4 | z) << 1 | y >> 6] >>> (y & 63) & 1L) != 0L;
    }

    private static float sin(double v) {
        return v >= 0.0D ? SIN[(int) ((long) (v * SIN_SCALE + 0.5D) & 65535L)]
            : -SIN[(int) ((long) (-v * SIN_SCALE + 0.5D) & 65535L)];
    }

    private static float cos(double v) {
        return SIN[(int) ((long) (Math.abs(v) * SIN_SCALE + 16384.0D + 0.5D) & 65535L)];
    }

    private void start(LegacyRandom random, int fromX, int fromZ) {
        int count = random.nextInt(random.nextInt(random.nextInt(MAX_COUNT + 1) + 1) + 1);
        for (int i = 0; i < count; i++) {
            double x = fromX + random.nextInt(16);
            double y = random.nextInt(NetherChunk.HEIGHT - 1);
            double z = fromZ + random.nextInt(16);
            int tunnels = 1;
            if (random.nextInt(4) == 0) {
                float thickness = 1.0F + random.nextFloat() * 6.0F;
                double radius = 1.5D + sin((float) (Math.PI / 2.0D)) * thickness;
                this.carveEllipsoid(x + 1.0D, y, z, radius, radius * ROOM_HEIGHT);
                tunnels += random.nextInt(4);
            }
            for (int j = 0; j < tunnels; j++) {
                float yaw = random.nextFloat() * (float) (Math.PI * 2.0D);
                float pitch = (random.nextFloat() - 0.5F) / 4.0F;
                float thickness = random.nextFloat() * 4.0F + random.nextFloat() * 2.0F;
                int length = MAX_LENGTH - random.nextInt(MAX_LENGTH / 4);
                this.tunnel(random.nextLong(), x, y, z, thickness, yaw, pitch, 0, length, TUNNEL_HEIGHT);
            }
        }
    }

    private void tunnel(long seed, double x, double y, double z, float thickness, float yaw, float pitch, int from,
        int length, double height) {
        LegacyRandom random = new LegacyRandom(seed);
        int split = random.nextInt(length / 2) + length / 4;
        boolean steep = random.nextInt(6) == 0;
        float yawChange = 0.0F;
        float pitchChange = 0.0F;
        for (int step = from; step < length; step++) {
            double radius = 1.5D + sin((float) Math.PI * step / length) * thickness;
            float cosPitch = cos(pitch);
            x += cos(yaw) * cosPitch;
            y += sin(pitch);
            z += sin(yaw) * cosPitch;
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
                    this.tunnel(branch, x, y, z, branchThickness, branchYaw, pitch / 3.0F, step, length, 1.0D);
                }
                return;
            }
            if (random.nextInt(4) != 0) {
                if (!this.canReach(x, z, length - step, thickness)) return;
                this.carveEllipsoid(x, y, z, radius, radius * height);
            }
        }
    }

    private boolean canReach(double x, double z, int remaining, float thickness) {
        double dx = x - (this.minX + 8);
        double dz = z - (this.minZ + 8);
        double reach = thickness + 2.0F + 16.0F;
        return dx * dx + dz * dz - (double) remaining * remaining <= reach * reach;
    }

    private void carveEllipsoid(double x, double y, double z, double radius, double height) {
        double maxDelta = 16.0D + radius * 2.0D;
        if (Math.abs(x - (this.minX + 8)) > maxDelta || Math.abs(z - (this.minZ + 8)) > maxDelta) return;
        int x0 = Math.max(Mth.floor(x - radius) - this.minX - 1, 0);
        int x1 = Math.min(Mth.floor(x + radius) - this.minX, 15);
        int z0 = Math.max(Mth.floor(z - radius) - this.minZ - 1, 0);
        int z1 = Math.min(Mth.floor(z + radius) - this.minZ, 15);
        int y0 = Math.max(Mth.floor(y - height) - 1, MIN_Y);
        int y1 = Math.min(Mth.floor(y + height) + 1, MAX_Y);
        for (int cx = x0; cx <= x1; cx++) {
            double dx = (this.minX + cx + 0.5D - x) / radius;
            for (int cz = z0; cz <= z1; cz++) {
                double dz = (this.minZ + cz + 0.5D - z) / radius;
                if (dx * dx + dz * dz >= 1.0D) continue;
                int column = (cx << 4 | cz) << 1;
                for (int cy = y1; cy > y0; cy--) {
                    double dy = (cy - 0.5D - y) / height;
                    if (dy <= FLOOR_LEVEL || dx * dx + dy * dy + dz * dz >= 1.0D) continue;
                    this.mask[column | cy >> 6] |= 1L << (cy & 63);
                }
            }
        }
    }
}
