package com.akashiic.vitagenesis.end;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;

import com.akashiic.vitagenesis.end.biome.EndBiomes;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * The mark of the chunks of the End that were generated here, saved with them. One without it is older than this
 * generator and never changes.
 */
public final class EndChunks {

    private static final String TAG = "vitagenesis:end";
    private static final String BARE_TAG = "vitagenesis:endBare";

    /** By the chunk itself: Forge keeps chunks that were unloaded and may bring them back without reading them. */
    private static final Set<Chunk> GENERATED = Collections.newSetFromMap(new WeakHashMap<>());

    /** Those of them that have no features yet. */
    private static final Set<Chunk> BARE = Collections.newSetFromMap(new WeakHashMap<>());

    /**
     * By world, while it is loaded. Not found through the generator of the world: Crucible hides it behind its own.
     */
    private static final Map<World, EndDecoration> DECORATIONS = new WeakHashMap<>();

    private EndChunks() {}

    static void register() {
        EndChunks events = new EndChunks();
        MinecraftForge.EVENT_BUS.register(events);
        FMLCommonHandler.instance()
            .bus()
            .register(events);
        EndLight.register();
    }

    static void generated(Chunk chunk) {
        GENERATED.add(chunk);
        BARE.add(chunk);
        EndLight.generated(chunk);
    }

    public static boolean isGenerated(Chunk chunk) {
        return GENERATED.contains(chunk);
    }

    /** For a new generator of the world. */
    static EndDecoration decorate(World world, EndBiomes biomes) {
        EndDecoration decoration = new EndDecoration(world, biomes);
        DECORATIONS.put(world, decoration);
        return decoration;
    }

    static void decorated(Chunk chunk) {
        BARE.remove(chunk);
        chunk.setChunkModified();
    }

    /** Whether the chunk still waits for its features. */
    public static boolean isBare(Chunk chunk) {
        return BARE.contains(chunk);
    }

    @SubscribeEvent
    public void read(ChunkDataEvent.Load event) {
        if (event.getData()
            .getBoolean(TAG)) GENERATED.add(event.getChunk());
        if (event.getData()
            .getBoolean(BARE_TAG)) BARE.add(event.getChunk());
    }

    @SubscribeEvent
    public void write(ChunkDataEvent.Save event) {
        if (GENERATED.contains(event.getChunk())) event.getData()
            .setBoolean(TAG, true);
        if (BARE.contains(event.getChunk())) event.getData()
            .setBoolean(BARE_TAG, true);
    }

    /** After the mods and structures that build into the chunk on this event. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void loaded(ChunkEvent.Load event) {
        EndDecoration decoration = DECORATIONS.get(event.world);
        if (decoration != null) decoration.loaded(event.getChunk());
    }

    @SubscribeEvent
    public void unloaded(WorldEvent.Unload event) {
        DECORATIONS.remove(event.world);
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        EndDecoration decoration = DECORATIONS.get(event.world);
        if (decoration != null) decoration.tick();
    }
}
