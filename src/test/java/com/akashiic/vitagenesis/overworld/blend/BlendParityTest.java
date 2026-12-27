package com.akashiic.vitagenesis.overworld.blend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.nether.Parity;
import com.akashiic.vitagenesis.noise.SampleGrid;

/** The way from old to new terrain against that of 26.4.1 (see tools/parity/parity.sh). */
class BlendParityTest {

    @Test
    void everyValueIsThatOfTheGame() throws IOException {
        Parity.check("blend.txt", BlendParityTest::values);
    }

    private static int[] values(String kind, long scene, SampleGrid grid) {
        // the middle of the grid is in the chunk, whatever its margins are
        int chunkX = grid.minX + (grid.sizeX * grid.stepX >> 1) >> (kind.equals("old_biome") ? 2 : 4);
        int chunkZ = grid.minZ + (grid.sizeZ * grid.stepZ >> 1) >> (kind.equals("old_biome") ? 2 : 4);
        Blender blender = blender((int) scene, chunkX, chunkZ);
        return Parity.each(grid, (x, y, z) -> {
            switch (kind) {
                case "alpha":
                    return Float.floatToRawIntBits(blender.alpha(x, z));
                case "offset":
                    return Float.floatToRawIntBits(blender.offset(x, z));
                case "density":
                    return Float.floatToRawIntBits(blender.density(x, y, z, BlendScene.noise(x, y, z)));
                case "old_biome":
                    return blender.biome(x, y, z);
                case "near_old":
                    return blender.blocksCarver(x - grid.minX, y, z - grid.minZ) ? 1 : 0;
                default:
                    throw new IllegalArgumentException("Unknown kind " + kind);
            }
        });
    }

    static Blender blender(int scene, int chunkX, int chunkZ) {
        int[] places = new int[Blender.SIZE * Blender.SIZE];
        OldChunk[] chunks = new OldChunk[places.length];
        int count = 0;
        for (int dx = -Blender.RADIUS; dx <= Blender.RADIUS; dx++) {
            for (int dz = -Blender.RADIUS; dz <= Blender.RADIUS; dz++) {
                int place = Blender.place(dx, dz);
                if (place < 0 || !BlendScene.isOld(scene, chunkX + dx, chunkZ + dz)) continue;
                places[count] = place;
                chunks[count++] = chunk(scene, chunkX + dx, chunkZ + dz);
            }
        }
        return new Blender(chunkX, chunkZ, Arrays.copyOf(places, count), Arrays.copyOf(chunks, count));
    }

    private static OldChunk chunk(int scene, int chunkX, int chunkZ) {
        int sides = 0;
        for (int i = 0; i < OldChunk.STEP_X.length; i++) {
            if (!BlendScene.isOld(scene, chunkX + OldChunk.STEP_X[i], chunkZ + OldChunk.STEP_Z[i])) sides |= 1 << i;
        }
        return sides == 0 ? OldChunk.BURIED : new OldChunk(new OldChunk.Terrain() {

            private int block(int x, int y, int z) {
                return BlendScene.block(scene, (chunkX << 4) + x, y, (chunkZ << 4) + z);
            }

            @Override
            public boolean isSurface(int x, int y, int z) {
                int block = this.block(x, y, z);
                return block >= 1 && block <= 3;
            }

            @Override
            public boolean isGround(int x, int y, int z) {
                int block = this.block(x, y, z);
                return block >= 1 && block <= 3 || block == 7 || block == 9;
            }

            @Override
            public int biome(int x, int z) {
                return BlendScene.biome((chunkX << 2) + (x >> 2), (chunkZ << 2) + (z >> 2));
            }
        }, sides);
    }

    @Test
    void withoutOldChunksNothingChanges() {
        assertTrue(Blender.EMPTY.isEmpty());
        assertEquals(1.0F, Blender.EMPTY.alpha(-40, 77));
        assertEquals(0.0F, Blender.EMPTY.offset(-40, 77));
        assertEquals(0.3F, Blender.EMPTY.density(4, 64, 8, 0.3F));
        assertEquals(-1, Blender.EMPTY.biome(1, 16, 2));
        assertFalse(Blender.EMPTY.blocksCarver(0, 40, 0));
    }
}
