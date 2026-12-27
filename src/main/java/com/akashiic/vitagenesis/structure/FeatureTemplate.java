package com.akashiic.vitagenesis.structure;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

/** A structure file of the game that a feature places block by block. */
public final class FeatureTemplate {

    public interface Placer {

        void place(int x, int y, int z, Block block, int meta);
    }

    /** How many ways there are to turn one, in the order in which the game draws them. */
    public static final int ROTATIONS = 4;

    private final Template template;
    private final BlockWriter writer;

    FeatureTemplate(Template template, BlockWriter writer) {
        this.template = template;
        this.writer = writer;
    }

    /** Along x once turned. */
    public int sizeX(int rotation) {
        return rotation % 2 == 0 ? this.template.sizeX : this.template.sizeZ;
    }

    public int sizeY() {
        return this.template.sizeY;
    }

    public int sizeZ(int rotation) {
        return rotation % 2 == 0 ? this.template.sizeZ : this.template.sizeX;
    }

    /** With the lowest corner of the turned file at a position. */
    public void placeAt(int x, int y, int z, int rotation, float integrity, Random random, Placer placer) {
        Rotation turn = Rotation.values()[rotation];
        int farX = turn.x(this.template.sizeX - 1, this.template.sizeZ - 1, 0, 0);
        int farZ = turn.z(this.template.sizeX - 1, this.template.sizeZ - 1, 0, 0);
        this.placeFrom(x - Math.min(0, farX), y, z - Math.min(0, farZ), rotation, integrity, random, placer);
    }

    /** With the middle of the turned file at a position, as {@code TemplateFeature} has it. */
    public void placeAround(int x, int y, int z, int rotation, Random random, Placer placer) {
        Rotation turn = Rotation.values()[rotation];
        int halfX = this.template.sizeX / 2;
        int halfZ = this.template.sizeZ / 2;
        this.placeFrom(
            x - turn.x(halfX, halfZ, 0, 0),
            y,
            z - turn.z(halfX, halfZ, 0, 0),
            rotation,
            1.0F,
            random,
            placer);
    }

    /**
     * @param integrity the share of the blocks that is left. The game only draws numbers for them below 1, and one for
     *                  the palette, of which there is a single one
     */
    private void placeFrom(int x, int y, int z, int rotation, float integrity, Random random, Placer placer) {
        random.nextInt(1);
        this.template.forEach(Rotation.values()[rotation], (dx, dy, dz, state) -> {
            if (integrity < 1.0F && random.nextFloat() > integrity) return;
            BlockWriter.Placed placed = this.writer.resolve(state);
            if (placed != null) placer.place(x + dx, y + dy, z + dz, placed.block, placed.meta);
            else if (state.air()) placer.place(x + dx, y + dy, z + dz, Blocks.air, 0);
        });
    }
}
