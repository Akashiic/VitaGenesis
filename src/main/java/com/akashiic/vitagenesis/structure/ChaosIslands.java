package com.akashiic.vitagenesis.structure;

import com.akashiic.vitagenesis.VitaGenesis;

import cpw.mods.fml.common.Loader;

/**
 * The islands with the chaos guardians of Draconic Evolution: at the points of a grid in the End, but for the one in
 * the middle. They are built over what is there, so no city may be.
 */
final class ChaosIslands {

    private static final String MOD = "DraconicEvolution";
    private static final String CONFIG = "com.brandon3055.draconicevolution.common.handler.ConfigHandler";
    private static final int END = 1;
    /** Blocks from the middle of an island to the outer edge of the rings round it. */
    private static final int RADIUS = 352;

    private static boolean failed;

    private ChaosIslands() {}

    static boolean touchIn(int dimension, Box box) {
        return dimension == END && touch(separation(), box);
    }

    /** @param separation blocks between two of them, or 0 if there are none */
    static boolean touch(int separation, Box box) {
        if (separation <= 0) return false;
        for (int x = Math.floorDiv(box.minX - RADIUS, separation); x
            <= Math.floorDiv(box.maxX + RADIUS, separation); x++)
            for (int z = Math.floorDiv(box.minZ - RADIUS, separation); z
                <= Math.floorDiv(box.maxZ + RADIUS, separation); z++) {
                    if (x == 0 && z == 0) continue;
                    int cx = x * separation;
                    int cz = z * separation;
                    if (box.intersects(cx - RADIUS, cz - RADIUS, cx + RADIUS, cz + RADIUS)) return true;
                }
        return false;
    }

    /** Asked each time: the mod reads its configuration again when it is changed in the game. */
    private static int separation() {
        if (failed || !Loader.isModLoaded(MOD)) return 0;
        try {
            Class<?> config = Class.forName(CONFIG);
            return config.getField("generateChaosIslands")
                .getBoolean(null)
                    ? config.getField("chaosIslandSeparation")
                        .getInt(null)
                    : 0;
        } catch (ReflectiveOperationException e) {
            failed = true;
            VitaGenesis.LOG.warn("End cities do not know the chaos islands of this version of Draconic Evolution", e);
            return 0;
        }
    }
}
