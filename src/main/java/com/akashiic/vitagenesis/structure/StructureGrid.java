package com.akashiic.vitagenesis.structure;

import java.util.Random;

/** Where the structures of one kind may start: one chunk in every cell of a grid ({@code random_spread}). */
final class StructureGrid {

    private static final int FREQUENCY_SALT = 10387320;

    private final int salt;
    final int spacing;
    private final int separation;
    private final boolean triangular;

    StructureGrid(int salt, int spacing, int separation, boolean triangular) {
        this.salt = salt;
        this.spacing = spacing;
        this.separation = separation;
        this.triangular = triangular;
    }

    /** The start chunk {x, z} of the cell. */
    int[] start(long seed, int cellX, int cellZ) {
        Random random = new Random(cellX * 341873128712L + cellZ * 132897987541L + seed + this.salt);
        int room = this.spacing - this.separation;
        int dx = this.draw(random, room);
        int dz = this.draw(random, room);
        return new int[] { cellX * this.spacing + dx, cellZ * this.spacing + dz };
    }

    /** Whether a chunk is the one of its cell. */
    boolean isStart(long seed, int chunkX, int chunkZ) {
        int[] at = this.start(seed, Math.floorDiv(chunkX, this.spacing), Math.floorDiv(chunkZ, this.spacing));
        return at[0] == chunkX && at[1] == chunkZ;
    }

    private int draw(Random random, int room) {
        return this.triangular ? (random.nextInt(room) + random.nextInt(room)) / 2 : random.nextInt(room);
    }

    interface Visitor {

        void visit(int chunkX, int chunkZ);
    }

    /** Calls the visitor for the start chunks at most {@code reach} chunks away. */
    void near(long seed, int chunkX, int chunkZ, int reach, Visitor visitor) {
        for (int x = Math.floorDiv(chunkX - reach, this.spacing); x <= Math.floorDiv(chunkX + reach, this.spacing); x++)
            for (int z = Math.floorDiv(chunkZ - reach, this.spacing); z
                <= Math.floorDiv(chunkZ + reach, this.spacing); z++) {
                    int[] start = this.start(seed, x, z);
                    if (Math.abs(start[0] - chunkX) <= reach && Math.abs(start[1] - chunkZ) <= reach)
                        visitor.visit(start[0], start[1]);
                }
    }

    /** The random that a structure starting in a chunk is made with ({@code setLargeFeatureSeed}). */
    static Random random(long seed, int chunkX, int chunkZ) {
        Random random = new Random(seed);
        long a = random.nextLong();
        long b = random.nextLong();
        return new Random(chunkX * a ^ chunkZ * b ^ seed);
    }

    /** {@code legacy_type_1}: one of so many of the starts exists. */
    static boolean rare(long seed, int chunkX, int chunkZ, int oneOf) {
        int x = chunkX >> 4;
        int z = chunkZ >> 4;
        Random random = new Random(x ^ z << 4 ^ seed);
        random.nextInt();
        return random.nextInt(oneOf) == 0;
    }

    /** {@code legacy_type_2}: whether one of the starts exists that are kept with a probability. */
    static boolean kept(long seed, int chunkX, int chunkZ, float probability) {
        return new Random(chunkX * 341873128712L + chunkZ * 132897987541L + seed + FREQUENCY_SALT).nextFloat()
            < probability;
    }
}
