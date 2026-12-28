package com.akashiic.vitagenesis.feature;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.overworld.OverworldBlocks;
import com.akashiic.vitagenesis.overworld.terrain.OverworldChunk;

/**
 * 1.18 {@code SpringFeature} for water and lava: a source in a wall with rock above, below and on three sides and one
 * open side. The source is placed still; the light stage sets it flowing once the chunks around it are loaded (1.18
 * schedules its fluid tick at once).
 */
final class Springs {

    private Springs() {}

    /** {@code validBlocks}: stone, granite, diorite, andesite, deepslate, tuff, calcite, dirt, packed ice (26.4). */
    private static boolean valid(Level lv, int x, int y, int z) {
        Block b = lv.block(x, y, z);
        return CaveBlocks.isBaseStone(b, lv.meta(x, y, z)) || b == Blocks.dirt
            || b == Blocks.packed_ice
            || b != null && b == CaveBlocks.calcite;
    }

    private static boolean isSnow(Block b) {
        return b == Blocks.snow || b == Blocks.packed_ice || b == OverworldBlocks.block(OverworldChunk.POWDER_SNOW);
    }

    /** {@code spring_water} of 26.4. */
    static void water(Level lv, int x, int y, int z) {
        place(lv, x, y, z, Blocks.water, (a, b, c) -> valid(lv, a, b, c) || isSnow(lv.block(a, b, c)));
    }

    /** {@code spring_lava_overworld}. */
    static void lava(Level lv, int x, int y, int z) {
        place(lv, x, y, z, Blocks.lava, (a, b, c) -> valid(lv, a, b, c) && !isSnow(lv.block(a, b, c)));
    }

    /** {@code spring_lava_frozen}. */
    static void frozenLava(Level lv, int x, int y, int z) {
        place(lv, x, y, z, Blocks.lava, (a, b, c) -> isSnow(lv.block(a, b, c)));
    }

    static void place(Level lv, int x, int y, int z, Block fluid) {
        place(lv, x, y, z, fluid, (a, b, c) -> valid(lv, a, b, c));
    }

    private static void place(Level lv, int x, int y, int z, Block fluid, Placement.Test rock) {
        if (!rock.test(x, y + 1, z) || !rock.test(x, y - 1, z)) return;
        if (!lv.air(x, y, z) && !rock.test(x, y, z)) return;
        int closed = 0;
        int hole = 0;
        int[][] sides = { { -1, 0, 0 }, { 1, 0, 0 }, { 0, 0, -1 }, { 0, 0, 1 }, { 0, -1, 0 } };
        for (int[] s : sides) {
            if (rock.test(x + s[0], y + s[1], z + s[2])) closed++;
            if (lv.air(x + s[0], y + s[1], z + s[2])) hole++;
        }
        if (closed == 4 && hole == 1 && lv.set(x, y, z, fluid, 0) && lv.exact()) lv.ground.flow(x, y, z);
    }

    static int lavaY(Random r, int minY) {
        return Placement.veryBiasedToBottom(r, minY, Placement.BELOW_TOP_8, 8);
    }

    static int waterY(Random r, int minY) {
        return Placement.uniform(r, minY, 192);
    }
}
