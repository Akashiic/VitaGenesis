package com.akashiic.vitagenesis.structure;

import net.minecraft.world.World;

/** The structures of the End, as its terrain generator needs them. */
public final class EndStructures {

    private EndStructures() {}

    /**
     * Called once by every generator, before its first chunk: the cities ask the terrain where they can stand. Without
     * it they look at the chunks that the generator of the world makes.
     */
    public static void terrain(World world, EndTerrain terrain) {
        Structures.terrain(world, terrain);
    }
}
