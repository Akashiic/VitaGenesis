package com.akashiic.vitagenesis.structure;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.gen.structure.StructureComponent;

/** A building of one piece ({@code ScatteredFeaturePiece}), which finds its height when its first chunk is built. */
abstract class TemplePiece extends LegacyPiece {

    private static final String HEIGHT = "HPos";

    final NBTTagCompound data;
    /** Whether the piece has something new to save. */
    boolean news;

    TemplePiece(StructureComponent old, NBTTagCompound data) {
        super(old, data);
        this.data = data;
    }

    static void settle(StructureComponent old, int height, int offset) {
        NBTTagCompound data = old.func_143010_b();
        int[] box = data.getIntArray("BB");
        int up = height + offset - box[1];
        box[1] += up;
        box[4] += up;
        data.setIntArray("BB", box);
        data.setInteger(HEIGHT, height);
        old.func_143009_a(null, data);
    }

    static boolean isSettled(NBTTagCompound data) {
        return data.getInteger(HEIGHT) >= 0;
    }

    /** The mean height of what is in a chunk of a piece, or -1. */
    static int average(DecorationLevel level, Box box, int chunkX, int chunkZ) {
        int total = 0;
        int count = 0;
        for (int z = Math.max(box.minZ, chunkZ << 4); z <= Math.min(box.maxZ, (chunkZ << 4) + 15); z++)
            for (int x = Math.max(box.minX, chunkX << 4); x <= Math.min(box.maxX, (chunkX << 4) + 15); x++) {
                total += height(level, x, z);
                count++;
            }
        return count == 0 ? -1 : total / count;
    }

    static int lowest(DecorationLevel level, Box box) {
        int lowest = Integer.MAX_VALUE;
        for (int z = box.minZ; z <= box.maxZ; z++)
            for (int x = box.minX; x <= box.maxX; x++) lowest = Math.min(lowest, height(level, x, z));
        return lowest;
    }

    /** {@code MOTION_BLOCKING_NO_LEAVES}: a trunk of the chunks around counts too. */
    private static int height(DecorationLevel level, int x, int z) {
        int y = level.chunk(x, z)
            .getTopFilledSegment() + 15;
        for (; y > 0; y--) {
            Material material = level.block(x, y, z)
                .getMaterial();
            if (material.isLiquid()
                || material.blocksMovement() && material != Material.leaves && material != Material.cactus) break;
        }
        return y + 1;
    }

    final void build(DecorationLevel level, Random random) {
        this.level = level;
        try {
            this.draw(random);
        } finally {
            this.level = null;
        }
    }

    abstract void draw(Random random);

    /** @param key what the piece saves once something is done that it does only once */
    final void once(String key, boolean done) {
        if (!done) return;
        this.data.setBoolean(key, true);
        this.remember(key);
        this.news = true;
    }

    final boolean has(String key) {
        return this.data.getBoolean(key);
    }

    /** Down to the ground. */
    final void column(ModernState state, int x, int y, int z) {
        int wx = this.x(x, z);
        int wz = this.z(x, z);
        for (int at = this.y(y); this.level.contains(wx, at, wz); at--) {
            Block block = this.level.block(wx, at, wz);
            if (!isFree(block)) return;
            this.level.set(wx, at, wz, state, null);
        }
    }
}
