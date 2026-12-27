package com.akashiic.vitagenesis.overworld;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.world.biome.BiomeGenBase;

import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;

/**
 * The biomes of the game for those of 26.4, and the other way round. Those that 1.7.10 has stay the same objects, as
 * other mods compare them; the others come from Et Futurum Chrono, or are the most similar old ones.
 */
public final class WorldBiomes {

    private static final String API = "ganymedes01.etfuturum.api.OverworldAPI";
    /** Added to the id of a biome for its rare variant. */
    private static final int MUTATED = 128;

    private static final BiomeGenBase[] BIOMES = new BiomeGenBase[OverworldBiome.values().length];
    private static final List<String> REPLACED = new ArrayList<>();
    /** By id; null for the biomes of other mods. */
    private static OverworldBiome[] official = new OverworldBiome[0];

    private WorldBiomes() {}

    /** When all mods are loaded, as they may take ids from each other. */
    static void resolve() {
        REPLACED.clear();
        Method api = api();
        for (OverworldBiome biome : OverworldBiome.values()) {
            if (biome.isCave()) continue;
            BiomeGenBase old = old(biome);
            BiomeGenBase found = api == null ? null : ask(api, biome);
            if (found == null && isNew(biome)) REPLACED.add(biome.id);
            BIOMES[biome.ordinal()] = found == null ? old : found;
        }
        if (!REPLACED.isEmpty()) {
            VitaGenesis.LOG.warn(
                "Old biomes take the place of these, which {} : {}",
                api == null ? "need Et Futurum Chrono with " + API : "Et Futurum Chrono does not have (see its log)",
                REPLACED);
        }
        official = new OverworldBiome[BiomeGenBase.getBiomeGenArray().length];
        for (int id = 0; id < official.length; id++) official[id] = findOfficial(id);
    }

    private static Method api() {
        try {
            return Class.forName(API)
                .getMethod("getBiome", String.class);
        } catch (ClassNotFoundException e) {
            return null;
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    private static BiomeGenBase ask(Method api, OverworldBiome biome) {
        try {
            return (BiomeGenBase) api.invoke(null, biome.id);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** @return the names of the biomes that have an old one in their place */
    public static List<String> replaced() {
        return REPLACED;
    }

    /** The one of a biome that is not only in caves. */
    public static BiomeGenBase of(OverworldBiome biome) {
        return BIOMES[biome.ordinal()];
    }

    /** The biome of 26.4 whose ground a biome of the game has, or null. */
    public static OverworldBiome official(int id) {
        return id < official.length ? official[id] : null;
    }

    private static OverworldBiome findOfficial(int id) {
        BiomeGenBase biome = BiomeGenBase.getBiomeGenArray()[id];
        if (biome == null) return null;
        int same = Arrays.asList(BIOMES)
            .indexOf(biome);
        if (same >= 0) return OverworldBiome.of(same);
        if (!isVanilla(biome)) return null;
        OverworldBiome variant = variant(id);
        return variant != null || id < MUTATED ? variant : findOfficial(id - MUTATED);
    }

    private static boolean isVanilla(BiomeGenBase biome) {
        return biome.getClass()
            .getName()
            .startsWith("net.minecraft.");
    }

    private static OverworldBiome variant(int id) {
        switch (id) {
            case 13:
                return OverworldBiome.SNOWY_PLAINS;
            case 15:
                return OverworldBiome.MUSHROOM_FIELDS;
            case 17:
                return OverworldBiome.DESERT;
            case 18:
                return OverworldBiome.FOREST;
            case 19:
                return OverworldBiome.TAIGA;
            case 20:
                return OverworldBiome.WINDSWEPT_HILLS;
            case 22:
                return OverworldBiome.JUNGLE;
            case 28:
                return OverworldBiome.BIRCH_FOREST;
            case 31:
                return OverworldBiome.SNOWY_TAIGA;
            case 33:
                return OverworldBiome.OLD_GROWTH_PINE_TAIGA;
            case 39:
                return OverworldBiome.BADLANDS;
            case 28 + MUTATED:
                return OverworldBiome.OLD_GROWTH_BIRCH_FOREST;
            case 33 + MUTATED:
                return OverworldBiome.OLD_GROWTH_SPRUCE_TAIGA;
            case 34 + MUTATED:
                return OverworldBiome.WINDSWEPT_GRAVELLY_HILLS;
            default:
                return null;
        }
    }

    private static boolean isNew(OverworldBiome biome) {
        switch (biome) {
            case CHERRY_GROVE:
            case MEADOW:
            case GROVE:
            case SNOWY_SLOPES:
            case FROZEN_PEAKS:
            case JAGGED_PEAKS:
            case STONY_PEAKS:
            case PALE_GARDEN:
            case MANGROVE_SWAMP:
            case BAMBOO_JUNGLE:
            case DAPPLED_FOREST:
            case WARM_OCEAN:
            case LUKEWARM_OCEAN:
            case COLD_OCEAN:
            case DEEP_LUKEWARM_OCEAN:
            case DEEP_COLD_OCEAN:
            case DEEP_FROZEN_OCEAN:
                return true;
            default:
                return false;
        }
    }

    /** The biome of 1.7.10 that is the same, or else the most similar one. */
    private static BiomeGenBase old(OverworldBiome biome) {
        switch (biome) {
            case MUSHROOM_FIELDS:
                return BiomeGenBase.mushroomIsland;
            case DEEP_FROZEN_OCEAN:
            case FROZEN_OCEAN:
                return BiomeGenBase.frozenOcean;
            case DEEP_COLD_OCEAN:
            case DEEP_OCEAN:
            case DEEP_LUKEWARM_OCEAN:
                return BiomeGenBase.deepOcean;
            case COLD_OCEAN:
            case OCEAN:
            case LUKEWARM_OCEAN:
            case WARM_OCEAN:
                return BiomeGenBase.ocean;
            case STONY_SHORE:
                return BiomeGenBase.stoneBeach;
            case BEACH:
                return BiomeGenBase.beach;
            case SNOWY_BEACH:
                return BiomeGenBase.coldBeach;
            case RIVER:
                return BiomeGenBase.river;
            case FROZEN_RIVER:
                return BiomeGenBase.frozenRiver;
            case SWAMP:
            case MANGROVE_SWAMP:
                return BiomeGenBase.swampland;
            case SUNFLOWER_PLAINS:
                return mutated(BiomeGenBase.plains);
            case SNOWY_PLAINS:
                return BiomeGenBase.icePlains;
            case ICE_SPIKES:
                return mutated(BiomeGenBase.icePlains);
            case DESERT:
                return BiomeGenBase.desert;
            case FOREST:
                return BiomeGenBase.forest;
            case FLOWER_FOREST:
            case CHERRY_GROVE:
                return mutated(BiomeGenBase.forest);
            case BIRCH_FOREST:
            case DAPPLED_FOREST:
                return BiomeGenBase.birchForest;
            case OLD_GROWTH_BIRCH_FOREST:
                return mutated(BiomeGenBase.birchForest);
            case DARK_FOREST:
            case PALE_GARDEN:
                return BiomeGenBase.roofedForest;
            case TAIGA:
                return BiomeGenBase.taiga;
            case SNOWY_TAIGA:
            case GROVE:
                return BiomeGenBase.coldTaiga;
            case OLD_GROWTH_PINE_TAIGA:
                return BiomeGenBase.megaTaiga;
            case OLD_GROWTH_SPRUCE_TAIGA:
                return mutated(BiomeGenBase.megaTaiga);
            case SAVANNA:
                return BiomeGenBase.savanna;
            case SAVANNA_PLATEAU:
                return BiomeGenBase.savannaPlateau;
            case WINDSWEPT_SAVANNA:
                return mutated(BiomeGenBase.savanna);
            case JUNGLE:
            case BAMBOO_JUNGLE:
                return BiomeGenBase.jungle;
            case SPARSE_JUNGLE:
                return BiomeGenBase.jungleEdge;
            case BADLANDS:
                return BiomeGenBase.mesa;
            case ERODED_BADLANDS:
                return mutated(BiomeGenBase.mesa);
            case WOODED_BADLANDS:
                return BiomeGenBase.mesaPlateau_F;
            case SNOWY_SLOPES:
            case FROZEN_PEAKS:
            case JAGGED_PEAKS:
                return BiomeGenBase.iceMountains;
            case STONY_PEAKS:
            case WINDSWEPT_HILLS:
                return BiomeGenBase.extremeHills;
            case WINDSWEPT_GRAVELLY_HILLS:
                return mutated(BiomeGenBase.extremeHills);
            case WINDSWEPT_FOREST:
                return BiomeGenBase.extremeHillsPlus;
            default:
                return BiomeGenBase.plains;
        }
    }

    private static BiomeGenBase mutated(BiomeGenBase biome) {
        BiomeGenBase mutated = BiomeGenBase.getBiomeGenArray()[biome.biomeID + MUTATED];
        return mutated != null && isVanilla(mutated) ? mutated : biome;
    }
}
