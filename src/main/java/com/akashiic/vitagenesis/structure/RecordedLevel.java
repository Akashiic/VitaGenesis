package com.akashiic.vitagenesis.structure;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/**
 * What a structure of the Nether writes when it is built at once over terrain that does not exist yet. Its random draws
 * depend on the blocks it finds, so it cannot be built chunk by chunk: each chunk takes its part of this instead.
 */
final class RecordedLevel implements StructureLevel {

    static final class Written {

        final ModernState state;
        final Map<String, Object> nbt;

        Written(ModernState state, Map<String, Object> nbt) {
            this.state = state;
            this.nbt = nbt;
        }
    }

    private static final int HEIGHT = 128;
    private static final int CHUNK = 16 * 16 * HEIGHT;

    private final NetherTerrain terrain;
    private final Map<Long, byte[]> chunks = new HashMap<>();
    private final Map<Long, Written> written = new LinkedHashMap<>();
    /** Containers that were written: the game draws the seed of their loot from the random of the structure. */
    int containers;

    RecordedLevel(NetherTerrain terrain) {
        this.terrain = terrain;
    }

    private static long key(int x, int y, int z) {
        return (long) (x & 0x3FFFFFF) << 38 | (long) (z & 0x3FFFFFF) << 12 | y & 0xFFF;
    }

    static int x(long key) {
        return (int) (key >> 38);
    }

    static int y(long key) {
        return (int) (key & 0xFFF);
    }

    static int z(long key) {
        return (int) (key << 26 >> 38);
    }

    Map<Long, Written> written() {
        return this.written;
    }

    private byte terrain(int x, int y, int z) {
        if (y < 0 || y >= HEIGHT) return NetherTerrain.AIR;
        byte[] chunk = this.chunks.computeIfAbsent((long) (x >> 4) << 32 | (z >> 4) & 0xFFFFFFFFL, k -> {
            byte[] codes = new byte[CHUNK];
            this.terrain.blocks(x >> 4, z >> 4, codes);
            return codes;
        });
        return chunk[((x & 15) << 4 | z & 15) << 7 | y];
    }

    /** The block of the structure, or null where the terrain is still there. */
    private ModernState state(int x, int y, int z) {
        Written w = this.written.get(key(x, y, z));
        return w == null ? null : w.state;
    }

    /** No structure of the Nether asks. */
    @Override
    public long seed() {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean contains(int x, int y, int z) {
        return true;
    }

    @Override
    public boolean containsColumn(int x, int z) {
        return true;
    }

    /** Of the terrain it knows the air, the lava, the bedrock and the netherrack. */
    @Override
    public boolean isBlock(int x, int y, int z, String block) {
        ModernState state = this.state(x, y, z);
        if (state != null) return state.is(block);
        switch (this.terrain(x, y, z)) {
            case NetherTerrain.AIR:
                return block.equals("air");
            case NetherTerrain.LAVA:
                return block.equals("lava");
            case NetherTerrain.BEDROCK:
                return block.equals("bedrock");
            case NetherTerrain.NETHERRACK:
                return block.equals("netherrack");
            default:
                return false;
        }
    }

    @Override
    public boolean isProtected(int x, int y, int z) {
        return this.isBlock(x, y, z, "bedrock") || this.isBlock(x, y, z, "chest");
    }

    @Override
    public int surface(int x, int z) {
        return HEIGHT;
    }

    @Override
    public void set(int x, int y, int z, ModernState state, Map<String, Object> nbt) {
        boolean container = state.is("chest");
        if (container) this.containers++;
        this.written.put(key(x, y, z), new Written(state, container ? nbt : null));
    }

    @Override
    public void entity(double x, double y, double z, Rotation rotation, Mirror mirror, Map<String, Object> nbt) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void itemFrame(int x, int y, int z, Dir facing, String item) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void feature(String feature, int x, int y, int z, Random random) {
        throw new UnsupportedOperationException();
    }
}
