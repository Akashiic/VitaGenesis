package com.akashiic.vitagenesis.nether.feature;

import java.util.Arrays;

import com.akashiic.vitagenesis.nether.noise.FeatureRandom;
import com.akashiic.vitagenesis.nether.noise.Sine;
import com.akashiic.vitagenesis.nether.terrain.NetherChunk;
import com.akashiic.vitagenesis.noise.Mth;

/** {@code OreFeature} and {@code ScatteredOreFeature}. */
final class OreFeatures {

    private OreFeatures() {}

    /** A vein in netherrack, round the segment between two points. */
    static void vein(FeatureArea area, FeatureRandom random, int x, int y, int z, byte ore, int size) {
        float angle = random.nextFloat() * (float) Math.PI;
        float spread = size / 8.0F;
        int reach = ceil(spread) + ceil((size / 16.0F * 2.0F + 1.0F) / 2.0F);
        double x0 = x + Math.sin(angle) * spread;
        double x1 = x - Math.sin(angle) * spread;
        double z0 = z + Math.cos(angle) * spread;
        double z1 = z - Math.cos(angle) * spread;
        double y0 = y + random.nextInt(3) - 2;
        double y1 = y + random.nextInt(3) - 2;

        double[] px = new double[size];
        double[] py = new double[size];
        double[] pz = new double[size];
        double[] radii = new double[size];
        double maxRadius = 0.0D;
        for (int i = 0; i < size; i++) {
            float step = (float) i / size;
            px[i] = x0 + step * (x1 - x0);
            py[i] = y0 + step * (y1 - y0);
            pz[i] = z0 + step * (z1 - z0);
            double thickness = random.nextDouble() * size / 16.0D;
            radii[i] = ((Sine.sin((float) Math.PI * step) + 1.0F) * thickness + 1.0D) / 2.0D;
            maxRadius = Math.max(maxRadius, radii[i]);
        }
        dropHidden(radii, maxRadius, length(x1 - x0, y1 - y0, z1 - z0) / size);

        // each column is filled from its lowest to its highest block, also between two spheres
        int minX = x - reach;
        int minZ = z - reach;
        int width = 2 * reach;
        int[] low = new int[width * width];
        int[] high = new int[width * width];
        Arrays.fill(low, Integer.MAX_VALUE);
        Arrays.fill(high, Integer.MIN_VALUE);
        for (int i = 0; i < size; i++) {
            double r = radii[i];
            if (r < 0.0D) continue;
            int fromX = Math.max(Mth.floor(px[i] - r), minX);
            int fromZ = Math.max(Mth.floor(pz[i] - r), minZ);
            int toX = Math.min(Math.max(Mth.floor(px[i] + r), fromX), minX + width - 1);
            int toZ = Math.min(Math.max(Mth.floor(pz[i] + r), fromZ), minZ + width - 1);
            for (int bx = fromX; bx <= toX; bx++) {
                double dx = bx + 0.5D - px[i];
                double leftX = r * r - dx * dx;
                if (leftX <= 0.0D) continue;
                for (int bz = fromZ; bz <= toZ; bz++) {
                    double dz = bz + 0.5D - pz[i];
                    double left = leftX - dz * dz;
                    if (left <= 0.0D) continue;
                    double half = Math.sqrt(left);
                    int from = Math.max(Mth.floor(py[i] - 0.5D - half) + 1, 0);
                    int to = Math.min(ceil(py[i] - 0.5D + half) - 1, 255);
                    if (from > to) continue;
                    int column = (bx - minX) * width + bz - minZ;
                    low[column] = Math.min(low[column], from);
                    high[column] = Math.max(high[column], to);
                }
            }
        }
        for (int column = 0; column < low.length; column++) {
            int bx = minX + column / width;
            int bz = minZ + column % width;
            for (int by = low[column]; by <= high[column]; by++) {
                if (area.get(bx, by, bz) == NetherChunk.NETHERRACK) area.set(bx, by, bz, ore);
            }
        }
    }

    /** Marks with -1 the spheres that lie within another one. */
    private static void dropHidden(double[] radii, double maxRadius, double step) {
        for (int i = 0; i < radii.length - 1; i++) {
            double radius = radii[i];
            if (radius <= 0.0D) continue;
            for (int j = i + 1; j < radii.length; j++) {
                if (radii[j] <= 0.0D) continue;
                double distance = (j - i) * step;
                double difference = radius - radii[j];
                if (difference * difference > distance * distance) {
                    if (difference <= 0.0D) {
                        radii[i] = -1.0D;
                        break;
                    }
                    radii[j] = -1.0D;
                }
                if (distance > maxRadius) break;
            }
        }
    }

    /** Ancient debris: a few blocks round a position, none of them beside air. */
    static void debris(FeatureArea area, FeatureRandom random, int x, int y, int z, int size) {
        int tries = random.nextInt(size + 1);
        for (int i = 0; i < tries; i++) {
            int bx = x + offset(random, i);
            int by = y + offset(random, i);
            int bz = z + offset(random, i);
            if (area.is(FeatureBlocks.BASE_STONE, bx, by, bz) && !isBesideAir(area, bx, by, bz)) {
                area.set(bx, by, bz, FeatureBlocks.ANCIENT_DEBRIS);
            }
        }
    }

    private static int offset(FeatureRandom random, int reach) {
        return Math.round((random.nextFloat() - random.nextFloat()) * reach);
    }

    private static boolean isBesideAir(FeatureArea area, int x, int y, int z) {
        return area.isAir(x, y - 1, z) || area.isAir(x, y + 1, z)
            || area.isAir(x, y, z - 1)
            || area.isAir(x, y, z + 1)
            || area.isAir(x - 1, y, z)
            || area.isAir(x + 1, y, z);
    }

    private static double length(double x, double y, double z) {
        return Math.sqrt(x * x + y * y + z * z);
    }

    private static int ceil(double value) {
        return -Mth.floor(-value);
    }
}
