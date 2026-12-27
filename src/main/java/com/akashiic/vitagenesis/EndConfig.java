package com.akashiic.vitagenesis;

import com.gtnewhorizon.gtnhlib.config.Config;

@Config(modid = VitaGenesis.MODID, category = "end")
@Config.Comment({ "The End of 26.4 in place of the one that Et Futurum Chrono or 1.7.10 makes.",
    "Only chunks generated from now on have it: a chunk that existed before never changes." })
public class EndConfig {

    @Config.Comment({
        "Terrain and biomes of 26.4, block by block: the main island and the outer ones. NOT FINISHED, only for tests: the",
        "outer islands have no chorus plants yet, and the small ones are missing. In a world with an older End the new",
        "chunks meet the old ones at a hard edge: begin with an End that has no chunks (without the folder DIM1). Needs Et",
        "Futurum Chrono with endDimensionProvider in experiments.cfg on; without it the End stays as it was, and the log",
        "tells why." })
    @Config.DefaultBoolean(false)
    @Config.RequiresMcRestart
    public static boolean enabled;
}
