package com.akashiic.vitagenesis.selftest;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.zip.CRC32;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.bellow.api.DeepConstants;
import com.akashiic.bellow.api.IDeepChunk;
import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.CaveConfig;
import com.akashiic.vitagenesis.GenStats;
import com.akashiic.vitagenesis.OverworldConfig;
import com.akashiic.vitagenesis.SurfaceConfig;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.feature.CaveBiomes;
import com.akashiic.vitagenesis.feature.CaveFeatures;
import com.akashiic.vitagenesis.layer.DeepLayer;
import com.akashiic.vitagenesis.layer.Ores;
import com.akashiic.vitagenesis.surface.NewChunks;
import com.akashiic.vitagenesis.surface.OceanLife;
import com.akashiic.vitagenesis.surface.SurfacePlants;

import cpw.mods.fml.common.registry.GameRegistry;

/**
 * Headless verification on a dedicated server ({@code tools/selftest.sh}), in separate JVMs:
 * <ul>
 * <li>{@code bootstrap}: Below Core generation off; area A is generated as a 1.7.10 world without deep layer.</li>
 * <li>{@code full}: area A is loaded from disk (retrogen) and area B generated fresh; then the nearest lush area (C)
 * and
 * dripstone area (D), and with Et Futurum Chrono a sulfur (G) and an ice area (H), are found and generated, and the
 * surface plants of new chunks are checked. All are measured and checked, and a checksum of their deep layer is
 * written.</li>
 * <li>{@code reload}: a new JVM reads every area back and compares the checksum (blocks, metadata, block light) and the
 * "lit" marks.</li>
 * <li>{@code nether} and {@code nether-reload}: {@link NetherTest}, in a world of its own.</li>
 * <li>{@code end} and {@code end-reload}: {@link EndTerrainTest}, in a world of its own.</li>
 * <li>{@code nether-structures}: the structures of the Nether in its new terrain, in another new world.</li>
 * <li>{@code overworld} and {@code overworld-reload}: {@link OverworldTest}, in a world of its own.</li>
 * <li>{@code overworld-structures}: {@link OldStructureTest} and those of {@link StructureTest} on the new surface;
 * a second time in the same world it also compares.</li>
 * <li>{@code overworld-maps}: {@link MapsTest}, on the new surface.</li>
 * <li>{@code overworld-old-ores}: the same with the ores of 1.7.10.</li>
 * <li>{@code overworld-plants}: {@link PlantsTest}, in one more.</li>
 * <li>{@code overworld-old} and {@code overworld-blend}: chunks of 1.7.10, and then the new surface around them.</li>
 * </ul>
 * The report is {@code vitagenesis-selftest-<phase>.txt} in the server directory.
 */
public final class SelfTest {

    /** Loaded radius around an area centre; chunks within LOADED - 3 are lit (5x5 decorated, each 3x3 with terrain). */
    static final int LOADED = 7;
    static final int MEASURED = LOADED - 3;
    static final int[] AREA_A = { 40, 40 };
    static final int[] AREA_B = { -60, 90 };
    /** Per-chunk checksums of area A at Y >= 0, written by bootstrap, compared after the retrogen. */
    static final String SURFACE_FILE = "vitagenesis-selftest-surface.txt";
    static final String ORE_SURVEY_FILE = "vitagenesis-ore-survey.txt";
    /** Chunks of area A whose population and that of their neighbours ended in bootstrap. */
    static final int SURFACE_RADIUS = LOADED - 2;

    /** Area of the seam test, far from the other areas and from spawn. */
    static final int[] AREA_E = { 120, -120 };
    static final String CHECKSUM_FILE = "vitagenesis-selftest-checksum.txt";

    private final List<String> lines = new ArrayList<>();
    private int failures;

    private SelfTest() {}

    public static void start() {
        MinecraftServer server = MinecraftServer.getServer();
        String phase = System.getProperty("vitagenesis.selftest.phase", "full");
        SelfTest test = new SelfTest();
        try {
            test.run(server.worldServerForDimension(0), phase);
        } catch (Throwable t) {
            test.fail("exception: " + t);
            VitaGenesis.LOG.error("[selftest] crashed", t);
        }
        test.line(test.failures == 0 ? "RESULT PASS" : "RESULT FAIL (" + test.failures + ")");
        for (String l : test.lines) VitaGenesis.LOG.info("[selftest] {}", l);
        try {
            Files
                .write(new File("vitagenesis-selftest-" + phase + ".txt").toPath(), test.lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            VitaGenesis.LOG.error("Cannot write the self test report", e);
        }
        if (Boolean.getBoolean("vitagenesis.selftest.exit")) server.initiateShutdown();
    }

    private void line(String s) {
        this.lines.add(s);
    }

    private void check(boolean ok, String what) {
        this.line((ok ? "PASS " : "FAIL ") + what);
        if (!ok) this.failures++;
    }

    private void fail(String what) {
        this.check(false, what);
    }

    private void run(WorldServer world, String phase) throws IOException {
        int minY = BellowAPI.getMinY(world);
        this.line("phase " + phase + ", floor " + minY + ", generators " + BellowAPI.getGeneratorIds());
        switch (phase) {
            case "bootstrap":
                this.check(minY < 0, "dimension 0 has a deep layer");
                long t0 = System.nanoTime();
                load(world, AREA_A);
                world.theChunkProviderServer.saveChunks(true, null);
                this.line(
                    String.format("area A generated without deep layer in %.1f s", (System.nanoTime() - t0) / 1e9));
                Chunk c = world.getChunkFromChunkCoords(AREA_A[0], AREA_A[1]);
                this.check(
                    ((IDeepChunk) c).bellow$getGenState() == DeepConstants.GEN_NONE,
                    "area A has no deep layer yet");
                String sums = surfaceSums(world, AREA_A);
                int[] ocean = findSea(world, "WARM", 0);
                if (ocean == null) {
                    this.fail("no warm ocean for the area from before");
                } else {
                    load(world, ocean);
                    world.theChunkProviderServer.saveChunks(true, null);
                    sums += surfaceSums(world, ocean);
                }
                Files.write(new File(SURFACE_FILE).toPath(), sums.getBytes(StandardCharsets.UTF_8));
                Files.write(new File(ORE_SURVEY_FILE).toPath(), oreSurvey(world).getBytes(StandardCharsets.UTF_8));
                return;
            case "full":
                this.full(world, minY);
                return;
            case "reload":
                this.reload(world, minY);
                return;
            case "structures":
                new StructureTest(this.report()).run();
                return;
            case "nether-structures":
                NetherTest.structures(this.report());
                return;
            case "nether":
            case "nether-reload":
                new NetherTest(this.report(), phase.equals("nether-reload")).run();
                return;
            case "end":
            case "end-reload":
                new EndTerrainTest(this.report(), phase.equals("end-reload")).run();
                return;
            case "overworld":
            case "overworld-old-ores":
            case "overworld-reload":
                new OverworldTest(this.report(), world).run(phase.equals("overworld-reload"));
                return;
            case "overworld-plants":
                new PlantsTest(this.report(), world).run();
                return;
            case "overworld-light":
            case "overworld-light-old":
                LightCheck.compare(this.report(), world);
                return;
            case "overworld-mods":
                new ModBiomesTest(this.report(), world).run();
                return;
            case "overworld-structures":
                new OldStructureTest(this.report(), world).run();
                new StructureTest(this.report()).runOverworld();
                return;
            case "overworld-maps":
                new MapsTest(this.report(), world).run();
                return;
            case "end-structures":
                new EndTest(this.report()).run();
                return;
            case "overworld-old":
                new OverworldTest(this.report(), world).old();
                return;
            case "overworld-blend":
                new OverworldTest(this.report(), world).blend();
                return;
            default:
                this.fail("unknown phase " + phase);
        }
    }

    private StructureTest.Report report() {
        return new StructureTest.Report() {

            @Override
            public void check(boolean ok, String what) {
                SelfTest.this.check(ok, what);
            }

            @Override
            public void line(String text) {
                SelfTest.this.line(text);
            }
        };
    }

    static void load(WorldServer world, int[] centre) {
        load(world, centre, LOADED);
    }

    public static void load(WorldServer world, int[] centre, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++)
                world.theChunkProviderServer.loadChunk(centre[0] + dx, centre[1] + dz);
        }
        // Below Core runs the stages after decoration (light, onLit) after the world tick; the self test runs before
        BellowAPI.runDeepStages(world);
    }

    private void full(WorldServer world, int minY) throws IOException {
        this.check(minY < 0, "dimension 0 has a deep layer");
        this.check(
            BellowAPI.getGeneratorIds()
                .contains(VitaGenesis.MODID + ":caves"),
            "generator registered with Below Core");
        long t0 = System.nanoTime();
        load(world, AREA_A);
        long t1 = System.nanoTime();
        this.surfaceUnchanged(world, AREA_A, 0);
        long t1b = System.nanoTime();
        load(world, AREA_B);
        long t2 = System.nanoTime();
        int chunks = (2 * LOADED + 1) * (2 * LOADED + 1);
        this.line(
            String.format(
                "area A (retrogen from disk): %.1f ms per chunk; area B (new): %.1f ms per chunk",
                (t1 - t0) / 1e6 / chunks,
                (t2 - t1b) / 1e6 / chunks));
        this.measure(world, minY, AREA_A, "A retrogen");
        this.measure(world, minY, AREA_B, "B new");
        List<int[]> areas = new ArrayList<>();
        areas.add(AREA_A);
        areas.add(AREA_B);
        CaveFeatures features = new CaveFeatures(world.getSeed());
        String[] names = { "C lush", "D dripstone", "G sulfur", "H ice" };
        int[] kinds = { CaveBiomes.LUSH, CaveBiomes.DRIPSTONE, CaveBiomes.SULFUR, CaveBiomes.ICE };
        Block[] markers = { CaveBlocks.mossBlock, CaveBlocks.dripstoneBlock, CaveBlocks.sulfur, CaveBlocks.icicle };
        // what else each has to contain, as far as the installed Et Futurum has it
        Block[][] contents = { { CaveBlocks.smallDripleaf, CaveBlocks.bigDripleaf, CaveBlocks.sporeBlossom },
            { CaveBlocks.pointedDripstone }, { CaveBlocks.cinnabar, CaveBlocks.sulfurSpike, CaveBlocks.potentSulfur },
            { Blocks.packed_ice, CaveBlocks.calcite, CaveBlocks.brittleIce, CaveBlocks.iceCrystal,
                Blocks.snow_layer } };
        for (int i = 0; i < names.length; i++) {
            if (markers[i] == null) {
                this.line("area " + names[i] + " skipped: its Et Futurum blocks are disabled");
                continue;
            }
            int[] area = findArea(world, features, kinds[i]);
            if (area == null) {
                this.fail("no " + names[i] + " area found within 600 chunks");
                continue;
            }
            load(world, area);
            Map<String, Integer> histogram = this
                .measure(world, minY, area, names[i] + " at chunk " + area[0] + "," + area[1]);
            int count = histogramPrefix(histogram, Block.blockRegistry.getNameForObject(markers[i]));
            this.check(
                count > 0,
                names[i] + " caves generated: " + count + " " + Block.blockRegistry.getNameForObject(markers[i]));
            for (Block b : contents[i]) {
                if (b == null) continue;
                int n = histogramPrefix(histogram, Block.blockRegistry.getNameForObject(b));
                this.check(n > 0, names[i] + " caves have " + n + " " + Block.blockRegistry.getNameForObject(b));
            }
            this.stable(world, minY, area, names[i]);
            areas.add(area);
        }
        this.surfacePlants(world);
        this.oceans(world);
        this.seamSetup(world);
        this.notOurs(world);
        this.emptyLayer(world, minY);
        this.otherDimension();
        this.externalFeatures();
        this.line(GenStats.report() + " (fluids: onLit, per lit chunk; the light stage itself is Below Core's)");
        world.theChunkProviderServer.saveChunks(true, null);
        StringBuilder sums = new StringBuilder();
        for (int[] area : areas) sums.append(area[0])
            .append(' ')
            .append(area[1])
            .append(' ')
            .append(checksum(world, minY, area))
            .append('\n');
        Files.write(
            new File(CHECKSUM_FILE).toPath(),
            sums.toString()
                .getBytes(StandardCharsets.UTF_8));
    }

    /** Whether Below Core lit the chunk and called VitaGenesis' {@code onLit} on it. */
    static boolean lit(Chunk c) {
        return (BellowAPI.getGeneratorStages(c, VitaGenesis.GENERATOR_ID) & DeepConstants.STAGE_ON_LIT) != 0
            && !BellowAPI.isLightPending(c);
    }

    /**
     * Chunk at the east edge of what area E decorates: decorated, but its 5x5 is not, so its light stage waits when
     * the server stops.
     */
    private static int[] seamTarget() {
        return new int[] { AREA_E[0] + LOADED - 1, AREA_E[1] };
    }

    /** First half of the seam test: the target is decorated and saved with its light stage pending. */
    private void seamSetup(WorldServer world) {
        load(world, AREA_E);
        int[] t = seamTarget();
        Chunk target = world.getChunkFromChunkCoords(t[0], t[1]);
        this.check(
            BellowAPI.isDecorated(target) && BellowAPI.isLightPending(target) && !lit(target),
            "seam set up: chunk at the edge decorated, light stage pending");
    }

    /**
     * Second half, in a new JVM: the target comes back from disk with its light pending; it is lit (and its fluids
     * started) once the chunks east of it are generated and decorated, and not before.
     */
    private void seamReload(WorldServer world) {
        int[] t = seamTarget();
        load(world, t, 1);
        Chunk target = world.getChunkFromChunkCoords(t[0], t[1]);
        boolean before = lit(target);
        load(world, t, 3);
        boolean after = lit(target);
        this.check(
            !before && after,
            "chunk saved with its light pending lit once its 5x5 is decorated (lit before " + before
                + ", after "
                + after
                + ")");
    }

    /**
     * VitaGenesis makes the layer on its own from what Below Core hands over (empty sections, or its provisional
     * stone): the
     * deep layer of one chunk is emptied (as Below Core will hand it over), two blocks a player could have placed are
     * put in it, and the layer stage runs again. Everything else must be the fill or the 1.18 bedrock floor.
     */
    /**
     * A dimension Below Core gives a deep layer to but that is not in {@code layer.dimensions} (the test enables the
     * Nether): VitaGenesis must not be asked there, so nothing of its layer appears (no deepslate, no stage records).
     */
    /** Self test only: the features of {@link TestFeatures}, through the public API. */
    public static void registerFeatures() {
        String phase = System.getProperty("vitagenesis.selftest.phase", "full");
        if (phase.startsWith("nether")) NetherTest.configure(phase.equals("nether-structures"));
        if (phase.startsWith("end")) EndTerrainTest.configure();
        if (phase.startsWith("overworld"))
            OverworldTest.configure(!phase.endsWith("-old"), phase.equals("overworld-old-ores"));
        // the other phases are about the deep layer and the structures of a world with the ground of 1.7.10
        else OverworldConfig.enabled = false;
        TestFeatures.register();
    }

    /**
     * The features registered through the public API ran once per decorated chunk of area A, each in its step (the
     * one in UNDERGROUND_ORES before the one in VEGETAL_DECORATION), the failing one between them did not stop the
     * decoration, none ran in the Nether (not in layer.dimensions), and they are part of the generator's version.
     */
    private void externalFeatures() {
        int chunks = 0;
        int inOrder = 0;
        for (int dx = -MEASURED; dx <= MEASURED; dx++) {
            for (int dz = -MEASURED; dz <= MEASURED; dz++) {
                String k = TestFeatures.key(0, AREA_A[0] + dx, AREA_A[1] + dz);
                chunks++;
                Long ores = TestFeatures.ORES_SEQ.get(k);
                Long vegetal = TestFeatures.VEGETAL_SEQ.get(k);
                if (ores != null && vegetal != null && ores < vegetal) inOrder++;
            }
        }
        int nether = 0;
        for (String k : TestFeatures.ORES_SEQ.keySet()) if (k.startsWith("-1/")) nether++;
        for (String k : TestFeatures.VEGETAL_SEQ.keySet()) if (k.startsWith("-1/")) nether++;
        String version = BellowAPI.getGeneratorIds()
            .toString();
        this.check(
            inOrder == chunks && nether == 0,
            "features of other mods ran in their steps despite a failing one: " + inOrder
                + "/"
                + chunks
                + " chunks in order, "
                + nether
                + " calls in the Nether");
        for (String line : com.akashiic.vitagenesis.feature.ExternalFeatures.report()) this.line(line);
        this.check(
            com.akashiic.vitagenesis.feature.ExternalFeatures.describe()
                .contains("+feature:" + TestFeatures.ORES + "@1"),
            "registered features are part of the generator's version " + version);
    }

    private void otherDimension() {
        WorldServer nether = net.minecraftforge.common.DimensionManager.getWorld(-1);
        if (nether == null || BellowAPI.getMinY(nether) >= 0) {
            this.line("other dimension skipped: the Nether has no deep layer in this run");
            return;
        }
        int minY = BellowAPI.getMinY(nether);
        load(nether, new int[] { 3, 3 }, 3);
        Chunk c = nether.getChunkFromChunkCoords(3, 3);
        int stages = BellowAPI.getGeneratorStages(c, VitaGenesis.GENERATOR_ID);
        int deepslate = 0;
        int blocks = 0;
        for (int y = minY; y < 0; y++) {
            ExtendedBlockStorage ebs = BellowAPI.getDeepSection(c, y >> 4);
            if (ebs == null) continue;
            for (int i = 0; i < 256; i++) {
                Block b = ebs.getBlockByExtId(i & 15, y & 15, i >> 4);
                if (b.getMaterial() != Material.air) blocks++;
                if (b == DeepLayer.fill && DeepLayer.fill != Blocks.stone) deepslate++;
            }
        }
        this.check(
            stages == 0 && deepslate == 0,
            "dimension not in layer.dimensions (Nether, floor " + minY
                + ") left to others: VitaGenesis stages "
                + stages
                + ", its fill blocks "
                + deepslate
                + " (deep blocks there: "
                + blocks
                + ")");
    }

    private void emptyLayer(WorldServer world, int minY) {
        int[] g = { 200, 200 };
        load(world, g, 0);
        Chunk c = world.getChunkFromChunkCoords(g[0], g[1]);
        for (int sy = minY >> 4; sy < 0; sy++) {
            ExtendedBlockStorage ebs = BellowAPI.getDeepSection(c, sy);
            for (int i = 0; i < 4096; i++) ebs.func_150818_a(i & 15, i >> 8, i >> 4 & 15, Blocks.air);
        }
        BellowAPI.getDeepSection(c, -2)
            .func_150818_a(5, 2, 5, Blocks.glass); // y -30
        BellowAPI.getDeepSection(c, minY >> 4)
            .func_150818_a(7, 1, 7, Blocks.glass); // floor band
        DeepLayer.generate(c, minY, DeepLayer.bedrockRandom(world.getSeed()));
        int glass = 0;
        int other = 0;
        int bedrock = 0;
        int floorBroken = 0;
        for (int y = minY; y < 0; y++) {
            ExtendedBlockStorage ebs = BellowAPI.getDeepSection(c, y >> 4);
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    Block b = ebs.getBlockByExtId(x, y & 15, z);
                    if (b == Blocks.glass) glass++;
                    else if (b == Blocks.bedrock) bedrock++;
                    else if (b != DeepLayer.fill || ebs.getExtBlockMetadata(x, y & 15, z) != DeepLayer.fillMeta)
                        other++;
                    if (y == minY && b != Blocks.bedrock) floorBroken++;
                }
            }
        }
        // 256 * (1 + 0.8 + 0.6 + 0.4 + 0.2) = 768 bedrock blocks expected
        this.check(
            glass == 2 && other == 0 && floorBroken == 0 && bedrock > 650 && bedrock < 880,
            "empty deep layer made by VitaGenesis: placed blocks kept " + glass
                + "/2, other blocks "
                + other
                + ", floor broken "
                + floorBroken
                + ", bedrock "
                + bedrock
                + " (~768)");
    }

    /**
     * A chunk decorated while VitaGenesis was off may hold what players built: its fluids must not be started. Area F
     * is decorated with VitaGenesis off (its 5x5 not yet, so it is not lit), a still water source is put next to an
     * air room in it (as a player could), then its 5x5 is decorated with VitaGenesis on, which lights it and calls
     * {@code onLit}.
     */
    private void notOurs(WorldServer world) {
        int[] f = { -130, -130 };
        boolean enabled = CaveConfig.enabled;
        CaveConfig.enabled = false;
        try {
            load(world, f, 2);
        } finally {
            CaveConfig.enabled = enabled;
        }
        int x0 = (f[0] << 4) + 6;
        int z0 = (f[1] << 4) + 6;
        int y0 = -30;
        for (int x = x0; x < x0 + 3; x++) {
            for (int y = y0; y < y0 + 3; y++) {
                for (int z = z0; z < z0 + 3; z++) world.setBlock(x, y, z, Blocks.air, 0, 2);
            }
        }
        world.setBlock(x0 - 1, y0, z0, Blocks.water, 0, 2);
        Chunk centre = world.getChunkFromChunkCoords(f[0], f[1]);
        boolean before = lit(centre);
        load(world, f, 4);
        // a started source turns into flowing water (BlockStaticLiquid.setNotStationary)
        this.check(
            !before && lit(centre) && world.getBlock(x0 - 1, y0, z0) == Blocks.water,
            "chunk decorated while VitaGenesis was off: lit, fluids left alone (lit before " + before
                + ", after "
                + lit(centre)
                + ", water still: "
                + (world.getBlock(x0 - 1, y0, z0) == Blocks.water)
                + ")");
    }

    /**
     * The blocks of the 1.17+ caves that can fall or pop off must be able to stay where they were generated.
     */
    private void stable(WorldServer world, int minY, int[] area, String name) {
        List<Block> kinds = new ArrayList<>();
        for (Block b : new Block[] { CaveBlocks.pointedDripstone, CaveBlocks.sulfurSpike, CaveBlocks.potentSulfur,
            CaveBlocks.icicle, CaveBlocks.brittleIce, CaveBlocks.iceCrystal, CaveBlocks.sporeBlossom,
            CaveBlocks.smallDripleaf, CaveBlocks.bigDripleaf, CaveBlocks.bigDripleafStem, Blocks.snow_layer })
            if (b != null) kinds.add(b);
        this.updateAll(world, area, MEASURED, minY, -1, kinds, "area " + name);
    }

    /**
     * Sends every block of these kinds a neighbour update: none may break. Some take another shape, which is how newer
     * versions generate them too: half of the tips that meet are left unmerged, and two sulfur pools can overlap.
     */
    private int updateAll(WorldServer world, int[] area, int radius, int fromY, int toY, List<Block> kinds,
        String name) {
        int total = 0;
        Map<String, Integer> lost = new TreeMap<>();
        Map<String, Integer> reshaped = new TreeMap<>();
        for (int x = area[0] - radius << 4; x < area[0] + radius + 1 << 4; x++) {
            for (int z = area[1] - radius << 4; z < area[1] + radius + 1 << 4; z++) {
                for (int y = fromY; y <= toY; y++) {
                    Block b = world.getBlock(x, y, z);
                    if (!kinds.contains(b)) continue;
                    int meta = world.getBlockMetadata(x, y, z);
                    total++;
                    boolean stays = b.canBlockStay(world, x, y, z);
                    b.onNeighborBlockChange(world, x, y, z, Blocks.stone);
                    if (!stays || world.getBlock(x, y, z) != b) {
                        lost.merge(
                            Block.blockRegistry.getNameForObject(b) + " on "
                                + Block.blockRegistry.getNameForObject(world.getBlock(x, y - 1, z)),
                            1,
                            Integer::sum);
                    } else if (world.getBlockMetadata(x, y, z) != meta) {
                        reshaped.merge(Block.blockRegistry.getNameForObject(b) + ":" + meta, 1, Integer::sum);
                    }
                }
            }
        }
        // the decoration of the next chunk puts the discs of sand, gravel and clay beside water under plants that are
        // already there, vanilla flowers too
        int discs = 0;
        for (Map.Entry<String, Integer> e : lost.entrySet()) {
            if (e.getKey()
                .matches(".* on minecraft:(sand|gravel|clay)")) discs += e.getValue();
        }
        this.check(
            lost.isEmpty() || fromY >= 0 && discs * 20 < total
                && discs == lost.values()
                    .stream()
                    .mapToInt(Integer::intValue)
                    .sum(),
            name + ": " + total + " blocks stay after a neighbour update, lost: " + lost + ", reshaped: " + reshaped);
        return total;
    }

    /**
     * The surface plants: present in new chunks of the biomes they belong to and stable there, and absent from the
     * chunks of area A, which were there before, even when the chunks next to them are generated and populated now.
     */
    private void surfacePlants(WorldServer world) {
        List<Block> plants = SurfacePlants.plants();
        if (plants.isEmpty()) {
            this.line("surface plants skipped: the installed Et Futurum has none of them");
            return;
        }
        load(world, AREA_A, LOADED + 2);
        int old = 0;
        int inOld = 0;
        int inNew = 0;
        for (int dx = -LOADED - 2; dx <= LOADED + 2; dx++) {
            for (int dz = -LOADED - 2; dz <= LOADED + 2; dz++) {
                Chunk c = world.getChunkFromChunkCoords(AREA_A[0] + dx, AREA_A[1] + dz);
                boolean before = Math.max(Math.abs(dx), Math.abs(dz)) <= LOADED;
                if (before && NewChunks.isNew(c)) this.fail("chunk from before taken for new");
                before = !NewChunks.isNew(c); // generating area A touched some chunks around it
                int n = 0;
                for (int i = 0; i < 1 << 16; i++) if (plants.contains(c.getBlock(i & 15, i >> 8, i >> 4 & 15))) n++;
                if (before) {
                    old++;
                    inOld += n;
                } else inNew += n;
            }
        }
        this.check(
            inOld == 0,
            "no surface plant in the " + old + " chunks from before (" + inNew + " in the new ones around them)");
        BiomeGenBase[] biomes = { BiomeGenBase.roofedForest, BiomeGenBase.desert, BiomeGenBase.birchForest,
            BiomeGenBase.forest, BiomeGenBase.plains, BiomeGenBase.swampland, BiomeGenBase.mesaPlateau,
            BiomeGenBase.icePlains };
        Map<String, Integer> all = new TreeMap<>();
        for (BiomeGenBase biome : biomes) {
            int[] area = findBiome(world, biome);
            if (area == null) {
                this.line("surface plants: no " + biome.biomeName + " within 4000 blocks");
                continue;
            }
            load(world, area, 5);
            Map<String, Integer> here = new TreeMap<>();
            for (int x = area[0] - 4 << 4; x < area[0] + 5 << 4; x++) {
                for (int z = area[1] - 4 << 4; z < area[1] + 5 << 4; z++) {
                    for (int y = 0; y < 256; y++) {
                        Block b = world.getBlock(x, y, z);
                        if (!plants.contains(b)) continue;
                        String name = Block.blockRegistry.getNameForObject(b);
                        here.merge(name.substring(name.indexOf(':') + 1), 1, Integer::sum);
                    }
                }
            }
            for (Map.Entry<String, Integer> e : here.entrySet()) all.merge(e.getKey(), e.getValue(), Integer::sum);
            this.line("surface plants, " + biome.biomeName + " at chunk " + area[0] + "," + area[1] + ": " + here);
            this.updateAll(world, area, 4, 0, 255, plants, "surface of " + biome.biomeName);
        }
        this.check(
            all.size() == plants.size(),
            "every surface plant generated somewhere: " + all.size() + "/" + plants.size() + " " + all);
    }

    /**
     * The oceans of newer versions: an ocean from before gets nothing while the new chunks around it do, a new one gets
     * nothing while they are switched off, and each kind of ocean has its plants, which stay and are lit.
     */
    private void oceans(WorldServer world) throws IOException {
        List<Block> life = OceanLife.blocks();
        if (life.isEmpty()) {
            this.line("oceans skipped: the installed Et Futurum has none of their blocks");
            return;
        }
        int[] old = findSea(world, "WARM", 0);
        load(world, old, LOADED + 3);
        int[] inOld = new int[2];
        int[] inNew = new int[2];
        for (int dx = -LOADED - 2; dx <= LOADED + 2; dx++) {
            for (int dz = -LOADED - 2; dz <= LOADED + 2; dz++) {
                Chunk c = world.getChunkFromChunkCoords(old[0] + dx, old[1] + dz);
                if (NewChunks.isNew(c) && Math.max(Math.abs(dx), Math.abs(dz)) <= LOADED)
                    this.fail("ocean chunk from before taken for new");
                int[] sum = NewChunks.isNew(c) ? inNew : inOld;
                sum[0]++;
                for (int i = 0; i < 1 << 16; i++) if (life.contains(c.getBlock(i & 15, i >> 8, i >> 4 & 15))) sum[1]++;
            }
        }
        this.check(
            inOld[1] == 0 && inNew[1] > 0,
            "ocean from before at chunk " + old[0]
                + ","
                + old[1]
                + ": "
                + inOld[1]
                + " ocean blocks in its "
                + inOld[0]
                + " chunks, "
                + inNew[1]
                + " in the "
                + inNew[0]
                + " new ones around them");
        int perArea = (2 * SURFACE_RADIUS + 1) * (2 * SURFACE_RADIUS + 1);
        this.surfaceUnchanged(world, old, perArea);
        int[] off = findSea(world, "WARM", 1);
        if (off != null) {
            SurfaceConfig.oceans = false;
            try {
                load(world, off, 3);
            } finally {
                SurfaceConfig.oceans = true;
            }
            Map<String, Integer> none = this.count(world, off, 2, life);
            this.check(none.isEmpty(), "surface.oceans=false generates nothing in a warm ocean: " + none);
        }
        Map<String, Integer> all = new TreeMap<>();
        for (String sea : new String[] { "WARM", "LUKEWARM", "DEEP_LUKEWARM", "NORMAL", "DEEP", "COLD", "DEEP_COLD",
            "RIVER", "SWAMP" }) {
            int[] area = findSea(world, sea, "WARM".equals(sea) ? 2 : 0);
            if (area == null) {
                this.line("oceans: no " + sea + " found");
                continue;
            }
            long t = System.nanoTime();
            load(world, area, 7);
            double ms = (System.nanoTime() - t) / 1e6 / 225;
            Map<String, Integer> here = this.count(world, area, MEASURED, life);
            for (Map.Entry<String, Integer> e : here.entrySet()) all.merge(e.getKey(), e.getValue(), Integer::sum);
            Map<String, Integer> floor = this
                .count(world, area, MEASURED, java.util.Arrays.asList(Blocks.sand, Blocks.gravel));
            this.line(
                String.format("oceans, %s at chunk %d,%d (%.1f ms per chunk): ", sea, area[0], area[1], ms) + here
                    + " floor "
                    + floor);
            this.seaPickleLight(world, area);
            this.waterInBlocks(world, area);
            this.updateAll(world, area, MEASURED, 0, 255, life, "life of " + sea);
        }
        this.check(
            all.size() == life.size(),
            "every ocean block generated somewhere: " + all.size() + "/" + life.size() + " " + all);
    }

    private Map<String, Integer> count(WorldServer world, int[] area, int radius, List<Block> kinds) {
        Map<String, Integer> out = new TreeMap<>();
        for (int x = area[0] - radius << 4; x < area[0] + radius + 1 << 4; x++) {
            for (int z = area[1] - radius << 4; z < area[1] + radius + 1 << 4; z++) {
                for (int y = 0; y < 128; y++) {
                    Block b = world.getBlock(x, y, z);
                    if (!kinds.contains(b)) continue;
                    String name = Block.blockRegistry.getNameForObject(b);
                    out.merge(name.substring(name.indexOf(':') + 1), 1, Integer::sum);
                }
            }
        }
        return out;
    }

    /** Glowing sea pickles have their light, and so has the water above them. */
    private void seaPickleLight(WorldServer world, int[] area) {
        Block pickle = GameRegistry.findBlock("etfuturum", "sea_pickle");
        if (pickle == null) return;
        int total = 0;
        int glowing = 0;
        int off = 0;
        int dark = 0;
        for (int x = area[0] - MEASURED << 4; x < area[0] + MEASURED + 1 << 4; x++) {
            for (int z = area[1] - MEASURED << 4; z < area[1] + MEASURED + 1 << 4; z++) {
                for (int y = 0; y < 128; y++) {
                    if (world.getBlock(x, y, z) != pickle) continue;
                    total++;
                    int light = pickle.getLightValue(world, x, y, z);
                    if (light == 0) {
                        // without a mod for water in blocks a pickle needs water above it, and a coral can be there
                        if (world.getBlock(x, y + 1, z)
                            .getMaterial() == Material.water) off++;
                        continue;
                    }
                    glowing++;
                    int above = world.getSavedLightValue(EnumSkyBlock.Block, x, y + 1, z);
                    if (world.getSavedLightValue(EnumSkyBlock.Block, x, y, z) < light
                        || above < light - Math.max(1, world.getBlockLightOpacity(x, y + 1, z))) {
                        dark++;
                        this.line(
                            String.format(
                                "dark sea pickle at %d %d %d: light %d of %d, %d above in %s",
                                x,
                                y,
                                z,
                                world.getSavedLightValue(EnumSkyBlock.Block, x, y, z),
                                light,
                                above,
                                Block.blockRegistry.getNameForObject(world.getBlock(x, y + 1, z))));
                    }
                }
            }
        }
        if (total > 0) this.check(
            dark == 0 && off == 0,
            "sea pickles: " + total
                + ", "
                + glowing
                + " glowing, "
                + off
                + " below water that do not, "
                + dark
                + " without their light around them");
    }

    /** With a mod that lets blocks hold water, the corals, fans and sea pickles are full of it. */
    private void waterInBlocks(WorldServer world, int[] area) {
        java.lang.reflect.Method isWaterlogged;
        try {
            Class<?> water = Class.forName("ganymedes01.etfuturum.compat.CompatWater");
            if (!(Boolean) water.getMethod("hasWaterlogging")
                .invoke(null)) return;
            isWaterlogged = water.getMethod("isWaterlogged", IBlockAccess.class, int.class, int.class, int.class);
            int total = 0;
            int dry = 0;
            for (int x = area[0] - MEASURED << 4; x < area[0] + MEASURED + 1 << 4; x++) {
                for (int z = area[1] - MEASURED << 4; z < area[1] + MEASURED + 1 << 4; z++) {
                    for (int y = 0; y < 128; y++) {
                        Block b = world.getBlock(x, y, z);
                        if (b.getMaterial() != Material.coral || !OceanLife.blocks()
                            .contains(b)) continue;
                        total++;
                        if (!(Boolean) isWaterlogged.invoke(null, world, x, y, z)) dry++;
                    }
                }
            }
            if (total > 0) this.check(dry == 0, "corals and sea pickles hold water: " + (total - dry) + "/" + total);
        } catch (ReflectiveOperationException e) {
            this.fail("water in blocks: " + e);
        }
    }

    /** The n-th area (spaced apart, from the origin) where 9 columns 32 blocks apart are all in this kind of sea. */
    public static int[] findSea(WorldServer world, String sea, int n) {
        int spread = "RIVER".equals(sea) ? 1 : 32;
        List<int[]> found = new ArrayList<>();
        for (int r = 0; r <= 400; r += 3) {
            for (int a = -r; a <= r; a += 3) {
                candidates: for (int[] c : new int[][] { { a, -r }, { a, r }, { -r, a }, { r, a } }) {
                    for (int i = 0; i < 9; i++) {
                        int x = (c[0] << 4) + 8 + (i % 3 - 1) * spread;
                        int z = (c[1] << 4) + 8 + (i / 3 - 1) * spread;
                        if (!sea.equals(OceanLife.seaName(world, x, z))) continue candidates;
                    }
                    for (int[] f : found)
                        if (Math.max(Math.abs(f[0] - c[0]), Math.abs(f[1] - c[1])) < 24) continue candidates;
                    if (found.size() == n) return c;
                    found.add(c);
                }
            }
        }
        return null;
    }

    /** A chunk with this biome near the origin, or null. */
    public static int[] findBiome(WorldServer world, BiomeGenBase biome) {
        ChunkPosition p = world.getWorldChunkManager()
            .findBiomePosition(0, 0, 4000, Collections.singletonList(biome), new Random(1));
        return p == null ? null : new int[] { p.chunkPosX >> 4, p.chunkPosZ >> 4 };
    }

    /** The nearest area (from the origin) where at least half of a 5x5 sample of columns has the cave biome. */
    public static int[] findArea(WorldServer world, CaveFeatures features, int kind) {
        // the sulfur and ice caves are narrower
        int spacing = kind == CaveBiomes.SULFUR || kind == CaveBiomes.ICE ? 16 : 32;
        for (int r = 0; r <= 600; r += 6) {
            for (int a = -r; a <= r; a += 6) {
                int[][] candidates = { { a, -r }, { a, r }, { -r, a }, { r, a } };
                for (int[] c : candidates) {
                    int hits = 0;
                    for (int i = -2; i <= 2; i++) {
                        for (int j = -2; j <= 2; j++) {
                            int x = (c[0] << 4) + 8 + i * spacing;
                            int z = (c[1] << 4) + 8 + j * spacing;
                            if (features.caveBiome(world, x, z) == kind) hits++;
                        }
                    }
                    if (hits >= 13) return c;
                }
            }
        }
        return null;
    }

    private void reload(WorldServer world, int minY) throws IOException {
        List<int[]> areas = new ArrayList<>();
        List<String> expected = new ArrayList<>();
        for (String l : Files.readAllLines(new File(CHECKSUM_FILE).toPath(), StandardCharsets.UTF_8)) {
            String[] f = l.trim()
                .split(" ");
            if (f.length != 3) continue;
            areas.add(new int[] { Integer.parseInt(f[0]), Integer.parseInt(f[1]) });
            expected.add(f[2]);
        }
        for (int i = 0; i < areas.size(); i++) {
            int[] area = areas.get(i);
            load(world, area);
            String actual = checksum(world, minY, area);
            this.check(
                expected.get(i)
                    .equals(actual),
                "area at chunk " + area[0]
                    + ","
                    + area[1]
                    + " read back unchanged (blocks, metadata, block light): "
                    + actual);
        }
        int lit = 0;
        int total = 0;
        for (int[] area : areas) {
            for (int dx = -MEASURED; dx <= MEASURED; dx++) {
                for (int dz = -MEASURED; dz <= MEASURED; dz++) {
                    total++;
                    if (lit(world.getChunkFromChunkCoords(area[0] + dx, area[1] + dz))) lit++;
                }
            }
        }
        this.check(lit == total, "lit marks restored from disk: " + lit + "/" + total);
        this.seamReload(world);
    }

    /**
     * Blocks and metadata at Y >= 0 of the chunks of area A that are fully populated (their neighbours too, so no later
     * population writes into them). The old bedrock at Y 0..4 may become the deep block (Below Core's documented
     * legacy bedrock replacement): bedrock and deepslate hash the same there.
     */
    /**
     * What the pack's own generators put at Y >= 0 of the pre-generated area A, for every ore Et Futurum has a
     * deepslate variant of: blocks per chunk, the Y range and the mean Y. The built-in list of {@code layer.packOres}
     * come from it.
     */
    private static String oreSurvey(WorldServer world) {
        Map<Long, Ores.EfrOre> keys = new java.util.HashMap<>();
        for (Ores.EfrOre o : Ores.etFuturumDeepslateMap())
            keys.put((long) Block.getIdFromBlock(o.from) << 4 | o.fromMeta & 15, o);
        Map<Long, int[]> stats = new TreeMap<>(); // count, minY, maxY, sumY
        int chunks = 0;
        for (int dx = -SURFACE_RADIUS; dx <= SURFACE_RADIUS; dx++) {
            for (int dz = -SURFACE_RADIUS; dz <= SURFACE_RADIUS; dz++) {
                chunks++;
                ExtendedBlockStorage[] sections = world.getChunkFromChunkCoords(AREA_A[0] + dx, AREA_A[1] + dz)
                    .getBlockStorageArray();
                for (int sy = 0; sy < sections.length; sy++) {
                    ExtendedBlockStorage ebs = sections[sy];
                    if (ebs == null) continue;
                    for (int i = 0; i < 4096; i++) {
                        int x = i & 15;
                        int y = i >> 8;
                        int z = i >> 4 & 15;
                        Block b = ebs.getBlockByExtId(x, y, z);
                        long key = (long) Block.getIdFromBlock(b) << 4 | ebs.getExtBlockMetadata(x, y, z) & 15;
                        if (!keys.containsKey(key)) continue;
                        int wy = (sy << 4) + y;
                        int[] st = stats.computeIfAbsent(key, k -> new int[] { 0, 999, -999, 0 });
                        st[0]++;
                        st[1] = Math.min(st[1], wy);
                        st[2] = Math.max(st[2], wy);
                        st[3] += wy;
                    }
                }
            }
        }
        StringBuilder out = new StringBuilder(
            "# ore, blocks per chunk, minY, maxY, mean Y -> deepslate variant [ore dictionary]; " + chunks
                + " chunks\n");
        for (Map.Entry<Long, int[]> e : stats.entrySet()) {
            Ores.EfrOre o = keys.get(e.getKey());
            int[] st = e.getValue();
            out.append(GameRegistry.findUniqueIdentifierFor(o.from))
                .append(':')
                .append(o.fromMeta)
                .append(
                    String
                        .format(" %.2f %d %d %.0f -> ", st[0] / (double) chunks, st[1], st[2], st[3] / (double) st[0]))
                .append(GameRegistry.findUniqueIdentifierFor(o.to))
                .append(':')
                .append(o.toMeta)
                .append(' ')
                .append(o.names)
                .append('\n');
        }
        return out.toString();
    }

    private static String surfaceSums(WorldServer world, int[] area) {
        StringBuilder out = new StringBuilder();
        for (int dx = -SURFACE_RADIUS; dx <= SURFACE_RADIUS; dx++) {
            for (int dz = -SURFACE_RADIUS; dz <= SURFACE_RADIUS; dz++) {
                Chunk c = world.getChunkFromChunkCoords(area[0] + dx, area[1] + dz);
                CRC32 crc = new CRC32();
                ExtendedBlockStorage[] sections = c.getBlockStorageArray();
                for (int sy = 0; sy < sections.length; sy++) {
                    ExtendedBlockStorage ebs = sections[sy];
                    if (ebs == null) continue;
                    for (int i = 0; i < 4096; i++) {
                        int x = i & 15;
                        int z = i >> 4 & 15;
                        int y = i >> 8;
                        Block b = ebs.getBlockByExtId(x, y, z);
                        boolean legacyFloor = sy == 0 && y <= 4 && (b == Blocks.bedrock || b == CaveBlocks.deepslate);
                        crc.update(legacyFloor ? -1 : Block.getIdFromBlock(b));
                        crc.update(legacyFloor ? 0 : ebs.getExtBlockMetadata(x, y, z));
                    }
                }
                out.append(c.xPosition)
                    .append(' ')
                    .append(c.zPosition)
                    .append(' ')
                    .append(Long.toHexString(crc.getValue()))
                    .append('\n');
            }
        }
        return out.toString();
    }

    /**
     * The golden rule, measured: nothing changed at Y >= 0 of a pre-generated area.
     *
     * @param first line of its first chunk in the file of the bootstrap phase
     */
    private void surfaceUnchanged(WorldServer world, int[] area, int first) throws IOException {
        File f = new File(SURFACE_FILE);
        if (!f.isFile()) {
            this.fail("no surface checksums from the bootstrap phase");
            return;
        }
        List<String> before = Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
        String[] after = surfaceSums(world, area).split("\n");
        int changed = 0;
        StringBuilder which = new StringBuilder();
        for (int i = 0; i < after.length; i++) {
            if (first + i >= before.size() || !before.get(first + i)
                .equals(after[i])) {
                changed++;
                if (changed <= 5) which.append(' ')
                    .append(after[i], 0, after[i].lastIndexOf(' '));
            }
        }
        this.check(
            changed == 0,
            "Y >= 0 of " + after.length + " pre-generated chunks unchanged: " + changed + " changed" + which);
    }

    /** Checksum of blocks, metadata and block light of the measured chunks, below Y 0. */
    private static String checksum(WorldServer world, int minY, int[] area) {
        CRC32 crc = new CRC32();
        for (int dx = -MEASURED; dx <= MEASURED; dx++) {
            for (int dz = -MEASURED; dz <= MEASURED; dz++) {
                Chunk c = world.getChunkFromChunkCoords(area[0] + dx, area[1] + dz);
                for (int sy = minY >> 4; sy < 0; sy++) {
                    ExtendedBlockStorage ebs = BellowAPI.getDeepSection(c, sy);
                    if (ebs == null) continue;
                    for (int i = 0; i < 4096; i++) {
                        int x = i & 15;
                        int z = i >> 4 & 15;
                        int y = i >> 8;
                        crc.update(Block.getIdFromBlock(ebs.getBlockByExtId(x, y, z)));
                        crc.update(ebs.getExtBlockMetadata(x, y, z));
                        crc.update(ebs.getExtBlocklightValue(x, y, z));
                    }
                }
            }
        }
        return Long.toHexString(crc.getValue());
    }

    private Map<String, Integer> measure(WorldServer world, int minY, int[] area, String name) {
        int ceiling = CaveConfig.settings()
            .ceiling();
        Map<String, Integer> histogram = new TreeMap<>();
        int[] openByBand = new int[(-minY + 7) / 8];
        int open = 0;
        int volume = 0;
        int floorBroken = 0;
        int sealBroken = 0;
        int emitters = 0;
        int emittersDark = 0;
        int notLit = 0;
        int decorated = 0;
        int columns = (2 * MEASURED + 1) * (2 * MEASURED + 1);
        List<int[]> lightSamples = new ArrayList<>();
        for (int dx = -MEASURED; dx <= MEASURED; dx++) {
            for (int dz = -MEASURED; dz <= MEASURED; dz++) {
                Chunk c = world.getChunkFromChunkCoords(area[0] + dx, area[1] + dz);
                if (BellowAPI.isDecorated(c)) decorated++;
                if (!lit(c)) notLit++;
                for (int y = minY; y < 0; y++) {
                    ExtendedBlockStorage ebs = BellowAPI.getDeepSection(c, y >> 4);
                    if (ebs == null) continue;
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            Block b = ebs.getBlockByExtId(x, y & 15, z);
                            int meta = ebs.getExtBlockMetadata(x, y & 15, z);
                            volume++;
                            Material m = b.getMaterial();
                            boolean isOpen = m == Material.air || m.isLiquid();
                            if (isOpen) {
                                open++;
                                openByBand[(y - minY) / 8]++;
                            }
                            if (y == minY && b != Blocks.bedrock) floorBroken++;
                            if (y > ceiling && isOpen) sealBroken++;
                            String key = Block.blockRegistry.getNameForObject(b) + (meta != 0 ? ":" + meta : "");
                            histogram.merge(key, 1, Integer::sum);
                            int wx = (c.xPosition << 4) + x;
                            int wz = (c.zPosition << 4) + z;
                            int light = b.getLightValue(world, wx, y, wz);
                            if (light > 0) {
                                emitters++;
                                if (ebs.getExtBlocklightValue(x, y & 15, z) < light) emittersDark++;
                                if (lightSamples.size() < 4000 && (wx * 31 + y * 17 + wz) % 7 == 0) {
                                    lightSamples.add(new int[] { wx, y, wz });
                                }
                            }
                        }
                    }
                }
            }
        }
        this.line("--- area " + name + " (" + columns + " chunks)");
        double fraction = open / (double) volume;
        StringBuilder bands = new StringBuilder();
        for (int i = 0; i < openByBand.length; i++) {
            bands.append(String.format(" %d:%.2f", minY + i * 8, openByBand[i] / (8.0D * 256 * columns)));
        }
        this.line(String.format("open (air + fluids) %.3f; by Y:%s", fraction, bands));
        this.check(decorated == columns, "all measured chunks decorated: " + decorated + "/" + columns);
        this.check(notLit == 0, "all measured chunks lit: " + (columns - notLit) + "/" + columns);
        this.check(floorBroken == 0, "floor (Y " + minY + ") is bedrock everywhere: " + floorBroken + " broken");
        this.check(sealBroken == 0, "seal below Y 0 (Y " + (ceiling + 1) + "..-1) is solid: " + sealBroken + " open");
        // 9x9-chunk areas of the 1.18 noise range from 1.7 % to 17 % open at floor -64 (60 random areas, two seeds):
        // the check only catches a generator that does nothing or carves everything
        this.check(
            fraction > 0.01D && fraction < 0.30D,
            String.format("cave volume plausible (1%%..30%%): %.3f", fraction));
        int lavaLow = 0;
        for (Map.Entry<String, Integer> e : histogram.entrySet()) {
            if (e.getKey()
                .contains("lava")) lavaLow += e.getValue();
        }
        this.check(lavaLow > 0, "lava in the deep layer: " + lavaLow);
        this.check(
            emittersDark == 0,
            "every light source carries its own light: " + emittersDark + " of " + emitters + " dark");
        this.lightCheck(world, lightSamples);
        StringBuilder h = new StringBuilder("blocks:");
        for (Map.Entry<String, Integer> e : histogram.entrySet()) h.append(' ')
            .append(e.getKey())
            .append('=')
            .append(e.getValue());
        this.line(h.toString());
        // ice caves have none
        if (CaveBlocks.glowLichen != null && !name.startsWith("H ice")) {
            String lichen = Block.blockRegistry.getNameForObject(CaveBlocks.glowLichen);
            this.check(histogramPrefix(histogram, lichen) > 0, "glow lichen generated");
        }
        // the ores of the layer are VitaGenesis' (Below Core's own are off in the test): 1.18 places about 25
        // deepslate diamond and 20 deepslate iron ore blocks per chunk at floor -64, outside the iron veins
        int chunks = (2 * MEASURED + 1) * (2 * MEASURED + 1);
        int diamond = histogramPrefix(histogram, "etfuturum:deepslate_diamond_ore");
        int redstone = histogramPrefix(histogram, "etfuturum:deepslate_redstone_ore");
        int fill = histogramPrefix(histogram, Block.blockRegistry.getNameForObject(DeepLayer.fill));
        this.check(
            diamond > 5 * chunks && diamond < 80 * chunks && redstone > 5 * chunks,
            "1.18 ores in the layer: " + diamond / chunks
                + " deepslate diamond and "
                + redstone / chunks
                + " deepslate redstone ore per chunk");
        this.check(fill > 0, "layer made of " + Block.blockRegistry.getNameForObject(DeepLayer.fill));
        List<Object[]> modded = Ores.moddedTargets();
        if (!modded.isEmpty()) {
            StringBuilder m = new StringBuilder("ores of other mods per chunk:");
            int missing = 0;
            for (Object[] t : modded) {
                String key = t[1] + ((Integer) t[2] == 0 ? "" : ":" + t[2]);
                Integer n = histogram.get(key);
                if (n == null) missing++;
                m.append(String.format(" %s=%.1f", t[0], (n == null ? 0 : n) / (double) chunks));
            }
            this.line(m.toString());
            this.check(
                missing == 0,
                "every configured ore of other mods placed: " + (modded.size() - missing) + "/" + modded.size());
        }
        return histogram;
    }

    private static int histogramPrefix(Map<String, Integer> histogram, String prefix) {
        int n = 0;
        for (Map.Entry<String, Integer> e : histogram.entrySet()) {
            if (e.getKey()
                .startsWith(prefix)) n += e.getValue();
        }
        return n;
    }

    /**
     * Recomputes the block light around sampled light sources with the world's own engine: if the stage wrote the
     * values vanilla would compute, the engine changes nothing.
     */
    private void lightCheck(WorldServer world, List<int[]> samples) {
        int cells = 0;
        int changed = 0;
        for (int[] s : samples) {
            int[] before = new int[27];
            int k = 0;
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                before[k++] = world.getSavedLightValue(EnumSkyBlock.Block, s[0] + dx, s[1] + dy, s[2] + dz);
            }
            world.updateLightByType(EnumSkyBlock.Block, s[0], s[1], s[2]);
            k = 0;
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                cells++;
                if (world.getSavedLightValue(EnumSkyBlock.Block, s[0] + dx, s[1] + dy, s[2] + dz) != before[k++])
                    changed++;
            }
        }
        this.check(
            samples.isEmpty() || changed <= cells / 100,
            "block light matches the vanilla engine around " + samples
                .size() + " sources: " + changed + " of " + cells + " cells changed when relit");
    }
}
