package com.akashiic.vitagenesis.structure;

import java.util.function.LongFunction;

import net.minecraft.entity.EntityList;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.gen.structure.MapGenMineshaft;
import net.minecraft.world.gen.structure.MapGenNetherBridge;
import net.minecraft.world.gen.structure.MapGenScatteredFeature;
import net.minecraft.world.gen.structure.MapGenStronghold;
import net.minecraft.world.gen.structure.MapGenVillage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.InitMapGenEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent.Populate.EventType;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.vitagenesis.CaveConfig;
import com.akashiic.vitagenesis.StructureConfig;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.feature.CaveBiomes;
import com.akashiic.vitagenesis.feature.CaveFeatures;
import com.akashiic.vitagenesis.overworld.OverworldGeneration;
import com.akashiic.vitagenesis.overworld.OverworldGenerator;
import com.akashiic.vitagenesis.surface.NewChunks;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Builds the structures above 0 into new chunks, and decides which creatures spawn in structures and cave biomes. */
public final class WorldEvents {

    private static final int SULFUR_CUBE_WEIGHT = 100;

    private final LongFunction<CaveFeatures> features;

    private WorldEvents(LongFunction<CaveFeatures> features) {
        this.features = features;
    }

    /** @param features the cave features by world seed */
    public static void register(LongFunction<CaveFeatures> features) {
        WorldEvents events = new WorldEvents(features);
        MinecraftForge.EVENT_BUS.register(events);
        MinecraftForge.TERRAIN_GEN_BUS.register(events);
        StructureVisits visits = StructureVisits.create();
        if (visits == null) return;
        MinecraftForge.EVENT_BUS.register(visits);
        FMLCommonHandler.instance()
            .bus()
            .register(visits);
    }

    /** Before the other mods see the chunk. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void chunkLoaded(ChunkEvent.Load event) {
        if (!event.world.isRemote) Structures.loaded(event.getChunk());
    }

    /**
     * The generator of the villages of 1.7.10 leaves places to those of the current version. That of another mod is not
     * replaced, and its worlds get no new villages.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void villages(InitMapGenEvent event) {
        if (event.type == InitMapGenEvent.EventType.VILLAGE && event.newGen.getClass() == MapGenVillage.class)
            event.newGen = OverworldGeneration.building() == null ? new SharedVillages()
                : new GroundVillages(OverworldGeneration.building());
    }

    /**
     * Where the ground is that of 26.4 the structures of 1.7.10 leave the old chunks alone and are at the places of
     * 26.4. Those of another mod are not replaced.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onGround(InitMapGenEvent event) {
        World world = OverworldGeneration.building();
        if (world == null) return;
        Class<?> generator = event.newGen.getClass();
        // Not a switch: its table is made once, and would fail on types that other mods add later.
        if (event.type == InitMapGenEvent.EventType.STRONGHOLD) {
            if (generator == MapGenStronghold.class) event.newGen = new Strongholds(world);
            else keep(event);
        } else if (event.type == InitMapGenEvent.EventType.MINESHAFT) {
            if (generator == MapGenMineshaft.class || Mineshafts.isMesa(generator))
                event.newGen = new Mineshafts(world, Mineshafts.isMesa(generator));
            else keep(event);
        } else if (event.type == InitMapGenEvent.EventType.SCATTERED_FEATURE) {
            if (generator == MapGenScatteredFeature.class) event.newGen = new Temples(world);
            else keep(event);
        }
    }

    private static void keep(InitMapGenEvent event) {
        VitaGenesis.LOG.info(
            "Another mod generates {} in the overworld: they stay as they are, also next to old chunks ({})",
            event.type,
            event.newGen);
    }

    /** The fortresses of 1.7.10 go to the places of 26.4. Those of another mod are not replaced. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void fortresses(InitMapGenEvent event) {
        if (event.type == InitMapGenEvent.EventType.NETHER_BRIDGE && event.newGen.getClass() == MapGenNetherBridge.class
            && Structures.enabled(StructureKind.FORTRESS)) event.newGen = new Fortresses();
    }

    /** No lakes of 1.7.10 in structures. Those of 26.4 look for themselves. */
    @SubscribeEvent
    public void populate(PopulateChunkEvent.Populate event) {
        if (event.type != EventType.LAKE && event.type != EventType.LAVA) return;
        // an answer here would count as that of another mod
        OverworldGenerator generator = OverworldGeneration.generator(event.world);
        if (generator != null && !generator.isOld(event.chunkX, event.chunkZ)) return;
        int x = (event.chunkX << 4) + 8;
        int z = (event.chunkZ << 4) + 8;
        // a lake may reach 8 blocks further
        if (Structures.touches(event.world, x - 8, z - 8, x + 23, z + 23)) event.setResult(Event.Result.DENY);
    }

    /** After the mods that add their creatures. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void spawns(WorldEvent.PotentialSpawns event) {
        World world = event.world;
        if (world.isRemote || !StructureConfig.spawns) return;
        if (event.y >= 0) {
            StructureKind kind = Structures.at(world, null, event.x, event.y, event.z);
            // on the ground of 26.4 they reach above 0
            if (kind == StructureKind.ANCIENT_CITY || kind == StructureKind.TRIAL_CHAMBERS) event.setCanceled(true);
            if (event.type != EnumCreatureType.monster || kind != StructureKind.PILLAGER_OUTPOST) return;
            event.list.clear();
            add(event, "pillager", 1, 1, 1);
            return;
        }
        if (!CaveConfig.enabled || !NewChunks.applies(world) || !BellowAPI.hasDeepLayers(world)) return;
        CaveFeatures caves = this.features.apply(world.getSeed());
        int biome = caves.caveBiome(world, event.x, event.y, event.z);
        if (biome == CaveBiomes.DEEP_DARK || Structures.at(world, caves, event.x, event.y, event.z) != null) {
            event.setCanceled(true);
        } else if (biome == CaveBiomes.SULFUR && event.type == EnumCreatureType.monster) {
            add(event, "sulfur_cube", SULFUR_CUBE_WEIGHT, 2, 4);
        }
    }

    @SuppressWarnings("unchecked")
    private static void add(WorldEvent.PotentialSpawns event, String entity, int weight, int min, int max) {
        String name = BlockWriter.entityName(entity);
        if (name == null) return;
        event.list.add(
            new BiomeGenBase.SpawnListEntry((Class<?>) EntityList.stringToClassMapping.get(name), weight, min, max));
    }
}
