package com.akashiic.vitagenesis.nether;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Random;
import java.util.function.Function;

import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraft.world.gen.ChunkProviderHell;

import com.akashiic.vitagenesis.NetherConfig;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.nether.biome.NetherBiomes;
import com.akashiic.vitagenesis.nether.decor.DecorBlocks;
import com.akashiic.vitagenesis.nether.decor.DecorationEvents;

/**
 * Hands the Nether of VitaGenesis to Et Futurum Chrono, which has the provider of the dimension and the biomes. By
 * reflection: Et Futurum Requiem, without that API, still works for the rest of the mod.
 */
public final class NetherGeneration {

    private static final String API = "ganymedes01.etfuturum.api.NetherAPI";

    /** By the constants of {@link NetherBiomes}. */
    private static final BiomeGenBase[] BIOMES = new BiomeGenBase[NetherBiomes.COUNT];

    private static boolean active;
    /** Null with a version of Et Futurum Chrono that does not have it. */
    private static Method animals;

    private NetherGeneration() {}

    public static void register() {
        if (!NetherConfig.enabled) return;
        List<String> missing = DecorBlocks.resolve();
        if (!missing.isEmpty()) {
            off("these blocks of Et Futurum Chrono are missing or disabled: " + missing);
            return;
        }
        try {
            Class<?> api = Class.forName(API);
            Method biome = api.getMethod("getBiome", String.class);
            BIOMES[NetherBiomes.NETHER_WASTES] = (BiomeGenBase) biome.invoke(null, "nether_wastes");
            BIOMES[NetherBiomes.SOUL_SAND_VALLEY] = (BiomeGenBase) biome.invoke(null, "soul_sand_valley");
            BIOMES[NetherBiomes.CRIMSON_FOREST] = (BiomeGenBase) biome.invoke(null, "crimson_forest");
            BIOMES[NetherBiomes.WARPED_FOREST] = (BiomeGenBase) biome.invoke(null, "warped_forest");
            BIOMES[NetherBiomes.BASALT_DELTAS] = (BiomeGenBase) biome.invoke(null, "basalt_deltas");
            Function<World, ChunkProviderHell> generator = NetherGenerator::new;
            Function<World, WorldChunkManager> manager = NetherChunkManager::new;
            // refuses, with the reason in the log, if one of the biomes is null
            active = (Boolean) api.getMethod("registerGenerator", String.class, Function.class, Function.class)
                .invoke(null, VitaGenesis.MODID, generator, manager);
            if (active) {
                DecorationEvents.register(NetherGenerator::decoration);
                if (api.getField("VERSION")
                    .getInt(null) >= 2) {
                    animals = api
                        .getMethod("spawnInNewChunk", WorldServer.class, int.class, int.class, Random.class);
                }
            }
            else off("Et Futurum Chrono refused it, see above");
        } catch (ClassNotFoundException e) {
            off("it needs Et Futurum Chrono with " + API);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void off(String reason) {
        VitaGenesis.LOG.error("The Nether stays as it was, although nether.enabled is on: {}", reason);
    }

    /** Whether the Nether of this server comes from VitaGenesis. */
    public static boolean isActive() {
        return active;
    }

    /** @param biome one of the constants of {@link NetherBiomes} */
    public static BiomeGenBase biome(byte biome) {
        return BIOMES[biome];
    }

    /** The last step of a new chunk: its striders. */
    public static void spawnAnimals(WorldServer world, int chunkX, int chunkZ, Random random) {
        if (animals == null) return;
        try {
            animals.invoke(null, world, chunkX, chunkZ, random);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
