package com.akashiic.vitagenesis.nether.feature;

import com.akashiic.vitagenesis.nether.noise.FeatureRandom;
import com.akashiic.vitagenesis.nether.terrain.NetherChunk;

/** {@code HugeFungusFeature}, as the generator places it. */
final class HugeFungus {

    private final FeatureArea area;
    private final FeatureRandom random;
    private final byte stem;
    private final byte hat;
    /** Only the hats of the crimson forest have vines. */
    private final boolean vines;

    private HugeFungus(FeatureArea area, FeatureRandom random, boolean crimson) {
        this.area = area;
        this.random = random;
        this.stem = crimson ? FeatureBlocks.CRIMSON_STEM : FeatureBlocks.WARPED_STEM;
        this.hat = crimson ? NetherChunk.NETHER_WART : NetherChunk.WARPED_WART;
        this.vines = crimson;
    }

    static void place(FeatureArea area, FeatureRandom random, int x, int y, int z, boolean crimson) {
        byte ground = crimson ? NetherChunk.CRIMSON_NYLIUM : NetherChunk.WARPED_NYLIUM;
        if (area.get(x, y - 1, z) != ground) return;
        int height = 4 + random.nextInt(10);
        if (random.nextInt(12) == 0) height *= 2;
        if (y + height + 1 >= NetherChunk.HEIGHT) return;
        boolean huge = random.nextFloat() < 0.06F;
        area.set(x, y, z, NetherChunk.AIR);
        HugeFungus fungus = new HugeFungus(area, random, crimson);
        fungus.placeStem(x, y, z, height, huge ? 1 : 0);
        fungus.placeHat(x, y, z, height, huge ? 1 : 0);
    }

    private void placeStem(int x, int y, int z, int height, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                boolean corner = dx != 0 && dz != 0;
                for (int dy = 0; dy < height; dy++) {
                    if (!this.area.is(FeatureBlocks.REPLACED_BY_STEM, x + dx, y + dy, z + dz)) continue;
                    if (!corner || this.random.nextFloat() < 0.1F) this.area.set(x + dx, y + dy, z + dz, this.stem);
                }
            }
        }
    }

    private void placeHat(int x, int y, int z, int height, int wider) {
        int hatHeight = Math.min(this.random.nextInt(1 + height / 3) + 5, height);
        int hatStart = height - hatHeight;
        for (int dy = hatStart; dy <= height; dy++) {
            int radius = dy < height - this.random.nextInt(3) ? 2 : 1;
            if (hatHeight > 8 && dy < hatStart + 4) radius = 3;
            radius += wider;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (!this.area.is(FeatureBlocks.REPLACEABLE, x + dx, y + dy, z + dz)) continue;
                    boolean edgeX = Math.abs(dx) == radius;
                    boolean edgeZ = Math.abs(dz) == radius;
                    boolean inside = !edgeX && !edgeZ && dy != height;
                    if (dy < hatStart + 3) {
                        if (!inside) this.placeRim(x + dx, y + dy, z + dz);
                    } else if (inside) {
                        this.placeHatBlock(x + dx, y + dy, z + dz, 0.1F, 0.2F, 0.1F);
                    } else if (edgeX && edgeZ) {
                        this.placeHatBlock(x + dx, y + dy, z + dz, 0.01F, 0.7F, 0.083F);
                    } else {
                        this.placeHatBlock(x + dx, y + dy, z + dz, 5.0E-4F, 0.98F, 0.07F);
                    }
                }
            }
        }
    }

    private void placeHatBlock(int x, int y, int z, float light, float hat, float vine) {
        if (this.random.nextFloat() < light) {
            this.area.set(x, y, z, FeatureBlocks.SHROOMLIGHT);
        } else if (this.random.nextFloat() < hat) {
            this.area.set(x, y, z, this.hat);
            // drawn without vines too
            if (this.random.nextFloat() < vine && this.vines) this.placeVines(x, y - 1, z);
        }
    }

    /** The lower blocks of the hat hang down from its rim. */
    private void placeRim(int x, int y, int z) {
        if (this.area.get(x, y - 1, z) == this.hat) {
            this.area.set(x, y, z, this.hat);
        } else if (this.random.nextFloat() < 0.15D) {
            this.area.set(x, y, z, this.hat);
            if (this.vines && this.random.nextInt(11) == 0) this.placeVines(x, y - 1, z);
        }
    }

    private void placeVines(int x, int y, int z) {
        if (!this.area.isAir(x, y, z)) return;
        int length = 1 + this.random.nextInt(5);
        if (this.random.nextInt(7) == 0) length *= 2;
        for (int i = 0; i <= length; i++, y--) {
            if (!this.area.isAir(x, y, z)) continue;
            if (i == length || !this.area.isAir(x, y - 1, z)) {
                int age = 23 + this.random.nextInt(3);
                this.area.set(x, y, z, (byte) (FeatureBlocks.WEEPING_VINES + age - FeatureBlocks.MIN_AGE));
                return;
            }
            this.area.set(x, y, z, FeatureBlocks.WEEPING_VINES_PLANT);
        }
    }
}
