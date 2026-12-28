package com.akashiic.vitagenesis.structure;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.api.IDeepChunk;
import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.CaveConfig;
import com.akashiic.vitagenesis.StructureConfig;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.feature.CaveFeatures;
import com.akashiic.vitagenesis.layer.LayerConfig;
import com.akashiic.vitagenesis.overworld.OverworldGeneration;
import com.akashiic.vitagenesis.overworld.terrain.OverworldTerrainGenerator;

/** The structures of the running server: opens the files of the game, and finds the structures of each world. */
public final class Structures {

    private static final String FOLDER = "vitagenesis";

    private static GameData data;
    private static BlockWriter writer;
    private static final Map<Integer, DeepStructures> DEEP = new HashMap<>();
    private static final Map<Integer, SurfaceStructures> SURFACE = new HashMap<>();

    /** Dimensions whose generator of villages leaves places to the new ones. */
    private static final Set<Integer> SHARED_VILLAGES = new HashSet<>();

    /** The generators of the Nether that know their own terrain. */
    private static final Map<Integer, NetherTerrain> TERRAIN = new HashMap<>();

    /** The generators of the End that know their own terrain. */
    private static final Map<Integer, EndTerrain> END_TERRAIN = new HashMap<>();

    private static final Map<Integer, OldStructures> OLD = new HashMap<>();

    /** Gets the fluids that are placed, and the magma under water. */
    public interface Flow {

        void at(int x, int y, int z);
    }

    /** Whether Et Futurum Chrono cannot be kept from building the structures of {@link StructureKind#isDecoration}. */
    private static boolean chronoBuilds;

    /** The steps of the decoration of 26.4 that have structures. */
    static final int UNDERGROUND = 3;
    static final int SURFACE_STEP = 4;
    static final int DEEP_STEP = 7;
    /** Numbers of structures of 26.4 whose pieces are drawn by the code of the game, see {@link GameData#number}. */
    private static final int MINESHAFT = 1;
    private static final int LAST = Integer.MAX_VALUE;

    private Structures() {}

    /**
     * Before the first chunk of a world is loaded.
     *
     * @throws IllegalStateException if structures are enabled and the files of the game cannot be had: chunks would be
     *                               generated without them, for good
     */
    public static void open(File gameFolder) {
        close();
        List<String> kinds = new ArrayList<>();
        for (StructureKind kind : StructureKind.values()) if (wanted(kind)) kinds.add(kind.id);
        if (kinds.isEmpty()) return;
        File folder = new File(gameFolder, FOLDER);
        try {
            data = GameData.open(folder, StructureConfig.download);
        } catch (IOException e) {
            throw new IllegalStateException(
                "VitaGenesis cannot get the structure files of Minecraft " + GameData.VERSION
                    + " ("
                    + e.getMessage()
                    + "). Let the server reach piston-data.mojang.com, or put the client file into "
                    + folder.getAbsolutePath()
                    + " as minecraft-"
                    + GameData.VERSION
                    + ".jar, or switch the structures off: structures.enabled=false in the configuration of VitaGenesis.",
                e);
        }
        use(data);
        VitaGenesis.LOG.info("Structures of Minecraft {}: {}", GameData.VERSION, kinds);
    }

    static void use(GameData files) {
        data = files;
        writer = new BlockWriter(files);
    }

    public static void close() {
        DEEP.clear();
        SURFACE.clear();
        SHARED_VILLAGES.clear();
        TERRAIN.clear();
        END_TERRAIN.clear();
        OLD.clear();
        writer = null;
        if (data == null) return;
        try {
            data.close();
        } catch (IOException e) {
            VitaGenesis.LOG.warn("Closing the structure files", e);
        }
        data = null;
    }

    /** Whether a kind is generated: switched on, and its blocks exist. */
    public static boolean enabled(StructureKind kind) {
        return data != null && wanted(kind);
    }

    private static boolean wanted(StructureKind kind) {
        if (!StructureConfig.enabled) return false;
        switch (kind) {
            case ANCIENT_CITY:
                return StructureConfig.ancientCities && CaveConfig.enabled && CaveFeatures.deepDark();
            case TRIAL_CHAMBERS:
                return StructureConfig.trialChambers && CaveConfig.enabled
                    && CaveBlocks.trialSpawner != null
                    && CaveBlocks.vault != null;
            case MANSION:
                return StructureConfig.mansions && BlockWriter.entityName("vindicator") != null
                    && BlockWriter.entityName("evoker") != null;
            case PILLAGER_OUTPOST:
                return StructureConfig.pillagerOutposts && BlockWriter.entityName("pillager") != null;
            case BASTION:
                return StructureConfig.bastions && CaveBlocks.blackstone != null
                    && BlockWriter.entityName("piglin_brute") != null;
            case VILLAGE:
                return StructureConfig.villages && exists("bell") && exists("barrel") && exists("composter");
            case TRAIL_RUINS:
                return StructureConfig.trailRuins && exists("packed_mud") && exists("suspicious_gravel");
            case ABANDONED_CAMP:
                return StructureConfig.abandonedCamps && exists("campfire") && exists("barrel");
            case OCEAN_RUIN:
                return StructureConfig.oceanRuins && BlockWriter.entityName("drowned") != null;
            case IGLOO:
                return StructureConfig.igloos;
            case BURIED_TREASURE:
                return StructureConfig.buriedTreasures;
            case NETHER_FOSSIL:
                return StructureConfig.netherFossils && exists("bone");
            case FORTRESS:
                return StructureConfig.fortresses;
            case RUINED_PORTAL_NETHER:
                return StructureConfig.netherRuinedPortals && CaveBlocks.blackstone != null
                    && exists("crying_obsidian");
            case RUINED_PORTAL:
                return !chronoBuilds && StructureConfig.ruinedPortals
                    && CaveBlocks.magma != null
                    && exists("crying_obsidian");
            case SHIPWRECK:
                return !chronoBuilds && StructureConfig.shipwrecks;
            case MONUMENT:
                return !chronoBuilds && StructureConfig.monuments
                    && exists("prismarine_block")
                    && exists("sea_lantern");
            case END_CITY:
                return StructureConfig.endCities && exists("purpur_block");
            default:
                return false;
        }
    }

    /** The choice made with the world ("generate structures"); as in 26.4 it holds in every dimension. */
    static boolean wantedIn(World world) {
        return world.getWorldInfo()
            .isMapFeaturesEnabled();
    }

    private static boolean exists(String block) {
        return Block.blockRegistry.containsKey("etfuturum:" + block);
    }

    /** For {@code version()} of the deep generator. */
    public static String describe() {
        return (wanted(StructureKind.ANCIENT_CITY) ? " ancientCities" : "")
            + (wanted(StructureKind.TRIAL_CHAMBERS) ? " trialChambers" : "");
    }

    /** The structures below 0 of a world, or null if there are none. */
    public static DeepStructures deep(World world, CaveFeatures features) {
        if (data == null || !wantedIn(world)) return null;
        int dimension = world.provider.dimensionId;
        if (!DEEP.containsKey(dimension)) {
            int minY = BellowAPI.getMinY(world);
            boolean deep = minY <= DeepStructures.FLOOR;
            if (!deep) VitaGenesis.LOG.warn(
                "No ancient cities and trial chambers in dimension {}: they need a floor of {} (it is {})",
                dimension,
                DeepStructures.FLOOR,
                minY);
            DEEP.put(dimension, deep ? new DeepStructures(world, minY, features, data, writer) : null);
        }
        return DEEP.get(dimension);
    }

    /** The structures above 0 of a world, or null if it is not one of the configured dimensions. */
    static SurfaceStructures surface(World world) {
        if (data == null || !(world instanceof WorldServer) || !wantedIn(world)) return null;
        int dimension = world.provider.dimensionId;
        if (!SURFACE.containsKey(dimension)) {
            List<StructureKind> kinds = new ArrayList<>();
            if (contains(StructureConfig.surfaceDimensions, dimension) && !LayerConfig.isFlat(world)) {
                kinds.add(StructureKind.MANSION);
                kinds.add(StructureKind.PILLAGER_OUTPOST);
                kinds.add(StructureKind.VILLAGE);
                kinds.add(StructureKind.TRAIL_RUINS);
                kinds.add(StructureKind.ABANDONED_CAMP);
                kinds.add(StructureKind.OCEAN_RUIN);
                kinds.add(StructureKind.IGLOO);
                kinds.add(StructureKind.BURIED_TREASURE);
                kinds.add(StructureKind.RUINED_PORTAL);
                kinds.add(StructureKind.SHIPWRECK);
                kinds.add(StructureKind.MONUMENT);
            }
            if (contains(StructureConfig.netherDimensions, dimension)) {
                kinds.add(StructureKind.FORTRESS);
                kinds.add(StructureKind.BASTION);
                kinds.add(StructureKind.RUINED_PORTAL_NETHER);
                kinds.add(StructureKind.NETHER_FOSSIL);
            }
            if (isEnd(world)) kinds.add(StructureKind.END_CITY);
            SURFACE.put(
                dimension,
                kinds.isEmpty() ? null
                    : new SurfaceStructures((WorldServer) world, data, writer, kinds.toArray(new StructureKind[0])));
        }
        return SURFACE.get(dimension);
    }

    /** Whether a world is one of those with end cities. */
    static boolean isEnd(World world) {
        return contains(StructureConfig.endDimensions, world.provider.dimensionId);
    }

    private static boolean contains(int[] dimensions, int dimension) {
        if (dimensions != null) for (int d : dimensions) if (d == dimension) return true;
        return false;
    }

    /** A chunk was loaded. Only those that were generated just now are written to. */
    public static void loaded(Chunk chunk) {
        if (chunk.isTerrainPopulated || ((IDeepChunk) chunk).bellow$isFromDisk()) return;
        SurfaceStructures surface = surface(chunk.worldObj);
        if (surface != null) surface.generate(chunk);
        DeepStructures deep = DEEP.get(chunk.worldObj.provider.dimensionId);
        if (deep != null) deep.placeAbove(chunk, ceiling());
    }

    /**
     * Builds the structures of a chunk that come after what is in the ground and before the ores, on the ground of 26.4
     * and in its order. Some of them, and the trees of others, write into 3 x 3 chunks.
     *
     * @param seed of the decoration of the chunk
     */
    public static void decorate(IDeepRegion region, Flow flow, long seed) {
        OldStructures old = features(region);
        SurfaceStructures surface = surface(region.world());
        SurfaceStructures.Building others = surface == null ? null : surface.building(region, flow, seed, SURFACE_STEP);
        if (old != null) {
            if (others != null) others.upTo(Temples.Kind.DESERT_PYRAMID.index);
            old.temples(Temples.Kind.DESERT_PYRAMID, region, flow, writer, seed);
            if (others != null) others.upTo(Temples.Kind.JUNGLE_TEMPLE.index);
            old.temples(Temples.Kind.JUNGLE_TEMPLE, region, flow, writer, seed);
            if (others != null) others.upTo(Strongholds.INDEX);
            old.strongholds(region, flow, writer, seed);
            old.temples(Temples.Kind.SWAMP_HUT, region, flow, writer, seed);
        }
        if (others != null) others.upTo(LAST);
    }

    /**
     * Builds the structures in the ground of a chunk on the ground of 26.4, before the rest of what is there and but
     * for the trial chambers, which come after them.
     *
     * @param seed of the decoration of the chunk
     */
    public static void underground(IDeepRegion region, Flow flow, long seed) {
        OldStructures old = features(region);
        SurfaceStructures surface = surface(region.world());
        SurfaceStructures.Building others = surface == null ? null : surface.building(region, flow, seed, UNDERGROUND);
        if (others != null) others.upTo(MINESHAFT);
        if (old != null) old.mineshafts(region, flow, writer, seed);
        if (others != null) others.upTo(LAST);
    }

    /** Those of 1.7.10 that are built with the features of a chunk, or null. */
    private static OldStructures features(IDeepRegion region) {
        World world = region.world();
        return writer != null && wantedIn(world) ? OLD.get(world.provider.dimensionId) : null;
    }

    /**
     * Tells Et Futurum Chrono what it must not build itself in a world with the ground of 26.4. An older one would, so
     * then its own structures are the only ones.
     *
     * @param api its {@code OverworldAPI}
     */
    public static void replace(Class<?> api, World world) throws ReflectiveOperationException {
        Set<String> ids = new HashSet<>();
        try {
            Method method = api.getMethod("setStructures", World.class, Set.class);
            for (StructureKind kind : StructureKind.values())
                if (kind.isDecoration() && enabled(kind)) ids.add(kind.id);
            method.invoke(null, world, ids);
        } catch (NoSuchMethodException e) {
            chronoBuilds = true;
            VitaGenesis.LOG.warn(
                "Ruined portals, shipwrecks and ocean monuments stay at the places of Et Futurum Chrono: "
                    + "for those of 26.4 it needs OverworldAPI 3");
        }
    }

    /** Tells Et Futurum Chrono about an ocean monument, where its guardians spawn. */
    static void monument(World world, int chunkX, int chunkZ, int x, int y, int z) {
        try {
            Class.forName("ganymedes01.etfuturum.api.OverworldAPI")
                .getMethod("addMonument", World.class, int.class, int.class, int.class, int.class, int.class)
                .invoke(null, world, chunkX, chunkZ, x, y, z);
        } catch (ReflectiveOperationException | LinkageError e) {
            VitaGenesis.LOG.warn("No guardians will spawn in the ocean monument at {}, {}", x, z, e);
        }
    }

    /** Whether a world has a kind of structure in new chunks. */
    public static boolean isIn(World world, StructureKind kind) {
        if (!enabled(kind) || !wantedIn(world)) return false;
        if (kind == StructureKind.ANCIENT_CITY || kind == StructureKind.TRIAL_CHAMBERS) return true;
        SurfaceStructures surface = surface(world);
        return surface != null && surface.has(kind);
    }

    static void terrain(World world, NetherTerrain terrain) {
        TERRAIN.put(world.provider.dimensionId, terrain);
    }

    /** What the generator of a world tells about its terrain, or null if it is not one of VitaGenesis. */
    static NetherTerrain terrain(World world) {
        return TERRAIN.get(world.provider.dimensionId);
    }

    static void terrain(World world, EndTerrain terrain) {
        END_TERRAIN.put(world.provider.dimensionId, terrain);
    }

    static EndTerrain endTerrain(World world) {
        return END_TERRAIN.get(world.provider.dimensionId);
    }

    /** The structures of a world whose fortresses are at the places of 26.4, or null. */
    static SurfaceStructures fortressesIn(World world) {
        if (!enabled(StructureKind.FORTRESS)) return null;
        SurfaceStructures surface = surface(world);
        return surface == null || !surface.has(StructureKind.FORTRESS) ? null : surface;
    }

    /** The items of a loot table that no mod has, for the self test. */
    public static Set<String> missingLoot(World world, String table) {
        SurfaceStructures surface = surface(world);
        return surface == null ? Collections.emptySet() : surface.missingLoot(table);
    }

    static NetherBeard beard(World world, int chunkX, int chunkZ) {
        SurfaceStructures surface = surface(world);
        return surface == null || !surface.has(StructureKind.NETHER_FOSSIL) ? null : surface.beard(chunkX, chunkZ);
    }

    /** What the structures do to the ground of 26.4 in a chunk that is being made, or null for nothing. */
    public static OverworldTerrainGenerator.Shaper shaper(WorldServer world, CaveFeatures features, int chunkX,
        int chunkZ) {
        GroundBeard beard = new GroundBeard(chunkX, chunkZ);
        SurfaceStructures surface = surface(world);
        if (surface != null) surface.shape(beard, chunkX, chunkZ);
        DeepStructures deep = deep(world, features);
        if (deep != null) deep.shape(beard, chunkX, chunkZ, ceiling());
        OldStructures old = OLD.get(world.provider.dimensionId);
        if (old != null) old.shape(beard, chunkX, chunkZ);
        return beard.isEmpty() ? null : beard;
    }

    /** What decides about the structures of 1.7.10 on the ground of 26.4, or null without the files of the game. */
    static GroundStructures onGround(World world) {
        if (data == null || !StructureConfig.newPlaces) return null;
        OverworldGround ground = OverworldGeneration.ground(world);
        return ground == null ? null : new GroundStructures(world.getSeed(), data, ground);
    }

    /** A structure file that a feature places, or null without the files of the game. */
    public static FeatureTemplate template(String id) {
        return data == null ? null : new FeatureTemplate(data.template(id), writer);
    }

    /** Whether there are the files of the game, without which nothing of 26.4 is built. */
    public static boolean isOpen() {
        return data != null;
    }

    /** The structures of 1.7.10 in a world with the ground of 26.4. */
    static OldStructures old(World world) {
        return OLD.computeIfAbsent(world.provider.dimensionId, dimension -> new OldStructures());
    }

    /** Writes the part below 0 of the structures of 1.7.10 into the centre chunk of a region. */
    public static void below(World world, int chunkX, int chunkZ) {
        OldStructures old = OLD.get(world.provider.dimensionId);
        if (old != null) old.below(world, chunkX, chunkZ);
    }

    static void sharesVillages(World world) {
        SHARED_VILLAGES.add(world.provider.dimensionId);
    }

    static boolean villagesShared(World world) {
        return SHARED_VILLAGES.contains(world.provider.dimensionId);
    }

    /** Whether a village place of 1.7.10 belongs to a village of the current version. */
    static boolean newVillage(World world, int chunkX, int chunkZ) {
        SurfaceStructures surface = surface(world);
        return surface != null && surface.newVillage(chunkX, chunkZ);
    }

    /** Whether a structure above 0 reaches into an area. */
    public static boolean touches(World world, int x0, int z0, int x1, int z1) {
        SurfaceStructures surface = surface(world);
        return surface != null && surface.touches(x0, z0, x1, z1);
    }

    /** The structure a position is in, or null. */
    public static StructureKind at(World world, CaveFeatures features, int x, int y, int z) {
        if (y >= 0) {
            SurfaceStructures surface = surface(world);
            StructureKind kind = surface == null ? null : surface.at(x, y, z);
            if (kind != null || !OverworldGeneration.isActive(world)) return kind;
        }
        DeepStructures deep = features == null ? DEEP.get(world.provider.dimensionId) : deep(world, features);
        return deep == null ? null : deep.at(x, y, z, ceiling());
    }

    /** Whether a position is in one of the pieces of a structure above 0. */
    static boolean inside(World world, StructureKind kind, int x, int y, int z) {
        SurfaceStructures surface = enabled(kind) ? surface(world) : null;
        return surface != null && surface.has(kind) && surface.inside(kind, x, y, z);
    }

    static int ceiling() {
        return CaveConfig.settings()
            .ceiling();
    }

    /** The structures of 1.7.10 that {@link #locateOld} finds on the ground of 26.4. */
    public static List<String> oldIds() {
        return Arrays.asList(
            OldStructures.STRONGHOLD,
            OldStructures.MINESHAFT,
            OldStructures.MESA_MINESHAFT,
            OldStructures.PYRAMID,
            OldStructures.JUNGLE_TEMPLE,
            OldStructures.HUT,
            OldStructures.OLD_VILLAGE);
    }

    /** Whether the structures of 1.7.10 in a world are at the places of 26.4. */
    public static boolean hasNewPlaces(World world) {
        return OLD.containsKey(world.provider.dimensionId) && onGround(world) != null;
    }

    /** The nearest structure of 1.7.10 of a world for which {@link #hasNewPlaces}: {x, y, z}, or null. */
    public static int[] locateOld(World world, String id, int x, int z) {
        return wantedIn(world) ? old(world).locate(world, id, x, z) : null;
    }

    /** The nearest structure of a kind within so many cells of its grid: {x, y, z}, or null. */
    public static int[] locate(World world, CaveFeatures features, StructureKind kind, int x, int z, int cells) {
        if (!enabled(kind)) return null;
        if (kind == StructureKind.ANCIENT_CITY || kind == StructureKind.TRIAL_CHAMBERS) {
            DeepStructures deep = features == null ? null : deep(world, features);
            return deep == null ? null : deep.locate(kind, x, z, ceiling(), cells);
        }
        SurfaceStructures surface = surface(world);
        return surface == null || !surface.has(kind) ? null : surface.locate(kind, x, z, cells);
    }
}
