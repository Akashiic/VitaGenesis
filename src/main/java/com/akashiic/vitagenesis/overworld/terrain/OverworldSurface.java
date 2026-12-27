package com.akashiic.vitagenesis.overworld.terrain;

import static com.akashiic.vitagenesis.overworld.biome.OverworldBiome.*;
import static com.akashiic.vitagenesis.overworld.terrain.OverworldChunk.*;

import java.util.Arrays;

import com.akashiic.vitagenesis.noise.FloatNoise;
import com.akashiic.vitagenesis.noise.Mth;
import com.akashiic.vitagenesis.noise.XoroshiroRandom;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;

/** {@code material_rule/overworld}: which block each block of the ground is. For one thread. */
final class OverworldSurface {

    /** What a rule gives where it has nothing to say. */
    private static final byte NONE = -1;
    /** The height of the water above a block that has none. */
    static final int NO_WATER = Integer.MIN_VALUE;

    private static final long BADLANDS_MASK = OverworldBiomes.mask(BADLANDS, ERODED_BADLANDS, WOODED_BADLANDS);
    /** With sandstone below the sand, deeper than any other surface. */
    private static final long SANDSTONE_MASK = OverworldBiomes.mask(DESERT, WARM_OCEAN, BEACH, SNOWY_BEACH);
    private static final long BANDS_MASK = OverworldBiomes.mask(SULFUR_CAVES, ICE_CAVES);

    private final OverworldNoises noises;
    private final ColumnCache columns;
    private final OreVeins veins;
    private final int minY;
    private final XoroshiroRandom.Positional bedrock;
    private final XoroshiroRandom.Positional deepslate;
    private final byte[] clayBands;

    // Of the chunk
    private OverworldBiomes.Area biomes;
    private int chunkX;
    private int chunkZ;
    private boolean badlands;
    private boolean sandstone;
    private boolean bands;

    // Of the column
    private int x;
    private int z;
    private int surfaceDepth;
    private int sandstoneDepth;
    private int desertDepth;
    /** Deeper below the open than this, only badlands have a surface. */
    private int deepest;
    private int minSurface;
    private boolean steep;
    private float surfaceNoise;

    // Of the block
    private int y;
    private int above;
    private int below;
    private int water;

    OverworldSurface(OverworldNoises noises, ColumnCache columns, int minY) {
        this.noises = noises;
        this.columns = columns;
        this.veins = new OreVeins(noises, minY);
        this.minY = minY;
        this.bedrock = noises.random.fromHashOf("minecraft:bedrock_floor")
            .forkPositional();
        this.deepslate = noises.random.fromHashOf("minecraft:deepslate")
            .forkPositional();
        this.clayBands = clayBands(noises.random.fromHashOf("minecraft:clay_bands"));
    }

    void start(int chunkX, int chunkZ, OverworldBiomes.Area biomes) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.biomes = biomes;
        this.badlands = biomes.hasAny(BADLANDS_MASK);
        this.sandstone = biomes.hasAny(SANDSTONE_MASK);
        this.bands = biomes.hasAny(BANDS_MASK);
        this.veins.start(chunkX, chunkZ);
    }

    /** Goes to a column. The gradients are how much the ground rises towards the higher x and z. */
    void column(int x, int z, int gradientX, int gradientZ) {
        OverworldNoises n = this.noises;
        this.x = (this.chunkX << 4) + x;
        this.z = (this.chunkZ << 4) + z;
        this.surfaceNoise = n.surface.get(this.x, 0.0D, this.z);
        this.surfaceDepth = (int) (this.surfaceNoise * 2.75D + 3.0D
            + n.random.at(this.x, 0, this.z)
                .nextDouble() * 0.25D);
        this.deepest = Math.max(1, 1 + this.surfaceDepth);
        if (this.sandstone) {
            double secondary = n.surfaceSecondary.get(this.x, 0.0D, this.z);
            this.sandstoneDepth = 1 + this.surfaceDepth + (int) Mth.map(secondary, -1.0D, 1.0D, 0.0D, 6.0D);
            this.desertDepth = 1 + this.surfaceDepth + (int) Mth.map(secondary, -1.0D, 1.0D, 0.0D, 30.0D);
            this.deepest = Math.max(this.deepest, Math.max(this.sandstoneDepth, this.desertDepth));
        }
        this.minSurface = this.columns.smoothSurface(this.x, this.z) + this.surfaceDepth - 8;
        this.steep = gradientX <= -4 || gradientZ >= 4;
    }

    /** The lowest height at which the column has a surface. */
    int minSurface() {
        return this.minSurface;
    }

    /**
     * The block of the ground at a height of the column.
     *
     * @param above how many blocks of ground there are from the open above to this one
     * @param below the same from the open below
     * @param water the first height above the water that is above the ground, or {@link #NO_WATER}
     */
    byte at(int y, int above, int below, int water) {
        if (y < this.minY + 5 && (y <= this.minY || this.gradient(this.bedrock, y, this.minY, this.minY + 5))) {
            return BEDROCK;
        }
        byte vein = this.veins.at(this.x & 15, y, this.z & 15);
        if (vein != AIR) return vein;
        if (y >= this.minSurface && (above <= this.deepest || this.badlands)) {
            this.y = y;
            this.above = above;
            this.below = below;
            this.water = water;
            byte block = this.surface(this.biomes.at(this.x, y, this.z));
            if (block != NONE) return block;
        }
        if (this.bands) {
            OverworldBiome biome = this.biomes.at(this.x, y, this.z);
            byte block = biome == SULFUR_CAVES ? this.sulfurBands(y) : biome == ICE_CAVES ? this.iceBands(y) : NONE;
            if (block != NONE) return block;
        }
        return y <= 0 || y < 8 && this.gradient(this.deepslate, y, 0, 8) ? DEEPSLATE : STONE;
    }

    private boolean gradient(XoroshiroRandom.Positional random, int y, int all, int none) {
        return random.at(this.x, y, this.z)
            .nextFloat() < Mth.map(y, all, none, 1.0D, 0.0D);
    }

    // The conditions

    private boolean isOnFloor() {
        return this.above <= 1;
    }

    private boolean isUnderFloor() {
        return this.above <= 1 + this.surfaceDepth;
    }

    private boolean isHole() {
        return this.surfaceDepth <= 0;
    }

    private boolean isNotUnderwater() {
        return this.water == NO_WATER || this.y >= this.water - 1;
    }

    private boolean isNotUnderDeepWater() {
        return this.water == NO_WATER || this.y + this.above >= this.water - 6 - this.surfaceDepth;
    }

    private boolean isPatch() {
        double noise = this.surfaceNoise;
        return noise >= -0.909D && noise <= -0.5454D || noise >= -0.1818D && noise <= 0.1818D
            || noise >= 0.5454D && noise <= 0.909D;
    }

    private boolean isBetween(FloatNoise noise, double min, double max) {
        double value = noise.get(this.x, 0.0D, this.z);
        return value >= min && value <= max;
    }

    private byte orStoneIfCeiling(byte block, byte stone) {
        return this.below <= 1 ? stone : block;
    }

    /** {@code overworld/surface}. */
    private byte surface(OverworldBiome biome) {
        boolean onFloor = this.isOnFloor();
        if (onFloor) {
            if (biome == WOODED_BADLANDS && this.y >= 97 + this.surfaceDepth * 2) {
                return this.isPatch() ? COARSE_DIRT : this.soil();
            }
            if ((biome == SWAMP && this.y == 62 || biome == MANGROVE_SWAMP && this.y >= 60 && this.y < 63)
                && this.noises.surfaceSwamp.get(this.x, 0.0D, this.z) >= 0.0F) return WATER;
        }
        if (biome == BADLANDS || biome == ERODED_BADLANDS || biome == WOODED_BADLANDS) return this.badlands(onFloor);
        boolean frozen = biome == FROZEN_OCEAN || biome == DEEP_FROZEN_OCEAN;
        if (onFloor && this.isNotUnderwater()) return frozen && this.isHole() ? AIR : this.floor(biome);
        if (this.isNotUnderDeepWater()) {
            if (onFloor && frozen && this.isHole()) return WATER;
            if (this.isUnderFloor()) return this.underFloor(biome);
            if ((biome == WARM_OCEAN || biome == BEACH || biome == SNOWY_BEACH) && this.above <= this.sandstoneDepth) {
                return SANDSTONE;
            }
            if (biome == DESERT && this.above <= this.desertDepth) return SANDSTONE;
        }
        if (!onFloor) return NONE;
        if (biome == FROZEN_PEAKS || biome == JAGGED_PEAKS) return STONE;
        if (biome == WARM_OCEAN || biome == LUKEWARM_OCEAN || biome == DEEP_LUKEWARM_OCEAN) {
            return this.orStoneIfCeiling(SAND, SANDSTONE);
        }
        return this.orStoneIfCeiling(GRAVEL, STONE);
    }

    private byte badlands(boolean onFloor) {
        boolean high = this.y + this.above >= 74 + this.surfaceDepth;
        if (onFloor) {
            if (this.y >= 256) return ORANGE_TERRACOTTA;
            if (high) return this.isPatch() ? TERRACOTTA : this.clayBand();
            if (this.isNotUnderwater()) return this.orStoneIfCeiling(RED_SAND, RED_SANDSTONE);
            if (!this.isHole()) return ORANGE_TERRACOTTA;
            if (this.isNotUnderDeepWater()) return WHITE_TERRACOTTA;
            return this.orStoneIfCeiling(GRAVEL, STONE);
        }
        if (this.y + this.above >= 63 - this.surfaceDepth) {
            return this.y >= 63 && !high ? ORANGE_TERRACOTTA : this.clayBand();
        }
        return this.isUnderFloor() && this.isNotUnderDeepWater() ? WHITE_TERRACOTTA : NONE;
    }

    private byte soil() {
        return this.isNotUnderwater() ? GRASS_BLOCK : DIRT;
    }

    /** {@code overworld/biome_surface}, which is only for blocks that are not under water. */
    private byte floor(OverworldBiome biome) {
        OverworldNoises n = this.noises;
        double surface = this.surfaceNoise;
        switch (biome) {
            case FROZEN_PEAKS:
                if (this.steep || this.isBetween(n.packedIce, 0.0D, 0.2D)) return PACKED_ICE;
                return this.isBetween(n.ice, 0.0D, 0.025D) ? ICE : SNOW_BLOCK;
            case SNOWY_SLOPES:
                if (this.steep) return STONE;
                return this.isBetween(n.powderSnow, 0.35D, 0.6D) ? POWDER_SNOW : SNOW_BLOCK;
            case JAGGED_PEAKS:
                return this.steep ? STONE : SNOW_BLOCK;
            case GROVE:
                return this.isBetween(n.powderSnow, 0.35D, 0.6D) ? POWDER_SNOW : SNOW_BLOCK;
            case WINDSWEPT_SAVANNA:
                if (surface >= 0.21212121212121213D) return STONE;
                return surface >= -0.06060606060606061D ? COARSE_DIRT : GRASS_BLOCK;
            case WINDSWEPT_GRAVELLY_HILLS:
                return this.gravellyHills(GRASS_BLOCK);
            case OLD_GROWTH_PINE_TAIGA:
            case OLD_GROWTH_SPRUCE_TAIGA:
                if (surface >= 0.21212121212121213D) return COARSE_DIRT;
                return surface >= -0.11515151515151514D ? PODZOL : GRASS_BLOCK;
            case ICE_SPIKES:
                return SNOW_BLOCK;
            case MUSHROOM_FIELDS:
                return MYCELIUM;
            case DAPPLED_FOREST:
                return n.smallPatch.get(this.x, 0.0D, this.z) >= 1.2F ? COARSE_DIRT : GRASS_BLOCK;
            default:
                byte block = this.anyDepth(biome);
                return block == NONE ? GRASS_BLOCK : block;
        }
    }

    /** {@code overworld/under_biome_surface}. */
    private byte underFloor(OverworldBiome biome) {
        OverworldNoises n = this.noises;
        switch (biome) {
            case FROZEN_PEAKS:
                if (this.steep || this.isBetween(n.packedIce, -0.5D, 0.2D)) return PACKED_ICE;
                if (this.isBetween(n.ice, -0.0625D, 0.025D)) return ICE;
                return this.isNotUnderwater() ? SNOW_BLOCK : DIRT;
            case SNOWY_SLOPES:
                if (this.steep) return STONE;
                if (!this.isNotUnderwater()) return DIRT;
                return this.isBetween(n.powderSnow, 0.45D, 0.58D) ? POWDER_SNOW : SNOW_BLOCK;
            case JAGGED_PEAKS:
                return STONE;
            case GROVE:
                return this.isNotUnderwater() && this.isBetween(n.powderSnow, 0.45D, 0.58D) ? POWDER_SNOW : DIRT;
            case WINDSWEPT_SAVANNA:
                return this.surfaceNoise >= 0.21212121212121213D ? STONE : DIRT;
            case WINDSWEPT_GRAVELLY_HILLS:
                return this.gravellyHills(DIRT);
            default:
                byte block = this.anyDepth(biome);
                return block == NONE ? DIRT : block;
        }
    }

    private byte gravellyHills(byte soil) {
        double surface = this.surfaceNoise;
        if (surface >= 0.24242424242424243D) return this.orStoneIfCeiling(GRAVEL, STONE);
        if (surface >= 0.12121212121212122D) return STONE;
        return surface >= -0.12121212121212122D ? soil : this.orStoneIfCeiling(GRAVEL, STONE);
    }

    /** The biomes whose surface is the same on the floor and under it. */
    private byte anyDepth(OverworldBiome biome) {
        switch (biome) {
            case STONY_PEAKS:
                return this.isBetween(this.noises.calcite, -0.0125D, 0.0125D) ? CALCITE : STONE;
            case STONY_SHORE:
                return this.isBetween(this.noises.gravel, -0.05D, 0.05D) ? this.orStoneIfCeiling(GRAVEL, STONE) : STONE;
            case WINDSWEPT_HILLS:
                return this.surfaceNoise >= 0.12121212121212122D ? STONE : NONE;
            case WARM_OCEAN:
            case BEACH:
            case SNOWY_BEACH:
            case DESERT:
                return this.orStoneIfCeiling(SAND, SANDSTONE);
            case DRIPSTONE_CAVES:
                return STONE;
            case SULFUR_CAVES:
                byte sulfur = this.sulfurBands(this.y);
                return sulfur == NONE ? STONE : sulfur;
            case ICE_CAVES:
                byte ice = this.iceBands(this.y);
                return ice == NONE ? STONE : ice;
            case MANGROVE_SWAMP:
                return MUD;
            default:
                return NONE;
        }
    }

    private byte sulfurBands(int y) {
        float noise = this.noises.sulfurCaveGradient.get(this.x, y, this.z);
        if (noise >= -0.4F && noise <= -0.1F || noise > 0.4F) return CINNABAR;
        return noise >= 0.0F && noise <= 0.4F ? SULFUR : NONE;
    }

    private byte iceBands(int y) {
        float noise = this.noises.iceCaveGradient.get(this.x, y, this.z);
        if (noise < -0.6F || noise > 0.7F) return NONE;
        if (noise <= -0.5F) return CALCITE;
        if (noise <= 0.2F) return PACKED_ICE;
        if (noise <= 0.3F) return CALCITE;
        return noise <= 0.5F ? PACKED_ICE : CALCITE;
    }

    private byte clayBand() {
        int offset = Math.round(this.noises.clayBandsOffset.get(this.x, 0.0D, this.z) * 4.0F);
        return this.clayBands[(this.y + offset + this.clayBands.length) % this.clayBands.length];
    }

    private static byte[] clayBands(XoroshiroRandom random) {
        byte[] bands = new byte[192];
        Arrays.fill(bands, TERRACOTTA);
        for (int i = 0; i < bands.length; i++) {
            i += random.nextInt(5) + 1;
            if (i < bands.length) bands[i] = ORANGE_TERRACOTTA;
        }
        addBands(random, bands, 1, YELLOW_TERRACOTTA);
        addBands(random, bands, 2, BROWN_TERRACOTTA);
        addBands(random, bands, 1, RED_TERRACOTTA);
        int white = random.nextInt(7) + 9;
        for (int i = 0, at = 0; i < white && at < bands.length; i++, at += random.nextInt(16) + 4) {
            bands[at] = WHITE_TERRACOTTA;
            if (at - 1 > 0 && random.nextBoolean()) bands[at - 1] = LIGHT_GRAY_TERRACOTTA;
            if (at + 1 < bands.length && random.nextBoolean()) bands[at + 1] = LIGHT_GRAY_TERRACOTTA;
        }
        return bands;
    }

    private static void addBands(XoroshiroRandom random, byte[] bands, int minWidth, byte block) {
        int count = random.nextInt(10) + 6;
        for (int i = 0; i < count; i++) {
            int width = minWidth + random.nextInt(3);
            int from = random.nextInt(bands.length);
            Arrays.fill(bands, from, Math.min(from + width, bands.length), block);
        }
    }
}
