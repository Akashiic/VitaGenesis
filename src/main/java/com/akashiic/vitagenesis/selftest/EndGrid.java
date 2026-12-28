package com.akashiic.vitagenesis.selftest;

import java.util.Random;

import com.akashiic.vitagenesis.end.feature.EndArea;
import com.akashiic.vitagenesis.end.feature.EndFeatures;
import com.akashiic.vitagenesis.end.terrain.EndTerrainGenerator;

/** A square of chunks of the End outside of a world, without the pillars. The unit tests compare it with 26.4.1. */
public final class EndGrid implements EndArea {

    private static final int HEIGHT = EndTerrainGenerator.HEIGHT;

    private final byte[] blocks;
    private final int minChunkX;
    private final int minChunkZ;
    private final int width;

    /** The terrain alone, of {@code size} x {@code size} chunks. */
    public EndGrid(EndTerrainGenerator generator, int minChunkX, int minChunkZ, int size) {
        this.minChunkX = minChunkX;
        this.minChunkZ = minChunkZ;
        this.width = size * 16;
        this.blocks = new byte[this.width * this.width * HEIGHT];
        for (int i = 0; i < size * size; i++) {
            int chunkX = minChunkX + i / size;
            int chunkZ = minChunkZ + i % size;
            boolean[] solid = generator.generate(chunkX, chunkZ);
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int y = 0; y < HEIGHT; y++) {
                        if (!solid[EndTerrainGenerator.index(x, y, z)]) continue;
                        this.blocks[this.index(chunkX << 4 | x, y, chunkZ << 4 | z)] = END_STONE;
                    }
                }
            }
        }
    }

    /** Puts the features into all chunks but those at the edge, by x and then z. */
    public EndGrid decorate(EndFeatures features) {
        int size = this.width >> 4;
        for (int x = 1; x < size - 1; x++) {
            for (int z = 1; z < size - 1; z++) features.decorate(this, this.minChunkX + x, this.minChunkZ + z);
        }
        return this;
    }

    private int index(int x, int y, int z) {
        return ((x - (this.minChunkX << 4)) * this.width + z - (this.minChunkZ << 4)) * HEIGHT + y;
    }

    @Override
    public byte block(int x, int y, int z) {
        return this.blocks[this.index(x, y, z)];
    }

    @Override
    public void set(int x, int y, int z, byte block) {
        if (this.block(x, y, z) != FOREIGN) this.blocks[this.index(x, y, z)] = block;
    }

    /** Of all blocks, by x, z and then y. */
    public byte[] blocks() {
        return this.blocks;
    }

    @Override
    public int height(int x, int z) {
        int y = HEIGHT;
        while (y > 0) {
            byte block = this.block(x, y - 1, z);
            if (block != AIR && block != CHORUS_PLANT && block != CHORUS_FLOWER && block != GATEWAY) break;
            y--;
        }
        return y;
    }

    /** As {@code EndGatewayFeature}, which Et Futurum Chrono has. */
    @Override
    public void returnGateway(int x, int y, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -2; dy <= 2; dy++) {
                    boolean middle = dx == 0 && dz == 0;
                    boolean cross = (dx == 0 || dz == 0) && Math.abs(dy) == 1;
                    byte block = AIR;
                    if (middle && dy == 0) block = GATEWAY;
                    else if (dy != 0 && (middle || cross)) block = BEDROCK;
                    this.set(x + dx, y + dy, z + dz, block);
                }
            }
        }
    }

    @Override
    public void pillars(int chunkX, int chunkZ, Random random) {}
}
