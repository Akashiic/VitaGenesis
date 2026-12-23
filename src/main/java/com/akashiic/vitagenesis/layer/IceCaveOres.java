package com.akashiic.vitagenesis.layer;

import java.util.BitSet;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.noise.Mth;

/**
 * What the {@code ice_cave_ore_*} features of 26.4 do differently: packed ice and calcite do not host ores, so each ore
 * first gets a blob of deepslate (size 20) in the ice and its vein goes into that; gravel replaces the ice itself.
 * Below Core's {@link IDeepRegion#placeBlob} knows neither host, so the geometry of the 1.18 {@code OreFeature} (without
 * its air check, which these blobs do not use) is repeated here.
 */
final class IceCaveOres {

    private static final int ROCK_SIZE = 20;

    private IceCaveOres() {}

    private static boolean iceRock(Block b) {
        return b == Blocks.packed_ice || b != null && b == CaveBlocks.calcite;
    }

    /** The deepslate an ore vein with this origin goes into. */
    static void rock(IDeepRegion region, Random r, int x, int y, int z) {
        blob(region, r, x, y, z, ROCK_SIZE, DeepLayer.fill, DeepLayer.fillMeta);
    }

    /** A blob in packed ice and calcite; other rock is left to the ordinary blob. */
    static void blob(IDeepRegion region, Random r, int ox, int oy, int oz, int size, Block block, int meta) {
        float angle = r.nextFloat() * (float) Math.PI;
        float half = size / 8.0F;
        double x0 = ox + Math.sin(angle) * half;
        double x1 = ox - Math.sin(angle) * half;
        double z0 = oz + Math.cos(angle) * half;
        double z1 = oz - Math.cos(angle) * half;
        double y0 = oy + r.nextInt(3) - 2;
        double y1 = oy + r.nextInt(3) - 2;
        // every sphere lies within this distance of the origin
        int reach = (int) Math.ceil(half + (size / 16.0D * 2.0D + 1.0D) / 2.0D) + 3;
        int width = 2 * reach + 1;
        BitSet visited = new BitSet(width * width * width);
        for (int k = 0; k < size; k++) {
            float t = (float) k / size;
            double cx = Mth.lerp(t, x0, x1);
            double cy = Mth.lerp(t, y0, y1);
            double cz = Mth.lerp(t, z0, z1);
            double radius = ((Mth.sin((float) Math.PI * t) + 1.0F) * (r.nextDouble() * size / 16.0D) + 1.0D) / 2.0D;
            for (int x = Mth.floor(cx - radius); x <= Mth.floor(cx + radius); x++) {
                double dx = (x + 0.5D - cx) / radius;
                for (int y = Mth.floor(cy - radius); y <= Mth.floor(cy + radius); y++) {
                    double dy = (y + 0.5D - cy) / radius;
                    for (int z = Mth.floor(cz - radius); z <= Mth.floor(cz + radius); z++) {
                        double dz = (z + 0.5D - cz) / radius;
                        if (dx * dx + dy * dy + dz * dz >= 1.0D) continue;
                        int bit = ((x - ox + reach) * width + y - oy + reach) * width + z - oz + reach;
                        if (visited.get(bit)) continue;
                        visited.set(bit);
                        if (iceRock(region.getBlock(x, y, z))) region.setBlock(x, y, z, block, meta);
                    }
                }
            }
        }
    }
}
