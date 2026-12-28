package com.akashiic.vitagenesis;

import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.ForgeModContainer;

/** Tells the game about blocks that were written to the storage of a chunk, and not through the world. */
public final class ChunkResend {

    private ChunkResend() {}

    /**
     * The chunk gets saved, and clients that have it already get the sections anew: marked enough blocks, the game
     * sends them whole.
     *
     * @param sections a bit for each section from 0 up
     */
    public static void sections(World world, Chunk chunk, int sections) {
        chunk.setChunkModified();
        // No player manager yet: some mods have chunks made while the world itself is still being made
        if (sections == 0 || !(world instanceof WorldServer server)
            || server.getPlayerManager() == null
            || !server.getPlayerManager()
                .func_152621_a(chunk.xPosition, chunk.zPosition))
            return;
        int blocks = Math.max(ForgeModContainer.clumpingThreshold, Integer.bitCount(sections));
        int section = 0;
        for (int i = 0; i < blocks; i++) {
            do section = section + 1 & 15; while ((sections >> section & 1) == 0);
            // another position each time, or the game would count it once
            int x = (chunk.xPosition << 4) + (i & 15);
            int z = (chunk.zPosition << 4) + (i >> 4 & 15);
            world.markBlockForUpdate(x, (section << 4) + (i >> 8 & 15), z);
        }
    }
}
