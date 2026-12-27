package com.akashiic.vitagenesis.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;

import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureStart;

import org.junit.jupiter.api.Test;

/**
 * Compares the structures of the Nether with those of the classes of the official 26.4.1 server, over the same made-up
 * terrain: tools/parity/StructureReference.java wrote the hashes. What is made of structure files is only compared
 * where
 * parity.sh has left the official server, because those files are not part of this mod.
 */
class NetherStructuresParityTest {

    private static final File GAME = new File("build/parity/server/META-INF/versions/26.4.1/server-26.4.1.jar");
    private static final Path VALUES = Paths.get("build/parity/values");
    private static final int HEIGHT = 128;

    private interface Case {

        /** What is there, for the numbers in the name of the case. */
        Collection<String> of(long seed, int chunkX, int chunkZ);
    }

    @Test
    void places() {
        this.compare("places nether_complexes", (seed, x, z) -> places(StructureKind.FORTRESS, seed));
        this.compare("places nether_complexes", (seed, x, z) -> places(StructureKind.BASTION, seed));
        this.compare("places ruined_portals", (seed, x, z) -> places(StructureKind.RUINED_PORTAL_NETHER, seed));
        this.compare("places nether_fossils", (seed, x, z) -> places(StructureKind.NETHER_FOSSIL, seed));
    }

    private static List<String> places(StructureKind kind, long seed) {
        List<String> found = new ArrayList<>();
        for (int x = -20; x < 20; x++) for (int z = -20; z < 20; z++) {
            int[] at = kind.grid.start(seed, x, z);
            found.add(at[0] + " " + at[1]);
        }
        return found;
    }

    @Test
    void fortresses() {
        this.compare("fortress", (seed, x, z) -> {
            List<String> found = new ArrayList<>();
            for (Object piece : Fortresses.plan(null, seed, x, z)
                .getComponents()) {
                StructureBoundingBox b = ((StructureComponent) piece).getBoundingBox();
                found.add(text(new Box(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ)));
            }
            return found;
        });
    }

    /** Chunk by chunk, with the pieces of 1.7.10 in a world that has nothing but blocks. */
    @Test
    void blocksOfTheFortresses() {
        this.compare("fortress_blocks", (seed, x, z) -> {
            BlockWorld world = BlockWorld.create(TERRAIN);
            StructureStart start = Fortresses.plan(world, seed, x, z);
            StructureBoundingBox around = start.getBoundingBox();
            for (int cx = around.minX >> 4; cx <= around.maxX >> 4; cx++)
                for (int cz = around.minZ >> 4; cz <= around.maxZ >> 4; cz++) {
                    StructureBoundingBox area = new StructureBoundingBox(
                        cx << 4,
                        cz << 4,
                        (cx << 4) + 15,
                        (cz << 4) + 15);
                    start.generateStructure(world, new Random(0L), area);
                    for (Object piece : start.getComponents())
                        if (((StructureComponent) piece).getBoundingBox()
                            .intersectsWith(area)) Fortresses.finish(world, (StructureComponent) piece, area);
                }
            return world.text();
        });
    }

    @Test
    void blocksOfTheBastions() throws IOException {
        try (GameData data = game()) {
            this.compare("bastion_blocks", (seed, x, z) -> {
                Start start = new Start(StructureKind.BASTION, x, z, bastion(data, seed, x, z));
                RecordedLevel level = new RecordedLevel(TERRAIN);
                for (int cx = start.box.minX >> 4; cx <= start.box.maxX >> 4; cx++)
                    for (int cz = start.box.minZ >> 4; cz <= start.box.maxZ >> 4; cz++) {
                        Box area = Box.chunk(cx, cz, 0, 127);
                        start.place(new ChunkOf(level, area), area, new Random(0L));
                    }
                return blocks(level.written());
            });
        }
    }

    /** One chunk of a recorded level, without creatures. */
    private static final class ChunkOf implements StructureLevel {

        private final RecordedLevel level;
        private final Box area;

        ChunkOf(RecordedLevel level, Box area) {
            this.level = level;
            this.area = area;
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
        public boolean isBlock(int x, int y, int z, String block) {
            return this.level.isBlock(x, y, z, block);
        }

        @Override
        public boolean isProtected(int x, int y, int z) {
            return this.level.isProtected(x, y, z);
        }

        @Override
        public int surface(int x, int z) {
            return this.level.surface(x, z);
        }

        @Override
        public void set(int x, int y, int z, ModernState state, Map<String, Object> nbt) {
            this.level.set(x, y, z, state, nbt);
        }

        @Override
        public void entity(double x, double y, double z, Rotation rotation, Mirror mirror, Map<String, Object> nbt) {}

        @Override
        public void feature(String feature, int x, int y, int z, Random random) {
            throw new UnsupportedOperationException();
        }
    }

    @Test
    void groundOfTheFossils() {
        NetherBeard beard = new NetherBeard(
            Arrays.asList(new Box(3, 40, 5, 9, 44, 12), new Box(-6, 60, -3, 4, 63, 1), new Box(20, 50, 8, 26, 55, 13)));
        this.compare("beard", (seed, cx, cz) -> {
            List<String> found = new ArrayList<>();
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 0; y < HEIGHT; y++) found.add(
                x + " " + y + " " + z + " " + Integer.toHexString(Float.floatToIntBits(beard.density(x, y, z) + 0.0F)));
            return found;
        });
    }

    @Test
    void bastions() throws IOException {
        try (GameData data = game()) {
            this.compare("bastion_remnant", (seed, x, z) -> {
                List<String> found = new ArrayList<>();
                for (PoolPiece piece : bastion(data, seed, x, z)) found.add(text(piece.box));
                return found;
            });
        }
    }

    private static List<PoolPiece> bastion(GameData data, long seed, int x, int z) {
        return JigsawAssembler.assemble(
            data,
            data.object("worldgen/structure/bastion_remnant"),
            x << 4,
            33,
            z << 4,
            seed,
            StructureGrid.random(seed, x, z),
            new JigsawAssembler.Limits(1, 126, false),
            (gx, gz) -> { throw new AssertionError(); });
    }

    @Test
    void portals() throws IOException {
        try (GameData data = game()) {
            this.compare(
                "ruined_portal_nether",
                (seed, x, z) -> blocks(
                    NetherPortal.plan(data, seed, x, z, TERRAIN)
                        .blocks()));
        }
    }

    @Test
    void fossils() throws IOException {
        try (GameData data = game()) {
            this.compare("nether_fossil", (seed, x, z) -> {
                TemplatePiece fossil = SmallStructures.fossil(data, seed, x, z, TERRAIN);
                if (fossil == null) return new ArrayList<>();
                RecordedLevel level = new RecordedLevel(TERRAIN);
                fossil.place(level, null, null);
                return blocks(level.written());
            });
        }
    }

    private static GameData game() throws IOException {
        assumeTrue(GAME.isFile(), "needs the files of the game: run tools/parity/parity.sh");
        return new GameData(GAME);
    }

    private static Collection<String> blocks(Map<Long, RecordedLevel.Written> written) {
        Collection<String> found = new TreeSet<>();
        for (Map.Entry<Long, RecordedLevel.Written> e : written.entrySet()) {
            long at = e.getKey();
            ModernState state = e.getValue().state;
            StringBuilder text = new StringBuilder(state.id);
            for (String property : new String[] { "axis", "facing", "half", "type" }) {
                String value = state.get(property, "");
                boolean plain = value.isEmpty() || value.matches("y|left|right")
                    || value.equals("north")
                    || value.equals("bottom")
                    || value.equals("single");
                if (!plain) text.append(' ')
                    .append(property)
                    .append('=')
                    .append(value);
            }
            found.add(RecordedLevel.x(at) + " " + RecordedLevel.y(at) + " " + RecordedLevel.z(at) + " " + text);
        }
        return found;
    }

    private static String text(Box b) {
        return b.minX + " " + b.minY + " " + b.minZ + " " + b.maxX + " " + b.maxY + " " + b.maxZ;
    }

    /** Lines: the kind, the seed, the chunk (not for places), how many values and their hash. */
    private void compare(String kind, Case made) {
        int cases = 0;
        try (BufferedReader in = new BufferedReader(
            new InputStreamReader(
                NetherStructuresParityTest.class.getResourceAsStream("/parity/structures.txt"),
                StandardCharsets.UTF_8))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                if (!line.startsWith(kind + " ")) continue;
                cases++;
                String[] w = line.substring(kind.length() + 1)
                    .split(" ");
                boolean chunk = w.length > 3;
                Collection<String> found = made
                    .of(Long.parseLong(w[0]), chunk ? Integer.parseInt(w[1]) : 0, chunk ? Integer.parseInt(w[2]) : 0);
                String all = String.join("\n", found);
                String expected = w[w.length - 2] + " " + w[w.length - 1];
                String name = line.substring(0, line.length() - expected.length() - 1);
                String actual = found.size() + " " + sha1(all);
                if (!expected.equals(actual)) difference(name, new ArrayList<>(found));
                assertEquals(expected, actual, name);
            }
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        assertTrue(cases > 0, kind);
    }

    /** Tells the first difference, where parity.sh --values has left the values. */
    private static void difference(String name, List<String> found) throws IOException {
        Path values = VALUES.resolve(name.replace(' ', '_') + ".txt");
        if (!Files.isRegularFile(values)) return;
        List<String> expected = Files.readAllLines(values, StandardCharsets.UTF_8);
        for (int i = 0; i < Math.max(found.size(), expected.size()); i++) assertEquals(
            i < expected.size() ? expected.get(i) : "nothing",
            i < found.size() ? found.get(i) : "nothing",
            name + ", value " + i);
    }

    private static String sha1(String text) {
        try {
            StringBuilder hex = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-1")
                .digest(text.getBytes(StandardCharsets.UTF_8))) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    /** The one of tools/parity/StructureReference.java. */
    private static final NetherTerrain TERRAIN = new NetherTerrain() {

        @Override
        public BiomeGenBase biome(int x, int y, int z) {
            throw new AssertionError();
        }

        @Override
        public void column(int x, int z, boolean[] solid) {
            for (int y = 0; y < solid.length; y++) solid[y] = solid(x, y, z);
        }

        @Override
        public void blocks(int chunkX, int chunkZ, byte[] out) {
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 0; y < HEIGHT; y++)
                out[(x << 4 | z) << 7 | y] = block((chunkX << 4) + x, y, (chunkZ << 4) + z);
        }

        private byte block(int x, int y, int z) {
            if (y == 0 || y == HEIGHT - 1) return BEDROCK;
            if (!solid(x, y, z)) return y < 32 ? LAVA : AIR;
            return Math.floorMod(x + y + z, 5) == 0 ? NETHERRACK + 1 : NETHERRACK;
        }

        private boolean solid(int x, int y, int z) {
            return y < 5 || y > 122 || ((x >> 2) * 31 + (z >> 2) * 17 + (y >> 3) * 11 & 7) < 4;
        }
    };
}
