package com.akashiic.vitagenesis.structure;

import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureStart;

import com.akashiic.vitagenesis.noise.LegacyRandom;

/**
 * Lets the pieces of 1.7.10 draw what those of 26.4 draw: their plans are the same but for the direction of the first
 * piece, which is counted from another one, and the height at the end.
 */
final class PieceRandom extends LegacyRandom {

    /** Between the top of a structure and the level of the sea ({@code moveBelowSeaLevel}). */
    private static final int BELOW_SEA = 10;

    private boolean turns;
    private long beforeLast;

    /** @param turns whether the first draw is a direction */
    PieceRandom(long seed, int chunkX, int chunkZ, boolean turns) {
        super(0L);
        this.setLargeFeatureSeed(seed, chunkX, chunkZ);
        this.turns = turns;
    }

    @Override
    public int nextInt(int bound) {
        this.beforeLast = this.state();
        int drawn = super.nextInt(bound);
        if (!this.turns) return drawn;
        this.turns = false;
        return drawn + 2 & 3;
    }

    /**
     * Draws the height that 26.4 gives a structure, which goes down to the new floor.
     *
     * @return how far it was moved
     */
    int moveBelowSea(StructureStart start) {
        StructureBoundingBox box = start.getBoundingBox();
        int highest = GroundStructures.SEA_LEVEL - BELOW_SEA;
        int top = box.getYSize() + GroundStructures.MIN_Y + 1;
        if (top < highest) top += this.nextInt(highest - top);
        int up = top - box.maxY;
        move(start, up);
        return up;
    }

    /** Undoes the last draw of a start of 1.7.10, which is for its height if there is any room. */
    void takeBackHeight(StructureStart start) {
        if (start.getBoundingBox()
            .getYSize() + 1 < GroundStructures.SEA_LEVEL - BELOW_SEA) this.restore(this.beforeLast);
    }

    static void move(StructureStart start, int up) {
        start.getBoundingBox()
            .offset(0, up, 0);
        for (Object piece : start.getComponents()) ((StructureComponent) piece).getBoundingBox()
            .offset(0, up, 0);
    }
}
