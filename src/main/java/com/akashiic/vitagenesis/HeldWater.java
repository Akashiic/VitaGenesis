package com.akashiic.vitagenesis;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import net.minecraft.block.Block;
import net.minecraft.world.chunk.Chunk;

import cpw.mods.fml.common.Loader;

/**
 * Water in the same place as a block, which Neo States keeps in the sections of a chunk. The generation writes it
 * there without telling the neighbours or the players: the chunk is not sent yet. Without Neo States no block holds
 * water, and what 26.4 grows in water is left out as a dry block would leave a hole in it.
 */
public final class HeldWater {

    private static final String MOD = "neostates";

    private static MethodHandle canHold;
    private static MethodHandle get;
    private static MethodHandle set;

    private HeldWater() {}

    static void resolve() {
        if (!Loader.isModLoaded(MOD)) return;
        try {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Class<?> layer = Class.forName("com.akashic.neostates.water.WaterLayer");
            get = lookup.findStatic(
                layer,
                "get",
                MethodType.methodType(boolean.class, Chunk.class, int.class, int.class, int.class));
            set = lookup.findStatic(
                layer,
                "set",
                MethodType.methodType(boolean.class, Chunk.class, int.class, int.class, int.class, boolean.class));
            canHold = lookup.findStatic(
                Class.forName("com.akashic.neostates.api.NeoStates"),
                "canHoldWater",
                MethodType.methodType(boolean.class, Block.class));
        } catch (ReflectiveOperationException | LinkageError e) {
            fail(e);
        }
    }

    private static void fail(Throwable t) {
        canHold = null;
        VitaGenesis.LOG.error("Neo States could not hold water in blocks; nothing grows in water", t);
    }

    /** Whether a block can stand in water. */
    public static boolean canHold(Block block) {
        if (canHold == null || block == null) return false;
        try {
            return (boolean) canHold.invokeExact(block);
        } catch (Throwable t) {
            fail(t);
            return false;
        }
    }

    public static boolean isFull(Chunk chunk, int x, int y, int z) {
        if (canHold == null || chunk == null) return false;
        try {
            return (boolean) get.invokeExact(chunk, x & 15, y, z & 15);
        } catch (Throwable t) {
            fail(t);
            return false;
        }
    }

    /**
     * Puts water into the block at a position, which has to be one that {@linkplain #canHold can hold it}, or takes it
     * out.
     */
    public static void set(Chunk chunk, int x, int y, int z, boolean water) {
        if (canHold == null || chunk == null) return;
        try {
            boolean changed = (boolean) set.invokeExact(chunk, x & 15, y, z & 15, water);
        } catch (Throwable t) {
            fail(t);
        }
    }
}
