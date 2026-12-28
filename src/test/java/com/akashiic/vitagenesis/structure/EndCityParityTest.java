package com.akashiic.vitagenesis.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

/**
 * Compares the end cities with those of the classes of the official 26.4.1 server, over the same made-up ground:
 * tools/parity/EndCityReference.java wrote the hashes. All but the places is only compared where parity.sh has left the
 * official server, because the structure files are not part of this mod.
 */
class EndCityParityTest {

    @Test
    void places() {
        compare("places end_cities", (seed, chunkX, chunkZ) -> {
            List<String> found = new ArrayList<>();
            for (int x = -20; x < 20; x++) for (int z = -20; z < 20; z++) {
                int[] at = StructureKind.END_CITY.grid.start(seed, x, z);
                found.add(at[0] + " " + at[1]);
            }
            return found;
        });
    }

    @Test
    void pieces() throws IOException {
        try (GameData data = StructureCases.game()) {
            compare("end_city", (seed, x, z) -> {
                List<String> found = new ArrayList<>();
                List<EndCityPiece> pieces = EndCity.plan(data, seed, x, z, ground("end_highlands"));
                if (pieces != null) for (EndCityPiece piece : pieces) found.add(StructureCases.text(piece.box));
                return found;
            });
        }
    }

    /** Chunk by chunk, as they are written in the game. */
    @Test
    void blocks() throws IOException {
        try (GameData data = StructureCases.game()) {
            compare("end_city_blocks", (seed, x, z) -> {
                Collection<String> found = new TreeSet<>();
                build(data, seed, x, z).blocks.forEach((at, state) -> found.add(at + " " + StructureCases.text(state)));
                return found;
            });
        }
    }

    /** The loot of the chests, the shulkers, and the elytra in their frame. */
    @Test
    void contents() throws IOException {
        try (GameData data = StructureCases.game()) {
            compare("end_city_contents", (seed, x, z) -> {
                City city = build(data, seed, x, z);
                Collection<String> found = new TreeSet<>(city.entities);
                city.blocks.forEach(
                    (at, state) -> {
                        if (state.is("chest")) found.add(at + " chest " + city.loot.getOrDefault(at, ""));
                    });
                return found;
            });
        }
    }

    @Test
    void onlyTheHighlandsAndMidlandsHaveCities() throws IOException {
        try (GameData data = StructureCases.game()) {
            int x = 0;
            while (EndCity.plan(data, 0L, x, 0, ground("end_highlands")) == null) x++;
            assertNotNull(EndCity.plan(data, 0L, x, 0, ground("end_midlands")));
            for (String biome : new String[] { "the_end", "small_end_islands", "end_barrens" })
                assertNull(EndCity.plan(data, 0L, x, 0, ground(biome)), biome);
        }
    }

    @Test
    void chaosIslandsKeepTheCitiesAway() {
        Box island = new Box(9900, 60, 19900, 9950, 90, 19950);
        assertTrue(ChaosIslands.touch(10000, island));
        assertFalse(ChaosIslands.touch(0, island), "there are none");
        assertTrue(ChaosIslands.touch(10000, island.moved(-20000, 0, -40000 + 150)));
        assertFalse(ChaosIslands.touch(10000, island.moved(1000, 0, 0)));
        assertFalse(ChaosIslands.touch(10000, new Box(-50, 60, -50, 50, 90, 50)), "the middle of the End");
    }

    /** What the cities are made of is there with Et Futurum Chrono, in the right direction. */
    @Test
    void everyBlockHasItsLikeness() {
        LegacyBlocks blocks = new LegacyBlocks(name -> true);
        String[][] expected = { { "purpur_pillar[axis=x]", "etfuturum:purpur_pillar:4" },
            { "purpur_slab[type=top]", "etfuturum:purpur_slab:8" },
            { "purpur_slab[type=double]", "etfuturum:double_purpur_slab:0" },
            { "purpur_stairs[facing=west,half=top]", "etfuturum:purpur_stairs:5" },
            { "end_stone_bricks", "etfuturum:end_bricks:0" }, { "end_rod[facing=down]", "etfuturum:end_rod:0" },
            { "end_rod[facing=east]", "etfuturum:end_rod:5" },
            { "ender_chest[facing=south]", "minecraft:ender_chest:3" },
            { "dragon_wall_head[facing=north]", "etfuturum:dragon_head:1" },
            { "dragon_wall_head[facing=west]", "etfuturum:dragon_head:4" },
            { "magenta_wall_banner[facing=north]", "etfuturum:banner:2" } };
        for (String[] e : expected) assertEquals(e[1], String.valueOf(blocks.get(e[0])), e[0]);
    }

    private static void compare(String kind, StructureCases.Case made) {
        StructureCases.compare("end_cities.txt", "", kind, made);
    }

    private static City build(GameData data, long seed, int x, int z) {
        City city = new City();
        List<EndCityPiece> pieces = EndCity.plan(data, seed, x, z, ground("end_highlands"));
        if (pieces == null) return city;
        Start start = new Start(StructureKind.END_CITY, x, z, pieces);
        for (int cx = start.box.minX >> 4; cx <= start.box.maxX >> 4; cx++)
            for (int cz = start.box.minZ >> 4; cz <= start.box.maxZ >> 4; cz++) {
                city.area = Box.chunk(cx, cz, 0, 255);
                start.place(city, city.area, new Random(0L));
            }
        return city;
    }

    /** The one of tools/parity/EndCityReference.java. */
    private static EndTerrain ground(String biome) {
        return new EndTerrain() {

            @Override
            public String biome(int x, int y, int z) {
                return biome;
            }

            @Override
            public int height(int x, int z) {
                return 56 + ((x >> 2) * 31 + (z >> 2) * 17 & 15);
            }
        };
    }

    /** Takes what is written to one chunk after the other. */
    private static final class City implements StructureLevel {

        final Map<String, ModernState> blocks = new HashMap<>();
        final Map<String, String> loot = new HashMap<>();
        final Collection<String> entities = new TreeSet<>();
        Box area;

        @Override
        public long seed() {
            return 0L;
        }

        @Override
        public boolean contains(int x, int y, int z) {
            return this.area.contains(x, y, z);
        }

        @Override
        public boolean containsColumn(int x, int z) {
            return this.area.intersects(x, z, x, z);
        }

        @Override
        public void set(int x, int y, int z, ModernState state, Map<String, Object> nbt) {
            assertTrue(this.contains(x, y, z), "written to another chunk");
            String at = x + " " + y + " " + z;
            this.blocks.put(at, state);
            this.loot.put(at, nbt == null ? "" : Nbt.string(nbt, "LootTable", ""));
        }

        @Override
        public void entity(double x, double y, double z, Rotation rotation, Mirror mirror, Map<String, Object> nbt) {
            this.entities.add((int) Math.floor(x) + " " + (int) y + " " + (int) Math.floor(z) + " " + nbt.get("id"));
        }

        @Override
        public void itemFrame(int x, int y, int z, Dir facing, String item) {
            this.entities.add(x + " " + y + " " + z + " minecraft:item_frame " + facing.id + " " + item);
        }

        @Override
        public boolean isBlock(int x, int y, int z, String block) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isProtected(int x, int y, int z) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int surface(int x, int z) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void feature(String feature, int x, int y, int z, Random random) {
            throw new UnsupportedOperationException();
        }
    }
}
