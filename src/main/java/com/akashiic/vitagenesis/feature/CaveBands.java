package com.akashiic.vitagenesis.feature;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.noise.Noises;
import com.akashiic.vitagenesis.noise.NormalNoise;
import com.akashiic.vitagenesis.terrain.DeepCaves;
import com.akashiic.vitagenesis.terrain.SectionTerrain;

/**
 * The rock of the sulfur and ice caves of 26.4 (its {@code SurfaceRuleData}): in the columns of these biomes, bands of a
 * 3D noise turn the deepslate into cinnabar and sulfur, or into packed ice and calcite. As there, iron veins and the
 * bedrock floor stay, and the bands do not depend on whether there is a cave. Below the ceiling of the caves only: the
 * seal under Y 0 stays what it is.
 */
final class CaveBands {

    private final NormalNoise sulfur;
    private final NormalNoise ice;

    CaveBands(Noises noises) {
        this.sulfur = noises.create(Noises.SULFUR_CAVE_GRADIENT);
        this.ice = noises.create(Noises.ICE_CAVE_GRADIENT);
    }

    /** One column of the chunk, after its caves were carved; {@code x} and {@code z} are world coordinates. */
    void paint(SectionTerrain terrain, int biome, int x, int z, int minY, int ceiling) {
        for (int y = minY; y <= ceiling; y++) {
            if (terrain.kind(x & 15, y, z & 15) != DeepCaves.Chunk.FILL) continue;
            Block b = biome == CaveBiomes.SULFUR ? sulfurBand(this.sulfur.getValue(x, y, z))
                : iceBand(this.ice.getValue(x, y, z));
            if (b != null) terrain.set(x & 15, y, z & 15, b, 0);
        }
    }

    /** Null: the rock stays. */
    static Block sulfurBand(double v) {
        if (v >= -0.4D && v <= -0.1D) return CaveBlocks.cinnabar;
        if (v < 0.0D) return null;
        return v <= 0.4D ? CaveBlocks.sulfur : CaveBlocks.cinnabar;
    }

    /** Null: the rock stays. */
    static Block iceBand(double v) {
        if (v < -0.6D || v > 0.7D) return null;
        if (v <= -0.5D) return CaveBlocks.calcite;
        if (v <= 0.2D) return Blocks.packed_ice;
        if (v <= 0.3D) return CaveBlocks.calcite;
        return v <= 0.5D ? Blocks.packed_ice : CaveBlocks.calcite;
    }
}
