package com.akashiic.vitagenesis.structure;

import net.minecraft.world.World;
import net.minecraft.world.gen.structure.MapGenNetherBridge;

/** The structures of the Nether, as its terrain generator needs them. */
public final class NetherStructures {

    private NetherStructures() {}

    /**
     * The fortresses of a world, at their places of 26.4. The generator uses them as {@code ChunkProviderHell} does its
     * own: {@code func_151539_a} in provideChunk and recreateStructures, generateStructuresInChunk in populate. Called
     * once by every generator, before anything else here: the terrain is what all the structures of the world ask.
     */
    public static MapGenNetherBridge fortresses(World world, NetherTerrain terrain) {
        Structures.terrain(world, terrain);
        return new Fortresses(world);
    }

    /** What the fossils near a chunk do to its terrain, or null if there are none. */
    public static NetherBeard beard(World world, int chunkX, int chunkZ) {
        return Structures.beard(world, chunkX, chunkZ);
    }
}
