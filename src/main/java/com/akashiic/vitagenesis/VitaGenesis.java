package com.akashiic.vitagenesis;

import net.minecraftforge.common.MinecraftForge;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.vitagenesis.end.EndGeneration;
import com.akashiic.vitagenesis.feature.ExternalFeatures;
import com.akashiic.vitagenesis.layer.DeepLayer;
import com.akashiic.vitagenesis.layer.LayerConfig;
import com.akashiic.vitagenesis.layer.Ores;
import com.akashiic.vitagenesis.nether.NetherGeneration;
import com.akashiic.vitagenesis.overworld.OverworldGeneration;
import com.akashiic.vitagenesis.structure.DesertPyramid;
import com.akashiic.vitagenesis.structure.ExplorationMaps;
import com.akashiic.vitagenesis.structure.Structures;
import com.akashiic.vitagenesis.structure.WorldEvents;
import com.akashiic.vitagenesis.surface.OceanLife;
import com.akashiic.vitagenesis.surface.SurfacePlants;
import com.gtnewhorizon.gtnhlib.config.ConfigException;
import com.gtnewhorizon.gtnhlib.config.ConfigurationManager;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLServerAboutToStartEvent;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.event.FMLServerStoppedEvent;
import cpw.mods.fml.common.registry.GameRegistry;

/**
 * 1.18+ world generation backported to 1.7.10. This first part shapes the deep layer of Below Core: noise caves,
 * aquifers, carvers, ore veins, lush, dripstone, sulfur and ice caves, geodes and the smaller cave features, with the
 * blocks of Et Futurum; new chunks also get the plants and oceans of newer versions on the surface, and
 * the world its structures. Server side only: it adds no block, item or packet.
 */
@Mod(
    modid = VitaGenesis.MODID,
    name = "VitaGenesis",
    version = Tags.VERSION,
    acceptedMinecraftVersions = "[1.7.10]",
    acceptableRemoteVersions = "*",
    dependencies = "required-after:akashicbellow;after:etfuturum")
public class VitaGenesis {

    public static final String MODID = "vitagenesis";
    public static final Logger LOG = LogManager.getLogger("VitaGenesis");

    private final VitaGenerator generator = new VitaGenerator();
    private final LocateCommand locate = new LocateCommand(this.generator);

    /** Below Core API with deep generators. */
    static final int REQUIRED_BELLOW_API = 4;
    public static final String GENERATOR_ID = MODID + ":caves";

    static {
        try {
            ConfigurationManager.registerConfig(CaveConfig.class);
            ConfigurationManager.registerConfig(FeatureConfig.class);
            ConfigurationManager.registerConfig(LayerConfig.class);
            ConfigurationManager.registerConfig(SurfaceConfig.class);
            ConfigurationManager.registerConfig(StructureConfig.class);
            ConfigurationManager.registerConfig(NetherConfig.class);
            ConfigurationManager.registerConfig(OverworldConfig.class);
            ConfigurationManager.registerConfig(EndConfig.class);
        } catch (ConfigException e) {
            throw new IllegalStateException(e);
        }
    }

    @Mod.EventHandler
    public void preInit(cpw.mods.fml.common.event.FMLPreInitializationEvent event) {
        if (event.getSide()
            .isClient()) {
            String test = System.getProperty("vitagenesis.clienttest", "false");
            if (test.equals("structures")) com.akashiic.vitagenesis.client.StructureShots.register();
            else if (test.equals("overworld")) com.akashiic.vitagenesis.client.OverworldShots.register();
            else if (test.equals("true")) com.akashiic.vitagenesis.client.ClientSelfTest.register();
        }
        if (Boolean.getBoolean("vitagenesis.selftest")) com.akashiic.vitagenesis.selftest.SelfTest.registerFeatures();
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        int api;
        try {
            api = BellowAPI.apiVersion();
        } catch (NoSuchMethodError e) {
            api = 1;
        }
        if (api < REQUIRED_BELLOW_API) {
            throw new IllegalStateException(
                "VitaGenesis needs Below Core with deep generator API " + REQUIRED_BELLOW_API
                    + " or newer (found "
                    + api
                    + "): update Below Core");
        }
        CaveBlocks.resolve();
        HeldWater.resolve();
        DeepLayer.resolve();
        SurfacePlants.resolve();
        OceanLife.resolve();
        GameRegistry.registerWorldGenerator(new SurfacePlants(), SurfacePlants.WEIGHT);
        GameRegistry.registerWorldGenerator(new OceanLife(), OceanLife.WEIGHT);
        BellowAPI.registerGenerator(GENERATOR_ID, this.generator);
        WorldEvents.register(this.generator::features);
        NetherGeneration.register();
        OverworldGeneration.register(this.generator::shaper);
        EndGeneration.register();
        DesertPyramid.register();
        ExplorationMaps.register(this.generator::features);
        MinecraftForge.EVENT_BUS.register(this.locate);
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        this.generator.clearCaches();
        ExternalFeatures.clearWorlds();
        OceanLife.clearCaches();
        Structures.close();
    }

    @Mod.EventHandler
    public void serverAboutToStart(FMLServerAboutToStartEvent event) {
        // every mod registered its ores by now; before the first chunk of the world is generated
        Ores.resolve();
        ExternalFeatures.freeze();
        Structures.open(
            Loader.instance()
                .getConfigDir()
                .getAbsoluteFile()
                .getParentFile());
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(this.locate);
    }

    /** Headless verification: {@code -Dvitagenesis.selftest=true [-Dvitagenesis.selftest.exit=true]}. */
    @Mod.EventHandler
    public void serverStarted(FMLServerStartedEvent event) {
        if (Boolean.getBoolean("vitagenesis.selftest")) com.akashiic.vitagenesis.selftest.SelfTest.start();
    }
}
