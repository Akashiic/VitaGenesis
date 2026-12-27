package com.akashiic.vitagenesis.end;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;

import com.akashiic.vitagenesis.ChunkResend;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * The light of what was put into a new chunk, such as the end rods of a city or a gateway. Most of it was written to
 * the
 * storage of the chunk while it was alone. The world lights a block only when all chunks at 17 blocks from it are
 * loaded, so the chunk waits for the
 * 5 x 5 around it, also in its save, and for their features: what comes later could stand in the light.
 */
public final class EndLight {

    private static final String TAG = "vitagenesis:endDark";
    private static final int REACH = 2;
    /** What the waiting chunks may take of a tick; at least one gets its turn. */
    private static final long TICK_NANOS = 5_000_000L;

    /** By the chunk itself, as in {@link EndChunks}. */
    private static final Set<Chunk> DARK = Collections.newSetFromMap(new WeakHashMap<>());

    /** The loaded ones of them that have something to light. */
    private static final Set<Chunk> WAITING = new LinkedHashSet<>();

    private EndLight() {}

    static void register() {
        EndLight events = new EndLight();
        MinecraftForge.EVENT_BUS.register(events);
        FMLCommonHandler.instance()
            .bus()
            .register(events);
    }

    static void generated(Chunk chunk) {
        DARK.add(chunk);
    }

    /** Something that shines was added to a loaded chunk. */
    static void darken(Chunk chunk) {
        DARK.add(chunk);
        WAITING.add(chunk);
    }

    /** Whether a chunk still waits for the light of its blocks. */
    public static boolean isDark(Chunk chunk) {
        return DARK.contains(chunk);
    }

    @SubscribeEvent
    public void read(ChunkDataEvent.Load event) {
        if (event.getData()
            .getBoolean(TAG)) DARK.add(event.getChunk());
    }

    @SubscribeEvent
    public void write(ChunkDataEvent.Save event) {
        if (DARK.contains(event.getChunk())) event.getData()
            .setBoolean(TAG, true);
    }

    /** After the structures, which build into the chunk on this event. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void loaded(ChunkEvent.Load event) {
        Chunk chunk = event.getChunk();
        if (event.world.isRemote || !DARK.contains(chunk)) return;
        if (sources(chunk).isEmpty()) DARK.remove(chunk);
        else WAITING.add(chunk);
    }

    @SubscribeEvent
    public void unloaded(ChunkEvent.Unload event) {
        if (!event.world.isRemote) WAITING.remove(event.getChunk());
    }

    @SubscribeEvent
    public void unloaded(WorldEvent.Unload event) {
        if (!event.world.isRemote) WAITING.removeIf(chunk -> chunk.worldObj == event.world);
    }

    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        if (WAITING.isEmpty() || event.world.isRemote || event.phase != TickEvent.Phase.END) return;
        long start = System.nanoTime();
        Set<Chunk> lit = new HashSet<>();
        for (Iterator<Chunk> i = WAITING.iterator(); i.hasNext();) {
            Chunk chunk = i.next();
            if (chunk.worldObj != event.world || !isSurrounded(chunk)) continue;
            i.remove();
            DARK.remove(chunk);
            light(chunk, lit);
            if (System.nanoTime() - start > TICK_NANOS) break;
        }
        for (Chunk chunk : lit) ChunkResend.sections(event.world, chunk, filled(chunk));
    }

    private static boolean isSurrounded(Chunk chunk) {
        IChunkProvider provider = chunk.worldObj.getChunkProvider();
        for (int x = -REACH; x <= REACH; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                int chunkX = chunk.xPosition + x;
                int chunkZ = chunk.zPosition + z;
                if (!provider.chunkExists(chunkX, chunkZ) || EndChunks.isBare(provider.provideChunk(chunkX, chunkZ)))
                    return false;
            }
        }
        return true;
    }

    private static void light(Chunk chunk, Set<Chunk> lit) {
        World world = chunk.worldObj;
        for (int at : sources(chunk)) {
            world.updateLightByType(
                EnumSkyBlock.Block,
                chunk.xPosition << 4 | at & 15,
                at >> 8,
                chunk.zPosition << 4 | at >> 4 & 15);
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                lit.add(world.getChunkFromChunkCoords(chunk.xPosition + x, chunk.zPosition + z));
            }
        }
    }

    /** The blocks of a chunk that shine: y, z and x, from the highest bits on. */
    private static List<Integer> sources(Chunk chunk) {
        List<Integer> sources = new ArrayList<>();
        for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
            if (section == null) continue;
            for (int i = 0; i < 4096; i++) {
                Block block = section.getBlockByExtId(i & 15, i >> 8, i >> 4 & 15);
                if (block == Blocks.air || block == Blocks.end_stone || block.getLightValue() == 0) continue;
                sources.add((section.getYLocation() << 8) + i);
            }
        }
        return sources;
    }

    private static int filled(Chunk chunk) {
        int sections = 0;
        for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
            if (section != null) sections |= 1 << (section.getYLocation() >> 4);
        }
        return sections;
    }
}
