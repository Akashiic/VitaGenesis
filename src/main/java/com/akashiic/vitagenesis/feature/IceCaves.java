package com.akashiic.vitagenesis.feature;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.noise.Mth;

/**
 * The ice caves of 26.4 besides their icicles ({@link Speleothem}): snow layers, ice crystals, and crevasses with water
 * at the bottom hidden under brittle ice ({@code CrevasseFeature}).
 */
final class IceCaves {

    /** ForgeDirection.UP. */
    private static final int CRYSTAL_UP = 1;

    // ice_crevasse
    private static final int MAX_WIDTH = 4;
    private static final int MAX_LENGTH = 16;
    private static final int MIN_FOOTPRINT = 10;
    private static final int SEARCH_RANGE = 8;
    private static final float TWISTINESS = 4.0F;
    private static final float TAPERING = 0.6F;
    private static final float TURN_FACTOR = 0.05F;

    private static final int[][] SIDES = { { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 } };

    private IceCaves() {}

    /** One snow layer; 1.7.10 snow does not lie on packed ice, so it only covers the other rock. */
    static void snow(Level lv, int x, int y, int z) {
        if (lv.air(x, y, z) && Blocks.snow_layer.canPlaceBlockAt(lv.world, x, y, z))
            lv.set(x, y, z, Blocks.snow_layer, 0);
    }

    static void crystal(Level lv, int x, int y, int z) {
        if (lv.air(x, y, z)) lv.set(x, y, z, CaveBlocks.iceCrystal, CRYSTAL_UP);
    }

    /** {@code #ice_crevasse_replaceables}. */
    static boolean carvable(Level lv, int x, int y, int z) {
        Block b = lv.block(x, y, z);
        return b == Blocks.packed_ice || b == CaveBlocks.calcite || CaveBlocks.isBaseStone(b, lv.meta(x, y, z));
    }

    private static final class Column {

        final int x;
        final int z;
        /** The ground: what becomes brittle ice. */
        final int surface;
        final int bottom;
        final Block block;
        final int meta;

        Column(Level lv, int x, int surface, int z, int depth) {
            this.x = x;
            this.z = z;
            this.surface = surface;
            this.bottom = surface - depth;
            this.block = lv.block(x, surface, z);
            this.meta = lv.meta(x, surface, z);
        }
    }

    /** Sorted as Minecraft carves the columns: by x, then z. */
    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL ^ 0x80000000L;
    }

    /** From an origin on the ground: two arms in opposite directions, carved together. */
    static void crevasse(Level lv, Random r, int x, int y, int z) {
        int carveDepth = Placement.uniform(r, 6, 10);
        if (y <= lv.minY + carveDepth) return;
        float yaw = r.nextFloat() * (float) (Math.PI * 2);
        int fillDepth = Placement.uniform(r, 4, 6);
        Map<Long, Column> columns = new TreeMap<>();
        arm(lv, r, columns, x, y, z, carveDepth, yaw);
        arm(lv, r, columns, x, y, z, carveDepth, yaw + (float) Math.PI);
        columns = connected(columns, x, z);
        if (columns.size() < MIN_FOOTPRINT) return;
        int lowest = Integer.MAX_VALUE;
        for (Column c : columns.values()) lowest = Math.min(lowest, c.surface);
        int fillLevel = Math.min(y - fillDepth, lowest - 1);
        for (Column c : columns.values()) carve(lv, columns, c, fillLevel);
    }

    /** Highest ground (a carvable block under air) around a height, or {@link Integer#MIN_VALUE}. */
    private static int surface(Level lv, int x, int y, int z) {
        int yy = y + SEARCH_RANGE / 2;
        boolean airAbove = lv.air(x, yy + 1, z);
        for (int end = Math.max(lv.minY, yy - SEARCH_RANGE); yy >= end; yy--) {
            if (airAbove && carvable(lv, x, yy, z)) return yy;
            airAbove = lv.air(x, yy, z);
        }
        return Integer.MIN_VALUE;
    }

    private static void arm(Level lv, Random r, Map<Long, Column> columns, int ox, int oy, int oz, int carveDepth,
        float yaw) {
        int length = MAX_LENGTH / 2;
        double cx = ox;
        double cz = oz;
        int y = oy;
        float turn = 0.0F;
        for (int step = 0; step < length; step++) {
            cx += Math.cos(yaw);
            cz += Math.sin(yaw);
            float direction = (float) r.nextGaussian();
            turn = turn * 0.5F + direction * r.nextFloat() * TWISTINESS;
            yaw += turn * TURN_FACTOR;
            int bx = Mth.floor(cx);
            int bz = Mth.floor(cz);
            int ground = surface(lv, bx, y, bz);
            if (ground == Integer.MIN_VALUE) continue;
            float taper = 1.0F - (float) step / length * TAPERING;
            float radius = Math.max(MAX_WIDTH * 0.5F * taper, 0.5F);
            int maxDepth = Math.max((int) (carveDepth * taper), 1);
            int reach = (int) Math.ceil(radius);
            for (int x = bx - reach; x <= bx + reach; x++) {
                for (int z = bz - reach; z <= bz + reach; z++) {
                    int dx = x - bx;
                    int dz = z - bz;
                    if (dx * dx + dz * dz > radius * radius || columns.containsKey(key(x, z))) continue;
                    int top = surface(lv, x, ground, z);
                    // the brittle ice has to go where Level can write, or the crevasse would be an open hole
                    if (top == Integer.MIN_VALUE || !lv.writable(x, top, z)) continue;
                    int depth = 1;
                    while (depth < maxDepth && carvable(lv, x, top - depth, z)) depth++;
                    columns.put(key(x, z), new Column(lv, x, top, z, depth - 1));
                }
            }
            y = ground;
        }
    }

    private static boolean steep(Map<Long, Column> columns, Column c) {
        for (int[] s : SIDES) {
            Column n = columns.get(key(c.x + s[0], c.z + s[1]));
            if (n != null && Math.abs(c.surface - n.surface) > 1) return true;
        }
        return false;
    }

    /** The columns connected to the origin without a step of more than one block. */
    private static Map<Long, Column> connected(Map<Long, Column> columns, int x, int z) {
        Column origin = columns.get(key(x, z));
        if (origin == null || steep(columns, origin)) return Collections.emptyMap();
        Map<Long, Column> out = new TreeMap<>();
        ArrayDeque<Column> open = new ArrayDeque<>();
        out.put(key(x, z), origin);
        open.add(origin);
        while (!open.isEmpty()) {
            Column c = open.remove();
            for (int[] s : SIDES) {
                long k = key(c.x + s[0], c.z + s[1]);
                Column n = columns.get(k);
                if (n == null || out.containsKey(k) || steep(columns, n)) continue;
                out.put(k, n);
                open.add(n);
            }
        }
        return out;
    }

    private static void carve(Level lv, Map<Long, Column> columns, Column c, int fillLevel) {
        boolean carved = false;
        for (int y = c.surface; y >= c.bottom; y--) {
            boolean fill = y <= fillLevel;
            if (!fill && liquidBeside(lv, c.x, y, c.z)) break;
            // walls: what is open around the crevasse is closed with the block of the ground
            for (int[] s : SIDES) {
                int nx = c.x + s[0];
                int nz = c.z + s[1];
                if (lv.solid(nx, y, nz)) continue;
                Column n = columns.get(key(nx, nz));
                if (n != null && y >= n.bottom && y <= n.surface) continue;
                if (fill ? !lv.water(nx, y, nz) : !lv.air(nx, y, nz)) lv.set(nx, y, nz, c.block, c.meta);
            }
            lv.set(c.x, y, c.z, fill ? Blocks.water : Blocks.air, 0);
            if (fill && y == c.bottom && !lv.solid(c.x, y - 1, c.z) && !lv.water(c.x, y - 1, c.z))
                lv.set(c.x, y - 1, c.z, c.block, c.meta);
            carved = true;
        }
        if (carved) lv.set(c.x, c.surface, c.z, CaveBlocks.brittleIce, 0);
    }

    private static boolean liquidBeside(Level lv, int x, int y, int z) {
        for (int[] s : SIDES) {
            if (lv.block(x + s[0], y, z + s[1])
                .getMaterial()
                .isLiquid()) return true;
        }
        return false;
    }
}
