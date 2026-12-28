package com.akashiic.vitagenesis.overworld;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeManager;
import net.minecraftforge.common.BiomeManager.BiomeEntry;
import net.minecraftforge.common.BiomeManager.BiomeType;

import com.akashiic.vitagenesis.OverworldConfig;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.noise.FloatNoise;
import com.akashiic.vitagenesis.noise.XoroshiroRandom;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;

/**
 * Where the biomes of other mods are. The land is cut into regions, and in some of them all of a climate belongs to a
 * biome from the list that Forge has for it. The part of the land is that of its weight in the list, as in 1.7.10. The
 * ground stays that of the climate, unless the mod makes its own. Immutable.
 */
final class ModBiomes {

    /** About how far the middles of the regions are from each other. */
    private static final int REGION = 384;
    /** How far the borders between them bend. */
    private static final float BEND = 72.0F;
    /** Desert, savanna and plains, which 1.7.10 adds in {@code GenLayerBiome} and not in the list of the climate. */
    private static final int DESERT_WEIGHT = 60;
    /** How much of a climate each number of a rare biome has in 1.7.10: one of 13 places is rare. */
    private static final float RARE_PART = 1.0F / 13.0F / DragonBiomes.VARIANTS;

    private final long seed;
    private final FloatNoise bend;
    private final Map<BiomeType, Choice[]> choices = new EnumMap<>(BiomeType.class);
    /** Whether some biome has its own rivers, and beaches. */
    private final boolean rivers;
    private final boolean beaches;

    /** Which biome would be at a block if there was no river or beach. */
    interface Land {

        OverworldBiome at(int x, int z, OverworldBiome instead);
    }

    ModBiomes(long seed) {
        XoroshiroRandom random = new XoroshiroRandom(seed).forkPositional()
            .fromHashOf("vitagenesis:mod_biomes");
        this.seed = random.nextLong();
        this.bend = new FloatNoise(random, -7, 1.0D, 1.0D, 1.0D, 1.0D, 0.5D);
        boolean rivers = false;
        boolean beaches = false;
        if (!OverworldConfig.modBiomes) {
            this.rivers = false;
            this.beaches = false;
            return;
        }
        DragonBiomes dragon = DragonBiomes.find();
        for (BiomeType type : BiomeType.values()) {
            Choice[] found = choices(type, dragon);
            if (found.length > 0) this.choices.put(type, found);
            for (Choice choice : found) {
                rivers |= choice.river != null;
                beaches |= choice.beach != null;
            }
        }
        this.rivers = rivers;
        this.beaches = beaches;
    }

    /** Those of other mods that are where a climate is, with their part of it from the first one on. */
    private static Choice[] choices(BiomeType type, DragonBiomes dragon) {
        List<BiomeEntry> entries = BiomeManager.getBiomes(type);
        List<Choice> found = new ArrayList<>();
        if (entries == null) return new Choice[0];
        int all = type == BiomeType.DESERT ? DESERT_WEIGHT : 0;
        for (BiomeEntry entry : entries) all += entry.itemWeight;
        for (BiomeEntry entry : entries) {
            BiomeGenBase biome = BiomeGenBase.getBiomeGenArray()[entry.biome.biomeID];
            if (entry.itemWeight <= 0 || biome == null || WorldBiomes.official(biome.biomeID) != null) continue;
            // the other one with its id may be made for another dimension
            if (biome != entry.biome && !listed(biome)) {
                VitaGenesis.LOG.warn(
                    "{} is not in the world: {} has its biome id too ({}). Give one of them another in its config.",
                    entry.biome.biomeName,
                    biome.biomeName,
                    biome.biomeID);
                continue;
            }
            found.add(new Choice(biome, entry.itemWeight / (float) all * OverworldConfig.modBiomeShare));
        }
        if (dragon != null) {
            for (BiomeGenBase biome : dragon.rare(type)) {
                found.add(new Choice(biome, RARE_PART * OverworldConfig.modBiomeShare));
            }
            for (Choice choice : found) {
                choice.river = dragon.river(choice.biome);
                choice.beach = dragon.beach(choice.biome);
            }
        }
        // whatever order the mods loaded in, and the same in each climate as far as possible
        found.sort(Comparator.comparingInt(c -> c.biome.biomeID));
        float end = 0.0F;
        for (Choice choice : found) choice.end = end += choice.part;
        if (!found.isEmpty()) VitaGenesis.LOG.info("Biomes of other mods in {} land: {}", type, found);
        return found.toArray(new Choice[0]);
    }

    /** Whether a biome is made for the overworld. */
    private static boolean listed(BiomeGenBase biome) {
        for (BiomeType type : BiomeType.values()) {
            List<BiomeEntry> entries = BiomeManager.getBiomes(type);
            if (entries == null) continue;
            for (BiomeEntry entry : entries) if (entry.biome == biome) return true;
        }
        return false;
    }

    /** Which climate of 1.7.10 a biome belongs to, or null if no other biome can take its place. */
    private static BiomeType climate(OverworldBiome biome) {
        switch (biome) {
            case DESERT:
            case SAVANNA:
                return BiomeType.DESERT;
            case PLAINS:
            case SUNFLOWER_PLAINS:
            case FOREST:
            case FLOWER_FOREST:
            case BIRCH_FOREST:
            case OLD_GROWTH_BIRCH_FOREST:
            case DARK_FOREST:
            case DAPPLED_FOREST:
            case SWAMP:
            case SPARSE_JUNGLE:
                return BiomeType.WARM;
            case TAIGA:
            case OLD_GROWTH_PINE_TAIGA:
            case OLD_GROWTH_SPRUCE_TAIGA:
            case WINDSWEPT_HILLS:
            case WINDSWEPT_FOREST:
                return BiomeType.COOL;
            case SNOWY_PLAINS:
            case SNOWY_TAIGA:
                return BiomeType.ICY;
            default:
                return null;
        }
    }

    /** The biome of another mod that is at a block in place of this one, or null. */
    BiomeGenBase at(int x, int z, OverworldBiome official, Land land) {
        if (this.choices.isEmpty()) return null;
        boolean river = official == OverworldBiome.RIVER;
        boolean beach = official == OverworldBiome.BEACH || official == OverworldBiome.STONY_SHORE;
        if (!river && !beach) {
            Choice choice = this.choice(climate(official), x, z);
            return choice == null ? null : choice.biome;
        }
        if (!(river ? this.rivers : this.beaches)) return null;
        Choice choice = this.choice(climate(land.at(x, z, official)), x, z);
        return choice == null ? null : river ? choice.river : choice.beach;
    }

    private Choice choice(BiomeType climate, int x, int z) {
        Choice[] found = climate == null ? null : this.choices.get(climate);
        if (found == null) return null;
        float chance = this.chance(x, z);
        for (Choice choice : found) if (chance < choice.end) return choice;
        return null;
    }

    /** From 0 to 1, the same in a whole region. */
    private float chance(int blockX, int blockZ) {
        double x = blockX + this.bend.get(blockX, 0.0D, blockZ) * BEND;
        double z = blockZ + this.bend.get(blockZ, 1000.0D, blockX) * BEND;
        int regionX = (int) Math.floor(x / REGION);
        int regionZ = (int) Math.floor(z / REGION);
        double closest = Double.MAX_VALUE;
        float chance = 1.0F;
        for (int rx = regionX - 1; rx <= regionX + 1; rx++) {
            for (int rz = regionZ - 1; rz <= regionZ + 1; rz++) {
                long region = mix(mix(this.seed ^ rx) ^ rz);
                double dx = (rx + part(region)) * REGION - x;
                double dz = (rz + part(region >> 20)) * REGION - z;
                double distance = dx * dx + dz * dz;
                if (distance >= closest) continue;
                closest = distance;
                chance = part(region >> 40);
            }
        }
        return chance;
    }

    /** From 0 to 1, by the lowest 20 bits. */
    private static float part(long random) {
        return (random & 0xFFFFF) / (float) 0x100000;
    }

    /** The end of SplitMix64. */
    private static long mix(long z) {
        long a = (z + 0x9E3779B97F4A7C15L ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
        long b = (a ^ a >>> 27) * 0x94D049BB133111EBL;
        return b ^ b >>> 31;
    }

    private static final class Choice {

        final BiomeGenBase biome;
        final float part;
        float end;
        /** What the rivers and beaches in it are, or null if they are the usual ones. */
        BiomeGenBase river;
        BiomeGenBase beach;

        Choice(BiomeGenBase biome, float part) {
            this.biome = biome;
            this.part = part;
        }

        @Override
        public String toString() {
            return String.format("%s (%d) %.1f%%", this.biome.biomeName, this.biome.biomeID, this.part * 100.0F);
        }
    }
}
