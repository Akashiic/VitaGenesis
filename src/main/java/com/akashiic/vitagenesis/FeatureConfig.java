package com.akashiic.vitagenesis;

import com.gtnewhorizon.gtnhlib.config.Config;

@Config(modid = VitaGenesis.MODID, category = "features")
@Config.Comment({ "1.18 cave features in the deep layer, placed once a chunk and its 8 neighbours have their caves.",
    "Features whose Et Futurum blocks are missing are skipped (see the log at startup)." })
public class FeatureConfig {

    @Config.Comment("Amethyst geodes (amethyst, budding amethyst, calcite, smooth basalt).")
    @Config.DefaultBoolean(true)
    public static boolean geodes;

    @Config.Comment("Dripstone caves: large dripstone, dripstone clusters, pointed dripstone (EFR: enableDripstone).")
    @Config.DefaultBoolean(true)
    public static boolean dripstoneCaves;

    @Config.Comment("Lush caves: moss, azalea, moss carpet, cave vines with glow berries, clay pools (EFR: enableMossAzalea).")
    @Config.DefaultBoolean(true)
    public static boolean lushCaves;

    @Config.Comment({
        "Dripleaves on the clay of lush caves and spore blossoms on their ceilings (26.4 placement), when the",
        "installed Et Futurum has the blocks (Et Futurum Chrono)." })
    @Config.DefaultBoolean(true)
    public static boolean lushPlants;

    @Config.Comment({ "Sulfur caves of 26.4: bands of sulfur and cinnabar, sulfur spikes, pools over potent sulfur",
        "(Et Futurum Chrono: enableSulfur, enableCinnabar)." })
    @Config.DefaultBoolean(true)
    public static boolean sulfurCaves;

    @Config.Comment({
        "Ice caves of 26.4: packed ice and calcite, icicles, snow, ice crystals, crevasses under brittle ice",
        "(Et Futurum Chrono: enableIceCaveBlocks)." })
    @Config.DefaultBoolean(true)
    public static boolean iceCaves;

    @Config.Comment({
        "The deep dark: caves without water under the climate of mountains, with sculk that hears (shriekers call",
        "the warden) and no other monsters (Et Futurum Chrono: sculk blocks). Ancient cities are built in it." })
    @Config.DefaultBoolean(true)
    public static boolean deepDark;

    @Config.Comment("Glow lichen on cave ceilings and walls.")
    @Config.DefaultBoolean(true)
    public static boolean glowLichen;

    @Config.Comment("Magma blocks in the floor of underwater caves.")
    @Config.DefaultBoolean(true)
    public static boolean underwaterMagma;

    @Config.Comment("Dungeons in the deep layer (1.18 monster_room_deep), with the pack's dungeon mobs and loot.")
    @Config.DefaultBoolean(true)
    public static boolean monsterRooms;

    @Config.Comment({
        "Fossils of 26.4 under deserts and swamps: bones with coal ore, or with diamond ore below 0. Only in chunks",
        "with the new surface (overworld.enabled), and with the files of the game that structures need (Et Futurum",
        "Chrono: bone blocks)." })
    @Config.DefaultBoolean(true)
    public static boolean fossils;

    @Config.Comment({
        "What shows from the surface that there is a cave: azalea trees over lush caves, with their roots down to",
        "the ceiling, and sulfur springs over sulfur caves. Only in chunks with the new surface (overworld.enabled)." })
    @Config.DefaultBoolean(true)
    public static boolean caveMarkers;

    @Config.Comment("Water and lava springs in cave walls.")
    @Config.DefaultBoolean(true)
    public static boolean springs;

    @Config.Comment({ "Set fluids that touch open air flowing once the chunks around them are loaded, like 1.18 does",
        "(springs, aquifer edges). Off: they stay still until something next to them changes." })
    @Config.DefaultBoolean(true)
    public static boolean flowingFluids;

    @Config.Comment("Humidity from which a column has lush caves (1.18: 0.7). Lower: more lush caves.")
    @Config.DefaultDouble(0.7)
    @Config.RangeDouble(min = -1.0, max = 2.0)
    public static double lushHumidity;

    @Config.Comment({
        "Weight of the rainfall of the 1.7.10 biome above in the humidity. In 1.18 the humidity of the lush",
        "caves is that of the land above; here the land is 1.7.10 and carries its humidity in the biome rainfall.",
        "1.0: lush caves under ~11% of jungles and swamps, ~5% of forests, almost none under plains and deserts.",
        "0: 1.18 noise only (lush caves under ~0.2% of the world, wherever the noise is humid)." })
    @Config.DefaultDouble(1.0)
    @Config.RangeDouble(min = 0.0, max = 2.0)
    public static double lushRainfallWeight;

    @Config.Comment("Continentalness from which a column has dripstone caves (1.18: 0.8). Lower: more dripstone caves.")
    @Config.DefaultDouble(0.8)
    @Config.RangeDouble(min = -1.0, max = 2.0)
    public static double dripstoneContinentalness;

    @Config.Comment({
        "How far outside their 26.4 climate range sulfur caves still appear. Minecraft gives a place to the",
        "biome with the nearest climate, which is about 0.25 in the middle of the layer.",
        "0.25: ~0.7% of the world; 0.3: ~1.1%; 0: only inside the range (~0.03%)." })
    @Config.DefaultDouble(0.25)
    @Config.RangeDouble(min = 0.0, max = 2.0)
    public static double sulfurCaveReach;

    @Config.Comment({ "How far outside their 26.4 climate range ice caves still appear (see sulfurCaveReach).",
        "0.25: under ~4.5% of snowy land, almost nowhere under temperate and warm land." })
    @Config.DefaultDouble(0.25)
    @Config.RangeDouble(min = 0.0, max = 2.0)
    public static double iceCaveReach;

    @Config.Comment({ "Weight of the temperature of the 1.7.10 biome above in the temperature that ice caves need (as",
        "lushRainfallWeight for lush caves). 0: 26.4 noise only (~0.6% of the world, under any land)." })
    @Config.DefaultDouble(1.0)
    @Config.RangeDouble(min = 0.0, max = 2.0)
    public static double iceCaveTemperatureWeight;

    @Config.Comment({
        "Erosion below which a column has the deep dark. 26.4 has it below -0.225 where the ground is deepest;",
        "lower: less deep dark, and fewer ancient cities." })
    @Config.DefaultDouble(-0.225)
    @Config.RangeDouble(min = -2.0, max = 1.0)
    public static double deepDarkErosion;
}
