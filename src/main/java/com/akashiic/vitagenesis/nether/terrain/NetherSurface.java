package com.akashiic.vitagenesis.nether.terrain;

import static com.akashiic.vitagenesis.nether.terrain.NetherChunk.BASALT;
import static com.akashiic.vitagenesis.nether.terrain.NetherChunk.BEDROCK;
import static com.akashiic.vitagenesis.nether.terrain.NetherChunk.BLACKSTONE;
import static com.akashiic.vitagenesis.nether.terrain.NetherChunk.CRIMSON_NYLIUM;
import static com.akashiic.vitagenesis.nether.terrain.NetherChunk.GRAVEL;
import static com.akashiic.vitagenesis.nether.terrain.NetherChunk.HEIGHT;
import static com.akashiic.vitagenesis.nether.terrain.NetherChunk.LAVA;
import static com.akashiic.vitagenesis.nether.terrain.NetherChunk.NETHERRACK;
import static com.akashiic.vitagenesis.nether.terrain.NetherChunk.NETHER_WART;
import static com.akashiic.vitagenesis.nether.terrain.NetherChunk.SEA_LEVEL;
import static com.akashiic.vitagenesis.nether.terrain.NetherChunk.SOUL_SAND;
import static com.akashiic.vitagenesis.nether.terrain.NetherChunk.SOUL_SOIL;
import static com.akashiic.vitagenesis.nether.terrain.NetherChunk.WARPED_NYLIUM;
import static com.akashiic.vitagenesis.nether.terrain.NetherChunk.WARPED_WART;

import com.akashiic.vitagenesis.nether.biome.NetherBiomes;
import com.akashiic.vitagenesis.nether.noise.ColumnNoise;
import com.akashiic.vitagenesis.nether.noise.LegacyRandom;
import com.akashiic.vitagenesis.nether.noise.NetherNoises;

/** {@code material_rule/nether}: which block the rock is, one column at a time. */
final class NetherSurface {

    private static final double LAYER = -0.012D;
    private static final double NETHERRACK_PATCH = 0.54D;
    private static final double WART_PATCH = 1.17D;
    private static final int BEDROCK_LAYERS = 5;

    private final NetherNoises noises;
    private final NetherBiomes.Area biomes;
    private final int minX;
    private final int minZ;
    private final LegacyRandom random = new LegacyRandom(0L);

    private int x;
    private int z;
    private int blockX;
    private int blockZ;
    /** Of the column, or -1. */
    private byte biome;
    private int depth;
    /** What the noises of the column said so far: two bits for each, known and above its threshold. */
    private int thresholds;

    NetherSurface(NetherNoises noises, NetherBiomes.Area biomes, int chunkX, int chunkZ) {
        this.noises = noises;
        this.biomes = biomes;
        this.minX = chunkX << 4;
        this.minZ = chunkZ << 4;
    }

    void column(int x, int z) {
        this.x = x;
        this.z = z;
        this.blockX = this.minX + x;
        this.blockZ = this.minZ + z;
        this.biome = this.biomes.column(x, z);
        this.random.setSeed(this.noises.surfaceRandom.seedAt(this.blockX, 0, this.blockZ));
        this.depth = (int) ((double) this.noises.surface.get(this.blockX, this.blockZ) * 2.75D + 3.0D
            + this.random.nextDouble() * 0.25D);
        this.thresholds = 0;
    }

    /**
     * @param above the solid blocks from here up to the next opening, this one included (lava does not count, but does
     *              not end them either)
     * @param below the same downwards, where lava does
     */
    byte block(int y, int above, int below) {
        if (y < BEDROCK_LAYERS && this.isBedrock(y, y, this.noises.bedrockFloor, true)) return BEDROCK;
        int top = HEIGHT - 1 - BEDROCK_LAYERS;
        if (y >= top) {
            return y > top && !this.isBedrock(y, y - top, this.noises.bedrockRoof, false) ? BEDROCK : NETHERRACK;
        }
        boolean onFloor = above <= 1;
        boolean underFloor = above <= 1 + this.depth;
        boolean underCeiling = below <= 1 + this.depth;
        if (!onFloor && !underFloor && !underCeiling) return NETHERRACK;

        byte biome = this.biome >= 0 ? this.biome : this.biomes.at(this.x, y, this.z);
        boolean hole = this.depth <= 0;
        boolean shore = y + above >= SEA_LEVEL - 2 && y + above < SEA_LEVEL + 3;
        if (biome == NetherBiomes.BASALT_DELTAS) {
            if (underCeiling) return BASALT;
            if (underFloor) {
                if (shore && this.isAbove(0, this.noises.patch, LAYER)) return GRAVEL;
                return this.isAbove(1, this.noises.stateSelector, 0.0D) ? BASALT : BLACKSTONE;
            }
        } else if (biome == NetherBiomes.SOUL_SAND_VALLEY) {
            if (underFloor && !underCeiling && shore && this.isAbove(0, this.noises.patch, LAYER)) return GRAVEL;
            if (underFloor || underCeiling) {
                return this.isAbove(1, this.noises.stateSelector, 0.0D) ? SOUL_SAND : SOUL_SOIL;
            }
        }
        if (onFloor) {
            if (y < SEA_LEVEL && hole) return LAVA;
            boolean warped = biome == NetherBiomes.WARPED_FOREST;
            if ((warped || biome == NetherBiomes.CRIMSON_FOREST) && y >= SEA_LEVEL - 1
                && !this.isAbove(2, this.noises.netherrack, NETHERRACK_PATCH)) {
                if (this.isAbove(3, this.noises.netherWart, WART_PATCH)) return warped ? WARPED_WART : NETHER_WART;
                return warped ? WARPED_NYLIUM : CRIMSON_NYLIUM;
            }
        }
        if (biome == NetherBiomes.NETHER_WASTES) {
            if (underFloor && this.isAbove(4, this.noises.soulSandLayer, LAYER)) {
                return !hole && shore ? SOUL_SAND : NETHERRACK;
            }
            if (onFloor && y >= SEA_LEVEL - 1
                && y + above < SEA_LEVEL + 3
                && (y >= SEA_LEVEL || !hole)
                && this.isAbove(5, this.noises.gravelLayer, LAYER)) return GRAVEL;
        }
        return NETHERRACK;
    }

    /** {@code vertical_gradient} over 5 blocks; {@code height} counts from the one where it is always true. */
    private boolean isBedrock(int y, int height, LegacyRandom.Positional randoms, boolean floor) {
        if (height <= 0) return true;
        if (height >= BEDROCK_LAYERS) return false;
        this.random.setSeed(randoms.seedAt(this.blockX, y, this.blockZ));
        // Mth.map, with the same steps
        int from = floor ? 0 : HEIGHT - 1 - BEDROCK_LAYERS;
        double t = ((double) y - from) / ((double) (from + BEDROCK_LAYERS) - from);
        return this.random.nextFloat() < 1.0D + t * (0.0D - 1.0D);
    }

    private boolean isAbove(int index, ColumnNoise noise, double threshold) {
        int known = 1 << (index << 1);
        if ((this.thresholds & known) == 0) {
            this.thresholds |= known;
            if (noise.get(this.blockX, this.blockZ) >= threshold) this.thresholds |= known << 1;
        }
        return (this.thresholds & known << 1) != 0;
    }
}
