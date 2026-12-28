package com.akashiic.vitagenesis.layer;

import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldType;

import com.akashiic.vitagenesis.VitaGenesis;
import com.gtnewhorizon.gtnhlib.config.Config;

@Config(modid = VitaGenesis.MODID, category = "layer")
@Config.Comment({
    "The deep layer itself (Y < 0): what it is made of, its bedrock floor and its ores. VitaGenesis generates",
    "the whole layer; Below Core only stores it. Changes apply to chunks generated afterwards." })
public class LayerConfig {

    @Config.Comment({ "Dimensions VitaGenesis generates the deep layer of. Below Core may give deep layers to more",
        "dimensions (general.dimensions, or a mod that claims its own): those with an underground of their own are",
        "left alone (Below Core's provisional layer, or the generator that claimed them). Read once per world:",
        "a change applies to chunks generated afterwards." })
    @Config.DefaultIntList({ 0 })
    public static int[] dimensions;

    @Config.Comment({ "Block that fills the deep layer, as modid:name[:meta].",
        "'auto' = etfuturum:deepslate when Et Futurum Requiem provides it, otherwise minecraft:stone.",
        "Ores replace only stone, Et Futurum's deepslate and tuff: in another fill block no ore is placed." })
    @Config.DefaultString("auto")
    public static String fillBlock;

    @Config.Comment("1.18 ores, tuff and gravel below Y 0 (the 1.18 overworld list; deepslate variants from Et Futurum).")
    @Config.DefaultBoolean(true)
    public static boolean ores;

    @Config.Comment({
        "For floors other than -64: scale the count of ores whose range starts at the bottom of the world",
        "so that their density per block stays the 1.18 one." })
    @Config.DefaultBoolean(true)
    public static boolean scaleBottomAnchoredCounts;

    @Config.Comment("Multiplier of every ore count, the modded ones included (expected value; fractions are stochastic).")
    @Config.DefaultDouble(1.0)
    @Config.RangeDouble(min = 0.0, max = 16.0)
    public static double oreCountMultiplier;

    @Config.Comment({
        "Ores of other mods below Y 0 that VitaGenesis knows for the TEOF 4.1 pack: every ore Et Futurum has a",
        "deepslate variant of (Ars Magica 2, Thaumcraft, AE2, Draconic Evolution, the metals, Mekanism's osmium), as",
        "dense per block as the mod that generates the most of it makes it above 0 (measured in the pack:",
        "docs/DESIGN.md). Ores of mods that are not installed are skipped. The list is built in, so updates of",
        "VitaGenesis bring its new values; change or add ores in extraOres." })
    @Config.DefaultBoolean(true)
    public static boolean packOres;

    @Config.Comment({
        "Ores of other mods below Y 0, one per line: ore;size;count;minY;maxY[;discardOnAir]. A line for an",
        "ore of the built-in list (same ore name) replaces it; count 0 removes it.",
        "  ore: an ore dictionary name (oreDraconium) or modid:name[:meta] of the ore as its mod generates it; in",
        "       deepslate it becomes Et Futurum's deepslate variant (modcompat.cfg: moddedDeepslateOres), if any.",
        "  size: 1.18 vein size (0..64); count: veins per chunk (fractions allowed);",
        "  minY/maxY: a height (-40) or a height above the floor (bottom+16); uniform between them.",
        "  discardOnAir: chance (0..1) to skip each block touching air (1.18 buried ores use 0.5..1). Default 0." })
    @Config.DefaultStringList({})
    public static String[] extraOres;

    /**
     * Whether VitaGenesis generates in a dimension: {@link #dimensions}, but not in a flat world, which has nothing but
     * its layers and villages.
     */
    public static boolean covers(World world) {
        if (dimensions == null || isFlat(world)) return false;
        for (int d : dimensions) if (d == world.provider.dimensionId) return true;
        return false;
    }

    /** The Nether and the End of a flat world are like those of the others. */
    public static boolean isFlat(World world) {
        return world.provider instanceof WorldProviderSurface && world.getWorldInfo()
            .getTerrainType() == WorldType.FLAT;
    }
}
