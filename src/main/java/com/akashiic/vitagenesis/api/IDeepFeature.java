package com.akashiic.vitagenesis.api;

import java.util.Random;

import net.minecraft.world.WorldServer;

import com.akashiic.bellow.api.IDeepRegion;

/**
 * A feature of another mod in the decoration of the deep layer ({@link VitaGenesisAPI#registerFeature}). Runs on the
 * server thread, once per chunk whose deep layer VitaGenesis decorates.
 *
 * @since API 1
 */
public interface IDeepFeature {

    /**
     * Whether the feature runs in a world; asked once per world, and only for worlds VitaGenesis generates in
     * ({@code layer.dimensions}). Default: all of them.
     */
    default boolean appliesTo(WorldServer world) {
        return true;
    }

    /**
     * Places the feature with its origins in the centre chunk of {@code region}. Writes go through the region only
     * ({@code minY..-1}, the 3x3 around the chunk; Below Core lights what is placed and sends it to players). Must be a
     * function of the region's blocks and {@code random}, so the world does not depend on the order chunks are
     * decorated in.
     *
     * @param random the feature's own random, derived from the world seed, the chunk and the feature id
     */
    void place(IDeepRegion region, Random random, IDeepContext context);
}
