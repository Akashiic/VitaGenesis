package com.akashiic.vitagenesis;

import com.gtnewhorizon.gtnhlib.config.Config;

@Config(modid = VitaGenesis.MODID, category = "structures")
@Config.Comment({ "Structures of Minecraft 26.4, built from its own files with the blocks of Et Futurum Chrono.",
    "Those of the deep layer (Y < 0) come with it, also in explored worlds that get their deep layer now. Those",
    "above only go where no chunk was generated before: a chunk that existed never changes.",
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

    @Config.Comment("Bastion remnants in the Nether: piglins, piglin brutes and hoglins.")
    @Config.DefaultBoolean(true)
    public static boolean bastions;

    @Config.Comment("Dimensions with mansions and pillager outposts.")
    @Config.DefaultIntList({ 0 })
    public static int[] surfaceDimensions;

    @Config.Comment("Dimensions with bastion remnants.")
    @Config.DefaultIntList({ -1 })
    public static int[] netherDimensions;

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

    @Config.Comment({
        "Creatures of 26.4 where they belong: nothing but the warden in the deep dark, nothing but what its",
        "spawners make in ancient cities and trial chambers, pillagers at their outposts, sulfur cubes in sulfur caves." })
    @Config.DefaultBoolean(true)
    public static boolean spawns;
}
