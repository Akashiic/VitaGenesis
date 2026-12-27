package com.akashiic.vitagenesis.overworld.feature;

import java.util.Random;

/** Something that grows at a place: a tree, a patch of grass, a rock. */
interface Feature {

    /** @return whether it did, which only some features ask about those they are made of */
    boolean place(SurfaceArea area, Random random, Pos origin);

    /** Where the feature is tried, step by step; each one gets the positions of the one before. */
    default Placed at(Step... steps) {
        return new Placed(this, steps);
    }
}
