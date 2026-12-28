package com.akashiic.vitagenesis.feature;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.noise.Mth;
import com.akashiic.vitagenesis.noise.Sine;

/**
 * The dripstone caves of 1.18: {@code LargeDripstoneFeature}, {@code DripstoneClusterFeature} and
 * {@code PointedDripstoneFeature} with their {@code dripstone_caves} configurations, plus {@code DripstoneUtils}. 26.4
 * calls them speleothems and uses the same features for the spikes of its sulfur caves and the icicles of its ice
 * caves: one instance of this class per material.
 * Pointed blocks use the metadata of Et Futurum: 0..4 point down (tip, frustum, middle, base, tip merge), 5..9 the
 * same pointing up. They stand in water too if blocks can hold it ({@link Level#open}), and only in air otherwise.
 */
final class Speleothem {

    static final int TIP = 0;
    static final int FRUSTUM = 1;
    static final int MIDDLE = 2;
    static final int BASE = 3;
    static final int TIP_MERGE = 4;
    static final int UP = 5;

    /** The full block: {@code base_block}. */
    private final Block block;
    /** The pointed block. */
    private final Block pointed;
    /** {@code replaceable_blocks}: what turns into {@link #block} around the roots, and what a column may stand on. */
    private final LushCaves.Replaceable replaceable;
    /** Shortest column whose root is a base: the rule of the block's own neighbour update. */
    private final int baseFrom;
    /** Radius limit of the large ones, and whether their wind stops at the edge of the 3x3 region (26.4). */
    private final int maxRadius;
    private final boolean clampWind;

    private Speleothem(Block block, Block pointed, LushCaves.Replaceable replaceable, int baseFrom, int maxRadius,
        boolean clampWind) {
        this.block = block;
        this.pointed = pointed;
        this.replaceable = replaceable;
        this.baseFrom = baseFrom;
        this.maxRadius = maxRadius;
        this.clampWind = clampWind;
    }

    static Speleothem dripstone() {
        return dripstone(19, false);
    }

    /** That of 26.4: the large ones are not as wide as in 1.18. */
    static Speleothem newDripstone() {
        return dripstone(16, true);
    }

    private static Speleothem dripstone(int maxRadius, boolean clampWind) {
        return new Speleothem(
            CaveBlocks.dripstoneBlock,
            CaveBlocks.pointedDripstone,
            CaveBlocks::isBaseStone,
            CaveBlocks.dripstoneBaseFrom,
            maxRadius,
            clampWind);
    }

    /** {@code #sulfur_spike_replaceable_blocks}: sulfur and cinnabar. */
    static Speleothem sulfur() {
        return new Speleothem(
            CaveBlocks.sulfur,
            CaveBlocks.sulfurSpike,
            (b, meta) -> b == CaveBlocks.sulfur || b == CaveBlocks.cinnabar,
            3,
            16,
            true);
    }

    /** {@code large_icicle}, {@code #large_icicle_replaceable}: calcite, stone, deepslate, packed ice. */
    static Speleothem largeIcicle() {
        return new Speleothem(
            Blocks.packed_ice,
            CaveBlocks.icicle,
            (b, meta) -> CaveBlocks.isBaseStone(b, meta) || b == CaveBlocks.calcite || b == Blocks.packed_ice,
            3,
            16,
            true);
    }

    /** {@code icicle_cluster}: hangs from packed ice only and replaces nothing. */
    static Speleothem icicle() {
        return new Speleothem(Blocks.packed_ice, CaveBlocks.icicle, (b, meta) -> false, 3, 16, true);
    }

    // ---------------------------------------------------------------------------------------------- DripstoneUtils

    static boolean emptyOrWater(Level lv, int x, int y, int z) {
        return lv.airOrWater(x, y, z);
    }

    static boolean emptyOrWaterOrLava(Level lv, int x, int y, int z) {
        return lv.airOrFluid(x, y, z);
    }

    private boolean base(Level lv, int x, int y, int z) {
        Block b = lv.block(x, y, z);
        return b == this.block || this.replaceable.test(b, lv.meta(x, y, z));
    }

    private boolean placeBlockIfPossible(Level lv, int x, int y, int z) {
        if (!this.replaceable.test(lv.block(x, y, z), lv.meta(x, y, z))) return false;
        return lv.set(x, y, z, this.block, 0);
    }

    /**
     * {@code growPointedDripstone} ({@code growSpeleothem}): a column of {@code height} from {@code y} towards
     * {@code dy} (+1 up, -1 down). The thickness of each block is the one Et Futurum's own update gives it, so a
     * neighbour update does not change it: tip, frustum, then middle by the distance to the tip, the root a base only
     * when the column is at least {@link #baseFrom} tall (3 as in 1.18, but 4 for the dripstone of Et Futurum Requiem).
     * Only tips that meet unmerged, as half of them do in 1.18, merge at the first update.
     */
    private void grow(Level lv, int x, int y, int z, int dy, int height, boolean merge) {
        if (height <= 0 || !this.base(lv, x, y - dy, z)) return;
        int offset = dy > 0 ? UP : 0;
        // cut to the room there is (a cave can be half full of water), so a column always ends in its tip
        int free = 0;
        while (free < height && lv.open(x, y + free * dy, z, this.pointed)) free++;
        height = free;
        for (int i = 0; i < height; i++) {
            int yy = y + i * dy;
            int toTip = height - 1 - i;
            int thickness = Math.min(toTip, MIDDLE);
            if (i == 0 && height >= this.baseFrom) thickness = BASE;
            if (toTip == 0 && merge) thickness = TIP_MERGE;
            lv.setInWater(x, yy, z, this.pointed, thickness + offset);
        }
    }

    /** {@code DripstoneUtils.getDripstoneHeight}. */
    static double dripstoneHeight(double r, double radius, double scale, double bluntness) {
        if (r < bluntness) r = bluntness;
        double d1 = r / radius * 0.384D;
        double d2 = 0.75D * Math.pow(d1, 1.3333333333333333D);
        double d3 = Math.pow(d1, 0.6666666666666666D);
        double d4 = 0.3333333333333333D * Math.log(d1);
        double d5 = Math.max(scale * (d2 - d3 - d4), 0.0D);
        return d5 / 0.384D * radius;
    }

    static boolean circleMostlyEmbeddedInStone(Level lv, int x, int y, int z, int radius) {
        if (emptyOrWaterOrLava(lv, x, y, z)) return false;
        float step = 6.0F / radius;
        for (float a = 0.0F; a < (float) Math.PI * 2.0F; a += step) {
            int i = (int) (Sine.cos(a) * radius);
            int j = (int) (Sine.sin(a) * radius);
            if (emptyOrWaterOrLava(lv, x + i, y, z + j)) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------ LargeDripstoneFeature

    /**
     * {@code large_dripstone}, {@code large_icicle}: search range 30, column radius 3..{@link #maxRadius}, height scale
     * 0.4..2, radius/height 0.33.
     */
    void large(Level lv, Random r, int x, int y, int z) {
        if (!emptyOrWater(lv, x, y, z)) return;
        Placement.Column col = Placement.Column.scan(
            x,
            y,
            z,
            30,
            (a, b, c) -> emptyOrWater(lv, a, b, c),
            (a, b, c) -> this.base(lv, a, b, c) || lv.lava(a, b, c));
        if (col == null || !col.hasFloor() || !col.hasCeiling()) return;
        int height = col.height();
        if (height < 4) return;
        int maxRadius = Mth.clamp((int) (height * 0.33F), 3, this.maxRadius);
        int radius = Placement.uniform(r, 3, maxRadius);
        Large stalactite = new Large(
            this.block,
            x,
            col.ceiling - 1,
            z,
            false,
            radius,
            Placement.uniform(r, 0.3F, 0.9F),
            Placement.uniform(r, 0.4F, 2.0F));
        Large stalagmite = new Large(
            this.block,
            x,
            col.floor + 1,
            z,
            true,
            radius,
            Placement.uniform(r, 0.4F, 1.0F),
            Placement.uniform(r, 0.4F, 2.0F));
        int maxWind = this.clampWind ? 16 - radius : Integer.MAX_VALUE;
        Wind wind = stalactite.suitableForWind() && stalagmite.suitableForWind() ? new Wind(y, r, maxWind) : Wind.NONE;
        boolean a = stalactite.settle(lv, wind);
        boolean b = stalagmite.settle(lv, wind);
        if (a) stalactite.place(lv, r, wind);
        if (b) stalagmite.place(lv, r, wind);
    }

    private static final class Large {

        final Block block;
        int x;
        int y;
        int z;
        final boolean up;
        int radius;
        final double bluntness;
        final double scale;

        Large(Block block, int x, int y, int z, boolean up, int radius, double bluntness, double scale) {
            this.block = block;
            this.x = x;
            this.y = y;
            this.z = z;
            this.up = up;
            this.radius = radius;
            this.bluntness = bluntness;
            this.scale = scale;
        }

        int heightAt(float r) {
            return (int) dripstoneHeight(r, this.radius, this.scale, this.bluntness);
        }

        boolean suitableForWind() {
            return this.radius >= 4 && this.bluntness >= 0.6D;
        }

        /** {@code moveBackUntilBaseIsInsideStoneAndShrinkRadiusIfNecessary}. */
        boolean settle(Level lv, Wind wind) {
            while (this.radius > 1) {
                int yy = this.y;
                int steps = Math.min(10, this.heightAt(0.0F));
                for (int j = 0; j < steps; j++) {
                    if (lv.lava(this.x, yy, this.z)) return false;
                    if (circleMostlyEmbeddedInStone(lv, wind.x(this.x, yy), yy, wind.z(this.z, yy), this.radius)) {
                        this.y = yy;
                        return true;
                    }
                    yy += this.up ? -1 : 1;
                }
                this.radius /= 2;
            }
            return false;
        }

        void place(Level lv, Random r, Wind wind) {
            for (int i = -this.radius; i <= this.radius; i++) {
                for (int j = -this.radius; j <= this.radius; j++) {
                    float d = (float) Math.sqrt(i * i + j * j);
                    if (d > this.radius) continue;
                    int h = this.heightAt(d);
                    if (h <= 0) continue;
                    if (r.nextFloat() < 0.2D) h = (int) (h * Placement.uniform(r, 0.8F, 1.0F));
                    int yy = this.y;
                    boolean placed = false;
                    for (int k = 0; k < h; k++) {
                        int px = wind.x(this.x + i, yy);
                        int pz = wind.z(this.z + j, yy);
                        if (emptyOrWaterOrLava(lv, px, yy, pz)) {
                            placed = true;
                            lv.set(px, yy, pz, this.block, 0);
                        } else if (placed && lv.baseStone(px, yy, pz)) {
                            break;
                        }
                        yy += this.up ? 1 : -1;
                    }
                }
            }
        }
    }

    /** {@code WindOffsetter}: leans large dripstone sideways by a constant speed per block from the origin. */
    private static final class Wind {

        static final Wind NONE = new Wind();

        private final int originY;
        private final double vx;
        private final double vz;
        /** Farthest a block moves; {@link Integer#MAX_VALUE}: no limit. */
        private final int max;
        private final boolean active;

        Wind(int originY, Random r, int max) {
            this.originY = originY;
            float speed = Placement.uniform(r, 0.0F, 0.3F);
            float angle = Placement.uniform(r, 0.0F, (float) Math.PI);
            this.vx = Sine.cos(angle) * speed;
            this.vz = Sine.sin(angle) * speed;
            this.max = max;
            this.active = true;
        }

        private Wind() {
            this.originY = 0;
            this.vx = 0.0D;
            this.vz = 0.0D;
            this.max = 0;
            this.active = false;
        }

        // BlockPos.offset(double, double, double) floors each coordinate
        int x(int x, int y) {
            return this.active ? this.move(x, this.vx * (this.originY - y)) : x;
        }

        int z(int z, int y) {
            return this.active ? this.move(z, this.vz * (this.originY - y)) : z;
        }

        private int move(int from, double offset) {
            if (this.max == Integer.MAX_VALUE) return Mth.floor(from + offset);
            return from + Mth.clamp(Mth.floor(offset), -this.max, this.max);
        }
    }

    // --------------------------------------------------------------------------------------- DripstoneClusterFeature

    /**
     * {@code dripstone_cluster}: search 12, height 3..6, radius 2..8, wetness N(0.1, 0.3) in 0.1..0.9, density
     * 0.3..0.7.
     */
    void dripstoneCluster(Level lv, Random r, int x, int y, int z) {
        if (!emptyOrWater(lv, x, y, z)) return;
        int height = Placement.uniform(r, 3, 6);
        float wetness = Placement.clampedNormal(r, 0.1F, 0.3F, 0.1F, 0.9F);
        float density = Placement.uniform(r, 0.3F, 0.7F);
        int rx = Placement.uniform(r, 2, 8);
        int rz = Placement.uniform(r, 2, 8);
        for (int i = -rx; i <= rx; i++) {
            for (int j = -rz; j <= rz; j++) {
                double chance = columnChance(rx, rz, i, j);
                this.clusterColumn(lv, r, x + i, y, z + j, i, j, wetness, chance, height, density);
            }
        }
    }

    /** {@code sulfur_spike_cluster}: search 12, height 1..4, radius 2..8, never wet, density 0.3..0.7. */
    void sulfurCluster(Level lv, Random r, int x, int y, int z) {
        if (!emptyOrWater(lv, x, y, z)) return;
        int height = Placement.uniform(r, 1, 4);
        float density = Placement.uniform(r, 0.3F, 0.7F);
        int rx = Placement.uniform(r, 2, 8);
        int rz = Placement.uniform(r, 2, 8);
        for (int i = -rx; i <= rx; i++) {
            for (int j = -rz; j <= rz; j++) {
                this.clusterColumn(lv, r, x + i, y, z + j, i, j, 0.0F, columnChance(rx, rz, i, j), height, density);
            }
        }
    }

    /**
     * {@code icicle_cluster}: ceilings only and never in water, search 32, height 3..5, radius 6, density 0.3..0.7. The
     * cluster replaces no block, so icicles hang only where the ceiling is packed ice.
     */
    void icicleCluster(Level lv, Random r, int x, int y, int z) {
        if (!emptyOrWater(lv, x, y, z)) return;
        int height = Placement.uniform(r, 3, 5);
        float density = Placement.uniform(r, 0.3F, 0.7F);
        for (int i = -6; i <= 6; i++) {
            for (int j = -6; j <= 6; j++) {
                Placement.Column col = Placement.Column
                    .scan(x + i, y, z + j, 32, (a, b, c) -> lv.air(a, b, c), (a, b, c) -> !emptyOrWater(lv, a, b, c));
                if (col == null || !col.hasCeiling() || r.nextDouble() >= columnChance(6, 6, i, j)) continue;
                int limit = col.hasFloor() ? Math.min(height, col.height()) : height;
                this.grow(lv, x + i, col.ceiling - 1, z + j, -1, columnHeight(r, i, j, density, limit), false);
            }
        }
    }

    /** The settings of a {@code SpeleothemClusterFeature} of 26.4 that differ between the materials. */
    enum Cluster {

        DRIPSTONE(3, 6, 2, 8, 12, false),
        SULFUR(1, 4, 2, 8, 12, false),
        ICICLE(3, 5, 6, 6, 32, true);

        final int minHeight;
        final int maxHeight;
        final int minRadius;
        final int maxRadius;
        final int search;
        /** Only on ceilings, and not in water. */
        final boolean hanging;

        Cluster(int minHeight, int maxHeight, int minRadius, int maxRadius, int search, boolean hanging) {
            this.minHeight = minHeight;
            this.maxHeight = maxHeight;
            this.minRadius = minRadius;
            this.maxRadius = maxRadius;
            this.search = search;
            this.hanging = hanging;
        }
    }

    /** The clusters of 26.4 draw for draw; {@link #dripstoneCluster} and the others are older. */
    void cluster(Level lv, Random r, int x, int y, int z, Cluster kind) {
        if (!emptyOrWater(lv, x, y, z)) return;
        int height = Placement.uniform(r, kind.minHeight, kind.maxHeight);
        float wetness = kind == Cluster.DRIPSTONE ? Placement.clampedNormal(r, 0.1F, 0.3F, 0.1F, 0.9F) : 0.0F;
        float density = Placement.uniform(r, 0.3F, 0.7F);
        boolean oneRadius = kind.minRadius == kind.maxRadius;
        int rx = oneRadius ? kind.maxRadius : Placement.uniform(r, kind.minRadius, kind.maxRadius);
        int rz = oneRadius ? kind.maxRadius : Placement.uniform(r, kind.minRadius, kind.maxRadius);
        for (int i = -rx; i <= rx; i++) {
            for (int j = -rz; j <= rz; j++) {
                this.column(lv, r, x + i, y, z + j, i, j, wetness, columnChance(rx, rz, i, j), height, density, kind);
            }
        }
    }

    private void column(Level lv, Random r, int x, int y, int z, int dx, int dz, float wetness, double chance,
        int height, float density, Cluster kind) {
        Placement.Test open = kind.hanging ? lv::air : (a, b, c) -> emptyOrWater(lv, a, b, c);
        Placement.Column col = Placement.Column
            .scan(x, y, z, kind.search, open, (a, b, c) -> !emptyOrWater(lv, a, b, c));
        if (col == null) return;
        boolean hasCeiling = col.hasCeiling();
        boolean hasFloor = col.hasFloor() && !kind.hanging;
        if (!hasCeiling && !hasFloor) return;
        int ceiling = col.ceiling;
        int floor = col.floor;
        if (r.nextFloat() < wetness && hasFloor && this.canPlacePool(lv, x, floor, z)) {
            lv.set(x, floor, z, Blocks.water, 0);
            floor--;
        }
        int down = 0;
        if (r.nextDouble() < chance && hasCeiling && !lv.lava(x, ceiling, z)) {
            this.replaceWithBlocks(lv, x, ceiling, z, Placement.uniform(r, 2, kind.hanging ? 3 : 4), 1);
            int limit = height;
            if (kind.hanging) limit = col.hasFloor() ? Math.min(height, col.height()) : height;
            else if (hasFloor) limit = Math.min(height, ceiling - floor);
            down = columnHeight(r, dx, dz, density, limit);
        }
        int up = 0;
        if (r.nextDouble() < chance && hasFloor && !lv.lava(x, floor, z)) {
            this.replaceWithBlocks(lv, x, floor, z, Placement.uniform(r, 2, 4), -1);
            up = hasCeiling ? Math.max(0, down + Placement.uniform(r, -1, 1))
                : columnHeight(r, dx, dz, density, height);
        }
        if (hasCeiling && hasFloor && ceiling - down <= floor + up) {
            int lowest = Math.max(ceiling - down, floor + 1);
            int highest = Math.min(floor + up, ceiling - 1);
            int meet = Placement.uniform(r, lowest, highest + 1);
            down = ceiling - meet;
            up = meet - 1 - floor;
        }
        if (hasCeiling) down = free(open, x, ceiling - 1, z, -1, down);
        if (hasFloor) up = free(open, x, floor + 1, z, 1, up);
        boolean merge = r.nextBoolean() && down > 0
            && up > 0
            && hasCeiling
            && hasFloor
            && down + up == ceiling - floor - 1;
        if (hasCeiling) this.grow(lv, x, ceiling - 1, z, -1, down, merge);
        if (hasFloor) this.grow(lv, x, floor + 1, z, 1, up, merge);
    }

    private static int free(Placement.Test open, int x, int y, int z, int dy, int height) {
        int free = 0;
        while (free < height && open.test(x, y + free * dy, z)) free++;
        return free;
    }

    private static double columnChance(int rx, int rz, int x, int z) {
        int edge = Math.min(rx - Math.abs(x), rz - Math.abs(z));
        // chance 0.1 at the edge, 1 from 3 blocks inside
        return Mth.clampedMap(edge, 0.0D, 3.0D, 0.1D, 1.0D);
    }

    private void clusterColumn(Level lv, Random r, int x, int y, int z, int dx, int dz, float wetness, double chance,
        int height, float density) {
        Placement.Column col = Placement.Column
            .scan(x, y, z, 12, (a, b, c) -> emptyOrWater(lv, a, b, c), (a, b, c) -> !emptyOrWater(lv, a, b, c));
        if (col == null || !col.hasCeiling() && !col.hasFloor()) return;
        int ceiling = col.ceiling;
        int floor = col.floor;
        boolean wet = r.nextFloat() < wetness;
        if (wet && col.hasFloor() && this.canPlacePool(lv, x, floor, z)) {
            lv.set(x, floor, z, Blocks.water, 0);
            floor = floor - 1;
        }
        boolean hasFloor = floor != Placement.Column.NONE;
        int stalactite;
        if (col.hasCeiling() && r.nextDouble() < chance && !lv.lava(x, ceiling, z)) {
            this.replaceWithBlocks(lv, x, ceiling, z, Placement.uniform(r, 2, 4), 1);
            int limit = hasFloor ? Math.min(height, ceiling - floor) : height;
            stalactite = columnHeight(r, dx, dz, density, limit);
        } else {
            stalactite = 0;
        }
        int stalagmite;
        if (hasFloor && r.nextDouble() < chance && !lv.lava(x, floor, z)) {
            this.replaceWithBlocks(lv, x, floor, z, Placement.uniform(r, 2, 4), -1);
            stalagmite = col.hasCeiling() ? Math.max(0, stalactite + Placement.uniform(r, -1, 1))
                : columnHeight(r, dx, dz, density, height);
        } else {
            stalagmite = 0;
        }
        int top;
        int bottom;
        if (col.hasCeiling() && hasFloor && ceiling - stalactite <= floor + stalagmite) {
            int lo = Math.max(ceiling - stalactite, floor + 1);
            int hi = Math.min(floor + stalagmite, ceiling - 1);
            int meet = Placement.uniform(r, lo, hi + 1);
            top = ceiling - meet;
            bottom = meet - 1 - floor;
        } else {
            top = stalactite;
            bottom = stalagmite;
        }
        int columnHeight = col.hasCeiling() && hasFloor ? ceiling - floor - 1 : -1;
        boolean merge = r.nextBoolean() && top > 0 && bottom > 0 && top + bottom == columnHeight;
        if (col.hasCeiling()) this.grow(lv, x, ceiling - 1, z, -1, top, merge);
        if (hasFloor) this.grow(lv, x, floor + 1, z, 1, bottom, merge);
    }

    private static int columnHeight(Random r, int dx, int dz, float density, int maxHeight) {
        if (r.nextFloat() > density) return 0;
        int d = Math.abs(dx) + Math.abs(dz);
        float mean = (float) Mth.clampedMap(d, 0.0D, 8.0D, maxHeight / 2.0D, 0.0D);
        return (int) Placement.clampedNormal(r, mean, 3.0F, 0.0F, maxHeight);
    }

    private boolean canPlacePool(Level lv, int x, int y, int z) {
        if (lv.water(x, y, z) || lv.block(x, y, z) == this.block || lv.block(x, y, z) == this.pointed) {
            return false;
        }
        if (lv.water(x, y + 1, z)) return false;
        return adjacentToWaterOk(lv, x + 1, y, z) && adjacentToWaterOk(lv, x - 1, y, z)
            && adjacentToWaterOk(lv, x, y, z + 1)
            && adjacentToWaterOk(lv, x, y, z - 1)
            && adjacentToWaterOk(lv, x, y - 1, z);
    }

    private static boolean adjacentToWaterOk(Level lv, int x, int y, int z) {
        return lv.baseStone(x, y, z) || lv.water(x, y, z);
    }

    private void replaceWithBlocks(Level lv, int x, int y, int z, int thickness, int dy) {
        for (int i = 0; i < thickness; i++) {
            if (!this.placeBlockIfPossible(lv, x, y + i * dy, z)) return;
        }
    }

    // ---------------------------------------------------------------------------------------- PointedDripstoneFeature

    /** {@code pointed_dripstone}, {@code sulfur_spike}: taller 0.2, directional spread 0.7, radius 2 / 3 spread 0.5. */
    void pointed(Level lv, Random r, int x, int y, int z) {
        boolean up = this.base(lv, x, y + 1, z);
        boolean down = this.base(lv, x, y - 1, z);
        int dy;
        if (up && down) {
            dy = r.nextBoolean() ? -1 : 1;
        } else if (up) {
            dy = -1;
        } else if (down) {
            dy = 1;
        } else {
            return;
        }
        int rootY = y - dy;
        this.patch(lv, r, x, rootY, z);
        int height = r.nextFloat() < 0.2F && emptyOrWater(lv, x, y + dy, z) ? 2 : 1;
        this.grow(lv, x, y, z, dy, height, false);
    }

    private static final int[][] HORIZONTAL = { { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 } }; // N, E, S, W

    private void patch(Level lv, Random r, int x, int y, int z) {
        this.placeBlockIfPossible(lv, x, y, z);
        for (int[] d : HORIZONTAL) {
            if (r.nextFloat() > 0.7F) continue;
            int px = x + d[0];
            int pz = z + d[1];
            this.placeBlockIfPossible(lv, px, y, pz);
            if (r.nextFloat() > 0.5F) continue;
            int s = r.nextInt(6);
            int qx = px + Geode.DX[s];
            int qy = y + Geode.DY[s];
            int qz = pz + Geode.DZ[s];
            this.placeBlockIfPossible(lv, qx, qy, qz);
            if (r.nextFloat() > 0.5F) continue;
            int t = r.nextInt(6);
            this.placeBlockIfPossible(lv, qx + Geode.DX[t], qy + Geode.DY[t], qz + Geode.DZ[t]);
        }
    }
}
