package com.akashiic.vitagenesis.overworld.biome;

import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;

/**
 * {@code NoiseSpawnFinder} of 26.4: looks for a place near the middle of the world that is inland and not in a valley.
 * Nothing but the climate is computed for it.
 */
public final class SpawnClimate {

    private static final int[] ANY = { BiomeTable.quantize(-1.0F), BiomeTable.quantize(1.0F) };
    private static final int[] INLAND = { BiomeTable.quantize(-0.11F), BiomeTable.quantize(1.0F) };
    private static final int[] LOW_RIDGES = { BiomeTable.quantize(-1.0F), BiomeTable.quantize(-0.16F) };
    private static final int[] HIGH_RIDGES = { BiomeTable.quantize(0.16F), BiomeTable.quantize(1.0F) };
    /** How far away a place may be that has a better climate by 1. */
    private static final long RADIUS = 2048L;

    private final OverworldNoises noises;
    private int x;
    private int z;
    private long best = Long.MAX_VALUE;

    private SpawnClimate(OverworldNoises noises) {
        this.noises = noises;
        this.look(0, 0);
        this.search(2048.0F, 512.0F);
        this.search(512.0F, 32.0F);
    }

    /** @return the x and the z of the place */
    public static int[] find(OverworldNoises noises) {
        SpawnClimate climate = new SpawnClimate(noises);
        return new int[] { climate.x, climate.z };
    }

    private void search(float maxRadius, float step) {
        float angle = 0.0F;
        float radius = step;
        int centerX = this.x;
        int centerZ = this.z;
        while (radius <= maxRadius) {
            this.look(centerX + (int) (Math.sin(angle) * radius), centerZ + (int) (Math.cos(angle) * radius));
            angle += step / radius;
            if (angle > Math.PI * 2.0D) {
                angle = 0.0F;
                radius += step;
            }
        }
    }

    private void look(int x, int z) {
        long distance = this.fitness(x & ~3, z & ~3) * RADIUS * RADIUS + (long) x * x + (long) z * z;
        if (distance >= this.best) return;
        this.best = distance;
        this.x = x;
        this.z = z;
    }

    private long fitness(int x, int z) {
        OverworldNoises n = this.noises;
        float shiftX = n.shiftX(x, z);
        float shiftZ = n.shiftZ(x, z);
        int ridges = BiomeTable.quantize(n.ridges(x, z, shiftX, shiftZ));
        return outside(INLAND, n.continents(x, z, shiftX, shiftZ)) + outside(ANY, n.erosion(x, z, shiftX, shiftZ))
            + outside(ANY, n.temperature(x, z, shiftX, shiftZ))
            + outside(ANY, n.vegetation(x, z, shiftX, shiftZ))
            + Math.min(BiomeTable.outside(LOW_RIDGES, ridges), BiomeTable.outside(HIGH_RIDGES, ridges));
    }

    private static long outside(int[] range, float value) {
        return BiomeTable.outside(range, BiomeTable.quantize(value));
    }
}
