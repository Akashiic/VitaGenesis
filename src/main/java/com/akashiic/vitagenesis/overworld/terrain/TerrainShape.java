package com.akashiic.vitagenesis.overworld.terrain;

import com.akashiic.vitagenesis.noise.FloatPerlin;
import com.akashiic.vitagenesis.overworld.noise.WorldShape;

/**
 * 26.4 {@code TerrainProvider}: what continents, erosion and ridges make of the ground. {@link #offset} is its height,
 * {@link #factor} how closely it keeps to that height and {@link #jaggedness} how pointed its peaks are.
 */
final class TerrainShape {

    // The coordinates of the splines
    static final int CONTINENTS = 0;
    static final int EROSION = 1;
    static final int RIDGES = 2;
    /** Peaks and valleys. */
    static final int FOLDED_RIDGES = 3;
    static final int COORDINATES = 4;

    private static final TerrainShape NORMAL = new TerrainShape(offset(), factor(v -> v), jaggedness());
    private static final TerrainShape AMPLIFIED = new TerrainShape(
        NORMAL.offset.withValues(v -> v < 0.0F ? v : v * 2.0F),
        factor(v -> 1.25F - 6.25F / (v + 5.0F)),
        NORMAL.jaggedness.withValues(v -> v * 2.0F));

    final Spline offset;
    final Spline factor;
    final Spline jaggedness;

    private TerrainShape(Spline offset, Spline factor, Spline jaggedness) {
        this.offset = offset;
        this.factor = factor;
        this.jaggedness = jaggedness;
    }

    static TerrainShape of(WorldShape shape) {
        return shape == WorldShape.AMPLIFIED ? AMPLIFIED : NORMAL;
    }

    static float fold(float ridges) {
        return (Math.abs(Math.abs(ridges) + -0.6666667F) + -0.33333334F) * -3.0F;
    }

    private static Spline offset() {
        Spline beach = erosionOffset(-0.15F, 0.0F, 0.0F, 0.1F, 0.0F, -0.03F, false);
        Spline low = erosionOffset(-0.1F, 0.03F, 0.1F, 0.1F, 0.01F, -0.03F, false);
        Spline mid = erosionOffset(-0.1F, 0.03F, 0.1F, 0.7F, 0.01F, -0.03F, true);
        Spline high = erosionOffset(-0.05F, 0.03F, 0.1F, 1.0F, 0.01F, 0.01F, true);
        return Spline.over(CONTINENTS)
            .point(-1.1F, 0.044F)
            .point(-1.02F, -0.2222F)
            .point(-0.51F, -0.2222F)
            .point(-0.44F, -0.12F)
            .point(-0.18F, -0.12F)
            .point(-0.16F, beach)
            .point(-0.15F, beach)
            .point(-0.1F, low)
            .point(0.25F, mid)
            .point(1.0F, high)
            .build();
    }

    /** @param inland changes the values away from the coast, the only ones that are amplified */
    private static Spline factor(Spline.ValueChange inland) {
        return Spline.over(CONTINENTS)
            .point(-0.19F, 3.95F)
            .point(-0.15F, erosionFactor(6.25F, true))
            .point(-0.1F, erosionFactor(5.47F, true).withValues(inland))
            .point(0.03F, erosionFactor(5.08F, true).withValues(inland))
            .point(0.06F, erosionFactor(4.69F, false).withValues(inland))
            .build();
    }

    private static Spline jaggedness() {
        return Spline.over(CONTINENTS)
            .point(-0.11F, 0.0F)
            .point(0.03F, erosionJaggedness(1.0F, 0.5F, 0.0F, 0.0F))
            .point(0.65F, erosionJaggedness(1.0F, 1.0F, 1.0F, 0.0F))
            .build();
    }

    private static Spline erosionJaggedness(float peakLow, float peakHigh, float highLow, float highHigh) {
        Spline first = ridgeJaggedness(peakLow, highLow);
        Spline second = ridgeJaggedness(peakHigh, highHigh);
        return Spline.over(EROSION)
            .point(-1.0F, first)
            .point(-0.78F, second)
            .point(-0.5775F, second)
            .point(-0.375F, 0.0F)
            .build();
    }

    private static Spline ridgeJaggedness(float atPeak, float atHigh) {
        float start = peaksAndValleys(0.4F);
        float middle = (start + peaksAndValleys(0.56666666F)) / 2.0F;
        Spline.Builder spline = Spline.over(FOLDED_RIDGES)
            .point(start, 0.0F);
        if (atHigh > 0.0F) spline.point(middle, weirdnessJaggedness(atHigh));
        else spline.point(middle, 0.0F);
        if (atPeak > 0.0F) spline.point(1.0F, weirdnessJaggedness(atPeak));
        else spline.point(1.0F, 0.0F);
        return spline.build();
    }

    /** As {@link #fold}, with the rounding of the numbers the splines are made of. */
    private static float peaksAndValleys(float weirdness) {
        return -(Math.abs(Math.abs(weirdness) - 0.6666667F) - 0.33333334F) * 3.0F;
    }

    private static Spline weirdnessJaggedness(float factor) {
        return weirdness(-0.01F, 0.63F * factor, 0.01F, 0.3F * factor);
    }

    private static Spline weirdness(float from, float first, float to, float second) {
        return Spline.over(RIDGES)
            .point(from, first)
            .point(to, second)
            .build();
    }

    private static Spline erosionFactor(float base, boolean shattered) {
        Spline common = weirdness(-0.2F, 6.3F, 0.2F, base);
        Spline.Builder spline = Spline.over(EROSION)
            .point(-0.6F, common)
            .point(-0.5F, weirdness(-0.05F, 6.3F, 0.05F, 2.67F))
            .point(-0.35F, common)
            .point(-0.25F, common)
            .point(-0.1F, weirdness(-0.05F, 2.67F, 0.05F, 6.3F))
            .point(0.03F, common);
        if (shattered) {
            Spline ridges = Spline.over(FOLDED_RIDGES)
                .point(-0.9F, base)
                .point(-0.69F, weirdness(0.0F, base, 0.1F, 0.625F))
                .build();
            return spline.point(0.35F, base)
                .point(0.45F, ridges)
                .point(0.55F, ridges)
                .point(0.62F, base)
                .build();
        }
        Spline hills = Spline.over(FOLDED_RIDGES)
            .point(-0.7F, common)
            .point(-0.15F, 1.37F)
            .build();
        Spline peaks = Spline.over(FOLDED_RIDGES)
            .point(0.45F, common)
            .point(0.7F, 1.56F)
            .build();
        return spline.point(0.05F, peaks)
            .point(0.4F, peaks)
            .point(0.45F, hills)
            .point(0.55F, hills)
            .point(0.58F, base)
            .build();
    }

    private static Spline erosionOffset(float valley, float hill, float tallHill, float mountain, float plain,
        float swamp, boolean inland) {
        Spline lowland = ridgeOffset(valley, plain, plain, hill, tallHill, 0.5F);
        Spline.Builder spline = Spline.over(EROSION)
            .point(-0.85F, mountains(FloatPerlin.lerp(mountain, 0.6F, 1.5F), inland))
            .point(-0.7F, mountains(FloatPerlin.lerp(mountain, 0.6F, 1.0F), inland))
            .point(-0.4F, mountains(mountain, inland))
            .point(
                -0.35F,
                ridgeOffset(valley - 0.15F, 0.5F * mountain, 0.5F * mountain, 0.5F * mountain, 0.6F * mountain, 0.5F))
            .point(
                -0.1F,
                ridgeOffset(valley, plain * mountain, hill * mountain, 0.5F * mountain, 0.6F * mountain, 0.5F))
            .point(0.2F, lowland);
        if (inland) {
            Spline windswept = Spline.over(FOLDED_RIDGES)
                .point(-1.0F, valley)
                .point(-0.4F, lowland)
                .point(0.0F, tallHill + 0.07F)
                .build();
            spline.point(0.4F, lowland)
                .point(0.45F, windswept)
                .point(0.55F, windswept)
                .point(0.58F, lowland);
        }
        return spline.point(0.7F, ridgeOffset(-0.02F, swamp, swamp, hill, tallHill, 0.0F))
            .build();
    }

    private static Spline ridgeOffset(float valley, float low, float mid, float high, float peaks, float steepness) {
        float first = Math.max(0.5F * (low - valley), steepness);
        float second = 5.0F * (mid - low);
        return Spline.over(FOLDED_RIDGES)
            .point(-1.0F, valley, first)
            .point(-0.4F, low, Math.min(first, second))
            .point(0.0F, mid, second)
            .point(0.4F, high, 2.0F * (high - mid))
            .point(1.0F, peaks, 0.7F * (peaks - high))
            .build();
    }

    private static Spline mountains(float modulation, boolean saddle) {
        Spline.Builder spline = Spline.over(FOLDED_RIDGES);
        float lowest = mountain(-1.0F, modulation);
        float highest = mountain(1.0F, modulation);
        float ridgeSlope = 1.0F - (1.0F - modulation) * 0.5F;
        float ridgeIntersect = 0.5F * (1.0F - modulation);
        float zero = ridgeIntersect / (0.46082947F * ridgeSlope) - 1.17F;
        if (-0.65F < zero && zero < 1.0F) {
            float beforeRiver = mountain(-0.75F, modulation);
            float atZero = mountain(zero, modulation);
            float slope = slope(atZero, highest, zero, 1.0F);
            return spline.point(-1.0F, lowest, slope(lowest, beforeRiver, -1.0F, -0.75F))
                .point(-0.75F, beforeRiver)
                .point(-0.65F, mountain(-0.65F, modulation))
                .point(zero - 0.01F, atZero)
                .point(zero, atZero, slope)
                .point(1.0F, highest, slope)
                .build();
        }
        float slope = slope(lowest, highest, -1.0F, 1.0F);
        if (saddle) {
            spline.point(-1.0F, Math.max(0.2F, lowest))
                .point(0.0F, FloatPerlin.lerp(0.5F, lowest, highest), slope);
        } else {
            spline.point(-1.0F, lowest, slope);
        }
        return spline.point(1.0F, highest, slope)
            .build();
    }

    private static float slope(float y1, float y2, float x1, float x2) {
        return (y2 - y1) / (x2 - x1);
    }

    /** Rivers cut through the ridges below -0.7. */
    private static float mountain(float ridge, float modulation) {
        float slope = 1.0F - (1.0F - modulation) * 0.5F;
        float intersect = 0.5F * (1.0F - modulation);
        float height = (ridge + 1.17F) * 0.46082947F * slope - intersect;
        return Math.max(height, ridge < -0.7F ? -0.2222F : 0.0F);
    }
}
