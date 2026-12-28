package com.akashiic.vitagenesis;

import com.gtnewhorizon.gtnhlib.config.Config;

@Config(modid = VitaGenesis.MODID, category = "overworld")
@Config.Comment({
    "The surface of 26.4 in place of the one of 1.7.10: ground, biomes and caves from the floor to the sky.",
    "Only chunks generated from now on have it: a chunk that existed before never changes, and the new ground",
    "leads over to it." })
public class OverworldConfig {

    @Config.Comment({
        "Generate the ground, biomes, water, caves and ore veins of 26.4 in dimension 0. Only in worlds of the types",
        "default, large biomes and amplified, and with the dimension in layer.dimensions and in Below Core: the ground above and below 0 is one. The",
        "caves settings do not change what the ground of these chunks is. Biomes that 1.7.10 does not have need Et",
        "Futurum Chrono; without it, the most similar old biome takes their place. What is under the ground is of",
        "26.4 too, with the switches of the features settings, and so are the trees and plants, except where a block is",
        "missing. Decide before the world is made: turned on later, only its new chunks have it." })
    @Config.DefaultBoolean(true)
    @Config.RequiresMcRestart
    public static boolean enabled;

    @Config.Comment({
        "Keep the ores of 1.7.10, with dirt, gravel and the stones of Et Futurum, from Y 0 up in the chunks with the",
        "new ground, and those of the deep layer below. Off, they have the ores of 26.4 at the heights where they are",
        "there: more iron and coal in mountains, copper, big veins. The ores of other mods stay the same either way." })
    @Config.DefaultBoolean(false)
    @Config.RequiresMcRestart
    public static boolean oldOres;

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
