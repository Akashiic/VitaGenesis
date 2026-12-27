package com.akashiic.vitagenesis.structure;

import java.util.function.LongFunction;

import net.minecraft.entity.EntityList;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.gen.structure.MapGenNetherBridge;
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
import com.akashiic.vitagenesis.feature.CaveBiomes;
import com.akashiic.vitagenesis.feature.CaveFeatures;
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
        BastionVisits visits = BastionVisits.create();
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
            event.newGen = new SharedVillages();
    }

    /** The fortresses of 1.7.10 go to the places of 26.4. Those of another mod are not replaced. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void fortresses(InitMapGenEvent event) {
        if (event.type == InitMapGenEvent.EventType.NETHER_BRIDGE && event.newGen.getClass() == MapGenNetherBridge.class
            && Structures.enabled(StructureKind.FORTRESS)) event.newGen = new Fortresses();
    }

    /** No lakes in structures. */
    @SubscribeEvent
    public void populate(PopulateChunkEvent.Populate event) {
        if (event.type != EventType.LAKE && event.type != EventType.LAVA) return;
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
            if (event.type != EnumCreatureType.monster
                || Structures.at(world, null, event.x, event.y, event.z) != StructureKind.PILLAGER_OUTPOST) return;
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
