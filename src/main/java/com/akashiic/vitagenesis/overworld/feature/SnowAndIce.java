package com.akashiic.vitagenesis.overworld.feature;

import java.util.Random;

import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.terrain.SurfaceTemperature;

/** {@code freeze_top_layer}, the last feature of every biome. */
final class SnowAndIce implements Feature {

    private static final State ICE = State.of("ice");
    private static final State SNOW = State.of("snow");
    private static final Kind WATER = Kinds.get("water");

    @Override
    public boolean place(SurfaceArea area, Random random, Pos origin) {
        for (int x = origin.x; x < origin.x + 16; x++) for (int z = origin.z; z < origin.z + 16; z++) {
            Pos top = new Pos(x, area.height(Surface.MOTION_BLOCKING, x, z), z);
            OverworldBiome biome = area.biome(top);
            if (biome == null) continue;
            Pos below = top.down();
            State ground = area.get(below);
            if (ground.kind == WATER && ground.has(Traits.WATER) && SurfaceTemperature.isCold(biome, x, below.y, z))
                area.set(below, ICE);
            if (!SurfaceTemperature.snows(biome, x, top.y, z)) continue;
            State old = area.get(top);
            if (!old.isAir() && old.kind != SNOW.kind || !SNOW.kind.rule.survives(SNOW, area, top)) continue;
            area.set(top, SNOW);
        }
        return true;
    }
}
