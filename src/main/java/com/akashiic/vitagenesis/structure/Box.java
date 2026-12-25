package com.akashiic.vitagenesis.structure;

/** Box of whole blocks; the maximum is inside. */
final class Box {

    final int minX;
    final int minY;
    final int minZ;
    final int maxX;
    final int maxY;
    final int maxZ;

    Box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
    }

    static Box corners(int x0, int y0, int z0, int x1, int y1, int z1) {
        return new Box(
            Math.min(x0, x1),
            Math.min(y0, y1),
            Math.min(z0, z1),
            Math.max(x0, x1),
            Math.max(y0, y1),
            Math.max(z0, z1));
    }

    static Box chunk(int chunkX, int chunkZ, int minY, int maxY) {
        int x = chunkX << 4;
        int z = chunkZ << 4;
        return new Box(x, minY, z, x + 15, maxY, z + 15);
    }

    int spanY() {
        return this.maxY - this.minY + 1;
    }

    Box moved(int dx, int dy, int dz) {
        return new Box(this.minX + dx, this.minY + dy, this.minZ + dz, this.maxX + dx, this.maxY + dy, this.maxZ + dz);
    }

    Box grown(int by) {
        return new Box(this.minX - by, this.minY - by, this.minZ - by, this.maxX + by, this.maxY + by, this.maxZ + by);
    }

    Box union(Box o) {
        return new Box(
            Math.min(this.minX, o.minX),
            Math.min(this.minY, o.minY),
            Math.min(this.minZ, o.minZ),
            Math.max(this.maxX, o.maxX),
            Math.max(this.maxY, o.maxY),
            Math.max(this.maxZ, o.maxZ));
    }

    /** The box with its top raised to {@code y} if it is lower. */
    Box reaching(int y) {
        return new Box(this.minX, this.minY, this.minZ, this.maxX, Math.max(this.maxY, y), this.maxZ);
    }

    boolean contains(int x, int y, int z) {
        return x >= this.minX && x <= this.maxX && y >= this.minY && y <= this.maxY && z >= this.minZ && z <= this.maxZ;
    }

    boolean contains(Box o) {
        return o.minX >= this.minX && o.maxX <= this.maxX
            && o.minY >= this.minY
            && o.maxY <= this.maxY
            && o.minZ >= this.minZ
            && o.maxZ <= this.maxZ;
    }

    boolean intersects(Box o) {
        return this.intersects(o.minX, o.minZ, o.maxX, o.maxZ) && o.maxY >= this.minY && o.minY <= this.maxY;
    }

    boolean intersects(int x0, int z0, int x1, int z1) {
        return x1 >= this.minX && x0 <= this.maxX && z1 >= this.minZ && z0 <= this.maxZ;
    }

    boolean intersectsChunk(int chunkX, int chunkZ) {
        return this.intersects(chunkX << 4, chunkZ << 4, (chunkX << 4) + 15, (chunkZ << 4) + 15);
    }

    int[] toArray() {
        return new int[] { this.minX, this.minY, this.minZ, this.maxX, this.maxY, this.maxZ };
    }

    static Box of(int[] v) {
        return new Box(v[0], v[1], v[2], v[3], v[4], v[5]);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Box && java.util.Arrays.equals(this.toArray(), ((Box) o).toArray());
    }

    @Override
    public int hashCode() {
        return java.util.Arrays.hashCode(this.toArray());
    }

    @Override
    public String toString() {
        return this.minX + "," + this.minY + "," + this.minZ + ".." + this.maxX + "," + this.maxY + "," + this.maxZ;
    }
}
