package com.akashiic.vitagenesis.structure;

import java.lang.reflect.Method;
import java.util.function.BiFunction;
import java.util.function.LongFunction;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.gen.structure.ComponentScatteredFeaturePieces.DesertPyramid;
import net.minecraft.world.gen.structure.ComponentScatteredFeaturePieces.JunglePyramid;
import net.minecraft.world.gen.structure.ComponentScatteredFeaturePieces.SwampHut;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureStart;

import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.feature.CaveFeatures;
import com.google.gson.JsonObject;

/**
 * Finds what the exploration maps lead to, as {@code ChunkGenerator.findNearestMapStructure} does: in rings of cells of
 * the grid around a place, and the first one found in a ring wins, even if another one is a bit nearer. No chunk is
 * made for it. The maps are items of Et Futurum Chrono, which asks for a place when somebody opens a chest or when a
 * villager begins to sell one.
 */
public final class ExplorationMaps {

    private static final String API = "ganymedes01.etfuturum.api.ExplorationMapAPI";
    private static final String VILLAGE = "village_";
    private static final String CAMP = "abandoned_camp_";
    private static final String BEACHED = "shipwreck_beached";
    /**
     * No cave biome is that high, so this is the biome at the surface. It is found without the height of the ground.
     */
    private static final int HIGH = 319;
    /** Most blocks between the corner of a chunk and the middle of the first piece of a structure. */
    private static final int FIRST_PIECE = 12;
    /** Blocks along the sides of the smallest area of a biome. */
    private static final int BIOME = 4;
    /** What {@code exploration_map} has where a loot table says nothing. */
    private static final int ZOOM = 2;
    private static final int RADIUS = 50;
    /** Where the chest of a buried treasure is in its chunk. */
    private static final int TREASURE = 9;

    /** Makes an item that becomes a map when somebody gets it, or null without an Et Futurum that has them. */
    private static Method maker;

    private final World world;
    private final CaveFeatures features;

    private ExplorationMaps(World world, CaveFeatures features) {
        this.world = world;
        this.features = features;
    }

    /** Tells Et Futurum Chrono whom to ask. */
    public static void register(LongFunction<CaveFeatures> features) {
        BiFunction<World, NBTTagCompound, int[]> locator = (world, wanted) -> find(
            world,
            features.apply(world.getSeed()),
            wanted.getString("Destination"),
            new int[] { wanted.getInteger("X"), wanted.getInteger("Y"), wanted.getInteger("Z") },
            wanted.getInteger("Radius"),
            wanted.getBoolean("SkipExisting"));
        try {
            Class<?> api = Class.forName(API);
            maker = api.getMethod(
                "create",
                String.class,
                String.class,
                String.class,
                int.class,
                int.class,
                boolean.class,
                String.class);
            api.getMethod("setLocator", BiFunction.class)
                .invoke(null, locator);
        } catch (ReflectiveOperationException | LinkageError e) {
            VitaGenesis.LOG.info("No exploration maps: they need an Et Futurum Chrono that has {}", API);
        }
    }

    /**
     * @param map  the item of 26.4
     * @param data the function {@code exploration_map} of a loot table
     * @param name the key of a name instead of the one of the item, or null
     * @return null if there are no maps
     */
    static ItemStack item(String map, JsonObject data, String name) {
        if (maker == null) return null;
        try {
            return (ItemStack) maker.invoke(
                null,
                map,
                data.get("destination")
                    .getAsString(),
                data.has("decoration") ? ModernState.plain(
                    data.get("decoration")
                        .getAsString())
                    : StructureKind.MANSION.id,
                data.has("zoom") ? data.get("zoom")
                    .getAsInt() : ZOOM,
                data.has("search_radius") ? data.get("search_radius")
                    .getAsInt() : RADIUS,
                !data.has("skip_existing_chunks") || data.get("skip_existing_chunks")
                    .getAsBoolean(),
                name);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Where structures of one name can be. */
    private interface Places {

        /** @return the space of the one that starts in a chunk, or null */
        Box at(int chunkX, int chunkZ);
    }

    private static final class Search {

        final String structure;
        final StructureGrid grid;
        final Places places;

        Search(String structure, StructureGrid grid, Places places) {
            this.structure = structure;
            this.grid = grid;
            this.places = places;
        }
    }

    /** Whether a world can have a structure with one of the names of 26.4. */
    public static boolean has(World world, CaveFeatures features, String structure) {
        return Structures.isOpen() && Structures.wantedIn(world)
            && new ExplorationMaps(world, features).search(structure) != null;
    }

    /** As {@link #find(String, int[], int, boolean)}, in a world of the running server. */
    public static int[] find(World world, CaveFeatures features, String destination, int[] from, int radius,
        boolean skipKnown) {
        return Structures.isOpen() && Structures.wantedIn(world)
            ? new ExplorationMaps(world, features).find(destination, from, radius, skipKnown)
            : null;
    }

    /**
     * @param destination a structure, or one of the tags of 26.4 for maps with {@code #}
     * @param from        {x, y, z}
     * @param radius      in cells of the grid
     * @param skipKnown   whether every map gets a structure that no other one leads to
     * @return {x, z}, or null if there is none
     */
    private int[] find(String destination, int[] from, int radius, boolean skipKnown) {
        MappedStructures known = MappedStructures.of(this.world);
        Search search = this.search(structure(destination));
        if (search == null) return null;
        if (skipKnown) this.claim(search, from, known);
        for (int ring = 0; ring <= radius; ring++) {
            int[] at = this.ring(search, from, ring, skipKnown ? known : null);
            if (at != null) return at;
        }
        return null;
    }

    /**
     * Each of the tags has only one structure. They are not among the files that servers have kept from the game, and
     * a server that cannot download it again would not start any more if they were needed.
     */
    private static String structure(String destination) {
        String name = ModernState.plain(destination.startsWith("#") ? destination.substring(1) : destination);
        if (!name.startsWith("on_")) return name;
        name = name.substring("on_".length());
        if (name.startsWith(CAMP)) return name;
        name = name.substring(0, name.length() - "_maps".length());
        if (name.endsWith("_village")) return VILLAGE + name.substring(0, name.length() - "_village".length());
        switch (name) {
            case "treasure":
                return StructureKind.BURIED_TREASURE.id;
            case "ocean_monument":
                return StructureKind.MONUMENT.id;
            case "woodland_mansion":
                return StructureKind.MANSION.id;
            case "buried_trial_chambers":
                return StructureKind.TRIAL_CHAMBERS.id;
            default:
                return name;
        }
    }

    /** A map found in a structure does not lead to the same one. */
    private void claim(Search search, int[] at, MappedStructures known) {
        search.grid.near(this.world.getSeed(), at[0] >> 4, at[2] >> 4, StructureKind.REACH, (x, z) -> {
            Box box = search.places.at(x, z);
            if (box != null && box.contains(at[0], at[1], at[2])) known.add(search.structure, x, z);
        });
    }

    /** @param known null to take also what other maps lead to */
    private int[] ring(Search search, int[] from, int ring, MappedStructures known) {
        int cellX = Math.floorDiv(from[0] >> 4, search.grid.spacing);
        int cellZ = Math.floorDiv(from[2] >> 4, search.grid.spacing);
        for (int x = -ring; x <= ring; x++) {
            boolean side = Math.abs(x) == ring;
            for (int z = -ring; z <= ring; z += side ? 1 : 2 * ring) {
                int[] at = search.grid.start(this.world.getSeed(), cellX + x, cellZ + z);
                if (known != null && known.contains(search.structure, at[0], at[1])
                    || search.places.at(at[0], at[1]) == null) continue;
                if (known != null) known.add(search.structure, at[0], at[1]);
                int offset = search.structure.equals(StructureKind.BURIED_TREASURE.id) ? TREASURE : 0;
                return new int[] { (at[0] << 4) + offset, (at[1] << 4) + offset };
            }
        }
        return null;
    }

    /** @return null for a structure that this world does not have */
    private Search search(String structure) {
        SurfaceStructures surface = Structures.surface(this.world);
        OldStructures old = Structures.old(this.world);
        GroundStructures ground = Structures.onGround(this.world);
        switch (structure) {
            case OldStructures.PYRAMID:
                return this.temple(structure, Temples.PYRAMIDS, DesertPyramid.class, old, ground);
            case OldStructures.JUNGLE_TEMPLE:
                return this.temple(structure, Temples.JUNGLE_TEMPLES, JunglePyramid.class, old, ground);
            case OldStructures.HUT:
                return this.temple(structure, Temples.HUTS, SwampHut.class, old, ground);
            case OldStructures.MINESHAFT:
                return new Search(structure, Mineshafts.EVERYWHERE, old::mineshaft);
            default:
                break;
        }
        if (structure.startsWith(VILLAGE)) {
            Places villages = this.variants(StructureKind.VILLAGE, structure, surface, ground);
            return new Search(
                structure,
                surface == null ? StructureKind.VILLAGE.grid : surface.grid(StructureKind.VILLAGE),
                (x, z) -> {
                    if (!isPossible(structure, x, z, ground)) return null;
                    Box box = villages == null ? null : villages.at(x, z);
                    if (box != null) return box;
                    // the other places have those of 1.7.10
                    return ground == null || !allows(structure, x, z, ground) ? null : box(old.village(x, z));
                });
        }
        if (structure.startsWith(CAMP)) {
            Places camps = this.variants(StructureKind.ABANDONED_CAMP, structure, surface, ground);
            return camps == null ? null
                : new Search(
                    structure,
                    grid(StructureKind.ABANDONED_CAMP, ground),
                    (x, z) -> isPossible(structure, x, z, ground) ? camps.at(x, z) : null);
        }
        boolean warm = structure.equals("ocean_ruin_warm");
        if (warm || structure.equals("ocean_ruin_cold")) {
            StructureKind kind = StructureKind.OCEAN_RUIN;
            return surface == null || !surface.has(kind) || !Structures.enabled(kind) ? null
                : new Search(
                    structure,
                    kind.grid,
                    (x, z) -> (ground == null ? Boolean.valueOf(warm)
                        .equals(surface.isWarmOcean(x, z)) : allows(structure, x, z, ground))
                            ? surface.located(kind, x, z)
                            : null);
        }
        StructureKind kind = ground == null ? StructureKind.of(structure) : kind(structure);
        if (kind == null || !Structures.enabled(kind)) return null;
        if (kind == StructureKind.ANCIENT_CITY || kind == StructureKind.TRIAL_CHAMBERS) {
            DeepStructures deep = this.features == null ? null : Structures.deep(this.world, this.features);
            return deep == null ? null : new Search(structure, kind.grid, (x, z) -> deep.located(kind, x, z));
        }
        if (surface == null || !surface.has(kind)) return null;
        if (ground == null || kind == StructureKind.BURIED_TREASURE)
            return new Search(structure, kind.grid, (x, z) -> surface.located(kind, x, z));
        if (kind == StructureKind.RUINED_PORTAL || kind == StructureKind.SHIPWRECK) return new Search(
            structure,
            kind.grid,
            (x, z) -> isPossible(structure, x, z, ground) && structure.equals(surface.name(kind, x, z))
                ? surface.located(kind, x, z)
                : null);
        boolean plansBiome = kind == StructureKind.MANSION || kind == StructureKind.PILLAGER_OUTPOST
            || kind == StructureKind.TRAIL_RUINS;
        return new Search(
            structure,
            kind.grid,
            (x, z) -> (plansBiome ? isPossible(structure, x, z, ground) : allows(structure, x, z, ground))
                ? surface.located(kind, x, z)
                : null);
    }

    /** Each biome has ruined portals with a name of their own, and beaches shipwrecks. */
    private static StructureKind kind(String structure) {
        StructureKind kind = StructureKind.of(structure);
        if (kind != null) return kind;
        if (structure.startsWith(StructureKind.RUINED_PORTAL.id + "_")) return StructureKind.RUINED_PORTAL;
        return structure.equals(BEACHED) ? StructureKind.SHIPWRECK : null;
    }

    private static StructureGrid grid(StructureKind kind, GroundStructures ground) {
        return ground == null ? kind.grid : GroundStructures.grid(kind);
    }

    private static Box box(StructureStart start) {
        if (start == null) return null;
        StructureBoundingBox b = start.getBoundingBox();
        return new Box(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
    }

    private Search temple(String structure, StructureGrid grid, Class<?> piece, OldStructures old,
        GroundStructures ground) {
        // 1.7.10 has one grid for all of them
        if (ground == null)
            return this.world.provider.dimensionId != 0 ? null
                : new Search(
                    structure,
                    Temples.PYRAMIDS.of(this.world),
                    (x, z) -> piece == this.oldTemple(x, z)
                        ? new Box(x << 4, 0, z << 4, (x << 4) + 15, HIGH, (z << 4) + 15)
                        : null);
        return new Search(
            structure,
            grid,
            (x, z) -> allows(structure, x, z, ground) ? box(old.temple(piece, x, z)) : null);
    }

    /** What 1.7.10 builds in a chunk that is a place of its grid, by the biome in the middle, or null. */
    private Class<?> oldTemple(int chunkX, int chunkZ) {
        BiomeGenBase biome = this.world.getWorldChunkManager()
            .getBiomeGenAt((chunkX << 4) + 8, (chunkZ << 4) + 8);
        if (biome == BiomeGenBase.desert || biome == BiomeGenBase.desertHills) return DesertPyramid.class;
        if (biome == BiomeGenBase.jungle || biome == BiomeGenBase.jungleHills) return JunglePyramid.class;
        return biome == BiomeGenBase.swampland ? SwampHut.class : null;
    }

    /** Those of a kind that are of one of its files, or null if the world has none. */
    private Places variants(StructureKind kind, String structure, SurfaceStructures surface, GroundStructures ground) {
        if (surface == null || !surface.has(kind) || !Structures.enabled(kind)) return null;
        return (x, z) -> {
            if (ground == null && !structure.equals(surface.file(kind, x, z))) return null;
            Box box = surface.located(kind, x, z);
            if (box == null || ground == null) return box;
            Box first = surface.first(kind, x, z);
            return first == null
                || ground.allows(structure, (first.minX + first.maxX) / 2, HIGH, (first.minZ + first.maxZ) / 2) ? box
                    : null;
        };
    }

    /** Whether the biome at the surface in the middle of a chunk has a structure. */
    private static boolean allows(String structure, int chunkX, int chunkZ, GroundStructures ground) {
        return ground.allows(structure, (chunkX << 4) + 8, HIGH, (chunkZ << 4) + 8);
    }

    /**
     * Whether a structure can be in the right biome, before it is planned. The plan looks at the biome where its first
     * piece is, which is not always the middle of the chunk.
     */
    private static boolean isPossible(String structure, int chunkX, int chunkZ, GroundStructures ground) {
        if (ground == null) return true;
        for (int x = -FIRST_PIECE; x <= FIRST_PIECE; x += BIOME)
            for (int z = -FIRST_PIECE; z <= FIRST_PIECE; z += BIOME)
                if (ground.allows(structure, (chunkX << 4) + x, HIGH, (chunkZ << 4) + z)) return true;
        return false;
    }
}
