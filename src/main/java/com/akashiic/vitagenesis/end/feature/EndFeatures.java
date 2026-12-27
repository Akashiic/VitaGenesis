package com.akashiic.vitagenesis.end.feature;

import com.akashiic.vitagenesis.end.biome.EndBiomes;
import com.akashiic.vitagenesis.nether.noise.FeatureRandom;

/**
 * The features of the End of 26.4, in its order and with its random numbers: equal to the game block by block
 * ({@code tools/parity}). Not for more than one thread.
 */
public final class EndFeatures {

    // the steps of the features, and their numbers within the step among those of all biomes of the End
    private static final int ISLANDS_STEP = 0;
    private static final int SURFACE_STEP = 4;
    private static final int GATEWAYS = 0;
    private static final int PILLARS = 1;
    private static final int PLANTS_STEP = 9;

    private static final int ISLAND_RARITY = 14;
    private static final int GATEWAY_RARITY = 700;
    /** Where one arrives from the overworld: the middle of the platform, the lowest block of air. */
    private static final int PLATFORM_X = 100;
    private static final int PLATFORM_Y = 49;
    private static final int PLATFORM_Z = 0;

    private static final int CHORUS_SPREAD = 8;
    private static final int CHORUS_DEPTH = 4;
    /** North, east, south and west. */
    private static final int[] DX = { 0, 1, 0, -1 };
    private static final int[] DZ = { -1, 0, 1, 0 };

    private final long seed;
    private final EndBiomes biomes;
    private final FeatureRandom random = new FeatureRandom();
    private EndArea area;

    public EndFeatures(long seed, EndBiomes biomes) {
        this.seed = seed;
        this.biomes = biomes;
    }

    public void decorate(EndArea area, int chunkX, int chunkZ) {
        this.area = area;
        int x = chunkX << 4;
        int z = chunkZ << 4;
        long decoration = this.random.setDecorationSeed(this.seed, x, z);

        this.random.setFeatureSeed(decoration, 0, ISLANDS_STEP);
        this.islands(x, z);
        this.random.setFeatureSeed(decoration, GATEWAYS, SURFACE_STEP);
        this.gateway(x, z);
        this.random.setFeatureSeed(decoration, PILLARS, SURFACE_STEP);
        if (this.biomes.at(x, 0, z) == EndBiomes.THE_END) area.pillars(chunkX, chunkZ, this.random);
        this.random.setFeatureSeed(decoration, 0, PLANTS_STEP);
        this.chorus(x, z);
        if (chunkX == PLATFORM_X >> 4 && chunkZ == PLATFORM_Z >> 4) this.platform();
        this.area = null;
    }

    private void islands(int minX, int minZ) {
        if (this.random.nextFloat() >= 1.0F / ISLAND_RARITY) return;
        int count = this.random.nextInt(4) < 3 ? 1 : 2;
        for (int i = 0; i < count; i++) {
            int x = minX + this.random.nextInt(16);
            int z = minZ + this.random.nextInt(16);
            int y = 55 + this.random.nextInt(16);
            if (this.biomes.at(x, y, z) == EndBiomes.SMALL_END_ISLANDS) this.island(x, y, z);
        }
    }

    private void island(int x, int y, int z) {
        float size = this.random.nextInt(3) + 4.0F;
        for (; size > 0.5F; y--) {
            int reach = (int) Math.ceil(size);
            float radius = (size + 1.0F) * (size + 1.0F);
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    if (dx * dx + dz * dz <= radius) this.area.set(x + dx, y, z + dz, EndArea.END_STONE);
                }
            }
            size -= this.random.nextInt(2) + 0.5F;
        }
    }

    private void gateway(int minX, int minZ) {
        if (this.random.nextFloat() >= 1.0F / GATEWAY_RARITY) return;
        int x = minX + this.random.nextInt(16);
        int z = minZ + this.random.nextInt(16);
        int ground = this.area.height(x, z);
        if (ground == 0) return;
        int y = ground + 3 + this.random.nextInt(7);
        if (this.biomes.at(x, y, z) != EndBiomes.END_HIGHLANDS) return;
        // 26.4 cuts it into the city that stands there
        for (int i = 0; i < 45; i++) {
            if (this.area.block(x - 1 + i / 15, y - 2 + i % 5, z - 1 + i / 5 % 3) == EndArea.FOREIGN) return;
        }
        this.area.returnGateway(x, y, z);
    }

    private void chorus(int minX, int minZ) {
        int count = this.random.nextInt(5);
        for (int i = 0; i < count; i++) {
            int x = minX + this.random.nextInt(16);
            int z = minZ + this.random.nextInt(16);
            int y = this.area.height(x, z);
            if (y == 0 || this.biomes.at(x, y, z) != EndBiomes.END_HIGHLANDS) continue;
            if (!this.isAir(x, y, z) || this.area.block(x, y - 1, z) != EndArea.END_STONE) continue;
            this.area.set(x, y, z, EndArea.CHORUS_PLANT);
            this.grow(x, y, z, x, z, 0);
        }
    }

    private void grow(int x, int y, int z, int startX, int startZ, int depth) {
        int height = this.random.nextInt(4) + 1;
        if (depth == 0) height++;
        for (int i = 1; i <= height; i++) {
            if (!this.isFree(x, y + i, z, -1) || this.area.block(x, y + i, z) == EndArea.FOREIGN) return;
            this.area.set(x, y + i, z, EndArea.CHORUS_PLANT);
        }
        int top = y + height;
        boolean branched = false;
        if (depth < CHORUS_DEPTH) {
            int stems = this.random.nextInt(4);
            if (depth == 0) stems++;
            for (int i = 0; i < stems; i++) {
                int side = this.random.nextInt(4);
                int nextX = x + DX[side];
                int nextZ = z + DZ[side];
                if (Math.abs(nextX - startX) >= CHORUS_SPREAD || Math.abs(nextZ - startZ) >= CHORUS_SPREAD
                    || !this.isAir(nextX, top, nextZ)
                    || !this.isAir(nextX, top - 1, nextZ)
                    || !this.isFree(nextX, top, nextZ, side + 2 & 3)) continue;
                branched = true;
                this.area.set(nextX, top, nextZ, EndArea.CHORUS_PLANT);
                this.grow(nextX, top, nextZ, startX, startZ, depth + 1);
            }
        }
        if (!branched) this.area.set(x, top, z, EndArea.CHORUS_FLOWER);
    }

    private boolean isAir(int x, int y, int z) {
        return this.area.block(x, y, z) == EndArea.AIR;
    }

    /** Whether there is only air on the four sides, except for one that is not looked at (-1 for none). */
    private boolean isFree(int x, int y, int z, int except) {
        for (int side = 0; side < 4; side++) {
            if (side != except && !this.isAir(x + DX[side], y, z + DZ[side])) return false;
        }
        return true;
    }

    private void platform() {
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -1; dy < 3; dy++) {
                    byte block = dy < 0 ? EndArea.OBSIDIAN : EndArea.AIR;
                    this.area.set(PLATFORM_X + dx, PLATFORM_Y + dy, PLATFORM_Z + dz, block);
                }
            }
        }
    }
}
