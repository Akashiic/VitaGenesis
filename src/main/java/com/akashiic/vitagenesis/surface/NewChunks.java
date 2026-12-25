package com.akashiic.vitagenesis.surface;

import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.layer.LayerConfig;

/**
 * The mark of the chunks that were new when VitaGenesis made their deep layer. What it generates at Y >= 0 only goes
 * into these, so the golden rule holds: a chunk that existed before, pre-generated or explored, never changes there.
 */
public final class NewChunks {

    /** Per-chunk data key: the chunk was generated, not loaded from an older save. */
    private static final String NEW = "N";

    private NewChunks() {}

    /** Terrain stage of a chunk that is not a retrogen one: it may be decorated, now or by its neighbours later. */
    public static void mark(Chunk chunk) {
        if (SurfacePlants.plants()
            .isEmpty()
            && OceanLife.blocks()
                .isEmpty())
            return;
        BellowAPI.getGeneratorData(chunk, VitaGenesis.GENERATOR_ID)
            .setBoolean(NEW, true);
        chunk.setChunkModified();
    }

    public static boolean isNew(Chunk chunk) {
        return BellowAPI.getGeneratorData(chunk, VitaGenesis.GENERATOR_ID)
            .getBoolean(NEW);
    }

    /** Whether VitaGenesis generates in this dimension: {@link LayerConfig#dimensions}. */
    public static boolean applies(World world) {
        if (LayerConfig.dimensions == null || !BellowAPI.hasDeepLayers(world)) return false;
        for (int d : LayerConfig.dimensions) if (d == world.provider.dimensionId) return true;
        return false;
    }
}
