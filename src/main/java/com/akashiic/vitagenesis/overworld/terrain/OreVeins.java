package com.akashiic.vitagenesis.overworld.terrain;

import java.util.Arrays;

import com.akashiic.vitagenesis.noise.FloatNoise;
import com.akashiic.vitagenesis.noise.XoroshiroRandom;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;

/** The large veins of copper and iron, {@code overworld/ore_vein} and {@code OreVeinRule}. For one thread. */
final class OreVeins {

    private static final int COPPER_MIN_Y = 0;
    private static final int COPPER_MAX_Y = 50;
    private static final int IRON_MAX_Y = -8;
    /** Above it the noises are not taken any more. */
    private static final int MAX_NOISE_Y = 57;
    private static final float THRESHOLD = 0.4F;

    private static final int CORNERS_XZ = 5;
    private static final byte NO_VEIN = 1;
    private static final byte VEIN = 2;

    private final FloatNoise[] noises;
    private final int minY;
    private final int ironMinY;
    private final int cellsY;
    private final float[][] known;
    private final byte[] cells;
    private final FloatNoise gap;
    private final XoroshiroRandom.Positional random;
    private int minX;
    private int minZ;

    OreVeins(OverworldNoises noises, int minY) {
        this.noises = new FloatNoise[] { noises.oreVeininess, noises.oreVeinA, noises.oreVeinB };
        this.gap = noises.oreGap;
        this.random = noises.random.fromHashOf("minecraft:ore")
            .forkPositional();
        this.minY = minY;
        this.ironMinY = minY + 4;
        this.cellsY = (64 - minY) / 8;
        this.known = new float[3][CORNERS_XZ * CORNERS_XZ * (this.cellsY + 1)];
        this.cells = new byte[16 * this.cellsY];
    }

    void start(int chunkX, int chunkZ) {
        this.minX = chunkX << 4;
        this.minZ = chunkZ << 4;
        for (float[] corners : this.known) Arrays.fill(corners, Float.NaN);
        Arrays.fill(this.cells, (byte) 0);
    }

    /** The block of a vein at x and z from 0 to 15, or {@link OverworldChunk#AIR} where there is none. */
    byte at(int x, int y, int z) {
        boolean copper = y >= COPPER_MIN_Y && y < COPPER_MAX_Y;
        if (!copper && (y < this.ironMinY || y >= IRON_MAX_Y)) return OverworldChunk.AIR;
        if (!this.canHaveVein(x >> 2, y - this.minY >> 3, z >> 2, copper)) return OverworldChunk.AIR;
        float toggle = this.at(0, x, y, z);
        int fromEdge = copper ? Math.min(COPPER_MAX_Y - y, y - COPPER_MIN_Y)
            : Math.min(IRON_MAX_Y - y, y - this.ironMinY);
        float edge = Math.min(fromEdge, 20.0F) * 0.01F + -0.2F;
        if (!((copper ? toggle : -toggle) - THRESHOLD + edge >= 0.0F)) return OverworldChunk.AIR;
        if (!(0.08F - Math.max(Math.abs(this.at(1, x, y, z)), Math.abs(this.at(2, x, y, z))) >= 0.0F)) {
            return OverworldChunk.AIR;
        }
        XoroshiroRandom random = this.random.at(this.minX + x, y, this.minZ + z);
        if (random.nextFloat() > 0.7F) return OverworldChunk.AIR;
        float richness = Math.max(0.4F, Math.min(Math.abs(toggle), 0.6F)) + -0.3F;
        if (random.nextFloat() < richness && -0.3F - this.gap.get(this.minX + x, y, this.minZ + z) < 0.0F) {
            boolean raw = random.nextFloat() < 0.02F;
            if (copper) return raw ? OverworldChunk.RAW_COPPER_BLOCK : OverworldChunk.COPPER_ORE;
            return raw ? OverworldChunk.RAW_IRON_BLOCK : OverworldChunk.DEEPSLATE_IRON_ORE;
        }
        return copper ? OverworldChunk.GRANITE : OverworldChunk.TUFF;
    }

    /** Whether one corner of a cell is beyond the threshold: only then can a block between them be. */
    private boolean canHaveVein(int cellX, int cellY, int cellZ, boolean copper) {
        int cell = (cellX << 2 | cellZ) * this.cellsY + cellY;
        if (this.cells[cell] == 0) {
            this.cells[cell] = NO_VEIN;
            for (int i = 0; i < 8; i++) {
                float veininess = this.corner(0, cellX + (i & 1), cellY + (i >> 1 & 1), cellZ + (i >> 2));
                if ((copper ? veininess : -veininess) >= THRESHOLD - 0.001F) this.cells[cell] = VEIN;
            }
        }
        return this.cells[cell] == VEIN;
    }

    private float at(int noise, int x, int y, int z) {
        int cellY = y - this.minY >> 3;
        float low = this.level(noise, x, cellY, z);
        return low + (this.level(noise, x, cellY + 1, z) - low) * 0.125F * (y & 7);
    }

    private float level(int noise, int x, int cornerY, int z) {
        int cellX = x >> 2;
        int cellZ = z >> 2;
        float tx = (x & 3) / 4.0F;
        float tz = (z & 3) / 4.0F;
        float near = (1.0F - tx) * this.corner(noise, cellX, cornerY, cellZ)
            + tx * this.corner(noise, cellX + 1, cornerY, cellZ);
        float far = (1.0F - tx) * this.corner(noise, cellX, cornerY, cellZ + 1)
            + tx * this.corner(noise, cellX + 1, cornerY, cellZ + 1);
        return (1.0F - tz) * near + tz * far;
    }

    private float corner(int noise, int cornerX, int cornerY, int cornerZ) {
        int index = (cornerX * CORNERS_XZ + cornerZ) * (this.cellsY + 1) + cornerY;
        float value = this.known[noise][index];
        if (value != value) {
            int y = this.minY + cornerY * 8;
            double scale = noise == 0 ? 1.5D : 4.0D;
            if (y >= MAX_NOISE_Y) value = noise == 0 ? 0.0F : 1.0F;
            else value = this.noises[noise].at(this.minX + cornerX * 4, y, this.minZ + cornerZ * 4, scale, scale);
            this.known[noise][index] = value;
        }
        return value;
    }
}
