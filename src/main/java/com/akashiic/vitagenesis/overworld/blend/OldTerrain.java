package com.akashiic.vitagenesis.overworld.blend;

import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.RegionFileCache;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.WorldEvent;

import com.akashiic.vitagenesis.VitaGenesis;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * The chunks of a world that are older than the terrain of 26.4, for the new ones next to them. They are read from
 * their region files and never loaded, let alone changed. For the server thread.
 */
public final class OldTerrain {

    /** In the data of a chunk: its terrain is new. */
    private static final String MARK = "vitagenesis:terrain";
    private static final int KEPT = 1024;
    private static final Map<World, OldTerrain> WORLDS = new WeakHashMap<>();

    private final File directory;
    private final ChunkStates states;
    private final Map<Long, OldChunk> chunks = new LinkedHashMap<Long, OldChunk>(256, 0.75F, true) {

        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, OldChunk> eldest) {
            return this.size() > KEPT;
        }
    };
    private GroundBlocks blocks;

    private OldTerrain(File directory) throws IOException {
        this.directory = directory;
        this.states = new ChunkStates(directory, System.currentTimeMillis() / 1000L);
    }

    /** To be called once, whether new terrain is enabled or not: the marks have to outlive a time without it. */
    public static void register() {
        MinecraftForge.EVENT_BUS.register(new Events());
    }

    /** From the first call on, every chunk of the world that is generated without {@link #markNew} is an old one. */
    public static OldTerrain of(WorldServer world) {
        OldTerrain terrain = WORLDS.get(world);
        if (terrain == null) {
            try {
                terrain = new OldTerrain(world.getChunkSaveLocation());
            } catch (IOException e) {
                // going on would make terrain that nobody can tell from the old one
                throw new IllegalStateException("Could not keep track of the old chunks", e);
            }
            WORLDS.put(world, terrain);
        }
        return terrain;
    }

    /** For a chunk with new terrain, before anything can save it. */
    public void markNew(Chunk chunk) {
        this.states.set(chunk.xPosition, chunk.zPosition, ChunkStates.NEW);
        chunk.setChunkModified();
    }

    public boolean isOld(int chunkX, int chunkZ) {
        int state = this.states.get(chunkX, chunkZ);
        if (state == ChunkStates.UNKNOWN) {
            NBTTagCompound data = this.read(chunkX, chunkZ);
            // the game makes a chunk that it cannot read anew
            state = data == null ? ChunkStates.ABSENT : stateOf(data);
            this.states.set(chunkX, chunkZ, state);
        }
        return state == ChunkStates.OLD;
    }

    private static int stateOf(NBTTagCompound data) {
        return data.getBoolean(MARK) ? ChunkStates.NEW : ChunkStates.OLD;
    }

    /** What leads the terrain of a new chunk over to the old chunks up to 7 chunks away. */
    public Blender blender(int chunkX, int chunkZ) {
        int[] places = new int[Blender.SIZE * Blender.SIZE];
        OldChunk[] found = new OldChunk[places.length];
        int count = 0;
        for (int dx = -Blender.RADIUS; dx <= Blender.RADIUS; dx++) {
            for (int dz = -Blender.RADIUS; dz <= Blender.RADIUS; dz++) {
                int place = Blender.place(dx, dz);
                if (place < 0 || !this.isOld(chunkX + dx, chunkZ + dz)) continue;
                OldChunk chunk = this.chunk(chunkX + dx, chunkZ + dz);
                if (chunk == null) continue;
                places[count] = place;
                found[count++] = chunk;
            }
        }
        if (count == 0) return Blender.EMPTY;
        return new Blender(chunkX, chunkZ, Arrays.copyOf(places, count), Arrays.copyOf(found, count));
    }

    private OldChunk chunk(int x, int z) {
        long key = (long) x << 32 | z & 0xFFFFFFFFL;
        OldChunk chunk = this.chunks.get(key);
        if (chunk != null) return chunk;
        int newSides = 0;
        for (int side = 0; side < OldChunk.STEP_X.length; side++) {
            if (!this.isOld(x + OldChunk.STEP_X[side], z + OldChunk.STEP_Z[side])) newSides |= 1 << side;
        }
        if (newSides == 0) return OldChunk.BURIED;
        NBTTagCompound data = this.read(x, z);
        if (data == null) return null;
        if (this.blocks == null) this.blocks = new GroundBlocks();
        chunk = new OldChunk(new SavedChunk(data.getCompoundTag("Level"), this.blocks), newSides);
        this.chunks.put(key, chunk);
        return chunk;
    }

    /** The data of a chunk that is in its region file, or null if it cannot be read. */
    private NBTTagCompound read(int x, int z) {
        try (DataInputStream in = RegionFileCache.getChunkInputStream(this.directory, x, z)) {
            NBTTagCompound data = in == null ? null : CompressedStreamTools.read(in);
            if (data != null && data.hasKey("Level")) return data;
            VitaGenesis.LOG.warn("Chunk " + x + ", " + z + " cannot be read: new terrain ignores it");
        } catch (IOException | RuntimeException e) {
            VitaGenesis.LOG.warn("Chunk " + x + ", " + z + " cannot be read: new terrain ignores it", e);
        }
        return null;
    }

    /** Public for the event bus only. */
    public static final class Events {

        private Events() {}

        @SubscribeEvent
        public void onChunkLoad(ChunkDataEvent.Load event) {
            if (!(event.world instanceof WorldServer)) return;
            int state = stateOf(event.getData());
            OldTerrain terrain = WORLDS.get(event.world);
            if (terrain == null) {
                if (state != ChunkStates.NEW) return;
                terrain = of((WorldServer) event.world);
            }
            Chunk chunk = event.getChunk();
            terrain.states.set(chunk.xPosition, chunk.zPosition, state);
        }

        @SubscribeEvent
        public void onChunkSave(ChunkDataEvent.Save event) {
            OldTerrain terrain = WORLDS.get(event.world);
            if (terrain == null) return;
            Chunk chunk = event.getChunk();
            if (terrain.states.get(chunk.xPosition, chunk.zPosition) == ChunkStates.NEW) {
                event.getData()
                    .setBoolean(MARK, true);
            }
        }

        @SubscribeEvent
        public void onWorldSave(WorldEvent.Save event) {
            OldTerrain terrain = WORLDS.get(event.world);
            if (terrain != null) terrain.states.save();
        }

        @SubscribeEvent
        public void onWorldUnload(WorldEvent.Unload event) {
            OldTerrain terrain = WORLDS.remove(event.world);
            if (terrain != null) terrain.states.save();
        }
    }
}
