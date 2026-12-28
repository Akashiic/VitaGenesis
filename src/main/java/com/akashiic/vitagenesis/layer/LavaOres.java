package com.akashiic.vitagenesis.layer;

import java.util.Random;
import java.util.function.IntFunction;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;

import com.akashiic.bellow.api.IDeepRegion;

import cpw.mods.fml.common.registry.GameRegistry;

/**
 * Ores of other mods that are only under lava. Their mods look for the lava that caves of 1.7.10 have up to Y 10. The
 * ground of 26.4 has it near the bottom of the world, where they do not look, so there would be none of them.
 */
public final class LavaOres {

    /** Random salt, after those of {@link Ores}. */
    private static final int SALT = 300;
    /** The ruby of OreSpawn. With so many columns looked at, it is as frequent as it was (0.2 in a chunk). */
    private static final String RUBY_MOD = "OreSpawn";
    private static final String RUBY = "OreRubyBlock";
    private static final int COLUMNS = 6;

    private LavaOres() {}

    /** For a chunk with the ground of 26.4, after its caves were made. */
    public static void place(IDeepRegion region, IntFunction<Random> random) {
        if (!LayerConfig.packOres) return;
        Block ruby = GameRegistry.findBlock(RUBY_MOD, RUBY);
        if (ruby == null || ruby == Blocks.air) return;
        Random r = random.apply(SALT);
        for (int i = 0; i < COLUMNS; i++) under(
            region,
            (region.centerChunkX() << 4) + r.nextInt(16),
            (region.centerChunkZ() << 4) + r.nextInt(16),
            ruby);
    }

    /** Makes the rock under the first lava of a column an ore. */
    private static void under(IDeepRegion region, int x, int z, Block ore) {
        boolean lava = false;
        for (int y = -1; y > region.minY(); y--) {
            Block block = region.getBlock(x, y, z);
            if (lava && block.getMaterial() != Material.lava) {
                if (block == Blocks.stone || block == DeepLayer.fill) region.setBlock(x, y, z, ore, 0);
                return;
            }
            lava = block.getMaterial() == Material.lava;
        }
    }
}
