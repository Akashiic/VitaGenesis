package com.akashiic.vitagenesis.overworld;

import java.util.Arrays;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.ChunkProviderGenerate;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;

import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.OverworldConfig;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.feature.FluidActivation;
import com.akashiic.vitagenesis.overworld.blend.OldTerrain;
import com.akashiic.vitagenesis.overworld.decor.SurfaceBlocks;
import com.akashiic.vitagenesis.overworld.noise.WorldShape;
import com.akashiic.vitagenesis.overworld.terrain.OverworldTerrainGenerator;
import com.akashiic.vitagenesis.structure.OverworldGround;
import com.akashiic.vitagenesis.structure.Structures;
import com.akashiic.vitagenesis.surface.NewChunks;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Gives the overworld the generator of 26.4 if {@link OverworldConfig} says so. */
public final class OverworldGeneration {

    /** The structures that shape the ground of a chunk. */
    public interface Shapers {

        /** @return null if there are none */
        OverworldTerrainGenerator.Shaper of(WorldServer world, int chunkX, int chunkZ);
    }

    /** In the data of a chunk: its fluids that have to move once everything around is there. */
    private static final String FLOWING = "W";

    /** The world whose generator is being made: it asks for those of the structures before it is there. */
    private static World building;

    private final Shapers shapers;
    /** The new world that is still to get its bonus chest, or null. */
    private WorldServer bonusChest;

    private OverworldGeneration(Shapers shapers) {
        this.shapers = shapers;
    }

    /** In postInit, after the blocks are resolved. */
    public static void register(Shapers shapers) {
        OldTerrain.register();
        if (!OverworldConfig.enabled) return;
        OverworldBlocks.resolve();
        SurfaceBlocks.resolve();
        OverworldGeneration generation = new OverworldGeneration(shapers);
        MinecraftForge.EVENT_BUS.register(generation);
        FMLCommonHandler.instance()
            .bus()
            .register(generation);
        OverworldEvents.register();
    }

    /** After the mods and structures that build into the chunk on this event. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onChunkLoad(ChunkEvent.Load event) {
        OverworldGenerator generator = generator(event.world);
        if (generator != null) generator.decoration()
            .loaded(event.getChunk());
    }

    @SubscribeEvent
    public void onTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        OverworldGenerator generator = generator(event.world);
        if (generator == null) return;
        if (event.world == this.bonusChest) {
            this.bonusChest = null;
            OverworldSpawn.addBonusChest((WorldServer) event.world);
        }
        generator.decoration()
            .tick();
    }

    /** A new world looks for its spawn before it is loaded. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onCreateSpawn(WorldEvent.CreateSpawnPosition event) {
        this.replace(event.world);
    }

    /** After the mods that have a spawn of their own. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onFindSpawn(WorldEvent.CreateSpawnPosition event) {
        OverworldGenerator generator = generator(event.world);
        if (generator == null) return;
        OverworldSpawn.set((WorldServer) event.world, generator);
        if (event.settings.isBonusChestEnabled()) this.bonusChest = (WorldServer) event.world;
        event.setCanceled(true);
    }

    /** Before the other mods see the world. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLoad(WorldEvent.Load event) {
        this.replace(event.world);
    }

    private void replace(World loaded) {
        if (!(loaded instanceof WorldServer world) || world.provider.dimensionId != 0 || isActive(world)) return;
        IChunkProvider provider = unwrap(world.theChunkProviderServer.currentChunkProvider);
        WorldType type = world.getWorldInfo()
            .getTerrainType();
        WorldShape shape = WorldShape.of(type);
        if (shape == null) {
            off("the type of the world is " + type.getWorldTypeName());
        } else if (provider == null || provider.getClass() != ChunkProviderGenerate.class
            || world.provider.worldChunkMgr.getClass() != WorldChunkManager.class) {
                off("another mod generates it: " + provider + " with " + world.provider.worldChunkMgr);
            } else if (!NewChunks.applies(world)) {
                off("dimension 0 is not in layer.dimensions, or has no deep layer in Below Core");
            } else {
                WorldBiomes.resolve();
                OverworldChunkManager manager = new OverworldChunkManager(world.getSeed(), shape);
                world.provider.worldChunkMgr = manager;
                building = world;
                try {
                    world.theChunkProviderServer.currentChunkProvider = new OverworldGenerator(
                        world,
                        manager,
                        this.shapers);
                } finally {
                    building = null;
                }
                announce(world);
                VitaGenesis.LOG.info("New chunks of the overworld have the ground and the biomes of 26.4");
            }
    }

    /**
     * Crucible (and the other servers that come from Cauldron) puts the generator of a world of the game into one of
     * Bukkit, which only passes everything on. The one of a plugin has nothing in it and stays.
     */
    private static IChunkProvider unwrap(IChunkProvider provider) {
        if (provider == null) return null;
        try {
            return (IChunkProvider) provider.getClass()
                .getMethod("getForgeChunkProvider")
                .invoke(provider);
        } catch (NoSuchMethodException e) {
            return provider;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Et Futurum Chrono has generators for the old ground: deepslate, stones, geodes, dripstone and others, and some
     * structures.
     */
    private static void announce(World world) {
        try {
            Class<?> api = Class.forName("ganymedes01.etfuturum.api.OverworldAPI");
            api.getMethod("setGenerated", World.class, boolean.class)
                .invoke(null, world, !OverworldConfig.oldOres);
            Structures.replace(api, world);
        } catch (ReflectiveOperationException | LinkageError e) {
            VitaGenesis.LOG.warn(
                "This Et Futurum does not know about the ground of 26.4 (or there is none): what it generates itself, "
                    + "like deepslate and stones above 0, comes on top. Et Futurum Chrono with OverworldAPI 2 does not");
        }
    }

    private static void off(String reason) {
        VitaGenesis.LOG.warn("The overworld stays as it was, although overworld.enabled is on: {}", reason);
    }

    /** The world that is getting the ground of 26.4 just now, or null: for the events of its generator. */
    public static World building() {
        return building;
    }

    /** Whether new chunks of a world come from {@link OverworldGenerator}. */
    public static boolean isActive(World world) {
        return generator(world) != null;
    }

    /** The ground that new chunks of a world will have, or null if it is not that of 26.4. */
    public static OverworldGround ground(World world) {
        OverworldGenerator generator = generator(world);
        return generator == null ? null : generator.ground;
    }

    /** The generator of a world, or null if its new chunks are not of 26.4. */
    public static OverworldGenerator generator(World world) {
        return world instanceof WorldServer server && server.theChunkProviderServer != null
            && server.theChunkProviderServer.currentChunkProvider instanceof OverworldGenerator generator ? generator
                : null;
    }

    /**
     * Makes the deep layer of a new chunk, which is one with the ground above it.
     *
     * @param data what is saved with the chunk
     * @return false if the ground of the chunk is not from here
     */
    public static boolean fillDeep(Chunk chunk, NBTTagCompound data) {
        OverworldGenerator generator = generator(chunk.worldObj);
        int[] flowing = generator == null ? null : generator.fillDeep(chunk, data);
        if (flowing == null) return false;
        if (flowing.length > 0) data.setIntArray(FLOWING, flowing);
        return true;
    }

    /** After everything below the surface of a chunk is placed: its trees and plants may come. */
    public static void undergroundDone(Chunk chunk) {
        OverworldGenerator generator = generator(chunk.worldObj);
        if (generator != null) generator.decoration()
            .undergroundDone(chunk);
    }

    /** Whether the plants of a column come from {@link OverworldGenerator}: it is active, in a biome of 26.4. */
    public static boolean hasPlants(World world, int x, int z) {
        return isActive(world) && WorldBiomes.official(world.getBiomeGenForCoords(x, z).biomeID) != null;
    }

    /** Adds a fluid above 0 to those that {@link #startFluids} lets go. */
    public static void addFluid(NBTTagCompound data, int x, int y, int z) {
        int[] flowing = data.getIntArray(FLOWING);
        flowing = Arrays.copyOf(flowing, flowing.length + 1);
        flowing[flowing.length - 1] = OverworldGenerator.position(x & 15, y, z & 15);
        data.setIntArray(FLOWING, flowing);
    }

    /** Lets the fluids of a new chunk go, once the chunks around it are there. */
    public static void startFluids(WorldServer world, Chunk chunk, NBTTagCompound data) {
        if (!data.hasKey(FLOWING)) return;
        int[] flowing = data.getIntArray(FLOWING);
        data.removeTag(FLOWING);
        chunk.setChunkModified();
        for (int position : flowing) {
            int x = chunk.xPosition << 4 | position >> 4 & 15;
            int y = position >> 8;
            int z = chunk.zPosition << 4 | position & 15;
            Block block = world.getBlock(x, y, z);
            if (block == CaveBlocks.magma) FluidActivation.startBubbles(world, x, y, z);
            if (block != Blocks.water && block != Blocks.lava) continue;
            block.onNeighborBlockChange(world, x, y, z, Blocks.air);
        }
    }
}
