package com.akashiic.vitagenesis;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.akashiic.vitagenesis.layer.DeepLayer;

import cpw.mods.fml.common.registry.GameRegistry;

/**
 * Blocks of the cave generator, resolved by registry name after every mod registered its blocks. Et Futurum Requiem
 * provides the 1.17+ blocks; a feature whose blocks are missing (an EFR option turned off) is disabled and logged.
 */
public final class CaveBlocks {

    /** Iron vein ore: Et Futurum's deepslate iron ore, or plain iron ore. */
    public static Block ironOre = Blocks.iron_ore;
    /** Raw iron block ({@code etfuturum:raw_ore_block:1}); null: the vein places ore instead. */
    public static Block rawOreBlock;
    public static final int RAW_IRON_META = 1;
    public static Block tuff;
    public static Block deepslate;
    /** Granite, diorite and andesite. */
    public static Block efrStone;

    public static Block calcite;
    public static Block smoothBasalt;
    public static Block amethystBlock;
    public static Block buddingAmethyst;
    /** Small (meta < 6) and medium (meta >= 6) amethyst buds; the low 3 bits of the meta are the facing. */
    public static Block amethystCluster1;
    /** Large bud (meta < 6) and amethyst cluster (meta >= 6). */
    public static Block amethystCluster2;

    public static Block dripstoneBlock;
    /** Metas 0..4: pointing down (tip, frustum, middle, base, tip merge); 5..9: pointing up. */
    public static Block pointedDripstone;

    /** Shortest dripstone column whose root is a base: 4 in Et Futurum Requiem, 3 as in 1.18 in Et Futurum Chrono. */
    public static int dripstoneBaseFrom = 4;

    public static Block sulfur;
    public static Block cinnabar;
    /** Same metadata as {@link #pointedDripstone}. */
    public static Block sulfurSpike;
    /** Has a tile entity; meta 1: under water. */
    public static Block potentSulfur;
    /** Same metadata as {@link #pointedDripstone}. */
    public static Block icicle;
    public static Block brittleIce;
    /** Meta: the ForgeDirection it points to. */
    public static Block iceCrystal;

    /** Meta 0 azalea leaves, 1 flowering ones. */
    public static Block azaleaLeaves;
    public static Block rootedDirt;
    public static Block hangingRoots;
    public static Block bone;
    public static Block powderSnow;
    public static Block mud;
    public static Block grassPath;
    public static Block coarseDirt;

    public static Block mossBlock;
    public static Block mossCarpet;
    /** Meta 0 azalea, 1 flowering azalea. */
    public static Block azalea;
    /** Tip of a cave vine (has a tile entity); meta 1 bears glow berries. */
    public static Block caveVine;
    public static Block caveVinePlant;
    public static Block sporeBlossom;
    /** Meta: horizontal direction (0..3), + 8 on the upper half. */
    public static Block smallDripleaf;
    /** Meta: horizontal direction (0..3). */
    public static Block bigDripleaf;
    public static Block bigDripleafStem;
    public static Block glowLichen;
    public static Block magma;

    public static Block sculk;
    /** Has a tile entity with its faces. */
    public static Block sculkVein;
    public static Block sculkSensor;
    public static Block sculkShrieker;
    public static Block sculkCatalyst;
    public static Block reinforcedDeepslate;
    public static Block trialSpawner;
    public static Block vault;
    public static Block blackstone;
    public static Block cobbledDeepslate;
    public static Block polishedDeepslate;
    public static Block deepslateBricks;

    public static boolean geodes;
    public static boolean dripstone;
    public static boolean lush;
    public static boolean sulfurCaves;
    public static boolean iceCaves;
    public static boolean dripleaf;
    public static boolean deepDark;

    private CaveBlocks() {}

    public static void resolve() {
        Block deepIron = efr("deepslate_iron_ore");
        ironOre = deepIron != null ? deepIron : Blocks.iron_ore;
        rawOreBlock = efr("raw_ore_block");
        tuff = efr("tuff");
        deepslate = efr("deepslate");
        efrStone = efr("stone");
        calcite = efr("calcite");
        smoothBasalt = efr("smooth_basalt");
        amethystBlock = efr("amethyst_block");
        buddingAmethyst = efr("budding_amethyst");
        amethystCluster1 = efr("amethyst_cluster_1");
        amethystCluster2 = efr("amethyst_cluster_2");
        dripstoneBlock = efr("dripstone_block");
        pointedDripstone = efr("pointed_dripstone");
        dripstoneBaseFrom = pointedDripstone != null && "BaseSpeleothem".equals(
            pointedDripstone.getClass()
                .getSuperclass()
                .getSimpleName()) ? 3 : 4;
        sulfur = efr("sulfur");
        cinnabar = efr("cinnabar");
        sulfurSpike = efr("sulfur_spike");
        potentSulfur = efr("potent_sulfur");
        icicle = efr("icicle");
        brittleIce = efr("brittle_ice");
        iceCrystal = efr("ice_crystal");
        azaleaLeaves = efr("azalea_leaves");
        rootedDirt = efr("rooted_dirt");
        hangingRoots = efr("hanging_roots");
        bone = efr("bone");
        powderSnow = efr("powder_snow");
        mud = efr("mud");
        grassPath = efr("grass_path");
        coarseDirt = efr("coarse_dirt");
        mossBlock = efr("moss_block");
        mossCarpet = efr("moss_carpet");
        azalea = efr("azalea");
        caveVine = efr("cave_vine");
        caveVinePlant = efr("cave_vine_plant");
        sporeBlossom = efr("spore_blossom");
        smallDripleaf = efr("small_dripleaf");
        bigDripleaf = efr("big_dripleaf");
        bigDripleafStem = efr("big_dripleaf_stem");
        glowLichen = efr("glow_lichen");
        magma = efr("magma");
        sculk = efr("sculk");
        sculkVein = efr("sculk_vein");
        sculkSensor = efr("sculk_sensor");
        sculkShrieker = efr("sculk_shrieker");
        sculkCatalyst = efr("sculk_catalyst");
        reinforcedDeepslate = efr("reinforced_deepslate");
        trialSpawner = efr("trial_spawner");
        vault = efr("vault");
        blackstone = efr("blackstone");
        cobbledDeepslate = efr("cobbled_deepslate");
        polishedDeepslate = efr("polished_deepslate");
        deepslateBricks = efr("deepslate_bricks");

        geodes = all(amethystBlock, buddingAmethyst, calcite, smoothBasalt);
        dripstone = all(dripstoneBlock, pointedDripstone);
        lush = all(mossBlock);
        sulfurCaves = all(sulfur, cinnabar, sulfurSpike, potentSulfur);
        iceCaves = all(icicle, brittleIce, iceCrystal, calcite);
        dripleaf = all(smallDripleaf, bigDripleaf, bigDripleafStem);
        deepDark = all(sculk, sculkVein, sculkSensor, sculkShrieker, sculkCatalyst);

        List<String> missing = new ArrayList<>();
        if (!geodes) missing.add("geodes (amethyst, calcite, smooth basalt)");
        if (!dripstone) missing.add("dripstone caves (EFR experiments: enableDripstone)");
        if (!lush) missing.add("lush caves (EFR experiments: enableMossAzalea)");
        if (glowLichen == null) missing.add("glow lichen");
        if (magma == null) missing.add("underwater magma");
        if (!sulfurCaves) missing.add("sulfur caves (Et Futurum Chrono: enableSulfur, enableCinnabar)");
        if (!iceCaves) missing.add("ice caves (Et Futurum Chrono: enableIceCaveBlocks)");
        if (!dripleaf) missing.add("dripleaves (Et Futurum Chrono)");
        if (sporeBlossom == null) missing.add("spore blossoms (Et Futurum Chrono)");
        if (!deepDark) missing.add("deep dark (Et Futurum Chrono: sculk blocks)");
        VitaGenesis.LOG.info(
            "Cave blocks: iron vein ore={}, raw iron={}, tuff={}, cave vines={}, azalea={}",
            Block.blockRegistry.getNameForObject(ironOre),
            rawOreBlock != null,
            tuff != null,
            caveVine != null && caveVinePlant != null,
            azalea != null);
        if (!missing.isEmpty()) VitaGenesis.LOG.warn("Disabled for lack of Et Futurum blocks: {}", missing);
    }

    private static Block efr(String name) {
        return GameRegistry.findBlock("etfuturum", name);
    }

    private static boolean all(Block... blocks) {
        for (Block b : blocks) {
            if (b == null) return false;
        }
        return true;
    }

    /**
     * Overworld base stone (1.18 {@code #base_stone_overworld}): stone and Et Futurum's stones, deepslate and tuff, and
     * the block the deep layer is filled with. Not what is built of them, which Et Futurum has as other metadata of the
     * same blocks: polished stones, polished tuff and tuff bricks.
     */
    public static boolean isBaseStone(Block b, int meta) {
        if (b == Blocks.stone) return true;
        if (b == null) return false;
        if (b == tuff) return meta == 0;
        // granite, diorite and andesite are 1, 3 and 5, each before its polished form
        if (b == efrStone) return (meta & 1) == 1;
        return b == deepslate || b == DeepLayer.fill;
    }
}
