package com.akashiic.vitagenesis.end;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ChunkDataEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * The mark of the chunks of the End that were generated here, saved with them. One without it is older than this
 * generator and never changes.
 */
public final class EndChunks {

    private static final String TAG = "vitagenesis:end";

    /** By the chunk itself: Forge keeps chunks that were unloaded and may bring them back without reading them. */
    private static final Set<Chunk> GENERATED = Collections.newSetFromMap(new WeakHashMap<>());

    private EndChunks() {}

    static void register() {
        MinecraftForge.EVENT_BUS.register(new EndChunks());
        EndLight.register();
    }

    static void generated(Chunk chunk) {
        GENERATED.add(chunk);
        EndLight.generated(chunk);
    }

    public static boolean isGenerated(Chunk chunk) {
        return GENERATED.contains(chunk);
    }

    @SubscribeEvent
    public void read(ChunkDataEvent.Load event) {
        if (event.getData()
            .getBoolean(TAG)) GENERATED.add(event.getChunk());
    }

    @SubscribeEvent
    public void write(ChunkDataEvent.Save event) {
        if (GENERATED.contains(event.getChunk())) event.getData()
            .setBoolean(TAG, true);
    }
}
