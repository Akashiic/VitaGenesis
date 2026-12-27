package com.akashiic.vitagenesis.overworld.feature;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;

/** {@code PlacedFeature}: a feature and where it is tried. */
final class Placed implements Feature {

    private final Feature feature;
    private final Step[] steps;

    Placed(Feature feature, Step... steps) {
        this.feature = feature;
        this.steps = steps;
    }

    @Override
    public boolean place(SurfaceArea area, Random random, Pos origin) {
        return this.place(area, random, origin, 0L);
    }

    /** @param biomes the ordinals of the biomes that have the feature, for {@link Step#BIOME} */
    boolean place(SurfaceArea area, Random random, Pos origin, long biomes) {
        return this.place(area, random, origin, biomes, 0);
    }

    private boolean place(SurfaceArea area, Random random, Pos pos, long biomes, int step) {
        if (step == this.steps.length) return this.feature.place(area, random, pos);
        if (this.steps[step] == Step.BIOME) {
            OverworldBiome biome = area.biome(pos);
            return biome != null && (biomes >> biome.ordinal() & 1L) != 0L
                && this.place(area, random, pos, biomes, step + 1);
        }
        List<Pos> next = new ArrayList<>(4);
        // draws for all of the positions before the first one goes on, as the game does
        this.steps[step].apply(area, random, pos, next);
        boolean placed = false;
        for (Pos position : next) placed |= this.place(area, random, position, biomes, step + 1);
        return placed;
    }
}
