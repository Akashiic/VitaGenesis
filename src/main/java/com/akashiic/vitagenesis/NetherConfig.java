package com.akashiic.vitagenesis;

import com.gtnewhorizon.gtnhlib.config.Config;

@Config(modid = VitaGenesis.MODID, category = "nether")
@Config.Comment({ "The Nether of 26.4 in place of the one of 1.7.10. Needs Et Futurum Chrono with its new Nether.",
    "Only chunks generated from now on have it: a chunk that existed before never changes." })
public class NetherConfig {

    @Config.Comment({
        "Terrain, caves, biomes, plants and ores of 26.4, block by block. Everything that makes the Nether of 1.7.10 is",
        "off then. In a world with an older Nether the new chunks meet the old ones at a hard edge: begin with a Nether",
        "that has no chunks (without the folder DIM-1). Without Et Futurum Chrono, or if it has the crimson or warped",
        "blocks off, the Nether stays as it was, and the log tells why." })
    @Config.DefaultBoolean(true)
    @Config.RequiresMcRestart
    public static boolean enabled;
}
