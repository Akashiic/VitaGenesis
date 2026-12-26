package com.akashiic.vitagenesis;

import com.gtnewhorizon.gtnhlib.config.Config;

@Config(modid = VitaGenesis.MODID, category = "nether")
@Config.Comment({ "The Nether of 26.4 in place of the one of 1.7.10. Needs Et Futurum Chrono with its new Nether.",
    "Only chunks generated from now on have it: a chunk that existed before never changes." })
public class NetherConfig {

    @Config.Comment({
        "Terrain, caves and biomes of 26.4, block by block. Everything that makes the Nether of 1.7.10 is off then.",
        "Not finished yet: without its plants, glowstone, ores and lava falls. Keep it off outside of tests." })
    @Config.DefaultBoolean(false)
    @Config.RequiresMcRestart
    public static boolean enabled;
}
