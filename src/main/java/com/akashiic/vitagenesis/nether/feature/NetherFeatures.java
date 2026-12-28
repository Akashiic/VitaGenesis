package com.akashiic.vitagenesis.nether.feature;

import static com.akashiic.vitagenesis.nether.feature.FeatureBlocks.*;
import static com.akashiic.vitagenesis.nether.terrain.NetherChunk.*;

import java.util.Arrays;

import com.akashiic.vitagenesis.nether.biome.NetherBiomes;
import com.akashiic.vitagenesis.nether.noise.FeatureRandom;

/**
 * The features of the five biomes of the Nether of 26.4: {@code ChunkGenerator.applyBiomeDecoration} without the
 * structures, in the same order and with the same draws, so that a chunk gets the same blocks as in the game
 * ({@code tools/parity}). The numbers of each feature are those of {@code data/minecraft/worldgen/placed_feature}.
 *
 * <p>
 * Three features of the biomes are left out because they never place anything: {@code spring_lava} (only in the stone
 * of the overworld) and the two normal mushrooms (only below the top of the world, and the top is the roof).
 *
 * <p>
 * One instance per world and thread.
 */
public final class NetherFeatures {

    /** The features that a mod can forbid by an event of 1.7.10, for {@link #decorate}. */
    public static final int SPRINGS = 1;
    public static final int FIRES = 1 << 1;
    public static final int GLOWSTONES = 1 << 2;
    public static final int MUSHROOMS = 1 << 3;
    public static final int QUARTZ = 1 << 4;

    private static final int WASTES = 1 << NetherBiomes.NETHER_WASTES;
    private static final int VALLEY = 1 << NetherBiomes.SOUL_SAND_VALLEY;
    private static final int CRIMSON = 1 << NetherBiomes.CRIMSON_FOREST;
    private static final int WARPED = 1 << NetherBiomes.WARPED_FOREST;
    private static final int DELTAS = 1 << NetherBiomes.BASALT_DELTAS;
    private static final int ALL = WASTES | VALLEY | CRIMSON | WARPED | DELTAS;
    private static final int NOT_DELTAS = ALL & ~DELTAS;

    /** The steps of the generation of 26.4 that have features here. */
    private static final int LOCAL_MODIFICATIONS = 2;
    private static final int SURFACE_STRUCTURES = 4;
    private static final int UNDERGROUND_DECORATION = 7;
    private static final int VEGETAL_DECORATION = 9;

    private final long seed;
    private final FeatureRandom random = new FeatureRandom();
    /** Two longs per column: the heights with ground below them. */
    private final long[] layers = new long[512];
    private int[] spots = new int[256];

    private FeatureArea area;
    private NetherBiomes.Area biomes;
    private int minX;
    private int minZ;
    private long decorationSeed;
    /** Of the chunk, as bits. */
    private int present;
    /** Of the current feature. */
    private int wanted;

    public NetherFeatures(long seed) {
        this.seed = seed;
    }

    /**
     * Places the features of a chunk; they reach into the ones around it.
     *
     * @param area   reset to this chunk
     * @param denied those that are not to be placed, e.g. {@link #SPRINGS}
     */
    public void decorate(FeatureArea area, NetherBiomes.Area biomes, int chunkX, int chunkZ, int denied) {
        this.decorate(area, biomes, chunkX, chunkZ, denied, () -> {});
    }

    /** @param fortresses what builds them, which 26.4 does after the deltas and before the ores */
    public void decorate(FeatureArea area, NetherBiomes.Area biomes, int chunkX, int chunkZ, int denied,
        Runnable fortresses) {
        this.area = area;
        this.biomes = biomes;
        this.present = biomes.all();
        this.minX = chunkX << 4;
        this.minZ = chunkZ << 4;
        this.decorationSeed = this.random.setDecorationSeed(this.seed, this.minX, this.minZ);
        boolean springs = (denied & SPRINGS) == 0;
        boolean fires = (denied & FIRES) == 0;
        boolean glowstones = (denied & GLOWSTONES) == 0;
        boolean mushrooms = (denied & MUSHROOMS) == 0;
        boolean quartz = (denied & QUARTZ) == 0;

        int step = LOCAL_MODIFICATIONS;
        if (this.starts(step, 0, VALLEY)) this.pillars();

        step = SURFACE_STRUCTURES;
        if (this.starts(step, 0, DELTAS)) this.deltas();
        if (this.starts(step, 1, DELTAS)) this.columns(4, false);
        if (this.starts(step, 2, DELTAS)) this.columns(2, true);

        fortresses.run();
        step = UNDERGROUND_DECORATION;
        if (this.starts(step, 0, DELTAS)) this.blobs(75, BASALT);
        if (this.starts(step, 1, DELTAS)) this.blobs(25, BLACKSTONE);
        if (springs && this.starts(step, 2, DELTAS)) this.springs(16, 4, DELTA_SPRING_WALLS, true, 4);
        if (springs && this.starts(step, 3, NOT_DELTAS)) this.springs(8, 4, NETHERRACKS, false, 4);
        if (fires && this.starts(step, 4, ALL)) this.fires(FIRE, NETHERRACK);
        if (fires && this.starts(step, 5, ALL & ~CRIMSON)) this.fires(SOUL_FIRE, SOUL_SOIL);
        if (glowstones && this.starts(step, 6, ALL)) {
            this.glowstones(this.random.nextInt(this.random.nextInt(10) + 1), 4);
        }
        if (glowstones && this.starts(step, 7, ALL)) this.glowstones(10, 0);
        if (this.starts(step, 8, VALLEY)) this.patch(0, 0, CRIMSON_ROOTS, PLANT_GROUND);
        if (mushrooms && this.starts(step, 9, WASTES | DELTAS)) this.mushrooms(BROWN_MUSHROOM);
        if (mushrooms && this.starts(step, 10, WASTES | DELTAS)) this.mushrooms(RED_MUSHROOM);
        if (this.starts(step, 11, ALL)) this.ores(4, 27, 36, MAGMA, 33);
        if (springs && this.starts(step, 12, DELTAS)) this.springs(32, 10, NETHERRACKS, false, 5);
        if (this.starts(step, 13, DELTAS)) this.ores(20, 10, 117, GOLD_ORE, 10);
        if (quartz && this.starts(step, 14, DELTAS)) this.ores(32, 10, 117, QUARTZ_ORE, 14);
        if (springs && this.starts(step, 15, NOT_DELTAS)) this.springs(16, 10, NETHERRACKS, false, 5);
        if (this.starts(step, 16, VALLEY)) this.ores(12, 0, 31, SOUL_SAND, 12);
        if (this.starts(step, 17, NOT_DELTAS)) this.ores(2, 5, 41, GRAVEL, 33);
        if (this.starts(step, 18, NOT_DELTAS)) this.ores(2, 5, 31, BLACKSTONE, 33);
        if (this.starts(step, 19, NOT_DELTAS)) this.ores(10, 10, 117, GOLD_ORE, 10);
        if (quartz && this.starts(step, 20, NOT_DELTAS)) this.ores(16, 10, 117, QUARTZ_ORE, 14);
        if (this.starts(step, 21, ALL)) this.largeDebris();
        if (this.starts(step, 22, ALL)) this.smallDebris();

        step = VEGETAL_DECORATION;
        if (this.starts(step, 3, WARPED)) this.hugeFungi(false);
        if (this.starts(step, 4, WARPED)) this.vegetation(5, 100, 85, 86, 99);
        if (this.starts(step, 5, WARPED)) this.sprouts();
        if (this.starts(step, 6, WARPED)) this.twistingVines();
        if (this.starts(step, 7, CRIMSON)) this.weepingVines();
        if (this.starts(step, 8, CRIMSON)) this.hugeFungi(true);
        if (this.starts(step, 9, CRIMSON)) this.vegetation(6, 99, 0, 87, 98);
    }

    /** @return whether the chunk has any of the biomes; the draws of a feature depend on nothing before it */
    private boolean starts(int step, int index, int wanted) {
        if ((this.present & wanted) == 0) return false;
        this.wanted = wanted;
        this.random.setFeatureSeed(this.decorationSeed, index, step);
        return true;
    }

    /** {@code in_square}. */
    private int x() {
        return this.minX + this.random.nextInt(16);
    }

    private int z() {
        return this.minZ + this.random.nextInt(16);
    }

    private int between(int min, int max) {
        return min + this.random.nextInt(max - min + 1);
    }

    /** A {@code trapezoid} without plateau. */
    private int triangle(int reach) {
        return this.random.nextInt(reach + 1) - this.random.nextInt(reach + 1);
    }

    /** The {@code trapezoid} from -4 to 1 with a plateau of 3. */
    private int vineOffset() {
        return -4 + this.random.nextInt(5) + this.random.nextInt(2);
    }

    /** {@code biome}: whether the feature belongs to the biome of a block of the chunk. */
    private boolean isInBiome(int x, int y, int z) {
        return (1 << this.biomes.at(x & 15, y, z & 15) & this.wanted) != 0;
    }

    private void pillars() {
        for (int i = 0; i < 10; i++) {
            int x = this.x();
            int z = this.z();
            int y = this.between(0, 127);
            if (this.area.isAir(x, y, z) && !this.area.isAir(x, y + 1, z) && this.isInBiome(x, y, z)) {
                BasaltFeatures.pillar(this.area, this.random, x, y, z);
            }
        }
    }

    private void deltas() {
        int count = this.spotsOnEveryLayer(40);
        for (int i = 0; i < count; i += 3) {
            BasaltFeatures.delta(this.area, this.random, this.spots[i], this.spots[i + 1], this.spots[i + 2]);
        }
    }

    private void columns(int perLayer, boolean large) {
        int count = this.spotsOnEveryLayer(perLayer);
        for (int i = 0; i < count; i += 3) {
            BasaltFeatures.columns(this.area, this.random, this.spots[i], this.spots[i + 1], this.spots[i + 2], large);
        }
    }

    private void blobs(int count, byte stone) {
        for (int i = 0; i < count; i++) {
            int x = this.x();
            int z = this.z();
            int y = this.between(0, 127);
            if (this.isInBiome(x, y, z)) BasaltFeatures.blob(this.area, this.random, x, y, z, stone);
        }
    }

    /** @param rocks how many of the four sides and the block below are walls; the others have to be air */
    private void springs(int count, int margin, long walls, boolean ground, int rocks) {
        for (int i = 0; i < count; i++) {
            int x = this.x();
            int z = this.z();
            int y = this.between(margin, 127 - margin);
            if (!this.isInBiome(x, y, z) || !this.area.is(walls, x, y + 1, z)) continue;
            if (ground && !this.area.is(walls, x, y - 1, z)) continue;
            byte block = this.area.get(x, y, z);
            if (block != AIR && !in(walls, block)) continue;
            byte[] sides = { this.area.get(x - 1, y, z), this.area.get(x + 1, y, z), this.area.get(x, y, z - 1),
                this.area.get(x, y, z + 1), this.area.get(x, y - 1, z) };
            int walled = 0;
            int open = 0;
            for (byte side : sides) {
                if (in(walls, side)) walled++;
                else if (side == AIR) open++;
            }
            if (walled == rocks && open == 5 - rocks) this.area.setSpring(x, y, z);
        }
    }

    private void fires(byte fire, byte ground) {
        int count = this.random.nextInt(6);
        for (int i = 0; i < count; i++) {
            int x = this.x();
            int z = this.z();
            int y = this.between(4, 123);
            if (this.isInBiome(x, y, z)) this.scatter(x, y, z, 96, fire, 1L << ground);
        }
    }

    /** A patch at one of the corners of the chunk or, with 15, anywhere in it. */
    private void patch(int dx, int dz, byte plant, long ground) {
        int y = this.between(0, 127);
        if (this.isInBiome(this.minX + dx, y, this.minZ + dz)) {
            this.scatter(this.minX + dx, y, this.minZ + dz, 96, plant, ground);
        }
    }

    private void mushrooms(byte mushroom) {
        if (this.random.nextFloat() >= 0.5F) return;
        int dx = this.random.nextInt(16);
        int dz = this.random.nextInt(16);
        this.patch(dx, dz, mushroom, FULL);
    }

    private void scatter(int x, int y, int z, int tries, byte plant, long ground) {
        for (int i = 0; i < tries; i++) {
            int bx = x + this.triangle(7);
            int by = y + this.triangle(3);
            int bz = z + this.triangle(7);
            if (this.area.isAir(bx, by, bz) && this.area.is(ground, bx, by - 1, bz)) this.area.set(bx, by, bz, plant);
        }
    }

    private void glowstones(int count, int margin) {
        for (int i = 0; i < count; i++) {
            int x = this.x();
            int z = this.z();
            int y = this.between(margin, 127 - margin);
            if (!this.area.isAir(x, y, z) || !this.area.is(BASE_STONE, x, y + 1, z) || !this.isInBiome(x, y, z)) {
                continue;
            }
            this.area.set(x, y, z, GLOWSTONE);
            for (int n = 0; n < 1500; n++) {
                int bx = x + this.triangle(7);
                int by = y + this.between(-11, 0);
                int bz = z + this.triangle(7);
                this.spread(bx, by, bz, 1L << GLOWSTONE, GLOWSTONE);
            }
        }
    }

    /** {@code random_neighbor_spread}: grows into air that touches what it grows on with exactly one side. */
    private void spread(int x, int y, int z, long neighbors, byte block) {
        if (!this.area.isAir(x, y, z)) return;
        int touching = 0;
        if (this.area.is(neighbors, x, y - 1, z)) touching++;
        if (this.area.is(neighbors, x, y + 1, z)) touching++;
        if (this.area.is(neighbors, x, y, z - 1)) touching++;
        if (this.area.is(neighbors, x, y, z + 1)) touching++;
        if (this.area.is(neighbors, x - 1, y, z)) touching++;
        if (this.area.is(neighbors, x + 1, y, z)) touching++;
        if (touching == 1) this.area.set(x, y, z, block);
    }

    private void ores(int count, int minY, int maxY, byte ore, int size) {
        for (int i = 0; i < count; i++) {
            int x = this.x();
            int z = this.z();
            int y = this.between(minY, maxY);
            if (this.isInBiome(x, y, z)) OreFeatures.vein(this.area, this.random, x, y, z, ore, size);
        }
    }

    private void largeDebris() {
        int x = this.x();
        int z = this.z();
        int y = 8 + this.random.nextInt(9) + this.random.nextInt(9);
        if (this.isInBiome(x, y, z)) OreFeatures.debris(this.area, this.random, x, y, z, 3);
    }

    private void smallDebris() {
        int x = this.x();
        int z = this.z();
        int y = this.between(8, 119);
        if (this.isInBiome(x, y, z)) OreFeatures.debris(this.area, this.random, x, y, z, 2);
    }

    private void hugeFungi(boolean crimson) {
        int count = this.spotsOnEveryLayer(8);
        for (int i = 0; i < count; i += 3) {
            HugeFungus.place(this.area, this.random, this.spots[i], this.spots[i + 1], this.spots[i + 2], crimson);
        }
    }

    /**
     * The plants on the ground of a forest, drawn from a weighted list.
     *
     * @param warpedRoots  the draws below this one are warped roots,
     * @param crimsonRoots those from there to this one crimson roots,
     * @param firstFungi   those to this one the fungi of the forest, and the rest those of the other forest
     */
    private void vegetation(int perLayer, int total, int warpedRoots, int crimsonRoots, int firstFungi) {
        boolean warped = warpedRoots > 0;
        int count = this.spotsOnEveryLayer(perLayer);
        for (int i = 0; i < count; i += 3) {
            if (!this.area.is(NYLIUM, this.spots[i], this.spots[i + 1] - 1, this.spots[i + 2])) continue;
            for (int n = 0; n < 64; n++) {
                int x = this.spots[i] + this.triangle(7);
                int y = this.spots[i + 1] + this.triangle(3);
                int z = this.spots[i + 2] + this.triangle(7);
                if (!this.area.isAir(x, y, z)) continue;
                int draw = this.random.nextInt(total);
                byte plant = draw < warpedRoots ? WARPED_ROOTS
                    : draw < crimsonRoots ? CRIMSON_ROOTS
                        : draw < firstFungi == warped ? WARPED_FUNGUS : CRIMSON_FUNGUS;
                if (this.area.is(PLANT_GROUND, x, y - 1, z)) this.area.set(x, y, z, plant);
            }
        }
    }

    private void sprouts() {
        int count = this.spotsOnEveryLayer(4);
        for (int i = 0; i < count; i += 3) {
            if (!this.area.is(NYLIUM, this.spots[i], this.spots[i + 1] - 1, this.spots[i + 2])) continue;
            this.scatter(this.spots[i], this.spots[i + 1], this.spots[i + 2], 64, NETHER_SPROUTS, PLANT_GROUND);
        }
    }

    private void twistingVines() {
        for (int i = 0; i < 10; i++) {
            int x = this.x();
            int z = this.z();
            int y = this.between(0, 127);
            if (!this.isInBiome(x, y, z) || !this.canTwist(x, y, z)) continue;
            for (int n = 0; n < 64; n++) {
                int bx = x + this.between(-8, 8);
                int by = y + this.between(-4, 4);
                int bz = z + this.between(-8, 8);
                by = this.ground(bx, by - 1, bz) + 1;
                if (by > 0 && this.canTwist(bx, by, bz))
                    this.vine(bx, by, bz, 1, 0, TWISTING_VINES_PLANT, TWISTING_VINES);
            }
        }
    }

    private boolean canTwist(int x, int y, int z) {
        return this.area.isAir(x, y, z) && this.area.is(TWISTING_SUPPORT, x, y - 1, z);
    }

    /** {@code environment_scan}: the first block from a height down, at most 32 lower, or -1. */
    private int ground(int x, int y, int z) {
        for (int i = 0; i <= 32 && y >= 0; i++, y--) if (!this.area.isAir(x, y, z)) return y;
        return -1;
    }

    private void weepingVines() {
        for (int i = 0; i < 10; i++) {
            int x = this.x();
            int z = this.z();
            int y = this.between(0, 127);
            if (!this.isInBiome(x, y, z) || !this.canWeep(x, y, z)) continue;
            this.area.set(x, y, z, NETHER_WART);
            for (int n = 0; n < 200; n++) {
                int bx = x + this.triangle(5);
                int by = y + this.vineOffset();
                int bz = z + this.triangle(5);
                this.spread(bx, by, bz, WEEPING_SUPPORT, NETHER_WART);
            }
            for (int n = 0; n < 100; n++) {
                int bx = x + this.triangle(7);
                int by = y + this.vineOffset();
                int bz = z + this.triangle(7);
                if (this.canWeep(bx, by, bz)) this.vine(bx, by, bz, -1, 1, WEEPING_VINES_PLANT, WEEPING_VINES);
            }
        }
    }

    private boolean canWeep(int x, int y, int z) {
        return this.area.isAir(x, y, z) && this.area.is(WEEPING_SUPPORT, x, y + 1, z);
    }

    /**
     * {@code block_column} of a vine, which leaves a block of air in front of its tip.
     *
     * @param shortest the least length of the body
     */
    private void vine(int x, int y, int z, int direction, int shortest, byte body, byte tip) {
        int kind = this.random.nextInt(15);
        int length = kind < 10 ? this.between(shortest, 7 + shortest)
            : kind < 12 ? this.between(1 + shortest, 15 + 2 * shortest) : shortest;
        for (int i = 0; i <= length; i++) {
            if (this.area.isAir(x, y + (i + 1) * direction, z)) continue;
            // the body is cut short, not the tip, but without any air the vine is not there at all
            if (i == 0) return;
            length = i - 1;
        }
        for (int i = 0; i < length; i++, y += direction) this.area.set(x, y, z, body);
        this.area.set(x, y, z, (byte) (tip + this.random.nextInt(MAX_AGE - MIN_AGE + 1)));
    }

    /**
     * {@code count_on_every_layer}, and then {@code biome}: so many tries for the highest ground of the chunk, then for
     * the one below it, until a layer is not found once. All of them are drawn before the first feature is placed.
     *
     * @return the length used of {@link #spots}, three per position
     */
    private int spotsOnEveryLayer(int perLayer) {
        Arrays.fill(this.layers, 0L);
        int length = 0;
        boolean found = true;
        for (int layer = 0; found; layer++) {
            found = false;
            for (int i = 0; i < perLayer; i++) {
                int dx = this.random.nextInt(16);
                int dz = this.random.nextInt(16);
                int y = this.layer(dx, dz, layer);
                if (y < 0) continue;
                found = true;
                if (!this.isInBiome(dx, y, dz)) continue;
                if (length + 3 > this.spots.length) this.spots = Arrays.copyOf(this.spots, length * 2);
                this.spots[length++] = this.minX + dx;
                this.spots[length++] = y;
                this.spots[length++] = this.minZ + dz;
            }
        }
        return length;
    }

    /** The height above the ground number {@code layer} of a column, counted from the roof, or -1. */
    private int layer(int dx, int dz, int layer) {
        int column = (dx << 4 | dz) << 1;
        long low = this.layers[column];
        long high = this.layers[column + 1];
        if (low == 0L) {
            boolean above = false;
            for (int y = HEIGHT - 1; y >= 0; y--) {
                byte block = this.area.get(this.minX + dx, y, this.minZ + dz);
                boolean open = block == AIR || block == LAVA;
                if (above && !open && block != BEDROCK) {
                    if (y + 1 >= 64) high |= 1L << y + 1;
                    else low |= 1L << y + 1;
                }
                above = open;
            }
            // height 0 is never above ground: its bit says that the column was looked at
            this.layers[column] = low |= 1L;
            this.layers[column + 1] = high;
        }
        low &= ~1L;
        for (int skip = layer; skip > 0; skip--) {
            if (high != 0L) high &= ~Long.highestOneBit(high);
            else low &= ~Long.highestOneBit(low);
        }
        if (high != 0L) return 127 - Long.numberOfLeadingZeros(high);
        return low == 0L ? -1 : 63 - Long.numberOfLeadingZeros(low);
    }
}
