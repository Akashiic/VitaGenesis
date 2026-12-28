package com.akashiic.vitagenesis;

import com.akashiic.vitagenesis.structure.StructureKind;
import com.gtnewhorizon.gtnhlib.config.Config;

@Config(modid = VitaGenesis.MODID, category = "structures")
@Config.Comment({ "Structures of Minecraft 26.4, built from its own files with the blocks of Et Futurum Chrono.",
    "Those of the deep layer (Y < 0) come with it, also in explored worlds that get their deep layer now. Those",
    "above only go where no chunk was generated before: a chunk that existed never changes.",
    "On the ground of 26.4 (overworld.enabled) all are at the places of 26.4 for the same seed, by its biomes; the",
    "lists of biomes below then only count for the biomes of other mods.",
    "A structure whose blocks are missing is skipped (see the log at startup)." })
public class StructureConfig {

    @Config.Comment("Master switch.")
    @Config.DefaultBoolean(true)
    public static boolean enabled;

    @Config.Comment({
        "The structure files belong to Mojang and are not part of VitaGenesis. true: when a server starts without",
        "them it downloads the game file of 26.4.1 from Mojang once (43 MB) and keeps the 4 MB it needs in the folder",
        "vitagenesis next to the config folder. false: put minecraft-26.4.1.jar (the client file) or",
        "minecraft-26.4.1.zip (kept by another server) into that folder yourself. Without the files the server does",
        "not start while structures are enabled, because chunks would be generated without them." })
    @Config.DefaultBoolean(true)
    public static boolean download;

    @Config.Comment({ "Ancient cities in the deep dark (features.deepDark): sculk shriekers that call the warden.",
        "Needs a floor of -64 or deeper." })
    @Config.DefaultBoolean(true)
    public static boolean ancientCities;

    @Config.Comment({ "Trial chambers in the deep layer, with trial spawners (the breeze among them) and vaults.",
        "Needs a floor of -64 or deeper." })
    @Config.DefaultBoolean(true)
    public static boolean trialChambers;

    @Config.Comment("Woodland mansions: vindicators, evokers with their vexes, and caged allays.")
    @Config.DefaultBoolean(true)
    public static boolean mansions;

    @Config.Comment("Pillager outposts: pillagers around them, and caged allays and iron golems.")
    @Config.DefaultBoolean(true)
    public static boolean pillagerOutposts;

    @Config.Comment({
        "Fortresses at the places of 26.4, which they share with the bastions, with its loot and creatures.",
        "false: at the places of 1.7.10, and no bastion near one." })
    @Config.DefaultBoolean(true)
    public static boolean fortresses;

    @Config.Comment("Ruined portals in the Nether.")
    @Config.DefaultBoolean(true)
    public static boolean netherRuinedPortals;

    @Config.Comment("Bastion remnants in the Nether: piglins, piglin brutes and hoglins.")
    @Config.DefaultBoolean(true)
    public static boolean bastions;

    @Config.Comment({
        "Strongholds, mineshafts, desert pyramids, jungle temples and swamp huts at the places and heights of 26.4,",
        "where the ground is that of 26.4 (overworld.enabled): 128 strongholds, and mineshafts below 0.",
        "false: at those of 1.7.10. Without effect on a kind that another mod generates." })
    @Config.DefaultBoolean(true)
    public static boolean newPlaces;

    @Config.Comment({ "Villages of 26.4 in new terrain, at the places of the villages of 1.7.10,",
        "or at those of 26.4 on the ground of 26.4.",
        "Without effect where another mod makes the villages of the terrain." })
    @Config.DefaultBoolean(true)
    public static boolean villages;

    @Config.Comment({ "How many of the places where 1.7.10 has villages get one of 26.4: 0 none, 1 all of them.",
        "The others keep the villages of 1.7.10, with the houses that other mods add to them.",
        "In the biomes of villageBiomes where 1.7.10 has no villages, all are of 26.4." })
    @Config.DefaultDouble(0.8D)
    @Config.RangeDouble(min = 0.0D, max = 1.0D)
    public static double villageShare;

    @Config.Comment("Trail ruins in the ground, with suspicious gravel to brush.")
    @Config.DefaultBoolean(true)
    public static boolean trailRuins;

    @Config.Comment("Abandoned camps of 26.4 in the forests.")
    @Config.DefaultBoolean(true)
    public static boolean abandonedCamps;

    @Config.Comment("Ruins on the floor of the oceans, with drowned and suspicious sand or gravel.")
    @Config.DefaultBoolean(true)
    public static boolean oceanRuins;

    @Config.Comment({
        "Ruined portals, shipwrecks and ocean monuments at the places of 26.4, where the ground is that of 26.4 (overworld.enabled).",
        "They take the place of those of Et Futurum Chrono there." })
    @Config.DefaultBoolean(true)
    public static boolean ruinedPortals;

    @Config.DefaultBoolean(true)
    public static boolean shipwrecks;

    @Config.DefaultBoolean(true)
    public static boolean monuments;

    @Config.Comment("Igloos, half of them with a laboratory below.")
    @Config.DefaultBoolean(true)
    public static boolean igloos;

    @Config.Comment("Buried treasures: chests in beaches.")
    @Config.DefaultBoolean(true)
    public static boolean buriedTreasures;

    @Config.Comment({
        "Nether fossils, some with a dried ghast: in the biomes of netherFossilBiomes, and in the terrain of 1.7.10",
        "on soul sand in all others." })
    @Config.DefaultBoolean(true)
    public static boolean netherFossils;

    @Config.Comment({
        "End cities, some with a ship that has elytra, on the outer islands of the End: at the places of 26.4",
        "in its biomes on the ground of 26.4, and wherever they can stand on any other." })
    @Config.DefaultBoolean(true)
    public static boolean endCities;

    @Config.Comment("Dimensions with the structures above 0 of the overworld.")
    @Config.DefaultIntList({ 0 })
    public static int[] surfaceDimensions;

    @Config.Comment("Dimensions with fortresses, bastion remnants, ruined portals and fossils of the Nether of 26.4.")
    @Config.DefaultIntList({ -1 })
    public static int[] netherDimensions;

    @Config.Comment("Dimensions with end cities.")
    @Config.DefaultIntList({ 1 })
    public static int[] endDimensions;

    @Config.Comment("Names of the biomes with woodland mansions.")
    @Config.DefaultStringList({ "Roofed Forest", "Roofed Forest M", "Pale Garden" })
    public static String[] mansionBiomes;

    @Config.Comment("Names of the biomes with pillager outposts.")
    @Config.DefaultStringList({ "Desert", "DesertHills", "Desert M", "Plains", "Sunflower Plains", "Savanna",
        "Savanna Plateau", "Savanna M", "Savanna Plateau M", "Ice Plains", "Ice Plains Spikes", "Ice Mountains",
        "Taiga", "TaigaHills", "Taiga M", "Cold Taiga", "Cold Taiga Hills", "Cold Taiga M", "Extreme Hills",
        "Extreme Hills+", "Extreme Hills Edge", "Extreme Hills M", "Extreme Hills+ M" })
    public static String[] outpostBiomes;

    @Config.Comment("Names of the biomes without bastion remnants; they are in every other biome of their dimensions.")
    @Config.DefaultStringList({ "Basalt Deltas" })
    public static String[] noBastionBiomes;

    @Config.Comment({ "Biomes with villages of 26.4, and their style: <name of the biome>=<style>.",
        "Styles: plains, desert, savanna, snowy, taiga." })
    @Config.DefaultStringList({ "Plains=plains", "Sunflower Plains=plains", "Meadow=plains", "Desert=desert",
        "Savanna=savanna", "Ice Plains=snowy", "Taiga=taiga" })
    public static String[] villageBiomes;

    @Config.Comment("Names of the biomes with trail ruins.")
    @Config.DefaultStringList({ "Taiga", "TaigaHills", "Cold Taiga", "Cold Taiga Hills", "Mega Taiga",
        "Mega Taiga Hills", "Mega Spruce Taiga", "Mega Spruce Taiga Hills", "Birch Forest M", "Birch Forest Hills M",
        "Jungle", "JungleHills" })
    public static String[] trailRuinBiomes;

    @Config.Comment({ "Biomes with abandoned camps, and which one of 26.4 it is there: <name of the biome>=<camp>.",
        "Camps: bamboo_jungle, birch_forest, cherry_grove, dappled_forest, flower_forest, forest, meadow,",
        "old_growth_birch_forest, old_growth_pine_taiga, old_growth_spruce_taiga, pale_garden, savanna, snowy_taiga,",
        "sparse_jungle, swamp, taiga, windswept_forest, wooded_badlands." })
    @Config.DefaultStringList({ "Forest=forest", "ForestHills=forest", "Flower Forest=flower_forest",
        "Birch Forest=birch_forest", "Birch Forest Hills=birch_forest", "Birch Forest M=old_growth_birch_forest",
        "Birch Forest Hills M=old_growth_birch_forest", "Taiga=taiga", "TaigaHills=taiga", "Cold Taiga=snowy_taiga",
        "Cold Taiga Hills=snowy_taiga", "Mega Taiga=old_growth_pine_taiga", "Mega Taiga Hills=old_growth_pine_taiga",
        "Mega Spruce Taiga=old_growth_spruce_taiga", "Mega Spruce Taiga Hills=old_growth_spruce_taiga",
        "JungleEdge=sparse_jungle", "JungleEdge M=sparse_jungle", "Swampland=swamp", "Savanna=savanna",
        "Extreme Hills+=windswept_forest", "Mesa Plateau F=wooded_badlands", "Bamboo Jungle=bamboo_jungle",
        "Cherry Grove=cherry_grove", "Dappled Forest=dappled_forest", "Meadow=meadow", "Pale Garden=pale_garden" })
    public static String[] campBiomes;

    @Config.Comment("Names of the biomes with igloos.")
    @Config.DefaultStringList({ "Ice Plains", "Cold Taiga", "Cold Taiga Hills" })
    public static String[] iglooBiomes;

    @Config.Comment("Names of the biomes with buried treasures.")
    @Config.DefaultStringList({ "Beach", "Cold Beach" })
    public static String[] buriedTreasureBiomes;

    @Config.Comment("Names of the biomes with Nether fossils.")
    @Config.DefaultStringList({ "Soul Sand Valley" })
    public static String[] netherFossilBiomes;

    /** The names of the biomes with a kind of structure, or null if there is no such list. */
    public static String[] biomes(StructureKind kind) {
        switch (kind) {
            case MANSION:
                return mansionBiomes;
            case PILLAGER_OUTPOST:
                return outpostBiomes;
            case TRAIL_RUINS:
                return trailRuinBiomes;
            case IGLOO:
                return iglooBiomes;
            case BURIED_TREASURE:
                return buriedTreasureBiomes;
            case NETHER_FOSSIL:
                return netherFossilBiomes;
            default:
                return null;
        }
    }

    /** What a list of {@code <name of the biome>=<variant>} has for a biome, or null. */
    public static String variant(String[] list, String biome) {
        if (list != null) for (String entry : list) {
            int at = entry.lastIndexOf('=');
            if (at > 0 && entry.substring(0, at)
                .trim()
                .equals(biome))
                return entry.substring(at + 1)
                    .trim();
        }
        return null;
    }

    @Config.Comment({
        "Creatures of 26.4 where they belong: nothing but the warden in the deep dark, nothing but what its",
        "spawners make in ancient cities and trial chambers, pillagers at their outposts, sulfur cubes in sulfur caves." })
    @Config.DefaultBoolean(true)
    public static boolean spawns;
}
