package com.akashiic.vitagenesis.selftest;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.CRC32;

import net.minecraft.block.Block;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.DimensionManager;

import com.akashiic.vitagenesis.EndConfig;
import com.akashiic.vitagenesis.GenStats;
import com.akashiic.vitagenesis.end.EndChunks;
import com.akashiic.vitagenesis.end.EndGeneration;
import com.akashiic.vitagenesis.end.EndGenerator;
import com.akashiic.vitagenesis.end.biome.EndBiomes;
import com.akashiic.vitagenesis.end.feature.EndArea;
import com.akashiic.vitagenesis.end.terrain.EndTerrainGenerator;

/**
 * The End in the game: its chunks have the blocks, features and biomes that the unit tests compare with 26.4.1; it
 * loads
 * no chunk by accident, and a second server reads the same.
 */
final class EndTerrainTest {

    private static final String CHECKSUM_FILE = "vitagenesis-selftest-end-checksum.txt";
    private static final String API = "ganymedes01.etfuturum.api.EndAPI";
    private static final int RADIUS = 4;
    private static final int SIZE = 2 * RADIUS + 1;

    private final StructureTest.Report report;
    private final boolean reload;

    EndTerrainTest(StructureTest.Report report, boolean reload) {
        this.report = report;
        this.reload = reload;
    }

    /** With {@code -Dvitagenesis.selftest.oldEnd=true} the End stays that of Et Futurum. */
    static void configure() {
        EndConfig.enabled = !Boolean.getBoolean("vitagenesis.selftest.oldEnd");
    }

    void run() throws IOException {
        Class<?> api;
        try {
            api = Class.forName(API);
        } catch (ClassNotFoundException e) {
            this.report.line("skipped: this Et Futurum has no EndAPI");
            return;
        }
        this.report.check(EndGeneration.isActive(), "generator registered with Et Futurum Chrono");
        if (!EndGeneration.isActive()) return;
        WorldServer world = DimensionManager.getWorld(1);
        IChunkProvider shell = world.theChunkProviderServer.currentChunkProvider;
        Object generator;
        try {
            generator = api.getMethod("getGenerator", World.class)
                .invoke(null, world);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        this.report.check(generator instanceof EndGenerator, "generator of the End: " + generator + " in " + shell);

        EndTerrainGenerator reference = new EndTerrainGenerator(world.getSeed());
        EndDecorationTest features = new EndDecorationTest(this.report, world, reference);
        if (!this.reload) this.cascade(world);
        CRC32 sum = new CRC32();
        int[][] centres = new int[EndBiomes.COUNT][];
        double[] millis = new double[EndBiomes.COUNT];
        // all first: mods put ores into the last chunks of one place once the next is there
        for (byte biome = 0; biome < EndBiomes.COUNT; biome++) {
            centres[biome] = biome == EndBiomes.THE_END ? new int[2] : find(reference.biomes(), biome);
            long start = System.nanoTime();
            SelfTest.load(world, centres[biome], RADIUS);
            millis[biome] = (System.nanoTime() - start) / 1e6 / (SIZE * SIZE);
        }
        for (byte biome = 0; biome < EndBiomes.COUNT; biome++) {
            this.area(world, reference, features, centres[biome], biome, millis[biome], sum);
            if (biome != EndBiomes.THE_END) this.asOthersSeeIt(world, shell, centres[biome], biome);
        }
        int[] highlands = centres[EndBiomes.END_HIGHLANDS];
        features.mainIsland();
        features.plants(highlands, RADIUS);
        this.manager(world, reference);
        features.platform();
        features.returnGateway();
        File file = new File(CHECKSUM_FILE);
        if (this.reload) {
            String before = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            this.report.check(before.equals(Long.toHexString(sum.getValue())), "the same after a restart");
        } else {
            world.theChunkProviderServer.saveChunks(true, null);
            Files.write(
                file.toPath(),
                Long.toHexString(sum.getValue())
                    .getBytes(StandardCharsets.UTF_8));
        }
        if (this.reload) features.waiting(highlands, RADIUS);
        else features.oldChunk();
        features.growth(highlands);
        this.report.line(GenStats.report());
    }

    /** Not at 5000: Draconic Evolution has one of its large islands every 625 chunks. */
    private void cascade(WorldServer world) {
        int before = world.theChunkProviderServer.getLoadedChunkCount();
        for (int x = 0; x < 6; x++) {
            for (int z = 0; z < 6; z++) world.theChunkProviderServer.loadChunk(5300 + x, 5300 + z);
        }
        int loaded = world.theChunkProviderServer.getLoadedChunkCount() - before;
        this.report.check(loaded == 36, "36 chunks asked for, " + loaded + " loaded");
    }

    /**
     * A chunk of a biome that has the same one on all sides, which the narrow barrens never have. Each biome is
     * searched
     * farther out, so that the areas have no chunks in common.
     */
    private static int[] find(EndBiomes biomes, byte biome) {
        for (int r = 65 + 30 * biome; r < 1000; r++) {
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z += Math.abs(x) == r ? 1 : 2 * r) {
                    boolean all = true;
                    for (int i = 0; i < 9 && all; i++) {
                        all = biomes.ofChunk(x - 1 + i / 3, z - 1 + i % 3) == biome || biome == EndBiomes.END_BARRENS;
                    }
                    all &= biomes.ofChunk(x, z) == biome;
                    if (all) return new int[] { x, z };
                }
            }
        }
        throw new IllegalStateException("No biome " + biome + " near the main island");
    }

    private void area(WorldServer world, EndTerrainGenerator reference, EndDecorationTest features, int[] centre,
        byte biome, double millis, CRC32 sum) {
        EndGrid grid = features.expected(centre, RADIUS);
        int[] found = new int[EndArea.FOREIGN + 1];
        Map<String, Integer> wrong = new TreeMap<>();
        int biomes = 0;
        int unmarked = 0;
        int borders = 0;
        for (int i = 0; i < SIZE * SIZE; i++) {
            Chunk chunk = world.getChunkFromChunkCoords(centre[0] - RADIUS + i / SIZE, centre[1] - RADIUS + i % SIZE);
            byte[] stored = reference.biomes()
                .stored(chunk.xPosition, chunk.zPosition);
            if (!EndChunks.isGenerated(chunk)) unmarked++;
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    int id = chunk.getBiomeGenForWorldCoords(x, z, world.getWorldChunkManager()).biomeID;
                    byte expected = stored[z << 4 | x];
                    if (id != EndGeneration.biome(expected).biomeID) biomes++;
                    if (expected != stored[0]) borders++;
                    sum.update(id);
                    sum.update(id >> 8);
                    for (int y = 0; y < EndTerrainGenerator.HEIGHT; y++) {
                        Block block = chunk.getBlock(x, y, z);
                        sum.update(Block.getIdFromBlock(block));
                        byte code = features.code(block);
                        found[code]++;
                        int blockX = chunk.xPosition << 4 | x;
                        int blockZ = chunk.zPosition << 4 | z;
                        if (code == grid.block(blockX, y, blockZ) || EndDecorationTest.isNearPillar(blockX, blockZ))
                            continue;
                        wrong.merge(Block.blockRegistry.getNameForObject(block), 1, Integer::sum);
                    }
                }
            }
        }
        String where = EndBiomes.name(biome) + " at chunk " + centre[0] + " " + centre[1];
        this.report.line(
            String.format(
                "%s: blocks %s, %d columns at borders, %.2f ms per chunk",
                where,
                Arrays.toString(found),
                borders,
                millis));
        this.report.check(biomes == 0, biomes + " columns with another biome");
        this.report.check(unmarked == 0, unmarked + " chunks without mark");
        this.report.check(wrong.isEmpty(), wrong + " blocks that 26.4 does not have there");
        if (biome == EndBiomes.END_HIGHLANDS) {
            this.report.check(found[EndArea.END_STONE] > 0, "an island in the highlands");
        }
    }

    /**
     * Other mods find highlands by a private method of the generator of Et Futurum Chrono, and add mobs to one biome.
     */
    private void asOthersSeeIt(WorldServer world, IChunkProvider shell, int[] centre, byte biome) {
        float height;
        try {
            Method method = shell.getClass()
                .getDeclaredMethod("getIslandHeightValue", int.class, int.class, int.class, int.class);
            method.setAccessible(true);
            height = (Float) method.invoke(shell, centre[0], centre[1], 1, 1);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        boolean right = switch (biome) {
            case EndBiomes.END_HIGHLANDS -> height > 40.0F;
            case EndBiomes.END_MIDLANDS -> height >= 0.0F && height <= 40.0F;
            case EndBiomes.END_BARRENS -> height < 0.0F && height >= -20.0F;
            default -> height < -20.0F;
        };
        this.report.check(right, "getIslandHeightValue in " + EndBiomes.name(biome) + ": " + height);
        String monsters = names(
            shell.getPossibleCreatures(EnumCreatureType.monster, centre[0] * 16 + 8, 64, centre[1] * 16 + 8));
        String main = names(BiomeGenBase.sky.getSpawnableList(EnumCreatureType.monster));
        this.report.check(
            !monsters.isEmpty() && monsters.equals(main),
            "monsters " + monsters + ", on the main island " + main);
    }

    private static String names(List<?> spawns) {
        return spawns.stream()
            .map(spawn -> ((BiomeGenBase.SpawnListEntry) spawn).entityClass.getSimpleName())
            .collect(Collectors.joining(" "));
    }

    private void manager(WorldServer world, EndTerrainGenerator reference) {
        int wrong = 0;
        BiomeGenBase[] cells = world.getWorldChunkManager()
            .getBiomesForGeneration(null, -400, 250, 60, 50);
        BiomeGenBase[] blocks = world.getWorldChunkManager()
            .loadBlockGeneratorData(null, -1607, 1095, 60, 50);
        for (int x = 0; x < 60; x++) {
            for (int z = 0; z < 50; z++) {
                byte cell = reference.biomes()
                    .cell(x - 400, z + 250);
                byte block = reference.biomes()
                    .at(x - 1607, EndBiomes.STORED_Y, z + 1095);
                if (cells[z * 60 + x] != EndGeneration.biome(cell)) wrong++;
                if (blocks[z * 60 + x] != EndGeneration.biome(block)) wrong++;
            }
        }
        this.report.check(wrong == 0, wrong + " wrong answers of the chunk manager");
    }
}
