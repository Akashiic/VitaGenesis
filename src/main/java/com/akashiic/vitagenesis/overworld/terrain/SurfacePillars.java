package com.akashiic.vitagenesis.overworld.terrain;

import static com.akashiic.vitagenesis.overworld.terrain.OverworldChunk.AIR;
import static com.akashiic.vitagenesis.overworld.terrain.OverworldChunk.PACKED_ICE;
import static com.akashiic.vitagenesis.overworld.terrain.OverworldChunk.SEA_LEVEL;
import static com.akashiic.vitagenesis.overworld.terrain.OverworldChunk.SNOW_BLOCK;
import static com.akashiic.vitagenesis.overworld.terrain.OverworldChunk.STONE;
import static com.akashiic.vitagenesis.overworld.terrain.OverworldChunk.WATER;

import com.akashiic.vitagenesis.noise.FlatSimplex;
import com.akashiic.vitagenesis.noise.LegacyRandom;
import com.akashiic.vitagenesis.noise.Mth;
import com.akashiic.vitagenesis.noise.XoroshiroRandom;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;

/** 26.4 {@code SurfaceExtensions}: the pillars of the eroded badlands and the icebergs of the frozen oceans. */
final class SurfacePillars {

    private static final FlatSimplex[] FROZEN = new FlatSimplex[3];
    private static final FlatSimplex PATCHES = new FlatSimplex(new LegacyRandom(2345L));

    static {
        LegacyRandom random = new LegacyRandom(3456L);
        for (int i = 0; i < FROZEN.length; i++) FROZEN[i] = new FlatSimplex(random);
    }

    private final OverworldNoises noises;
    private final int minY;

    SurfacePillars(OverworldNoises noises, int minY) {
        this.noises = noises;
        this.minY = minY;
    }

    /**
     * Raises a pillar in a column whose blocks are not known yet, only whether they are stone, a fluid or air.
     *
     * @param top the index of the highest one that is not air
     */
    void raiseBadlands(int x, int z, int top, byte[] out, int start) {
        OverworldNoises n = this.noises;
        double pillar = Math.min(
            Math.abs(n.badlandsSurface.get(x, 0.0D, z) * 8.25D),
            n.badlandsPillar.get(x * 0.2D, 0.0D, z * 0.2D) * 15.0F);
        if (pillar <= 0.0D) return;
        double roof = Math.abs(n.badlandsPillarRoof.get(x * 0.75D, 0.0D, z * 0.75D) * 1.5D);
        double pillarTop = 64.0D + Math.min(pillar * pillar * 2.5D, Math.ceil(roof * 50.0D) + 24.0D);
        int first = Math.min(Mth.floor(pillarTop), OverworldChunk.TOP - 1) - this.minY;
        if (top >= first) return;
        for (int y = first; y >= 0 && out[start + y] != STONE; y--) if (out[start + y] == WATER) return;
        for (int y = first; y >= 0 && out[start + y] == AIR; y--) out[start + y] = STONE;
    }

    /**
     * Puts an iceberg into a finished column.
     *
     * @param deep   whether it is the deep ocean, which is less cold everywhere
     * @param height the first height above the blocks of the column
     */
    void raiseIceberg(int x, int z, boolean deep, int minSurface, int height, OverworldCaves caves, byte[] out,
        int start) {
        OverworldNoises n = this.noises;
        double iceberg = Math.min(
            Math.abs(n.icebergSurface.get(x, 0.0D, z) * 8.25D),
            n.icebergPillar.get(x * 1.28D, 0.0D, z * 1.28D) * 15.0F);
        if (iceberg <= 1.8D) return;
        double roof = Math.abs(n.icebergPillarRoof.get(x * 1.17D, 0.0D, z * 1.17D) * 1.5D);
        double top = Math.min(iceberg * iceberg * 1.2D, Math.ceil(roof * 40.0D) + 14.0D);
        if (deep || isLessCold(x, z)) top -= 2.0D;
        if (top <= 2.0D) return;
        int bottom = (int) (SEA_LEVEL - top - 7.0D);
        top += SEA_LEVEL;
        XoroshiroRandom random = n.random.at(x, 0, z);
        int maxSnow = 2 + random.nextInt(4);
        int minSnowY = SEA_LEVEL + 18 + random.nextInt(10);
        int snow = 0;
        for (int y = Math.max(height, (int) top + 1); y >= Math.max(minSurface, this.minY); y--) {
            int at = start + y - this.minY;
            byte block = y < OverworldChunk.TOP ? out[at] : AIR;
            boolean ice = block == AIR && y < (int) top && random.nextDouble() > 0.01D
                || block == WATER && y > bottom && y < SEA_LEVEL && random.nextDouble() > 0.15D;
            if (!ice) continue;
            boolean snowy = snow <= maxSnow && y > minSnowY;
            if (snowy) snow++;
            if (!caves.isCarved(x & 15, y, z & 15)) out[at] = snowy ? SNOW_BLOCK : PACKED_ICE;
        }
    }

    /** {@code TemperatureModifier.FROZEN}: where the temperature of a frozen ocean is 0.2 and not 0. */
    private static boolean isLessCold(int x, int z) {
        float large = 0.0F;
        float amplitude = 0.14285715F;
        double frequency = 1.0D;
        for (FlatSimplex noise : FROZEN) {
            large += amplitude * noise.get(x * 0.05D * frequency, z * 0.05D * frequency);
            amplitude *= 2.0F;
            frequency *= 0.5D;
        }
        if ((double) (large * 7.0F) + PATCHES.get(x * 0.2D, z * 0.2D) >= 0.3D) return false;
        return PATCHES.get(x * 0.09D, z * 0.09D) < 0.8D;
    }
}
