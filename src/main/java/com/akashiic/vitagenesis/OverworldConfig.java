package com.akashiic.vitagenesis;

import com.gtnewhorizon.gtnhlib.config.Config;

@Config(modid = VitaGenesis.MODID, category = "overworld")
@Config.Comment({
    "The surface of 26.4 in place of the one of 1.7.10: ground, biomes and caves from the floor to the sky.",
    "Only chunks generated from now on have it: a chunk that existed before never changes, and the new ground",
    "leads over to it." })
public class OverworldConfig {

    @Config.Comment({
        "Generate the ground, biomes, water, caves and ore veins of 26.4 in dimension 0. Only in worlds of the default",
        "type, and with the dimension in layer.dimensions and in Below Core: the ground above and below 0 is one. The",
        "caves settings do not change what the ground of these chunks is. Biomes that 1.7.10 does not have need Et",
        "Futurum Chrono; without it, the most similar old biome takes their place. Trees and plants are those of 26.4",
        "too, except where a block is missing; ores are still the old ones." })
    @Config.DefaultBoolean(false)
    @Config.RequiresMcRestart
    public static boolean enabled;

    @Config.Comment({
        "Areas of the biomes that other mods add to the world (those in the lists of Forge for the climates). They take",
        "the place of a biome of the same climate, on the same ground, with their own surface and plants." })
    @Config.DefaultBoolean(true)
    @Config.RequiresMcRestart
    public static boolean modBiomes;

    @Config.Comment({
        "How much of the land of their climate the biomes of other mods get, times what their weights in the lists of",
        "Forge give them. More than 1 because mountains, beaches and rivers, where they are not, are more of the land",
        "than in 1.7.10: with 1.25 each has about the area that it had." })
    @Config.DefaultFloat(1.25F)
    @Config.RangeFloat(min = 0.0F, max = 10.0F)
    @Config.RequiresMcRestart
    public static float modBiomeShare;
}
