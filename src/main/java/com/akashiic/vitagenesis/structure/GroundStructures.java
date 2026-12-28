package com.akashiic.vitagenesis.structure;

import net.minecraftforge.common.BiomeDictionary;
import java.util.Collections;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import net.minecraft.world.biome.BiomeGenBase;

import com.akashiic.vitagenesis.StructureConfig;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.terrain.OverworldChunk;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/**
 * Which structures the overworld of 26.4 has at a place, draw for draw as the game decides it: by the ground that the
 * noise alone makes and the biomes of the files of the game. In the biomes of other mods the lists of
 * {@link StructureConfig} decide. It knows nothing of the chunks that exist, and makes none.
 */
final class GroundStructures {

    static final int SEA_LEVEL = 63;
    /** The heights of the overworld of 26.4. Pieces above the 255 of 1.7.10 are only cut off. */
    static final int MIN_Y = -64;
    private static final int MAX_Y = 319;
    private static final int OUTPOST_ONE_OF = 5;
    /** Chunks between an outpost and a place of villages. */
    private static final int OUTPOST_DISTANCE = 10;
    private static final int MANSION_MIN_Y = 60;
    private static final int TRAIL_RUINS_Y = -15;
    private static final int CITY_Y = -27;
    private static final int CHAMBERS_MIN_Y = -40;
    private static final int CHAMBERS_MAX_Y = -20;
    private static final int CHAMBERS_PADDING = 10;

    /** Unlike those of 1.7.10 these are 34 chunks apart. */
    private static final StructureGrid VILLAGES = new StructureGrid(10387312, 34, 8, false);

    private static final JigsawAssembler.Limits LIMITS = new JigsawAssembler.Limits(MIN_Y, MAX_Y, false);

    private final long seed;
    private final GameData data;
    final OverworldGround ground;
    private final Map<String, Set<String>> biomes = new HashMap<>();

    GroundStructures(long seed, GameData data, OverworldGround ground) {
        this.seed = seed;
        this.data = data;
        this.ground = ground;
    }

    static StructureGrid grid(StructureKind kind) {
        return kind == StructureKind.VILLAGE ? VILLAGES : kind.grid;
    }

    /** @return null if there is none at a place of its grid */
    Start plan(StructureKind kind, int chunkX, int chunkZ) {
        String set = set(kind);
        if (set != null) return this.oneOf(kind, set, chunkX, chunkZ);
        List<? extends Piece> pieces = this.pieces(kind, kind.id, chunkX, chunkZ);
        return pieces == null || pieces.isEmpty() ? null : new Start(kind, chunkX, chunkZ, pieces);
    }

    /** @param structure the file in {@code worldgen/structure} */
    private List<? extends Piece> pieces(StructureKind kind, String structure, int chunkX, int chunkZ) {
        switch (kind) {
            case ANCIENT_CITY:
                return this.jigsaw(kind.id, chunkX, chunkZ, random -> CITY_Y, LIMITS);
            case TRIAL_CHAMBERS:
                return this.jigsaw(
                    kind.id,
                    chunkX,
                    chunkZ,
                    random -> CHAMBERS_MIN_Y + random.nextInt(CHAMBERS_MAX_Y - CHAMBERS_MIN_Y + 1),
                    new JigsawAssembler.Limits(MIN_Y + CHAMBERS_PADDING, MAX_Y - CHAMBERS_PADDING, true));
            case PILLAGER_OUTPOST:
                return StructureGrid.rare(this.seed, chunkX, chunkZ, OUTPOST_ONE_OF)
                    && !this.nearVillages(chunkX, chunkZ) ? this.jigsaw(kind.id, chunkX, chunkZ, 0) : null;
            case VILLAGE:
            case ABANDONED_CAMP:
                return this.jigsaw(structure, chunkX, chunkZ, 0);
            case TRAIL_RUINS:
                return this.jigsaw(kind.id, chunkX, chunkZ, TRAIL_RUINS_Y);
            case OCEAN_RUIN:
                return this.oceanRuin(structure, chunkX, chunkZ);
            case MANSION:
                return this.mansion(chunkX, chunkZ);
            case IGLOO:
                return this.onGround(kind.id, chunkX, chunkZ) ? Igloo.plan(
                    this.data,
                    chunkX << 4,
                    chunkZ << 4,
                    this.ground::surface,
                    StructureGrid.random(this.seed, chunkX, chunkZ)) : null;
            case RUINED_PORTAL:
                return this.portal(structure, chunkX, chunkZ);
            case MONUMENT:
                return this.isMonumentPlace(chunkX, chunkZ)
                    ? Collections
                        .singletonList(new Monument(chunkX, chunkZ, StructureGrid.random(this.seed, chunkX, chunkZ)))
                    : null;
            case SHIPWRECK:
                return this.shipwreck(structure, chunkX, chunkZ);
            default:
                throw new IllegalArgumentException(kind.id);
        }
    }

    /** The file in {@code worldgen/structure_set} for the kinds that have several structures, or null. */
    private static String set(StructureKind kind) {
        switch (kind) {
            case VILLAGE:
                return "villages";
            case ABANDONED_CAMP:
                return "abandoned_camp";
            case OCEAN_RUIN:
                return "ocean_ruins";
            case RUINED_PORTAL:
                return "ruined_portals";
            case SHIPWRECK:
                return "shipwrecks";
            default:
                return null;
        }
    }

    /**
     * The structures of a set take the place in turns until one of them can be there, drawn by their weights.
     */
    private Start oneOf(StructureKind kind, String set, int chunkX, int chunkZ) {
        List<JsonObject> left = new ArrayList<>();
        int total = 0;
        for (JsonElement entry : this.data.object("worldgen/structure_set/" + set)
            .getAsJsonArray("structures")) {
            left.add(entry.getAsJsonObject());
            total += weight(entry.getAsJsonObject());
        }
        Random random = StructureGrid.random(this.seed, chunkX, chunkZ);
        while (!left.isEmpty()) {
            int drawn = random.nextInt(total);
            int i = 0;
            while ((drawn -= weight(left.get(i))) >= 0) i++;
            JsonObject entry = left.remove(i);
            String structure = ModernState.plain(
                entry.get("structure")
                    .getAsString());
            List<? extends Piece> pieces = this.pieces(kind, structure, chunkX, chunkZ);
            if (pieces != null && !pieces.isEmpty()) return new Start(kind, structure, chunkX, chunkZ, pieces);
            total -= weight(entry);
        }
        return null;
    }

    private static int weight(JsonObject entry) {
        return entry.get("weight")
            .getAsInt();
    }

    private interface StartHeight {

        int draw(Random random);
    }

    private List<PoolPiece> jigsaw(String structure, int chunkX, int chunkZ, int y) {
        return this.jigsaw(structure, chunkX, chunkZ, random -> y, LIMITS);
    }

    /** @param structure the file in {@code worldgen/structure} */
    private List<PoolPiece> jigsaw(String structure, int chunkX, int chunkZ, StartHeight height,
        JigsawAssembler.Limits limits) {
        Random random = StructureGrid.random(this.seed, chunkX, chunkZ);
        return JigsawAssembler.assemble(
            this.data,
            this.data.object("worldgen/structure/" + structure),
            chunkX << 4,
            height.draw(random),
            chunkZ << 4,
            this.seed,
            random,
            limits,
            this.ground::surface,
            (x, y, z) -> this.allows(structure, x, y, z));
    }

    private List<? extends Piece> oceanRuin(String structure, int chunkX, int chunkZ) {
        int x = chunkX << 4;
        int z = chunkZ << 4;
        if (!this.allows(structure, x + 8, this.ground.floor(x + 8, z + 8) - 1, z + 8)) return null;
        return OceanRuins.plan(
            this.data,
            structure.endsWith("_warm"),
            x,
            z,
            this.ground::floor,
            StructureGrid.random(this.seed, chunkX, chunkZ));
    }

    private List<? extends Piece> portal(String structure, int chunkX, int chunkZ) {
        // of the one in the Nether, too, only its turn counts
        RuinedPortal portal = structure.equals(StructureKind.RUINED_PORTAL_NETHER.id) ? null
            : RuinedPortal.plan(
                this.data,
                structure,
                chunkX,
                chunkZ,
                this.ground,
                StructureGrid.random(this.seed, chunkX, chunkZ));
        return portal == null || !this.allows(structure, portal.x, portal.y, portal.z) ? null
            : Collections.singletonList(portal);
    }

    /** In the middle of a deep ocean, with nothing but water around. */
    private boolean isMonumentPlace(int chunkX, int chunkZ) {
        int x = (chunkX << 4) + 8;
        int z = (chunkZ << 4) + 8;
        if (!this.allows(StructureKind.MONUMENT.id, x, this.ground.floor(x, z) - 1, z)) return false;
        // the corners and the sea level first: they decide most of the others
        int radius = Monument.SIZE / 2;
        int sea = OverworldChunk.SEA_LEVEL;
        for (int dx = -1; dx <= 1; dx += 2) for (int dz = -1; dz <= 1; dz += 2)
            if (!this.isWater(x + 1 + dx * radius, sea, z + 1 + dz * radius)) return false;
        for (int cy = sea - radius >> 2; cy <= sea + radius >> 2; cy++)
            for (int cz = z + 1 - radius >> 2; cz <= z + 1 + radius >> 2; cz++)
                for (int cx = x + 1 - radius >> 2; cx <= x + 1 + radius >> 2; cx++)
                    if (!this.isWater(cx << 2, cy << 2, cz << 2)) return false;
        return true;
    }

    private boolean isWater(int x, int y, int z) {
        OverworldBiome biome = this.ground.biome(x, y, z);
        BiomeGenBase other = this.ground.other(x, z, biome);
        return other == null ? biome.name()
            .endsWith("OCEAN")
            || biome.name()
                .endsWith("RIVER")
            : BiomeDictionary.isBiomeOfType(other, BiomeDictionary.Type.OCEAN)
                || BiomeDictionary.isBiomeOfType(other, BiomeDictionary.Type.RIVER);
    }

    private List<? extends Piece> shipwreck(String structure, int chunkX, int chunkZ) {
        boolean beached = structure.endsWith("_beached");
        int x = (chunkX << 4) + 8;
        int z = (chunkZ << 4) + 8;
        int y = beached ? this.ground.surface(x, z) : this.ground.floor(x, z);
        return this.allows(structure, x, y - 1, z) ? Collections.singletonList(
            Shipwreck
                .plan(this.data, beached, chunkX, chunkZ, this.ground, StructureGrid.random(this.seed, chunkX, chunkZ)))
            : null;
    }

    private List<? extends Piece> mansion(int chunkX, int chunkZ) {
        int x = (chunkX << 4) + 7;
        int z = (chunkZ << 4) + 7;
        Random random = StructureGrid.random(this.seed, chunkX, chunkZ);
        Rotation rotation = Rotation.random(random);
        int dx = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.CLOCKWISE_180 ? -5 : 5;
        int dz = rotation == Rotation.COUNTERCLOCKWISE_90 || rotation == Rotation.CLOCKWISE_180 ? -5 : 5;
        int y = this.lowest(x, z, dx, dz);
        return y < MANSION_MIN_Y || !this.allows(StructureKind.MANSION.id, x, y, z) ? null
            : Mansion.plan(this.data, x, y, z, rotation, random);
    }

    /** Whether a treasure is under the middle of a chunk. */
    boolean treasure(int chunkX, int chunkZ, float probability) {
        int x = (chunkX << 4) + 8;
        int z = (chunkZ << 4) + 8;
        return StructureGrid.kept(this.seed, chunkX, chunkZ, probability)
            && this.allows(StructureKind.BURIED_TREASURE.id, x, this.ground.floor(x, z) - 1, z);
    }

    /** Whether the biome on the ground in the middle of a chunk has a structure ({@code onTopOfChunkCenter}). */
    boolean onGround(String structure, int chunkX, int chunkZ) {
        int x = (chunkX << 4) + 8;
        int z = (chunkZ << 4) + 8;
        return this.allows(structure, x, this.ground.surface(x, z) - 1, z);
    }

    /** The lowest of the highest blocks at the corners of an area ({@code getLowestY}). */
    int lowest(int x, int z, int dx, int dz) {
        return Math.min(
            Math.min(this.ground.surface(x, z), this.ground.surface(x, z + dz)),
            Math.min(this.ground.surface(x + dx, z), this.ground.surface(x + dx, z + dz))) - 1;
    }

    /** @param structure the file in {@code worldgen/structure} */
    boolean allows(String structure, int x, int y, int z) {
        OverworldBiome biome = this.ground.biome(x, y, z);
        BiomeGenBase other = this.ground.other(x, z, biome);
        return other == null ? this.biomes(structure)
            .contains(biome.id)
            : listed(structure, other) || suits(structure, other) && this.biomes(structure)
                .contains(biome.id);
    }

    /**
     * Whether a structure stays where a biome of another mod took the place of its own one. The rare ones that nothing
     * else makes up for do if the biome is of the same sort, and what lies under the ground does in any.
     */
    private static boolean suits(String structure, BiomeGenBase other) {
        if (structure.equals(StructureKind.TRAIL_RUINS.id)) return true;
        if (structure.equals(StructureKind.MANSION.id))
            return BiomeDictionary.isBiomeOfType(other, BiomeDictionary.Type.FOREST);
        return structure.equals(OldStructures.HUT) && BiomeDictionary.isBiomeOfType(other, BiomeDictionary.Type.SWAMP);
    }

    /** Whether a structure is where 26.4 has a biome, whatever other mods have in its place. */
    boolean allowsGround(String structure, int x, int y, int z) {
        return this.biomes(structure)
            .contains(this.ground.biome(x, y, z).id);
    }

    /** @param names a biome, or a tag with {@code #} */
    Set<String> members(String names) {
        return this.biomes.computeIfAbsent(names, name -> this.data.members("worldgen/biome", new JsonPrimitive(name)));
    }

    private Set<String> biomes(String structure) {
        return this.biomes.computeIfAbsent(
            structure,
            name -> this.data.members(
                "worldgen/biome",
                this.data.object("worldgen/structure/" + name)
                    .get("biomes")));
    }

    /** Whether the configuration has a structure in a biome of another mod. */
    private static boolean listed(String structure, BiomeGenBase other) {
        String biome = other.biomeName;
        if (structure.startsWith(StructureKind.RUINED_PORTAL.id)) return structure.equals(portal(other));
        if (structure.equals(StructureKind.MONUMENT.id)) return false;
        if (structure.startsWith(StructureKind.SHIPWRECK.id)) return structure.equals(
            BiomeDictionary.isBiomeOfType(other, BiomeDictionary.Type.OCEAN) ? "shipwreck"
                : BiomeDictionary.isBiomeOfType(other, BiomeDictionary.Type.BEACH) ? "shipwreck_beached" : null);
        if (structure.startsWith("village_"))
            return structure.equals("village_" + StructureConfig.variant(StructureConfig.villageBiomes, biome));
        if (structure.startsWith("abandoned_camp_"))
            return structure.equals("abandoned_camp_" + StructureConfig.variant(StructureConfig.campBiomes, biome));
        StructureKind kind = StructureKind.of(structure);
        String[] names = kind == null ? null : StructureConfig.biomes(kind);
        if (names != null) for (String name : names) if (name.equals(biome)) return true;
        // below the ground it does not matter which mod made the grass
        return kind == StructureKind.TRIAL_CHAMBERS;
    }

    /** The portals that suit a biome of another mod. */
    private static String portal(BiomeGenBase biome) {
        String id = StructureKind.RUINED_PORTAL.id;
        if (BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.OCEAN)) return id + "_ocean";
        if (BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.SWAMP)) return id + "_swamp";
        if (BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.JUNGLE)) return id + "_jungle";
        if (BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.SANDY)
            && BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.HOT)) return id + "_desert";
        return BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.MOUNTAIN) ? id + "_mountain" : id;
    }

    boolean isVillagePlace(int chunkX, int chunkZ) {
        return VILLAGES.isStart(this.seed, chunkX, chunkZ);
    }

    /** Whether villages have a place near by, also one where there is none. */
    private boolean nearVillages(int chunkX, int chunkZ) {
        boolean[] found = { false };
        VILLAGES.near(this.seed, chunkX, chunkZ, OUTPOST_DISTANCE, (x, z) -> found[0] = true);
        return found[0];
    }

    /** What a structure does to the ground around it, or null for nothing. */
    static GroundBeard.Adaptation adaptation(StructureKind kind) {
        switch (kind) {
            case PILLAGER_OUTPOST:
            case VILLAGE:
            case ABANDONED_CAMP:
                return GroundBeard.Adaptation.THIN;
            case ANCIENT_CITY:
                return GroundBeard.Adaptation.BOX;
            case TRAIL_RUINS:
                return GroundBeard.Adaptation.BURY;
            case TRIAL_CHAMBERS:
                return GroundBeard.Adaptation.ENCAPSULATE;
            default:
                return null;
        }
    }
}
