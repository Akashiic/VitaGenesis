package com.akashiic.vitagenesis.overworld.terrain;

import java.util.ArrayList;
import java.util.List;

import com.akashiic.vitagenesis.noise.FloatPerlin;

/**
 * 26.4 {@code CubicSpline}: a curve over one coordinate whose points are numbers or other curves. The coordinates are
 * given as an array and each curve knows the index of its own.
 */
final class Spline {

    private final int coordinate;
    private final float[] locations;
    private final Spline[] values;
    private final float[] derivatives;
    /** What the curve is worth everywhere if it has no points. */
    private final float constant;

    private Spline(float constant) {
        this(-1, null, null, null, constant);
    }

    private Spline(int coordinate, float[] locations, Spline[] values, float[] derivatives, float constant) {
        this.coordinate = coordinate;
        this.locations = locations;
        this.values = values;
        this.derivatives = derivatives;
        this.constant = constant;
    }

    /** The same curve with other values; its derivatives stay. */
    Spline withValues(ValueChange change) {
        if (this.locations == null) return new Spline(change.apply(this.constant));
        Spline[] values = new Spline[this.values.length];
        for (int i = 0; i < values.length; i++) values[i] = this.values[i].withValues(change);
        return new Spline(this.coordinate, this.locations, values, this.derivatives, 0.0F);
    }

    interface ValueChange {

        float apply(float value);
    }

    float sample(float[] coordinates) {
        float[] at = this.locations;
        if (at == null) return this.constant;
        float input = coordinates[this.coordinate];
        int last = at.length - 1;
        if (input <= at[0]) return this.extend(input, 0, coordinates);
        if (input >= at[last]) return this.extend(input, last, coordinates);
        int next = 1;
        while (next < last && input >= at[next]) next++;
        int i = next - 1;
        float first = this.values[i].sample(coordinates);
        float second = this.values[next].sample(coordinates);
        float width = at[next] - at[i];
        float rise = second - first;
        float t = (input - at[i]) / width;
        float a = this.derivatives[i] * width - rise;
        float b = -this.derivatives[next] * width + rise;
        return FloatPerlin.lerp(t, first, second) + t * (1.0F - t) * FloatPerlin.lerp(t, a, b);
    }

    private float extend(float input, int point, float[] coordinates) {
        float value = this.values[point].sample(coordinates);
        float derivative = this.derivatives[point];
        return derivative == 0.0F ? value : value + derivative * (input - this.locations[point]);
    }

    static Builder over(int coordinate) {
        return new Builder(coordinate);
    }

    static final class Builder {

        private final int coordinate;
        private final List<Float> locations = new ArrayList<>();
        private final List<Spline> values = new ArrayList<>();
        private final List<Float> derivatives = new ArrayList<>();

        private Builder(int coordinate) {
            this.coordinate = coordinate;
        }

        Builder point(float location, float value) {
            return this.point(location, value, 0.0F);
        }

        Builder point(float location, float value, float derivative) {
            return this.point(location, new Spline(value), derivative);
        }

        Builder point(float location, Spline value) {
            return this.point(location, value, 0.0F);
        }

        private Builder point(float location, Spline value, float derivative) {
            this.locations.add(location);
            this.values.add(value);
            this.derivatives.add(derivative);
            return this;
        }

        Spline build() {
            int n = this.locations.size();
            float[] locations = new float[n];
            float[] derivatives = new float[n];
            for (int i = 0; i < n; i++) {
                locations[i] = this.locations.get(i);
                derivatives[i] = this.derivatives.get(i);
            }
            return new Spline(this.coordinate, locations, this.values.toArray(new Spline[0]), derivatives, 0.0F);
        }
    }
}
