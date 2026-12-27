package com.akashiic.vitagenesis.structure;

import java.util.Random;
import java.util.Set;

import com.akashiic.vitagenesis.noise.LegacyRandom;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;

/** Where the strongholds of 26.4 are: 128 in rings around the origin, each near a biome for it. */
final class Rings {

    private static final int COUNT = 128;
    private static final int DISTANCE = 32;
    private static final int SPREAD = 3;
    /** Cells of 4 blocks around a place where the biome is looked for. */
    private static final int CELLS = 28;
    /** The same in chunks. */
    static final int REACH = 8;

    private final OverworldGround ground;
    /** The ids of the biomes they are near. */
    private final Set<String> preferred;
    private final int[][] places = new int[COUNT][];
    private final long[] seeds = new long[COUNT];
    private final boolean[] found = new boolean[COUNT];

    Rings(long seed, OverworldGround ground, Set<String> preferred) {
        this.ground = ground;
        this.preferred = preferred;
        LegacyRandom random = new LegacyRandom(seed);
        double angle = random.nextDouble() * Math.PI * 2.0D;
        int spread = SPREAD;
        int circle = 0;
        int inCircle = 0;
        for (int i = 0; i < COUNT; i++) {
            double distance = 4 * DISTANCE + DISTANCE * circle * 6 + (random.nextDouble() - 0.5D) * (DISTANCE * 2.5D);
            this.places[i] = new int[] { (int) Math.round(Math.cos(angle) * distance),
                (int) Math.round(Math.sin(angle) * distance) };
            this.seeds[i] = random.nextLong();
            angle += Math.PI * 2.0D / spread;
            if (++inCircle < spread) continue;
            circle++;
            inCircle = 0;
            spread += 2 * spread / (circle + 1);
            spread = Math.min(spread, COUNT - i);
            angle += random.nextDouble() * Math.PI * 2.0D;
        }
    }

    int count() {
        return COUNT;
    }

    /** About where one is, at most {@link #REACH} chunks off. */
    int[] about(int index) {
        return this.places[index];
    }

    /** The chunk {x, z} that one starts in. The first time it takes some milliseconds. */
    int[] place(int index) {
        if (this.found[index]) return this.places[index];
        this.found[index] = true;
        int cellX = (this.places[index][0] << 4) + 8 >> 2;
        int cellZ = (this.places[index][1] << 4) + 8 >> 2;
        Random random = new LegacyRandom(this.seeds[index]);
        OverworldBiome biome = null;
        int count = 0;
        for (int z = cellZ - CELLS; z <= cellZ + CELLS; z++) for (int x = cellX - CELLS; x <= cellX + CELLS; x++) {
            biome = this.ground.biome(x << 2, 0, z << 2, biome);
            if (!this.preferred.contains(biome.id)) continue;
            if (count == 0 || random.nextInt(count + 1) == 0) this.places[index] = new int[] { x >> 2, z >> 2 };
            count++;
        }
        return this.places[index];
    }
}
