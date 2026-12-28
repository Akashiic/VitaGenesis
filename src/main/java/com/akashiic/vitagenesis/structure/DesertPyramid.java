package com.akashiic.vitagenesis.structure;

import java.util.Random;

import net.minecraft.world.gen.structure.ComponentScatteredFeaturePieces;
import net.minecraft.world.gen.structure.MapGenStructureIO;

/**
 * A desert pyramid at a place of 26.4, which {@link DesertPyramidPiece} builds. It is still one of 1.7.10 for other
 * mods, with the loot that they add to its chests.
 */
public final class DesertPyramid extends ComponentScatteredFeaturePieces.DesertPyramid {

    /** For {@link MapGenStructureIO}. */
    public DesertPyramid() {}

    DesertPyramid(Random random, int x, int z) {
        super(random, x, z);
        this.coordBaseMode = Temples.MODES[this.coordBaseMode];
    }

    /** Before a world is loaded that may have one saved. */
    public static void register() {
        MapGenStructureIO.func_143031_a(DesertPyramid.class, "VitaGenesisDesertPyramid");
    }
}
