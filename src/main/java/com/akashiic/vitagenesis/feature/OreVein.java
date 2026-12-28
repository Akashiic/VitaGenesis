package com.akashiic.vitagenesis.feature;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.layer.DeepLayer;
import com.akashiic.vitagenesis.layer.Ores;
import com.akashiic.vitagenesis.noise.Mth;
import com.akashiic.vitagenesis.noise.Sine;

/** {@code OreFeature} of 26.4, draw for draw, at every height of the world. */
final class OreVein {

    /** The rock a vein goes into. */
    enum Host {
        /** Stone, granite, diorite and andesite; deepslate gets the other variant, and tuff one by its height. */
        ORE,
        /** {@code #base_stone_overworld}: all of these alike. */
        ROCK,
        /** The same and the rock of ice caves. */
        ROCK_OR_ICE,
        /** Like {@link #ORE}, with the rock of ice caves as tuff: what makes room for the ores there. */
        ORE_OR_ICE
    }

    /** Tuff has the ore of stone from here on. */
    private static final int STONE_IN_TUFF_FROM = 4;

    /** By identity: {@link Ores} makes its lists once. */
    private static final Map<Ores.Feature, OreVein> BELOW = new IdentityHashMap<>();

    private final int size;
    private final float discardOnAir;
    private final Host host;
    private final Block stone;
    private final int stoneMeta;
    private final Block deep;
    private final int deepMeta;

    OreVein(int size, float discardOnAir, Host host, Block stone, int stoneMeta, Block deep, int deepMeta) {
        this.size = size;
        this.discardOnAir = discardOnAir;
        this.host = host;
        this.stone = stone;
        this.stoneMeta = stoneMeta;
        this.deep = deep;
        this.deepMeta = deepMeta;
    }

    /** Whether an old block becomes the variant for stone (1), the one for deepslate (-1) or stays (0). */
    private int variant(Block old, int meta, int y) {
        if (old == Blocks.stone) return 1;
        // tuff bricks and polished stones are the same blocks
        if (old != null && (old == CaveBlocks.efrStone || old == CaveBlocks.tuff) && !CaveBlocks.isBaseStone(old, meta))
            return 0;
        if (old != null && old == CaveBlocks.efrStone) return 1;
        if (old != null && (old == CaveBlocks.deepslate || old == DeepLayer.fill)) return this.isBlob() ? 1 : -1;
        boolean ice = this.host == Host.ROCK_OR_ICE || this.host == Host.ORE_OR_ICE;
        if (old != null && old == CaveBlocks.tuff || ice && (old == Blocks.packed_ice || old == CaveBlocks.calcite))
            return this.isBlob() || y >= STONE_IN_TUFF_FROM ? 1 : -1;
        return 0;
    }

    /**
     * The veins of {@link Ores} in the deep layer. Those of Below Core would go into tuff bricks as well, which are
     * tuff to
     * it.
     *
     * @param lv a level that may be changed up to Y -1
     */
    static Ores.Veins below(Level lv) {
        return (r, x, y, z, ore) -> {
            OreVein vein = BELOW.computeIfAbsent(ore, OreVein::of);
            vein.place(lv, r, x, y, z, lv.minY, -1);
        };
    }

    private static OreVein of(Ores.Feature ore) {
        int[] meta = { ore.meta };
        Block deep = ore.blob ? ore.block : Ores.inDeepslate(ore.block, meta);
        Host host = ore.blob ? Host.ROCK : Host.ORE;
        return new OreVein(ore.size, ore.discardOnAir, host, ore.block, ore.meta, deep, meta[0]);
    }

    private boolean isBlob() {
        return this.host == Host.ROCK || this.host == Host.ROCK_OR_ICE;
    }

    /**
     * @param from the lowest height that it may change
     * @return whether some block is part of it
     */
    boolean place(Level lv, Random r, int x, int y, int z, int from) {
        return this.place(lv, r, x, y, z, from, Integer.MAX_VALUE);
    }

    private boolean place(Level lv, Random r, int x, int y, int z, int from, int to) {
        float angle = r.nextFloat() * (float) Math.PI;
        float spread = this.size / 8.0F;
        int maxRadius = Mth.ceil((this.size / 16.0F * 2.0F + 1.0F) / 2.0F);
        double x0 = x + Math.sin(angle) * spread;
        double x1 = x - Math.sin(angle) * spread;
        double z0 = z + Math.cos(angle) * spread;
        double z1 = z - Math.cos(angle) * spread;
        double y0 = y + r.nextInt(3) - 2;
        double y1 = y + r.nextInt(3) - 2;
        int minX = x - Mth.ceil(spread) - maxRadius;
        int minZ = z - Mth.ceil(spread) - maxRadius;
        int width = 2 * (Mth.ceil(spread) + maxRadius);
        int lowest = y - 2 - maxRadius;
        for (int i = 0; i < width * width; i++) {
            if (lv.ground != null && lv.ground.oceanFloor(minX + i / width, minZ + i % width) < lowest) continue;
            return this.place(lv, r, x0, x1, y0, y1, z0, z1, minX, minZ, width, from, to);
        }
        return false;
    }

    private boolean place(Level lv, Random r, double x0, double x1, double y0, double y1, double z0, double z1,
        int minX, int minZ, int width, int from, int to) {
        double[] radii = this.radii(r, Mth.length(x1 - x0, y1 - y0, z1 - z0) / this.size);
        int[] bottom = new int[width * width];
        int[] top = new int[width * width];
        Arrays.fill(bottom, Integer.MAX_VALUE);
        Arrays.fill(top, Integer.MIN_VALUE);
        for (int i = 0; i < this.size; i++) {
            double radius = radii[i];
            if (radius < 0.0D) continue;
            double step = (float) i / this.size;
            double cx = Mth.lerp(step, x0, x1);
            double cy = Mth.lerp(step, y0, y1);
            double cz = Mth.lerp(step, z0, z1);
            int fromX = Math.max(Mth.floor(cx - radius), minX);
            int fromZ = Math.max(Mth.floor(cz - radius), minZ);
            int toX = Mth.clamp(Mth.floor(cx + radius), fromX, minX + width - 1);
            int toZ = Mth.clamp(Mth.floor(cz + radius), fromZ, minZ + width - 1);
            for (int x = fromX; x <= toX; x++) {
                double dx = x + 0.5D - cx;
                for (int z = fromZ; z <= toZ; z++) {
                    double dz = z + 0.5D - cz;
                    double left = radius * radius - dx * dx - dz * dz;
                    if (left <= 0.0D) continue;
                    double half = Math.sqrt(left);
                    int low = Math.max(Mth.floor(cy - 0.5D - half) + 1, lv.minY);
                    int high = Mth.ceil(cy - 0.5D + half) - 1;
                    if (low > high) continue;
                    int column = (x - minX) * width + z - minZ;
                    bottom[column] = Math.min(bottom[column], low);
                    top[column] = Math.max(top[column], high);
                }
            }
        }
        boolean placed = false;
        for (int i = 0; i < width * width; i++) {
            int x = minX + i / width;
            int z = minZ + i % width;
            for (int y = bottom[i]; y <= top[i]; y++) {
                int variant = this.variant(lv.block(x, y, z), lv.meta(x, y, z), y);
                if (variant == 0 || !this.staysBesideAir(lv, r, x, y, z)) continue;
                placed = true;
                if (y < from || y > to) continue;
                if (variant > 0) lv.set(x, y, z, this.stone, this.stoneMeta);
                else lv.set(x, y, z, this.deep, this.deepMeta);
            }
        }
        return placed;
    }

    /** The radii of the spheres along the vein, or -1 for one that lies within another. */
    private double[] radii(Random r, double distance) {
        double[] radii = new double[this.size];
        double max = 0.0D;
        for (int i = 0; i < this.size; i++) {
            float step = (float) i / this.size;
            double random = r.nextDouble() * this.size / 16.0D;
            radii[i] = ((Sine.sin((float) Math.PI * step) + 1.0F) * random + 1.0D) / 2.0D;
            max = Math.max(max, radii[i]);
        }
        for (int i = 0; i < this.size - 1; i++) {
            double radius = radii[i];
            if (radius <= 0.0D) continue;
            for (int j = i + 1; j < this.size; j++) {
                if (radii[j] <= 0.0D) continue;
                double between = (j - i) * distance;
                double difference = radius - radii[j];
                if (difference * difference > between * between) {
                    if (difference <= 0.0D) {
                        radii[i] = -1.0D;
                        break;
                    }
                    radii[j] = -1.0D;
                }
                if (between > max) break;
            }
        }
        return radii;
    }

    private boolean staysBesideAir(Level lv, Random r, int x, int y, int z) {
        if (this.discardOnAir <= 0.0F || this.discardOnAir < 1.0F && r.nextFloat() >= this.discardOnAir) return true;
        for (int d = 0; d < 6; d++) if (lv.air(x + Geode.DX[d], y + Geode.DY[d], z + Geode.DZ[d])) return false;
        return true;
    }
}
