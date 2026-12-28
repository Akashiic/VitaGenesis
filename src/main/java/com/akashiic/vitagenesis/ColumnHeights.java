package com.akashiic.vitagenesis;

import net.minecraft.world.WorldProvider;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.bellow.api.BellowAPI;

/** The heights from which the columns of a chunk see the sky, after blocks were written straight into its sections. */
public final class ColumnHeights {

    private ColumnHeights() {}

    /**
     * In a world with layers outside Y 0..255 Below Core answers {@code canBlockSeeTheSky} from heights of its own, and
     * {@code Chunk.heightMap} is only a copy of them. A change of the copy alone leaves the old answer, and the next
     * light check of the game lights the ground below a new tree as if nothing were above it. The API has no call for
     * this, but {@code generateSkylightMap} measures both again; as in a world without sky, it leaves the light alone.
     */
    public static void changed(Chunk chunk) {
        if (!BellowAPI.isExtended(chunk.worldObj)) return;
        WorldProvider provider = chunk.worldObj.provider;
        boolean noSky = provider.hasNoSky;
        provider.hasNoSky = true;
        try {
            chunk.generateSkylightMap();
        } finally {
            provider.hasNoSky = noSky;
        }
    }
}
