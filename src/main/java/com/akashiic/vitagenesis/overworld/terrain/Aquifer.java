package com.akashiic.vitagenesis.overworld.terrain;

import static com.akashiic.vitagenesis.overworld.terrain.OverworldChunk.AIR;
import static com.akashiic.vitagenesis.overworld.terrain.OverworldChunk.LAVA;
import static com.akashiic.vitagenesis.overworld.terrain.OverworldChunk.STONE;
import static com.akashiic.vitagenesis.overworld.terrain.OverworldChunk.WATER;

import java.util.Arrays;

import com.akashiic.vitagenesis.noise.Mth;
import com.akashiic.vitagenesis.noise.XoroshiroRandom;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;

/**
 * 26.4 {@code Aquifer.NoiseBasedAquifer}: what fills the open blocks. There is a centre in every cell of
 * 16 x 12 x 16 blocks, each with a fluid and its level; a block takes those of the nearest one, and between centres
 * that differ there is a wall. For one thread.
 */
final class Aquifer {

    private static final int GRID_XZ = 3;
    /** How far above the floor everything open is full of lava. */
    private static final int LAVA_HEIGHT = 10;
    /** The level of a fluid that is nowhere. */
    private static final int NO_FLUID = Short.MIN_VALUE;
    private static final int UNKNOWN = Integer.MIN_VALUE;
    /** Below this similarity of two centres the fluid does not move. */
    private static final double FLOWING = similarity(100, 144);

    /** The chunks around a centre whose surface can keep its fluid from being its own. */
    private static final int[][] SURFACES = { { 0, 0 }, { -2, -1 }, { -1, -1 }, { 0, -1 }, { 1, -1 }, { -3, 0 },
        { -2, 0 }, { -1, 0 }, { 1, 0 }, { -2, 1 }, { -1, 1 }, { 0, 1 }, { 1, 1 } };

    private final OverworldNoises noises;
    private final ColumnCache columns;
    private final XoroshiroRandom.Positional random;

    private final int lavaLevel;
    private final int minGridY;
    private final int gridY;
    private final int[] centreX;
    private final int[] centreY;
    private final int[] centreZ;
    private final int[] levels;
    private final byte[] fluids;
    private int minGridX;
    private int minGridZ;
    private int highest;

    private double barrier;
    private boolean flowing;

    Aquifer(OverworldNoises noises, ColumnCache columns, int minY) {
        this.noises = noises;
        this.columns = columns;
        this.random = noises.random.fromHashOf("minecraft:aquifer")
            .forkPositional();
        this.lavaLevel = minY + LAVA_HEIGHT;
        this.minGridY = Math.floorDiv(minY + 1, 12) - 1;
        this.gridY = Math.floorDiv(OverworldChunk.TOP, 12) + 2 - this.minGridY;
        int cells = GRID_XZ * GRID_XZ * this.gridY;
        this.centreX = new int[cells];
        this.centreY = new int[cells];
        this.centreZ = new int[cells];
        this.levels = new int[cells];
        this.fluids = new byte[cells];
    }

    void start(int chunkX, int chunkZ) {
        this.minGridX = (chunkX << 4) - 5 >> 4;
        this.minGridZ = (chunkZ << 4) - 5 >> 4;
        Arrays.fill(this.centreX, UNKNOWN);
        Arrays.fill(this.levels, UNKNOWN);
        int minX = this.minGridX << 4;
        int minZ = this.minGridZ << 4;
        int surface = Integer.MIN_VALUE;
        for (int x = 0; x <= (GRID_XZ - 1) * 16 + 9; x += 4) {
            for (int z = 0; z <= (GRID_XZ - 1) * 16 + 9; z += 4) {
                surface = Math.max(surface, this.columns.surface(minX + x, minZ + z));
            }
        }
        this.highest = (Math.floorDiv(surface + 8 + 12, 12) + 1) * 12 + 11 - 1;
    }

    /** Above this height there is only air and the sea, wherever the density is not above 0. */
    int highest() {
        return this.highest;
    }

    /** Whether the fluid that {@link #at} last returned is next to a place it can run to. */
    boolean isFlowing() {
        return this.flowing;
    }

    /** What there is outside of the ground, without aquifers. */
    private byte sea(int y) {
        return y < this.lavaLevel ? LAVA : y < OverworldChunk.SEA_LEVEL ? WATER : AIR;
    }

    private int seaLevel(int y) {
        return y < this.lavaLevel ? this.lavaLevel : OverworldChunk.SEA_LEVEL;
    }

    /** {@code computeSubstance}: air, water, lava or, for the ground and the walls, stone. */
    byte at(int x, int y, int z, float density) {
        this.flowing = false;
        if (density > 0.0F) return STONE;
        if (y > this.highest) return this.sea(y);
        if (y < this.lavaLevel) return LAVA;

        int gridX = x - 5 >> 4;
        int gridY = Math.floorDiv(y + 1, 12);
        int gridZ = z - 5 >> 4;
        int distance1 = Integer.MAX_VALUE;
        int distance2 = Integer.MAX_VALUE;
        int distance3 = Integer.MAX_VALUE;
        int distance4 = Integer.MAX_VALUE;
        int first = 0;
        int second = 0;
        int third = 0;
        int fourth = 0;
        for (int cx = gridX; cx <= gridX + 1; cx++) {
            for (int cy = gridY - 1; cy <= gridY + 1; cy++) {
                for (int cz = gridZ; cz <= gridZ + 1; cz++) {
                    int cell = this.cell(cx, cy, cz);
                    int dx = this.centreX[cell] - x;
                    int dy = this.centreY[cell] - y;
                    int dz = this.centreZ[cell] - z;
                    int distance = dx * dx + dy * dy + dz * dz;
                    if (distance1 >= distance) {
                        fourth = third;
                        third = second;
                        second = first;
                        first = cell;
                        distance4 = distance3;
                        distance3 = distance2;
                        distance2 = distance1;
                        distance1 = distance;
                    } else if (distance2 >= distance) {
                        fourth = third;
                        third = second;
                        second = cell;
                        distance4 = distance3;
                        distance3 = distance2;
                        distance2 = distance;
                    } else if (distance3 >= distance) {
                        fourth = third;
                        third = cell;
                        distance4 = distance3;
                        distance3 = distance;
                    } else if (distance4 >= distance) {
                        fourth = cell;
                        distance4 = distance;
                    }
                }
            }
        }

        this.findFluid(first);
        byte fluid = this.fluidAt(first, y);
        double similarity12 = similarity(distance1, distance2);
        if (similarity12 <= 0.0D) {
            this.flowing = similarity12 >= FLOWING && this.differ(first, second);
            return fluid;
        }
        if (fluid == WATER && this.sea(y - 1) == LAVA) {
            this.flowing = true;
            return fluid;
        }

        this.barrier = Double.NaN;
        if (density + similarity12 * this.pressure(x, y, z, first, second) > 0.0D) return STONE;
        double similarity13 = similarity(distance1, distance3);
        if (similarity13 > 0.0D && density + similarity12 * similarity13 * this.pressure(x, y, z, first, third) > 0.0D)
            return STONE;
        double similarity23 = similarity(distance2, distance3);
        if (similarity23 > 0.0D && density + similarity12 * similarity23 * this.pressure(x, y, z, second, third) > 0.0D)
            return STONE;

        this.flowing = this.differ(first, second) || similarity23 >= FLOWING && this.differ(second, third)
            || similarity13 >= FLOWING && (this.differ(first, third)
                || similarity(distance1, distance4) >= FLOWING && this.differ(first, fourth));
        return fluid;
    }

    private static double similarity(int distance1, int distance2) {
        return 1.0D - (distance2 - distance1) / 25.0D;
    }

    /** The index of a cell, whose centre is known from then on. */
    private int cell(int gridX, int gridY, int gridZ) {
        int cell = ((gridX - this.minGridX) * GRID_XZ + gridZ - this.minGridZ) * this.gridY + gridY - this.minGridY;
        if (this.centreX[cell] == UNKNOWN) {
            XoroshiroRandom random = this.random.at(gridX, gridY, gridZ);
            this.centreX[cell] = (gridX << 4) + random.nextInt(10);
            this.centreY[cell] = gridY * 12 + random.nextInt(9);
            this.centreZ[cell] = (gridZ << 4) + random.nextInt(10);
        }
        return cell;
    }

    private byte fluidAt(int cell, int y) {
        return y < this.levels[cell] ? this.fluids[cell] : AIR;
    }

    private boolean differ(int first, int second) {
        this.findFluid(first);
        this.findFluid(second);
        return this.levels[first] != this.levels[second] || this.fluids[first] != this.fluids[second];
    }

    /** {@code calculatePressure}: how much of a wall there is between two centres. */
    private double pressure(int x, int y, int z, int first, int second) {
        this.findFluid(first);
        this.findFluid(second);
        byte firstFluid = this.fluidAt(first, y);
        byte secondFluid = this.fluidAt(second, y);
        if (firstFluid != AIR && secondFluid != AIR && firstFluid != secondFluid) return 2.0D;
        int difference = Math.abs(this.levels[first] - this.levels[second]);
        if (difference == 0) return 0.0D;
        double aboveMiddle = y + 0.5D - 0.5D * (this.levels[first] + this.levels[second]);
        double toEdge = difference / 2.0D - Math.abs(aboveMiddle);
        double gradient;
        if (aboveMiddle > 0.0D) {
            gradient = toEdge > 0.0D ? toEdge / 1.5D : toEdge / 2.5D;
        } else {
            double centre = 3.0D + toEdge;
            gradient = centre > 0.0D ? centre / 3.0D : centre / 10.0D;
        }
        if (gradient < -2.0D || gradient > 2.0D) return 2.0D * gradient;
        if (this.barrier != this.barrier) this.barrier = this.noises.aquiferBarrier.get(x, y * 0.5D, z);
        return 2.0D * (this.barrier + gradient);
    }

    /** {@code computeFluid}, for the centre of a cell. */
    private void findFluid(int cell) {
        if (this.levels[cell] != UNKNOWN) return;
        int x = this.centreX[cell];
        int y = this.centreY[cell];
        int z = this.centreZ[cell];
        this.fluids[cell] = y < this.lavaLevel ? LAVA : WATER;
        this.levels[cell] = this.seaLevel(y);
        int lowest = Integer.MAX_VALUE;
        boolean underSea = false;
        for (int i = 0; i < SURFACES.length; i++) {
            int surface = this.columns.surface(x + SURFACES[i][0] * 16 & ~3, z + SURFACES[i][1] * 16 & ~3);
            int ground = surface + 8;
            if (i == 0 && y - 12 > ground) return;
            boolean reachesSurface = y + 12 > ground;
            if ((reachesSurface || i == 0) && this.sea(ground) != AIR) {
                if (i == 0) underSea = true;
                if (reachesSurface) {
                    this.fluids[cell] = this.sea(ground);
                    this.levels[cell] = this.seaLevel(ground);
                    return;
                }
            }
            lowest = Math.min(lowest, surface);
        }
        this.levels[cell] = this.level(x, y, z, lowest, underSea);
        if (this.fluids[cell] == WATER && this.levels[cell] <= -10 && this.levels[cell] != NO_FLUID) {
            float lava = this.noises.aquiferLava.get(x >> 6, Math.floorDiv(y, 40), z >> 6);
            if (Math.abs((double) lava) > 0.3D) this.fluids[cell] = LAVA;
        }
    }

    /** {@code computeSurfaceLevel}: as the sea, a level of its own, or none. */
    private int level(int x, int y, int z, int lowestSurface, boolean underSea) {
        if (this.isDry(x, y, z)) return NO_FLUID;
        double nearSurface = underSea ? Mth.clampedMap(lowestSurface + 8 - y, 0.0D, 64.0D, 1.0D, 0.0D) : 0.0D;
        double noise = this.noises.aquiferFloodedness.get(x, y * 0.67D, z);
        noise = Math.max(-1.0D, Math.min(noise, 1.0D));
        if (noise - Mth.map(nearSurface, 1.0D, 0.0D, -0.3D, 0.8D) > 0.0D) return this.seaLevel(y);
        if (noise - Mth.map(nearSurface, 1.0D, 0.0D, -0.8D, 0.4D) <= 0.0D) return NO_FLUID;
        int cellY = Math.floorDiv(y, 40);
        double spread = this.noises.aquiferSpread.get(x >> 4, cellY * 0.7142857142857143D, z >> 4) * 10.0F;
        return Math.min(lowestSurface, cellY * 40 + 20 + Mth.quantize(spread, 3));
    }

    /** Whether it is where the deep dark is, which has no water of its own. */
    private boolean isDry(int x, int y, int z) {
        OverworldNoises n = this.noises;
        float erosion = n.erosion(x, z, n.shiftX(x, z), n.shiftZ(x, z));
        if (!(-0.225F - erosion > 0.0F)) return false;
        return OverworldDensity.depth(y) + this.columns.offsetAt(x, z) - 0.9F > 0.0F;
    }
}
