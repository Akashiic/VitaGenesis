package com.akashiic.vitagenesis.nether.noise;

/** 26.4 {@code DensityVolume}: the block positions a noise is sampled at, ordered by x, then z, then y. */
public final class SampleGrid {

    public final int minX;
    public final int minY;
    public final int minZ;
    public final int sizeX;
    public final int sizeY;
    public final int sizeZ;
    public final int stepX;
    public final int stepY;
    public final int stepZ;

    public SampleGrid(int minX, int minY, int minZ, int sizeX, int sizeY, int sizeZ, int stepX, int stepY, int stepZ) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.stepX = stepX;
        this.stepY = stepY;
        this.stepZ = stepZ;
    }

    public int size() {
        return this.sizeX * this.sizeY * this.sizeZ;
    }

    public int index(int x, int y, int z) {
        return (x * this.sizeZ + z) * this.sizeY + y;
    }

    public int blockX(int x) {
        return this.minX + x * this.stepX;
    }

    public int blockY(int y) {
        return this.minY + y * this.stepY;
    }

    public int blockZ(int z) {
        return this.minZ + z * this.stepZ;
    }
}
