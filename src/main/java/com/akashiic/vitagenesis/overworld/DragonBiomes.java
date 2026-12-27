package com.akashiic.vitagenesis.overworld;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeManager.BiomeType;
import net.minecraftforge.common.MinecraftForge;

import cpw.mods.fml.common.eventhandler.Event;

/**
 * What mods tell DragonAPI about their biomes and Forge does not know: the rare ones (the Luminous Cliffs of
 * ChromatiCraft), and what the rivers and beaches in a biome are. DragonAPI brings it into the layers of the old
 * generator, which are not used here.
 */
final class DragonBiomes {

    private static final String PACKAGE = "Reika.DragonAPI.";
    /** The rare biomes of 1.7.10 have numbers from 1 to this in each climate. */
    static final int VARIANTS = 15;

    private final Class<?> registry;
    private final Class<?> category;
    private final Method biomeId;
    private final Constructor<?> riverEvent;
    private final Field river;
    private final Constructor<?> beachEvent;
    private final Field beach;

    private DragonBiomes() throws ReflectiveOperationException {
        this.registry = Class.forName(PACKAGE + "Auxiliary.SpecialBiomePlacementRegistry");
        this.category = Class.forName(PACKAGE + "Auxiliary.SpecialBiomePlacementRegistry$Category");
        this.biomeId = this.registry.getMethod("getBiomeID", this.category, int.class);
        Class<?> riverClass = Class.forName(PACKAGE + "Instantiable.Event.GenLayerRiverEvent");
        this.riverEvent = riverClass.getConstructor(int.class, boolean.class);
        this.river = riverClass.getField("riverBiomeID");
        Class<?> beachClass = Class.forName(PACKAGE + "Instantiable.Event.GenLayerBeachEvent");
        this.beachEvent = beachClass.getConstructor(BiomeGenBase.class, int.class);
        this.beach = beachClass.getField("beachIDToPlace");
    }

    /** @return null without DragonAPI */
    static DragonBiomes find() {
        try {
            Class.forName(PACKAGE + "Auxiliary.SpecialBiomePlacementRegistry");
        } catch (ClassNotFoundException e) {
            return null;
        }
        try {
            return new DragonBiomes();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("This version of DragonAPI is not known", e);
        }
    }

    /** The rare biomes of a climate, one for each number that has one. */
    List<BiomeGenBase> rare(BiomeType climate) {
        List<BiomeGenBase> found = new ArrayList<>();
        String name = category(climate);
        if (name == null) return found;
        try {
            Object registry = this.registry.getField("instance")
                .get(null);
            Object category = this.category.getField(name)
                .get(null);
            for (int variant = 1; variant <= VARIANTS; variant++) {
                BiomeGenBase biome = biome((int) this.biomeId.invoke(registry, category, variant));
                // without one of a mod it is a jungle or the like, which 26.4 puts where it wants
                if (biome != null && WorldBiomes.official(biome.biomeID) == null) found.add(biome);
            }
        } catch (ReflectiveOperationException e) {
            throw failed(e);
        }
        return found;
    }

    private static String category(BiomeType climate) {
        switch (climate) {
            case WARM:
                return "WARM";
            case COOL:
                return "COOL";
            case ICY:
                return "COLD";
            default:
                return null;
        }
    }

    /** What a river is where this biome would be, or null for a usual river. */
    BiomeGenBase river(BiomeGenBase biome) {
        try {
            Event event = (Event) this.riverEvent.newInstance(biome.biomeID, true);
            MinecraftForge.EVENT_BUS.post(event);
            if (event.getResult() == Event.Result.DENY) return biome;
            return unless(this.river.getInt(event), BiomeGenBase.river);
        } catch (ReflectiveOperationException e) {
            throw failed(e);
        }
    }

    /** What a beach is where this biome would be, or null for a usual beach. */
    BiomeGenBase beach(BiomeGenBase biome) {
        try {
            Event event = (Event) this.beachEvent.newInstance(biome, BiomeGenBase.beach.biomeID);
            MinecraftForge.EVENT_BUS.post(event);
            return unless(this.beach.getInt(event), BiomeGenBase.beach);
        } catch (ReflectiveOperationException e) {
            throw failed(e);
        }
    }

    private static BiomeGenBase unless(int id, BiomeGenBase usual) {
        return id == usual.biomeID ? null : biome(id);
    }

    private static BiomeGenBase biome(int id) {
        return id < 0 || id >= BiomeGenBase.getBiomeGenArray().length ? null : BiomeGenBase.getBiomeGenArray()[id];
    }

    private static IllegalStateException failed(ReflectiveOperationException e) {
        return new IllegalStateException(e instanceof InvocationTargetException ? e.getCause() : e);
    }
}
