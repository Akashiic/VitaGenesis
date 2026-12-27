package com.akashiic.vitagenesis.nether.decor;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.chunk.Chunk;

/**
 * What is known of each chunk of the Nether, saved with it: that it was generated here, whether its features are placed
 * and which of them another mod forbade. A chunk without mark is older than this generator and never changes.
 */
final class ChunkMarks {

    private static final String TAG = "vitagenesis:nether";

    static final int GENERATED = 1;
    static final int DECORATED = 1 << 1;
    /** The features that are not to be placed, as in {@code NetherFeatures}, begin at this bit. */
    private static final int DENIED_SHIFT = 2;

    /** By the chunk itself: Forge keeps chunks that were unloaded and may bring them back without reading them. */
    private static final Map<Chunk, Integer> MARKS = new WeakHashMap<>();

    private ChunkMarks() {}

    static int get(Chunk chunk) {
        Integer mark = MARKS.get(chunk);
        return mark == null ? 0 : mark;
    }

    static void add(Chunk chunk, int bits) {
        int before = get(chunk);
        if ((before | bits) == before) return;
        MARKS.put(chunk, before | bits);
        chunk.setChunkModified();
    }

    static void deny(Chunk chunk, int features) {
        add(chunk, features << DENIED_SHIFT);
    }

    static int denied(Chunk chunk) {
        return get(chunk) >> DENIED_SHIFT;
    }

    static boolean isGenerated(Chunk chunk) {
        return (get(chunk) & GENERATED) != 0;
    }

    static boolean isWaiting(Chunk chunk) {
        return (get(chunk) & (GENERATED | DECORATED)) == GENERATED;
    }

    static void load(Chunk chunk, NBTTagCompound data) {
        int mark = data.getByte(TAG);
        if (mark != 0) MARKS.put(chunk, mark);
    }

    static void save(Chunk chunk, NBTTagCompound data) {
        int mark = get(chunk);
        if (mark != 0) data.setByte(TAG, (byte) mark);
    }
}
