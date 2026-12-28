package com.akashiic.vitagenesis.structure;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.gen.structure.ComponentScatteredFeaturePieces;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureMineshaftStart;
import net.minecraft.world.gen.structure.StructureStart;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;
import com.akashiic.vitagenesis.overworld.blend.Blender;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;
import com.akashiic.vitagenesis.overworld.terrain.BaseHeights;
import com.akashiic.vitagenesis.overworld.terrain.ColumnCache;
import com.akashiic.vitagenesis.overworld.terrain.OverworldChunk;
import com.akashiic.vitagenesis.overworld.terrain.OverworldTerrainGenerator;

/**
 * Compares the structures of the overworld, and the ground around them, with those that the generator of the official
 * 26.4.1 server makes: tools/parity/GroundReference.java wrote the hashes. Without the files of the game only the
 * heights are compared.
 */
class GroundStructuresParityTest {

    private static final int MIN_Y = -64;
    private static final int REACH = 8;

    @BeforeAll
    static void registerBlocks() {
        BlockWorld.registerBlocks();
    }

    /** Everything of one world seed. */
    static final class Seed implements OverworldGround {

        final long seed;
        final OverworldNoises noises;
        final OverworldBiomes biomes;
        final ColumnCache columns;
        final BaseHeights heights;

        Seed(long seed) {
            this.seed = seed;
            this.noises = new OverworldNoises(seed);
            this.biomes = new OverworldBiomes(seed, this.noises);
            this.columns = new ColumnCache(this.noises);
            this.heights = new BaseHeights(this.noises, MIN_Y, (x, z) -> Blender.EMPTY);
        }

        @Override
        public OverworldBiome biome(int x, int y, int z, OverworldBiome last) {
            return this.biomes.cell(this.columns, x >> 2, y >> 2, z >> 2, last);
        }

        @Override
        public BiomeGenBase other(int x, int z, OverworldBiome biome) {
            return null;
        }

        @Override
        public int surface(int x, int z) {
            return this.heights.surface(x, z);
        }

        @Override
        public int floor(int x, int z) {
            return this.heights.floor(x, z);
        }

        @Override
        public void column(int x, int z, byte[] out) {
            this.heights.column(x, z, out);
        }

        @Override
        public boolean isOld(int chunkX, int chunkZ) {
            return false;
        }
    }

    private interface Finder {

        /** @return the text of what starts in a chunk, or null */
        String at(Seed seed, GroundStructures structures, int chunkX, int chunkZ);
    }

    private static void compare(String kind, StructureCases.Case made) {
        StructureCases.compare("ground.txt", "ground_", kind, made);
    }

    /** All places in an area that are on a grid. */
    private static void compare(String set, StructureGrid grid, int reach, Finder finder) throws IOException {
        try (GameData data = StructureCases.game()) {
            compare(set, (seed, chunkX, chunkZ) -> {
                Seed ground = new Seed(seed);
                GroundStructures structures = new GroundStructures(seed, data, ground);
                List<String> found = new ArrayList<>();
                for (int x = Math.floorDiv(chunkX - reach, grid.spacing); x
                    <= Math.floorDiv(chunkX + reach - 1, grid.spacing); x++)
                    for (int z = Math.floorDiv(chunkZ - reach, grid.spacing); z
                        <= Math.floorDiv(chunkZ + reach - 1, grid.spacing); z++) {
                            int[] at = grid.start(seed, x, z);
                            if (at[0] < chunkX - reach || at[0] >= chunkX + reach
                                || at[1] < chunkZ - reach
                                || at[1] >= chunkZ + reach) continue;
                            String text = finder.at(ground, structures, at[0], at[1]);
                            if (text != null) found.add(text);
                        }
                return found;
            });
        }
    }

    /** Without the names, as the pieces tell which one it is. */
    private static void compare(String set, StructureKind kind, int reach) throws IOException {
        compare(set, GroundStructures.grid(kind), reach, (seed, structures, x, z) -> {
            List<? extends Piece> pieces = structures.plan(kind, x, z);
            if (pieces == null || pieces.isEmpty()) return null;
            StringBuilder text = new StringBuilder(x + " " + z);
            // the official game moves those to the ground only when it builds them
            boolean flat = kind == StructureKind.IGLOO || kind == StructureKind.OCEAN_RUIN
                || kind == StructureKind.SHIPWRECK;
            for (Piece piece : pieces) {
                Box b = piece.box;
                text.append(" | ")
                    .append(flat ? b.minX + " " + b.minZ + " " + b.maxX + " " + b.maxZ : StructureCases.text(b));
            }
            return text.toString();
        });
    }

    private static String text(StructureStart start, int chunkX, int chunkZ) {
        if (start == null) return null;
        StringBuilder text = new StringBuilder(chunkX + " " + chunkZ);
        for (Object piece : start.getComponents()) text.append(" | ")
            .append(StructureCases.text(box(((StructureComponent) piece).getBoundingBox())));
        return text.toString();
    }

    private static Box box(StructureBoundingBox b) {
        return new Box(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
    }

    @Test
    void heights() {
        compare("heights", (seed, chunkX, chunkZ) -> {
            Seed ground = new Seed(seed);
            List<String> found = new ArrayList<>();
            for (int i = 0; i < 4096; i++) {
                int x = (chunkX << 4) + (i & 63) * 29;
                int z = (chunkZ << 4) + (i >> 6) * 31;
                found.add(x + " " + z + " " + ground.surface(x, z) + " " + ground.floor(x, z));
            }
            return found;
        });
    }

    @Test
    void villages() throws IOException {
        compare("villages", StructureKind.VILLAGE, 300);
    }

    @Test
    void outposts() throws IOException {
        compare("pillager_outposts", StructureKind.PILLAGER_OUTPOST, 400);
    }

    @Test
    void mansions() throws IOException {
        compare("woodland_mansions", StructureKind.MANSION, 1600);
    }

    @Test
    void camps() throws IOException {
        compare("abandoned_camp", StructureKind.ABANDONED_CAMP, 300);
    }

    @Test
    void trailRuins() throws IOException {
        compare("trail_ruins", StructureKind.TRAIL_RUINS, 300);
    }

    @Test
    void igloos() throws IOException {
        compare("igloos", StructureKind.IGLOO, 600);
    }

    @Test
    void oceanRuins() throws IOException {
        compare("ocean_ruins", StructureKind.OCEAN_RUIN, 200);
    }

    @Test
    void ruinedPortals() throws IOException {
        compare("ruined_portals", StructureKind.RUINED_PORTAL, 400);
    }

    @Test
    void shipwrecks() throws IOException {
        compare("shipwrecks", StructureKind.SHIPWRECK, 250);
    }

    @Test
    void monuments() throws IOException {
        compare("ocean_monuments", StructureKind.MONUMENT, 600);
    }

    @Test
    void cities() throws IOException {
        compare("ancient_cities", StructureKind.ANCIENT_CITY, 200);
    }

    @Test
    void chambers() throws IOException {
        compare("trial_chambers", StructureKind.TRIAL_CHAMBERS, 200);
    }

    @Test
    void treasures() throws IOException {
        compare(
            "buried_treasures",
            StructureKind.BURIED_TREASURE.grid,
            100,
            (seed, structures, x, z) -> structures.treasure(x, z, 0.01F) ? x + " " + z : null);
    }

    @Test
    void desertPyramids() throws IOException {
        temples("desert_pyramids", Temples.PYRAMIDS, 500, DesertPyramid.class);
    }

    @Test
    void jungleTemples() throws IOException {
        temples("jungle_temples", Temples.JUNGLE_TEMPLES, 800, ComponentScatteredFeaturePieces.JunglePyramid.class);
    }

    @Test
    void swampHuts() throws IOException {
        temples("swamp_huts", Temples.HUTS, 800, ComponentScatteredFeaturePieces.SwampHut.class);
    }

    private static void temples(String set, StructureGrid grid, int reach, Class<?> piece) throws IOException {
        compare(set, grid, reach, (seed, structures, x, z) -> {
            StructureStart start = Temples.plan(seed.seed, x, z, structures);
            return start == null || start.getComponents()
                .get(0)
                .getClass() != piece ? null : x + " " + z;
        });
    }

    @Test
    void mineshafts() throws IOException {
        compare(
            "mineshafts",
            new StructureGrid(0, 1, 0, false),
            64,
            (seed, structures, x,
                z) -> text(Mineshafts.plan(null, seed.seed, x, z, structures, StructureMineshaftStart::new), x, z));
    }

    @Test
    void strongholds() throws IOException {
        try (GameData data = StructureCases.game()) {
            compare("strongholds", (seed, x, z) -> {
                Seed ground = new Seed(seed);
                Rings rings = Strongholds.rings(seed, new GroundStructures(seed, data, ground));
                List<String> found = new ArrayList<>();
                for (int i = 0; i < rings.count(); i++) {
                    int[] at = rings.place(i);
                    found.add(text(Strongholds.plan(null, seed, at[0], at[1]), at[0], at[1]));
                }
                return found;
            });
        }
    }

    @Test
    void ground() throws IOException {
        try (GameData data = StructureCases.game()) {
            for (String set : new String[] { "villages", "pillager_outposts", "abandoned_camp", "trail_ruins",
                "ancient_cities", "trial_chambers", "strongholds" })
                compare("shaped_" + set, (seed, chunkX, chunkZ) -> shaped(data, seed, chunkX, chunkZ));
        }
    }

    /** A chunk with the structures around it. */
    private static Collection<String> shaped(GameData data, long seed, int chunkX, int chunkZ) {
        Seed ground = new Seed(seed);
        GroundStructures structures = new GroundStructures(seed, data, ground);
        GroundBeard beard = new GroundBeard(chunkX, chunkZ);
        for (StructureKind kind : new StructureKind[] { StructureKind.VILLAGE, StructureKind.PILLAGER_OUTPOST,
            StructureKind.ABANDONED_CAMP, StructureKind.TRAIL_RUINS, StructureKind.ANCIENT_CITY,
            StructureKind.TRIAL_CHAMBERS })
            GroundStructures.grid(kind)
                .near(seed, chunkX, chunkZ, REACH, (x, z) -> {
                    List<? extends Piece> pieces = structures.plan(kind, x, z);
                    if (pieces == null || pieces.isEmpty()) return;
                    Start start = new Start(kind, x, z, pieces);
                    if (GroundBeard.reaches(start.box, chunkX, chunkZ))
                        beard.add(start, GroundStructures.adaptation(kind));
                });
        Rings rings = Strongholds.rings(seed, structures);
        for (int i = 0; i < rings.count(); i++) {
            int[] about = rings.about(i);
            if (Math.abs(about[0] - chunkX) > 2 * REACH || Math.abs(about[1] - chunkZ) > 2 * REACH) continue;
            int[] at = rings.place(i);
            for (Object piece : Strongholds.plan(null, seed, at[0], at[1])
                .getComponents())
                beard.add(box(((StructureComponent) piece).getBoundingBox()), GroundBeard.Adaptation.BURY);
        }
        OverworldTerrainGenerator generator = new OverworldTerrainGenerator(seed, ground.noises, ground.biomes, MIN_Y);
        byte[] codes = new byte[OverworldChunk.size(MIN_Y)];
        generator.generate(
            generator.biomes(chunkX, chunkZ, Blender.EMPTY, id -> null),
            beard.isEmpty() ? null : beard,
            codes,
            new java.util.BitSet());
        List<String> found = new ArrayList<>();
        int i = 0;
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++)
            for (int y = MIN_Y; y < OverworldChunk.TOP; y++) found.add(x + " " + y + " " + z + " " + codes[i++]);
        return found;
    }
}
