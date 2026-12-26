package com.akashiic.vitagenesis.nether.decor;

import java.util.function.Function;

import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Keeps the marks of the chunks with them, and wakes those that wait for their features. */
public final class DecorationEvents {

    /** Null in every world whose generator is not ours. */
    private final Function<World, NetherDecoration> decorations;

    private DecorationEvents(Function<World, NetherDecoration> decorations) {
        this.decorations = decorations;
    }

    public static void register(Function<World, NetherDecoration> decorations) {
        DecorationEvents events = new DecorationEvents(decorations);
        MinecraftForge.EVENT_BUS.register(events);
        FMLCommonHandler.instance()
            .bus()
            .register(events);
    }

    @SubscribeEvent
    public void read(ChunkDataEvent.Load event) {
        ChunkMarks.load(event.getChunk(), event.getData());
    }

    @SubscribeEvent
    public void write(ChunkDataEvent.Save event) {
        ChunkMarks.save(event.getChunk(), event.getData());
    }

    /** After the mods and structures that build into the chunk on this event. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void loaded(ChunkEvent.Load event) {
        if (event.world.isRemote) return;
        NetherDecoration decoration = this.decorations.apply(event.world);
        if (decoration != null) decoration.loaded(event.getChunk());
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        if (event.world.isRemote || event.phase != TickEvent.Phase.END) return;
        NetherDecoration decoration = this.decorations.apply(event.world);
        if (decoration != null) decoration.tick();
    }
}
