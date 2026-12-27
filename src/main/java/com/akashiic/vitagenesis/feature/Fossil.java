package com.akashiic.vitagenesis.feature;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.akashiic.vitagenesis.structure.FeatureTemplate;
import com.akashiic.vitagenesis.structure.Structures;

import cpw.mods.fml.common.registry.GameRegistry;

/** {@code FossilFeature} of 26.4: the spine or skull of something large, 15 to 24 blocks below the ground. */
final class Fossil {

    private static final String[] BONES = { "spine_1", "spine_2", "spine_3", "spine_4", "skull_1", "skull_2", "skull_3",
        "skull_4" };
    private static final float BONES_LEFT = 0.9F;
    private static final float ORE_SHARE = 0.1F;
    /** Of its 8 corners, how many may be in the open. */
    private static final int MAX_OPEN_CORNERS = 4;

    private Fossil() {}

    static Block diamondOre() {
        Block deep = GameRegistry.findBlock("etfuturum", "deepslate_diamond_ore");
        return deep == null ? Blocks.diamond_ore : deep;
    }

    static void place(Level lv, Random r, int x, int y, int z, Block ore) {
        int rotation = r.nextInt(FeatureTemplate.ROTATIONS);
        String name = "fossil/" + BONES[r.nextInt(BONES.length)];
        FeatureTemplate bones = Structures.template(name);
        int sizeX = bones.sizeX(rotation);
        int sizeZ = bones.sizeZ(rotation);
        int x0 = x - sizeX / 2;
        int z0 = z - sizeZ / 2;
        int lowest = y;
        for (int dx = 0; dx < sizeX; dx++) {
            for (int dz = 0; dz < sizeZ; dz++) lowest = Math.min(lowest, lv.ground.oceanFloor(x0 + dx, z0 + dz));
        }
        int y0 = Math.max(lowest - 15 - r.nextInt(10), lv.minY + 10);
        int open = 0;
        for (int corner = 0; corner < 8; corner++) {
            int cx = (corner & 1) == 0 ? x0 : x0 + sizeX - 1;
            int cy = (corner & 2) == 0 ? y0 : y0 + bones.sizeY() - 1;
            int cz = (corner & 4) == 0 ? z0 : z0 + sizeZ - 1;
            if (lv.airOrFluid(cx, cy, cz)) open++;
        }
        if (open > MAX_OPEN_CORNERS) return;
        bones.placeAt(x0, y0, z0, rotation, BONES_LEFT, r, lv::set);
        Structures.template(name + "_coal")
            .placeAt(x0, y0, z0, rotation, ORE_SHARE, r, (bx, by, bz, block, meta) -> lv.set(bx, by, bz, ore, 0));
    }
}
