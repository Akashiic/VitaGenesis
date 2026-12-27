package com.akashiic.vitagenesis.overworld.blend;

/** Made-up old chunks, the same as those of {@code tools/parity/BlendReference.java}. */
final class BlendScene {

    static final int COUNT = 5;

    private BlendScene() {}

    static int mix(int a, int b, int c) {
        int h = a * 0x9E3779B1 ^ b * 0x85EBCA77 ^ c * 0xC2B2AE3D;
        h = (h ^ h >>> 15) * 0x27D4EB2F;
        return (h ^ h >>> 13) & 0x7FFFFFFF;
    }

    /** A straight edge, a corner, small islands, single chunks nearly everywhere and a hole among old chunks. */
    static boolean isOld(int scene, int chunkX, int chunkZ) {
        switch (scene) {
            case 0:
                return chunkX < 0;
            case 1:
                return chunkX >= 0 && chunkZ >= 0;
            case 2:
                return mix(chunkX >> 1, chunkZ >> 1, 2) % 9 == 0;
            case 3:
                return mix(chunkX, chunkZ, 3) % 3 == 0;
            default:
                return chunkX < -5 || chunkX > 4 || chunkZ < -4 || chunkZ > 2;
        }
    }

    static int height(int scene, int x, int z) {
        int range = scene == 3 ? 200 : 40;
        return 45 + mix(x >> 4, z >> 4, 5) % range + (x >> 1 & 3) + (z >> 2 & 3);
    }

    /** Air, stone, dirt, grass, water, a log, leaves, cobblestone, tall grass or bedrock. */
    static int block(int scene, int x, int y, int z) {
        int height = height(scene, x, z);
        int kind = mix(x, z, 6) % 8;
        if (y == 0) return 9;
        if (y <= height) {
            if (y < height - 4 && mix(x >> 2, y >> 2, z >> 2) % 6 == 0) return 0;
            return y < height - 3 ? 1 : y == height && height >= 62 ? 3 : 2;
        }
        if (y <= 62) return 4;
        if (kind == 0) return y <= height + 4 ? 5 : y <= height + 7 ? 6 : 0;
        if (kind == 1) return y <= height + 9 ? 7 : 0;
        return kind < 4 && y == height + 1 ? 8 : 0;
    }

    static int biome(int quartX, int quartZ) {
        return mix(quartX >> 1, quartZ >> 1, 7) % 5;
    }

    static float noise(int x, int y, int z) {
        return (mix(x, y, z) % 2001 - 1000) / 1000.0F;
    }
}
