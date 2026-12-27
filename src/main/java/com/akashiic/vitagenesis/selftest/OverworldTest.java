package com.akashiic.vitagenesis.selftest;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.CRC32;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.ChunkProviderGenerate;
import net.minecraftforge.common.BiomeManager;
import net.minecraftforge.common.BiomeManager.BiomeEntry;
import net.minecraftforge.common.BiomeManager.BiomeType;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.vitagenesis.GenStats;
import com.akashiic.vitagenesis.OverworldConfig;
import com.akashiic.vitagenesis.overworld.OverworldBlocks;
import com.akashiic.vitagenesis.overworld.OverworldGeneration;
import com.akashiic.vitagenesis.overworld.OverworldGenerator;
import com.akashiic.vitagenesis.overworld.WorldBiomes;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.terrain.OverworldChunk;
import com.akashiic.vitagenesis.structure.OverworldGround;
import com.akashiic.vitagenesis.structure.Structures;

/**
 * The surface of 26.4 in the game: its chunks have the ground that the unit tests compare with 26.4.1 and one deep
 * layer
 * with it, a second server reads the same, and old chunks stay as they are and are led over to.
 */
final class OverworldTest {

    private static final String CHECKSUM_FILE = "vitagenesis-selftest-overworld-checksum.txt";
    private static final String OLD_FILE = "vitagenesis-selftest-overworld-sums.txt";
    private static final int RADIUS = 5;
    /** The middles of the areas, by chunk. */
    private static final int[][] AREAS = { { 0, 0 }, { 200, 0 }, { 0, 200 }, { -200, 60 }, { 150, -300 },
        { -4000, 2500 } };
    /** The chunks that are old in the world of {@link #blend}: a square, and islands of one chunk. */
    private static final int OLD_RADIUS = 4;
    private static final int[][] ISLANDS = { { 20, 0 }, { 23, 2 }, { 20, 6 }, { 28, 4 } };

    private static BiomeGenBase other;

    private final StructureTest.Report report;
    private final WorldServer world;
    private final int minY;

    OverworldTest(StructureTest.Report report, WorldServer world) {
        this.report = report;
        this.world = world;
        this.minY = BellowAPI.getMinY(world);
    }

    /**
     * Also makes a biome of another mod, but where there may be real ones ({@code -Dvitagenesis.selftest.biome=false}).
     */
    static void configure(boolean enabled, boolean oldOres) {
        OverworldConfig.enabled = enabled;
        OverworldConfig.oldOres = oldOres;
        if (!Boolean.parseBoolean(System.getProperty("vitagenesis.selftest.biome", "true"))) return;
        int id = 60;
        while (BiomeGenBase.getBiomeGenArray()[id] != null) id++;
        other = new TestBiome(id).setBiomeName("VitaGenesis Test");
        other.topBlock = Blocks.wool;
        other.fillerBlock = Blocks.clay;
        for (BiomeType type : BiomeType.values()) BiomeManager.addBiome(type, new BiomeEntry(other, 10));
    }

    private static final class TestBiome extends BiomeGenBase {

        TestBiome(int id) {
            super(id);
        }
    }

    void run(boolean reload) throws IOException {
        IChunkProvider provider = this.world.theChunkProviderServer.currentChunkProvider;
        this.report.check(provider instanceof OverworldGenerator, "generator of the overworld: " + provider.getClass());
        if (!(provider instanceof OverworldGenerator generator)) return;
        this.report.line("spawn " + this.world.getSpawnPoint() + ", old biomes in place of " + WorldBiomes.replaced());
        if (!reload) this.cascade();
        CRC32 sum = new CRC32();
        Map<String, Integer> biomes = new TreeMap<>();
        Map<String, Integer> blocks = new TreeMap<>();
        for (int[] area : AREAS) {
            long start = System.nanoTime();
            SelfTest.load(this.world, area, RADIUS);
            double millis = (System.nanoTime() - start) / 1e6 / ((2 * RADIUS + 1) * (2 * RADIUS + 1));
            this.area(generator, area, millis, sum, biomes, blocks, reload);
        }
        this.report.line("biomes " + biomes);
        this.report.line("blocks " + blocks);
        this.underground();
        if (!reload && !OverworldConfig.oldOres) this.share();
        File file = new File(CHECKSUM_FILE);
        if (reload) {
            String before = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            this.report.check(before.equals(Long.toHexString(sum.getValue())), "the same after a restart");
        } else {
            this.world.theChunkProviderServer.saveChunks(true, null);
            Files.write(
                file.toPath(),
                Long.toHexString(sum.getValue())
                    .getBytes(StandardCharsets.UTF_8));
        }
        this.report.line(GenStats.report());
    }

    /** Chunks far from everything: only what was asked for is loaded. */
    private void cascade() {
        int before = this.world.theChunkProviderServer.getLoadedChunkCount();
        for (int x = 0; x < 6; x++) {
            for (int z = 0; z < 6; z++) this.world.theChunkProviderServer.loadChunk(5000 + x, 5000 + z);
        }
        int loaded = this.world.theChunkProviderServer.getLoadedChunkCount() - before;
        this.report.line("36 chunks asked for, " + loaded + " loaded");
    }

    private void area(OverworldGenerator generator, int[] area, double millis, CRC32 sum, Map<String, Integer> biomes,
        Map<String, Integer> blocks, boolean reload) {
        int[] same = new int[2];
        int[] all = new int[2];
        int bedrock = 0;
        int wrongBiome = 0;
        int cut = 0;
        int open = 0;
        int radius = RADIUS - 3;
        for (int cx = area[0] - radius; cx <= area[0] + radius; cx++) {
            for (int cz = area[1] - radius; cz <= area[1] + radius; cz++) {
                Chunk chunk = this.world.getChunkFromChunkCoords(cx, cz);
                byte[] codes = generator.terrain(cx, cz);
                for (int i = 0; i < 256; i++) {
                    int x = i & 15;
                    int z = i >> 4;
                    BiomeGenBase biome = chunk.getBiomeGenForWorldCoords(x, z, this.world.getWorldChunkManager());
                    biomes.merge(biome.biomeName, 1, Integer::sum);
                    if (!reload && biome != this.world.getWorldChunkManager()
                        .getBiomeGenAt(cx << 4 | x, cz << 4 | z)) wrongBiome++;
                    sum.update(biome.biomeID);
                    for (int y = this.minY; y < 256; y++) {
                        byte code = codes[OverworldChunk.index(this.minY, x, y, z)];
                        Block block = this.block(chunk, x, y, z);
                        sum.update(Block.getIdFromBlock(block));
                        if (block == Blocks.bedrock && y >= this.minY + 5) bedrock++;
                        int half = y < 0 ? 0 : 1;
                        // trees and plants; ores and the like only take the place of other rock
                        if (code == OverworldChunk.AIR) continue;
                        Material expected = OverworldBlocks.block(code)
                            .getMaterial();
                        all[half]++;
                        if (expected.isLiquid() ? block.getMaterial() == expected : block.isOpaqueCube()) {
                            same[half]++;
                        } else if (Structures.at(this.world, null, cx << 4 | x, y, cz << 4 | z) != null) {
                            all[half]--; // the rooms of a structure
                        } else {
                            blocks.merge(
                                (y < 0 ? "deep " : "")
                                    + Block.blockRegistry.getNameForObject(OverworldBlocks.block(code))
                                        .replace("minecraft:", "")
                                    + ">"
                                    + Block.blockRegistry.getNameForObject(block)
                                        .replace("minecraft:", ""),
                                1,
                                Integer::sum);
                        }
                    }
                    boolean openBelow = this.block(chunk, x, -1, z)
                        .getMaterial() == Material.air;
                    boolean openAbove = this.block(chunk, x, 0, z)
                        .getMaterial() == Material.air;
                    if (openBelow && openAbove) open++;
                    else if (openBelow != openAbove) cut++;
                }
            }
        }
        this.report.line(
            String.format(
                "area %d, %d: %.1f ms per chunk; rock and fluids are where the generator has them in %.2f%% above 0, %.2f%% below",
                area[0],
                area[1],
                millis,
                100.0D * same[1] / all[1],
                100.0D * same[0] / all[0]));
        this.report.check(
            same[1] > all[1] * 0.95D && same[0] > all[0] * 0.95D,
            "the ground is that of the generator, but for structures");
        this.report.check(bedrock == 0, "bedrock above the floor: " + bedrock);
        // the manager only knows about how high the ground of a chunk will be
        int columns = (2 * radius + 1) * (2 * radius + 1) * 256;
        this.report.check(
            wrongBiome <= columns / 100,
            "columns with another biome than the manager says for chunks to come: " + wrongBiome + " of " + columns);
        this.report.check(cut <= open + 40, "caves go through Y 0 in " + open + " columns and end there in " + cut);
    }

    private Block block(Chunk chunk, int x, int y, int z) {
        if (y >= 0) return chunk.getBlock(x, y, z);
        ExtendedBlockStorage section = BellowAPI.getDeepSection(chunk, y >> 4);
        return section == null ? Blocks.air : section.getBlockByExtId(x, y & 15, z);
    }

    /** What generates under the ground, for all chunks of the areas, and if its light is right. */
    private void underground() {
        Map<String, Integer> above = new TreeMap<>();
        Map<String, Integer> below = new TreeMap<>();
        int[] dark = new int[2];
        int lamps = 0;
        int diamondsAt = 0;
        int chunks = 0;
        int radius = RADIUS - 3;
        for (int[] area : AREAS) {
            for (int cx = area[0] - radius; cx <= area[0] + radius; cx++) {
                for (int cz = area[1] - radius; cz <= area[1] + radius; cz++) {
                    Chunk chunk = this.world.getChunkFromChunkCoords(cx, cz);
                    chunks++;
                    for (int i = 0; i < 256; i++) {
                        for (int y = this.minY; y < 256; y++) {
                            int x = i & 15;
                            int z = i >> 4;
                            Block block = this.block(chunk, x, y, z);
                            String name = Block.blockRegistry.getNameForObject(block)
                                .replaceAll(".*:", "");
                            if (name.matches(".*ore.*|stone_1|tuff|mob_spawner|glow_lichen|amethyst.*|calcite")
                                || name.matches("dripstone_block|pointed_dripstone|sculk.*|cave_vine.*|moss.*|geode.*")
                                || name.matches("deepslate|sulfur.*|icicle|packed_ice|clay|spore_blossom"))
                                (y < 0 ? below : above).merge(name, 1, Integer::sum);
                            if (block == Blocks.diamond_ore) diamondsAt = Math.max(diamondsAt, y);
                            if (block.getLightValue() == 0 || block.getMaterial() == Material.lava) continue;
                            // the game plants them while chunks nearby are missing, and then leaves out their light
                            if (block == Blocks.brown_mushroom) continue;
                            lamps++;
                            int light = this.world.getSavedLightValue(EnumSkyBlock.Block, cx << 4 | x, y, cz << 4 | z);
                            int value = block.getLightValue(this.world, cx << 4 | x, y, cz << 4 | z);
                            if (light < value) {
                                dark[y < 0 ? 0 : 1]++;
                                if (dark[0] + dark[1] <= 10) this.report.line(
                                    name + " without its light at "
                                        + (cx << 4 | x)
                                        + " "
                                        + y
                                        + " "
                                        + (cz << 4 | z)
                                        + ": "
                                        + light
                                        + " of "
                                        + value);
                            }
                        }
                    }
                }
            }
        }
        this.report.line("under the ground of " + chunks + " chunks, from 0 up: " + above);
        this.report.line("and below 0: " + below);
        this.report.check(
            dark[0] + dark[1] == 0,
            lamps + " blocks that shine, without their light: " + dark[1] + " from 0 up, " + dark[0] + " below");
        this.report.check(above.getOrDefault("coal_ore", 0) > chunks * 20, "coal from 0 up");
        if (!OverworldConfig.oldOres) this.report.check(diamondsAt <= 16, "highest diamond at " + diamondsAt);
    }

    /** How much of a large area each biome has. */
    private void share() {
        int size = 300;
        BiomeGenBase[] biomes = this.world.getWorldChunkManager()
            .getBiomesForGeneration(null, -8 * size, -8 * size, 1, 1);
        Map<String, Integer> count = new TreeMap<>();
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                biomes = this.world.getWorldChunkManager()
                    .getBiomesForGeneration(biomes, (x - size / 2) * 16, (z - size / 2) * 16, 1, 1);
                count.merge(biomes[0].biomeName, 1, Integer::sum);
            }
        }
        StringBuilder text = new StringBuilder("part of 19200 x 19200 blocks:");
        count.forEach((name, n) -> text.append(String.format(" %s %.1f%%", name, n * 100.0D / (size * size))));
        this.report.line(text.toString());
        for (OverworldBiome biome : OverworldBiome.values()) {
            if (biome.isCave() || count.containsKey(WorldBiomes.of(biome).biomeName)) continue;
            this.report.line("not in it: " + biome.id);
        }
        if (other != null)
            this.report.check(count.containsKey(other.biomeName), "the biome of another mod is in the world");
    }

    // ------------------------------------------------------------------------------------------- old chunks

    private static List<int[]> oldChunks() {
        List<int[]> old = new ArrayList<>();
        for (int x = -OLD_RADIUS; x <= OLD_RADIUS; x++) {
            for (int z = -OLD_RADIUS; z <= OLD_RADIUS; z++) old.add(new int[] { x, z });
        }
        for (int[] island : ISLANDS) old.add(island);
        return old;
    }

    /** Chunks of 1.7.10, before {@link #blend}. */
    void old() throws IOException {
        IChunkProvider provider = this.world.theChunkProviderServer.currentChunkProvider;
        this.report.check(provider.getClass() == ChunkProviderGenerate.class, "generator " + provider.getClass());
        for (int[] chunk : oldChunks()) this.world.theChunkProviderServer.loadChunk(chunk[0], chunk[1]);
        BellowAPI.runDeepStages(this.world);
        this.world.theChunkProviderServer.saveChunks(true, null);
        // those next to each other are populated by now, and the others may be only when the new ones come
        Files.write(new File(OLD_FILE).toPath(), this.inner(), StandardCharsets.UTF_8);
    }

    private List<String> inner() {
        List<String> sums = new ArrayList<>();
        for (int x = -OLD_RADIUS + 1; x < OLD_RADIUS; x++) {
            for (int z = -OLD_RADIUS + 1; z < OLD_RADIUS; z++) {
                Chunk chunk = this.world.getChunkFromChunkCoords(x, z);
                CRC32 sum = new CRC32();
                for (int i = 0; i < 65536; i++) {
                    sum.update(Block.getIdFromBlock(chunk.getBlock(i >> 12, i & 255, i >> 8 & 15)));
                }
                sums.add(x + " " + z + " " + Long.toHexString(sum.getValue()));
            }
        }
        return sums;
    }

    /** New chunks around the old ones. */
    void blend() throws IOException {
        IChunkProvider provider = this.world.theChunkProviderServer.currentChunkProvider;
        this.report.check(provider instanceof OverworldGenerator, "generator " + provider.getClass());
        List<String> before = this.inner();
        // ticks of the other server may have come after its sums
        List<String> then = Files.readAllLines(new File(OLD_FILE).toPath(), StandardCharsets.UTF_8);
        then.removeAll(before);
        this.report.line("old chunks that changed before that server stopped: " + then);
        long start = System.nanoTime();
        int count = 0;
        for (int x = -OLD_RADIUS - 10; x <= 32; x++) {
            for (int z = -OLD_RADIUS - 10; z <= OLD_RADIUS + 10; z++) {
                this.world.theChunkProviderServer.loadChunk(x, z);
                count++;
            }
        }
        BellowAPI.runDeepStages(this.world);
        this.report.line(String.format("%d chunks in %.1f ms each", count, (System.nanoTime() - start) / 1e6 / count));
        List<String> after = this.inner();
        after.removeAll(before);
        this.report.check(after.isEmpty(), "old chunks that changed: " + after);
        // with this seed one would start in the first chunk, and go on in the new ones
        int[] mineshaft = Structures.locateOld(this.world, "mineshaft", 0, 0);
        OverworldGround ground = OverworldGeneration.ground(this.world);
        this.report.check(
            mineshaft != null && !ground.isOld(mineshaft[0] >> 4, mineshaft[2] >> 4),
            "no mineshaft of the new ground in old chunks, the nearest is at " + Arrays.toString(mineshaft));
        this.steps("the edge of the old square", -OLD_RADIUS, OLD_RADIUS);
        this.steps("a line through new chunks", -OLD_RADIUS - 8, OLD_RADIUS + 8);
        for (int[] island : ISLANDS) this.steps("an old chunk alone", island[0], island[0], island[1], island[1], 6.0D);
        this.report.line(GenStats.report());
    }

    private void steps(String what, int from, int to) {
        this.steps(what, from, to, from, to, 3.0D);
    }

    /** How much the ground rises or falls from the last block of a square of chunks to the first one outside. */
    private void steps(String what, int fromX, int toX, int fromZ, int toZ, double most) {
        long total = 0L;
        int highest = 0;
        int count = 0;
        for (int x = fromX << 4; x < toX + 1 << 4; x++) {
            for (int[] z : new int[][] { { fromZ << 4, -1 }, { (toZ << 4) + 15, 1 } }) {
                int step = Math.abs(this.ground(x, z[0]) - this.ground(x, z[0] + z[1]));
                total += step;
                highest = Math.max(highest, step);
                count++;
            }
        }
        for (int z = fromZ << 4; z < toZ + 1 << 4; z++) {
            for (int[] x : new int[][] { { fromX << 4, -1 }, { (toX << 4) + 15, 1 } }) {
                int step = Math.abs(this.ground(x[0], z) - this.ground(x[0] + x[1], z));
                total += step;
                highest = Math.max(highest, step);
                count++;
            }
        }
        double mean = total / (double) count;
        this.report.check(mean < most, String.format("%s: steps of %.2f blocks, at most %d", what, mean, highest));
    }

    private int ground(int x, int z) {
        Chunk chunk = this.world.getChunkFromBlockCoords(x, z);
        int y = chunk.getTopFilledSegment() + 15;
        for (; y > 0; y--) {
            Block block = chunk.getBlock(x & 15, y, z & 15);
            Material material = block.getMaterial();
            if (block.isOpaqueCube() && material != Material.wood && material != Material.leaves) break;
        }
        return y;
    }
}
