package com.akashiic.vitagenesis.overworld.decor;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import com.akashiic.vitagenesis.ColumnHeights;
import com.akashiic.vitagenesis.LightQueue;

/**
 * The light around the blocks that the features of a chunk placed, all at once: that of the sky, then that of blocks.
 * The game would do it block by block, some of it only while players are near.
 */
final class AreaLight {

    private static final int[] DX = { -1, 1, 0, 0, 0, 0 };
    private static final int[] DY = { 0, 0, -1, 1, 0, 0 };
    private static final int[] DZ = { 0, 0, 0, 0, -1, 1 };
    /** Positions are packed as x, z and y from the lowest chunk on, below the level of the light. */
    private static final int WIDTH = LoadedArea.SIZE * 16;
    private static final int LEVEL_SHIFT = 24;
    private static final int FULL = 15;

    private final WorldServer world;
    private final LoadedArea area;
    private final LightQueue darker = new LightQueue();
    private final LightQueue brighter = new LightQueue();
    private final Set<Chunk> withNewHeights = Collections.newSetFromMap(new IdentityHashMap<>());
    private int minX;
    private int minZ;
    private boolean sky;

    AreaLight(WorldServer world, LoadedArea area) {
        this.world = world;
        this.area = area;
    }

    void light(int chunkX, int chunkZ) {
        this.minX = chunkX - LoadedArea.RADIUS << 4;
        this.minZ = chunkZ - LoadedArea.RADIUS << 4;
        this.sky = true;
        this.start();
        this.updateHeights();
        for (int[] at : this.area.relit) this.take(at[0], at[1], at[2]);
        this.removeAll();
        this.spreadAll();
        this.sky = false;
        this.start();
        for (int[] at : this.area.relit) this.take(at[0], at[1], at[2]);
        this.removeAll();
        for (int[] at : this.area.relit) this.source(at[0], at[1], at[2]);
        this.spreadAll();
    }

    private void start() {
        this.darker.clear();
        this.brighter.clear();
    }

    /** Takes the light of the sky from below the new blocks, and gives it to what is open now. */
    private void updateHeights() {
        for (int[] at : this.area.relit) {
            int x = at[0];
            int z = at[2];
            Chunk chunk = this.area.chunk(x, z);
            int column = (z & 15) << 4 | x & 15;
            int old = chunk.heightMap[column];
            int height = Math.max(old, at[1] + 1);
            while (height > 0 && this.area.blockAt(x, height - 1, z)
                .getLightOpacity() == 0) height--;
            if (height == old) continue;
            for (int y = old; y < height; y += 16) this.ensureSection(x, y, z);
            if (height > old) this.ensureSection(x, height - 1, z);
            chunk.heightMap[column] = height;
            chunk.heightMapMinimum = Math.min(chunk.heightMapMinimum, height);
            this.withNewHeights.add(chunk);
            for (int y = old; y < height; y++) this.take(x, y, z);
            for (int y = height; y < old; y++) {
                if (this.set(x, y, z, FULL)) this.brighter.add(this.pack(x, y, z, FULL));
            }
        }
        this.withNewHeights.forEach(ColumnHeights::changed);
        this.withNewHeights.clear();
    }

    private void ensureSection(int x, int y, int z) {
        if (this.area.section(x, y, z) == null) this.area.create(x, y, z);
    }

    /** Darkens a place; what is around it lights it again. */
    private void take(int x, int y, int z) {
        if (this.sky && this.isOpen(x, y, z)) return;
        int level = this.level(x, y, z);
        if (level == 0) {
            for (int i = 0; i < 6; i++) this.lightFrom(x + DX[i], y + DY[i], z + DZ[i]);
            return;
        }
        this.set(x, y, z, 0);
        this.darker.add(this.pack(x, y, z, level));
    }

    private void lightFrom(int x, int y, int z) {
        if (!this.contains(x, y, z)) return;
        int level = this.level(x, y, z);
        if (level > 1) this.brighter.add(this.pack(x, y, z, level));
    }

    private boolean contains(int x, int y, int z) {
        return LoadedArea.isInWorld(y) && this.area.chunk(x, z) != null;
    }

    private void removeAll() {
        while (!this.darker.isEmpty()) {
            int at = this.darker.next();
            int level = at >>> LEVEL_SHIFT;
            for (int i = 0; i < 6; i++) {
                int x = this.x(at) + DX[i];
                int y = (at & 255) + DY[i];
                int z = this.z(at) + DZ[i];
                if (!this.contains(x, y, z)) continue;
                int other = this.level(x, y, z);
                if (other == 0) continue;
                if (other >= level) {
                    this.brighter.add(this.pack(x, y, z, other));
                    continue;
                }
                this.set(x, y, z, 0);
                this.darker.add(this.pack(x, y, z, other));
                if (!this.sky) this.source(x, y, z);
            }
        }
    }

    private void source(int x, int y, int z) {
        int emission = this.area.blockAt(x, y, z)
            .getLightValue(this.world, x, y, z);
        if (emission <= this.level(x, y, z)) return;
        if (this.set(x, y, z, emission)) this.brighter.add(this.pack(x, y, z, emission));
    }

    private void spreadAll() {
        while (!this.brighter.isEmpty()) {
            int at = this.brighter.next();
            int level = at >>> LEVEL_SHIFT;
            // it was dark or brighter when its turn came
            if (this.level(this.x(at), at & 255, this.z(at)) != level) continue;
            for (int i = 0; i < 6; i++) {
                int x = this.x(at) + DX[i];
                int y = (at & 255) + DY[i];
                int z = this.z(at) + DZ[i];
                if (!this.contains(x, y, z) || this.level(x, y, z) >= level - 1) continue;
                int next = level - Math.max(
                    1,
                    this.area.blockAt(x, y, z)
                        .getLightOpacity());
                if (next <= this.level(x, y, z)) continue;
                if (this.set(x, y, z, next) && next > 1) this.brighter.add(this.pack(x, y, z, next));
            }
        }
    }

    private boolean isOpen(int x, int y, int z) {
        return y >= this.area.chunk(x, z).heightMap[(z & 15) << 4 | x & 15];
    }

    private int level(int x, int y, int z) {
        ExtendedBlockStorage section = this.area.section(x, y, z);
        if (!this.sky) return section == null ? 0 : section.getExtBlocklightValue(x & 15, y & 15, z & 15);
        if (section == null) return this.isOpen(x, y, z) ? FULL : 0;
        return section.getExtSkylightValue(x & 15, y & 15, z & 15);
    }

    /** @return false where nothing can keep it: far from every block */
    private boolean set(int x, int y, int z, int level) {
        ExtendedBlockStorage section = this.area.section(x, y, z);
        if (section == null) return false;
        if (this.sky) section.setExtSkylightValue(x & 15, y & 15, z & 15, level);
        else section.setExtBlocklightValue(x & 15, y & 15, z & 15, level);
        this.area.changed(x, y, z);
        return true;
    }

    private int pack(int x, int y, int z, int level) {
        return level << LEVEL_SHIFT | ((x - this.minX) * WIDTH + z - this.minZ) << 8 | y;
    }

    private int x(int at) {
        return this.minX + (at >> 8 & 0xFFFF) / WIDTH;
    }

    private int z(int at) {
        return this.minZ + (at >> 8 & 0xFFFF) % WIDTH;
    }
}
