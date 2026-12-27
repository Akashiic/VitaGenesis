package com.akashiic.vitagenesis.end;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.function.Function;

import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraft.world.chunk.IChunkProvider;

import com.akashiic.vitagenesis.EndConfig;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.end.biome.EndBiomes;

/**
 * Hands the End of VitaGenesis to Et Futurum Chrono, which has the provider of the dimension and the biomes. By
 * reflection: Et Futurum Requiem, without that API, still works for the rest of the mod.
 */
public final class EndGeneration {

    private static final String API = "ganymedes01.etfuturum.api.EndAPI";

    /** By the constants of {@link EndBiomes}. */
    private static final BiomeGenBase[] BIOMES = new BiomeGenBase[EndBiomes.COUNT];

    private static boolean active;

    private EndGeneration() {}

    public static void register() {
        if (!EndConfig.enabled) return;
        try {
            Class<?> api = Class.forName(API);
            if (!EndFight.resolve()) {
                off("this Et Futurum Chrono has no EndFightAPI, update it");
                return;
            }
            Method biome = api.getMethod("getBiome", String.class);
            for (byte i = 0; i < BIOMES.length; i++) {
                BIOMES[i] = (BiomeGenBase) biome.invoke(null, EndBiomes.name(i));
            }
            Function<World, IChunkProvider> generator = EndGenerator::new;
            Function<World, WorldChunkManager> manager = EndChunkManager::new;
            // refuses, with the reason in the log, if one of the biomes is null
            active = (Boolean) api.getMethod("registerGenerator", String.class, Function.class, Function.class)
                .invoke(null, VitaGenesis.MODID, generator, manager);
            if (active) EndChunks.register();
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
        VitaGenesis.LOG.warn("The End stays as it was, although end.enabled is on: {}", reason);
    }

    /** Whether the End of this server comes from VitaGenesis. */
    public static boolean isActive() {
        return active;
    }

    /** @param biome one of the constants of {@link EndBiomes} */
    public static BiomeGenBase biome(byte biome) {
        return BIOMES[biome];
    }
}
