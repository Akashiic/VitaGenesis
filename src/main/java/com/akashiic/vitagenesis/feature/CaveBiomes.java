package com.akashiic.vitagenesis.feature;

import net.minecraft.world.biome.BiomeGenBase;

import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.FeatureConfig;
import com.akashiic.vitagenesis.noise.Noises;
import com.akashiic.vitagenesis.noise.NormalNoise;

/**
 * Cave biomes below Y 0, chosen from the 1.18 climate noises: lush caves where the humidity ({@code vegetation}) is at
 * least 0.7, dripstone caves where the continentalness is at least 0.8 (far inland), and the ice and sulfur caves of
 * 26.4 in the climate boxes of its {@code OverworldBiomeBuilder}. In 1.18 these climate values are also those of the
 * surface biome above, so lush caves lie under humid land and ice caves under frozen land; the world above is a 1.7.10
 * one here, so the rainfall and the temperature of its biome can be blended in to keep that relation. Below 0 the depth
 * parameter of 1.18 is inside the range of every cave biome, so the choice depends on x and z only.
 * <p>
 * Minecraft takes the biome whose climate box is nearest, so a cave biome reaches past its box until another biome is
 * nearer; {@code reach} is that distance for the ice and sulfur caves (0: only inside the box). They are only chosen
 * where neither lush nor dripstone caves are, so those stay where they were. The deep dark comes before them.
 */
public final class CaveBiomes {

    public static final int NORMAL = 0;
    public static final int LUSH = 1;
    public static final int DRIPSTONE = 2;
    public static final int ICE = 3;
    public static final int SULFUR = 4;
    public static final int DEEP_DARK = 5;

    /** Inland of the coasts, whose erosion says nothing about the height of the land. */
    private static final double DEEP_DARK_CONTINENTALNESS = -0.11D;

    /** The configured selection; one per use, so a change of the configuration cannot split a chunk. */
    static final class Selection {

        /** Weight of the rainfall in the humidity. */
        double lushBias;
        /** Humidity threshold of lush caves (1.18: 0.7). */
        double lushMin;
        /** Continentalness threshold of dripstone caves (1.18: 0.8). */
        double dripstoneMin;
        boolean ice;
        double iceReach;
        /** Weight of the biome temperature in the temperature. */
        double iceBias;
        boolean sulfur;
        double sulfurReach;
        boolean deepDark;
        double deepDarkErosion;

        static Selection configured() {
            Selection s = new Selection();
            s.lushBias = FeatureConfig.lushRainfallWeight;
            s.lushMin = FeatureConfig.lushHumidity;
            s.dripstoneMin = FeatureConfig.dripstoneContinentalness;
            s.ice = FeatureConfig.iceCaves && CaveBlocks.iceCaves;
            s.iceReach = FeatureConfig.iceCaveReach;
            s.iceBias = FeatureConfig.iceCaveTemperatureWeight;
            s.sulfur = FeatureConfig.sulfurCaves && CaveBlocks.sulfurCaves;
            s.sulfurReach = FeatureConfig.sulfurCaveReach;
            s.deepDark = FeatureConfig.deepDark && CaveBlocks.deepDark;
            s.deepDarkErosion = FeatureConfig.deepDarkErosion;
            return s;
        }
    }

    private final NormalNoise shift;
    private final NormalNoise vegetation;
    private final NormalNoise continentalness;
    private final NormalNoise temperature;
    private final NormalNoise erosion;
    private final NormalNoise weirdness;

    CaveBiomes(Noises noises) {
        this.shift = noises.create(Noises.SHIFT);
        this.vegetation = noises.create(Noises.VEGETATION);
        this.continentalness = noises.create(Noises.CONTINENTALNESS);
        this.temperature = noises.create(Noises.TEMPERATURE);
        this.erosion = noises.create(Noises.EROSION);
        this.weirdness = noises.create(Noises.RIDGE);
    }

    /** Whether the climate of a column is that of the deep dark: under the high and rugged land of 26.4. */
    boolean deepDarkClimate(int x, int z, Selection s) {
        if (!s.deepDark) return false;
        double sx = this.shift.getValue(x * 0.25D, 0.0D, z * 0.25D) * 4.0D;
        double sz = this.shift.getValue(z * 0.25D, x * 0.25D, 0.0D) * 4.0D;
        double qx = x * 0.25D + sx;
        double qz = z * 0.25D + sz;
        return this.deepDark(qx, qz, this.continentalness.getValue(qx, 0.0D, qz), s);
    }

    private boolean deepDark(double qx, double qz, double continentalness, Selection s) {
        return s.deepDark && continentalness > DEEP_DARK_CONTINENTALNESS
            && this.erosion.getValue(qx, 0.0D, qz) < s.deepDarkErosion;
    }

    int at(int x, int z, BiomeGenBase biome, Selection s) {
        return biome == null ? this.at(x, z, 0.5F, 0.5F, s) : this.at(x, z, biome.rainfall, biome.temperature, s);
    }

    /**
     * @param rainfall    rainfall of the 1.7.10 biome of the column (0 desert .. 0.9 jungle)
     * @param temperature temperature of that biome (-0.5 cold taiga, 0 ice plains, 0.8 plains, 2 desert)
     */
    int at(int x, int z, float rainfall, float temperature, Selection s) {
        // 1.18 shifted_noise: shift_x/shift_z from the offset noise, xz scale 0.25, y ignored
        double sx = this.shift.getValue(x * 0.25D, 0.0D, z * 0.25D) * 4.0D;
        double sz = this.shift.getValue(z * 0.25D, x * 0.25D, 0.0D) * 4.0D;
        double qx = x * 0.25D + sx;
        double qz = z * 0.25D + sz;
        double continentalness = this.continentalness.getValue(qx, 0.0D, qz);
        if (continentalness >= s.dripstoneMin) return DRIPSTONE;
        double humidity = this.vegetation.getValue(qx, 0.0D, qz) + s.lushBias * (Math.min(rainfall, 1.0F) - 0.5F);
        if (humidity >= s.lushMin) return LUSH;
        if (this.deepDark(qx, qz, continentalness, s)) return DEEP_DARK;
        if (!s.ice && !s.sulfur) return NORMAL;
        // the two boxes lie at opposite ends of the weirdness, which rules most columns out by itself
        double weirdness = this.weirdness.getValue(qx, 0.0D, qz);
        if (s.ice && outside(weirdness, 0.5D, 1.1D) <= s.iceReach) {
            float land = Math.max(-0.5F, Math.min(temperature, 1.0F)) - 0.5F;
            double t = this.temperature.getValue(qx, 0.0D, qz) + s.iceBias * land;
            if (within(
                s.iceReach,
                outside(weirdness, 0.5D, 1.1D),
                Math.max(t + 0.8D, 0.0D),
                outside(continentalness, -1.05D, -0.19D))) return ICE;
        } else if (s.sulfur && outside(weirdness, -1.1D, -0.85D) <= s.sulfurReach) {
            if (within(
                s.sulfurReach,
                outside(weirdness, -1.1D, -0.85D),
                outside(continentalness, -0.19D, 0.55D),
                outside(this.erosion.getValue(qx, 0.0D, qz), 0.45D, 1.0D))) return SULFUR;
        }
        return NORMAL;
    }

    /** Distance of a value to a range; 0 inside. */
    static double outside(double v, double min, double max) {
        return v < min ? min - v : Math.max(v - max, 0.0D);
    }

    /** Whether the climate is at most {@code reach} away from a box, given its distance on each parameter. */
    private static boolean within(double reach, double a, double b, double c) {
        return a * a + b * b + c * c <= reach * reach;
    }

    /** For {@code version()}: empty while neither biome can appear, so other packs keep their version. */
    static String describe() {
        Selection s = Selection.configured();
        return (s.ice ? " iceCaves=" + s.iceReach + "/" + s.iceBias : "")
            + (s.sulfur ? " sulfurCaves=" + s.sulfurReach : "")
            + (s.deepDark ? " deepDark=" + s.deepDarkErosion : "");
    }
}
