package com.akashiic.vitagenesis.selftest;

import net.minecraft.block.Block;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.vitagenesis.GenStats;

/** Compares the light of places with what the light of the blocks next to them makes of it. */
final class LightCheck {

    private static final int[][] SIDES = { { -1, 0, 0 }, { 1, 0, 0 }, { 0, -1, 0 }, { 0, 1, 0 }, { 0, 0, -1 },
        { 0, 0, 1 } };
    /** Areas of {@link #compare}, in chunks. */
    private static final int[][] AREAS = { { 400, 400 }, { -500, 300 }, { 300, -600 }, { -700, -700 } };
    private static final int RADIUS = 7;

    private final WorldServer world;
    private int places;
    private int skyTooBright;
    private int skyTooDark;
    private int blocksTooBright;
    private int blocksTooDark;

    LightCheck(WorldServer world) {
        this.world = world;
    }

    /**
     * Light and time of the generator that the world has, for a comparison of the new surface with that of 1.7.10
     * among the same mods: many of them leave wrong light behind on their own.
     */
    static void compare(StructureTest.Report report, WorldServer world) {
        LightCheck light = new LightCheck(world);
        for (int[] area : AREAS) {
            long start = System.nanoTime();
            SelfTest.load(world, area, RADIUS);
            double ms = (System.nanoTime() - start) / 1e6 / ((2 * RADIUS + 1) * (2 * RADIUS + 1));
            report.line(String.format("area %d, %d: %.1f ms per chunk", area[0], area[1], ms));
            for (int cx = area[0] - RADIUS + 2; cx <= area[0] + RADIUS - 2; cx++) {
                for (int cz = area[1] - RADIUS + 2; cz <= area[1] + RADIUS - 2; cz++) light.look(world, cx, cz);
            }
        }
        report.line(light.toString());
        report.line(GenStats.report());
    }

    private void look(WorldServer world, int chunkX, int chunkZ) {
        Chunk chunk = world.getChunkFromChunkCoords(chunkX, chunkZ);
        int top = chunk.getTopFilledSegment() + 16;
        for (int i = 0; i < 256; i++) {
            for (int y = 1; y < top; y++) {
                this.look(chunkX << 4 | i & 15, y, chunkZ << 4 | i >> 4, chunk.getBlock(i & 15, y, i >> 4));
            }
        }
    }

    void look(int x, int y, int z, Block block) {
        if (block.isOpaqueCube()) return;
        this.places++;
        int opacity = Math.max(1, block.getLightOpacity());
        int sky = 0;
        int blocks = 0;
        for (int[] side : SIDES) {
            if (y + side[1] > 255) continue;
            sky = Math.max(sky, this.light(EnumSkyBlock.Sky, x + side[0], y + side[1], z + side[2]) - opacity);
            blocks = Math.max(blocks, this.light(EnumSkyBlock.Block, x + side[0], y + side[1], z + side[2]) - opacity);
        }
        if (this.world.canBlockSeeTheSky(x, y, z)) sky = 15;
        blocks = Math.max(blocks, block.getLightValue(this.world, x, y, z));
        int isSky = this.light(EnumSkyBlock.Sky, x, y, z);
        int isBlocks = this.light(EnumSkyBlock.Block, x, y, z);
        if (isSky > sky) this.skyTooBright++;
        if (isSky < sky) this.skyTooDark++;
        if (isBlocks > blocks) this.blocksTooBright++;
        if (isBlocks < blocks) this.blocksTooDark++;
    }

    private int light(EnumSkyBlock kind, int x, int y, int z) {
        return this.world.getSavedLightValue(kind, x, y, z);
    }

    /** The game itself leaves some behind, where it changes a block next to the trees later. */
    boolean isGood() {
        return this.skyTooBright <= this.places / 100000 && this.skyTooDark <= this.places / 1000
            && this.blocksTooBright == 0;
    }

    @Override
    public String toString() {
        return String.format(
            "light of the sky: %d too bright, %d too dark; of blocks: %d, %d; of %d places",
            this.skyTooBright,
            this.skyTooDark,
            this.blocksTooBright,
            this.blocksTooDark,
            this.places);
    }
}
