package com.akashiic.vitagenesis.overworld.terrain;

import java.util.LinkedHashMap;
import java.util.Map;

import com.akashiic.vitagenesis.overworld.blend.Blender;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;

/**
 * How high the ground will be where nothing is generated yet ({@code getBaseHeight}): that of the noise, before the
 * surface, the carvers and the structures. Structures are planned with it. For one thread, as it keeps what it found.
 */
public final class BaseHeights {

    /** What leads over to old terrain in a chunk. */
    public interface Blenders {

        Blender of(int chunkX, int chunkZ);
    }

    private static final int CELL = OverworldDensity.CELL_XZ;
    private static final int COLUMNS = CELL * CELL;
    private static final int KEPT = 8192;

    private final int minY;
    private final Blenders blenders;
    private final ColumnCache columns;
    private final OverworldDensity density;
    private final Aquifer aquifer;
    private final float[] densities;
    private final Map<Long, short[]> cells = new LinkedHashMap<Long, short[]>(256, 0.75F, true) {

        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, short[]> eldest) {
            return this.size() > KEPT;
        }
    };
    /** Of the chunk that was asked last. */
    private Blender blender;
    private int chunkX;
    private int chunkZ;

    public BaseHeights(OverworldNoises noises, int minY, Blenders blenders) {
        this.minY = minY;
        this.blenders = blenders;
        this.columns = new ColumnCache(noises);
        this.density = new OverworldDensity(noises, this.columns, minY, CELL);
        this.aquifer = new Aquifer(noises, this.columns, minY);
        this.densities = new float[COLUMNS * (OverworldChunk.TOP - minY)];
    }

    /** The first height above the ground and the water ({@code WORLD_SURFACE_WG}). */
    public int surface(int x, int z) {
        return this.cell(x, z)[(x & 3) << 2 | z & 3];
    }

    /** The first height above the ground alone ({@code OCEAN_FLOOR_WG}). */
    public int floor(int x, int z) {
        return this.cell(x, z)[COLUMNS | (x & 3) << 2 | z & 3];
    }

    private short[] cell(int x, int z) {
        long key = (long) (x >> 2) << 32 | (z >> 2) & 0xFFFFFFFFL;
        short[] cell = this.cells.get(key);
        if (cell == null) {
            cell = this.find(x & -CELL, z & -CELL);
            this.cells.put(key, cell);
        }
        return cell;
    }

    private short[] find(int minX, int minZ) {
        if (this.blender == null || this.chunkX != minX >> 4 || this.chunkZ != minZ >> 4) {
            this.chunkX = minX >> 4;
            this.chunkZ = minZ >> 4;
            this.blender = this.blenders.of(this.chunkX, this.chunkZ);
            this.columns.start(this.blender);
            this.aquifer.start(this.chunkX, this.chunkZ);
        }
        int height = OverworldChunk.TOP - this.minY;
        int known = this.density.fillArea(minX, minZ, this.aquifer.highest(), this.blender, this.densities);
        short[] found = new short[COLUMNS * 2];
        for (int column = 0; column < COLUMNS; column++) {
            int x = minX + (column >> 2);
            int z = minZ + (column & 3);
            int surface = OverworldChunk.MIN_Y;
            int floor = OverworldChunk.MIN_Y;
            for (int y = Math.max(this.minY + known, OverworldChunk.SEA_LEVEL) - 1; y >= OverworldChunk.MIN_Y; y--) {
                int i = y - this.minY;
                byte block = i < known ? this.aquifer.at(x, y, z, this.densities[column * height + i])
                    : OverworldChunk.WATER;
                if (block == OverworldChunk.AIR) continue;
                if (surface == OverworldChunk.MIN_Y) surface = y + 1;
                if (block != OverworldChunk.STONE) continue;
                floor = y + 1;
                break;
            }
            found[column] = (short) surface;
            found[COLUMNS | column] = (short) floor;
        }
        return found;
    }
}
