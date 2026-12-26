package com.akashiic.vitagenesis.selftest;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.CRC32;

import net.minecraft.block.Block;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Blocks;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.structure.MapGenNetherBridge;
import net.minecraftforge.common.DimensionManager;

import com.akashiic.vitagenesis.GenStats;
import com.akashiic.vitagenesis.NetherConfig;
import com.akashiic.vitagenesis.StructureConfig;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.feature.CaveFeatures;
import com.akashiic.vitagenesis.nether.NetherGeneration;
import com.akashiic.vitagenesis.nether.NetherGenerator;
import com.akashiic.vitagenesis.nether.biome.NetherBiomes;
import com.akashiic.vitagenesis.nether.terrain.NetherChunk;
import com.akashiic.vitagenesis.nether.terrain.NetherTerrainGenerator;

/**
 * The Nether in the game: its chunks have the blocks and biomes of the terrain that the unit tests compare with 26.4.1,
 * except for the fortresses; it loads no chunk by accident, and a second server reads the same.
 */
final class NetherTest {

    private static final String CHECKSUM_FILE = "vitagenesis-selftest-nether-checksum.txt";
    /** Block names by the codes of {@link NetherChunk}. */
    private static final String[] NAMES = { "minecraft:air:0", "minecraft:lava:0", "minecraft:bedrock:0",
        "minecraft:netherrack:0", "etfuturum:basalt:0", "etfuturum:blackstone:0", "minecraft:soul_sand:0",
        "etfuturum:soul_soil:0", "minecraft:gravel:0", "etfuturum:nylium:0", "etfuturum:nylium:1",
        "etfuturum:nether_wart:0", "etfuturum:nether_wart:1" };
    private static final int RADIUS = 4;

    private final StructureTest.Report report;
    private final boolean reload;

    NetherTest(StructureTest.Report report, boolean reload) {
        this.report = report;
        this.reload = reload;
    }

    /** The terrain alone: the structures of 26.4 are off, which leaves the fortresses of 1.7.10. */
    static void configure(boolean structures) {
        NetherConfig.enabled = true;
        if (!structures) StructureConfig.netherDimensions = new int[0];
    }

    /** The structures of 26.4 in this terrain. */
    static void structures(StructureTest.Report report) {
        WorldServer world = DimensionManager.getWorld(-1);
        IChunkProvider provider = world.theChunkProviderServer.currentChunkProvider;
        report.check(provider instanceof NetherGenerator, "generator of the Nether: " + provider.getClass());
        if (provider instanceof NetherGenerator) new StructureTest(report).runNether(new CaveFeatures(world.getSeed()));
    }

    void run() throws IOException {
        if (!NetherGeneration.isActive()) {
            if (this.hasApi()) this.report.check(false, "generator registered with Et Futurum Chrono");
            else this.report.line("skipped: this Et Futurum has no NetherAPI");
            return;
        }
        WorldServer world = DimensionManager.getWorld(-1);
        IChunkProvider provider = world.theChunkProviderServer.currentChunkProvider;
        this.report.check(provider instanceof NetherGenerator, "generator of the Nether: " + provider.getClass());
        if (!(provider instanceof NetherGenerator generator)) return;
        NetherTerrainGenerator reference = new NetherTerrainGenerator(world.getSeed());

        if (!this.reload) this.cascade(world);
        CRC32 sum = new CRC32();
        Map<String, Integer> blocks = new TreeMap<>();
        for (byte biome = 0; biome < NetherBiomes.COUNT; biome++) {
            int[] centre = find(reference.biomes(), biome);
            long start = System.nanoTime();
            SelfTest.load(world, centre, RADIUS);
            double millis = (System.nanoTime() - start) / 1e6 / ((2 * RADIUS + 1) * (2 * RADIUS + 1));
            this.area(world, generator, reference, centre, biome, millis, sum, blocks);
        }
        this.report.line("blocks " + blocks);
        // the wart blocks of the ground are so rare, in the game too, that no area can be asked to have one
        for (int code = 1; code < NetherChunk.NETHER_WART; code++) {
            this.report.check(blocks.containsKey(NAMES[code]), NAMES[code] + " generated");
        }
        this.managers(world, reference);
        this.fortresses(world, generator);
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
        this.report.line(GenStats.report());
    }

    private boolean hasApi() {
        try {
            Class.forName("ganymedes01.etfuturum.api.NetherAPI");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /** A chunk far from everything, and then its neighbours, which decorates it: only what was asked for is loaded. */
    private void cascade(WorldServer world) {
        int before = world.theChunkProviderServer.getLoadedChunkCount();
        for (int x = 0; x < 6; x++) {
            for (int z = 0; z < 6; z++) world.theChunkProviderServer.loadChunk(5000 + x, 5000 + z);
        }
        int loaded = world.theChunkProviderServer.getLoadedChunkCount() - before;
        this.report.check(loaded == 36, "36 chunks asked for, " + loaded + " loaded");
    }

    /** The chunk nearest to the origin whose corners are in a biome. */
    private static int[] find(NetherBiomes biomes, byte biome) {
        for (int r = 0; r < 400; r++) {
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z += Math.abs(x) == r ? 1 : 2 * r) {
                    int cx = x << 2;
                    int cz = z << 2;
                    if (biomes.cell(cx, cz) == biome && biomes.cell(cx + 3, cz + 3) == biome
                        && biomes.cell(cx + 3, cz) == biome
                        && biomes.cell(cx, cz + 3) == biome) return new int[] { x, z };
                }
            }
        }
        throw new IllegalStateException("No biome " + biome + " near the origin");
    }

    private void area(WorldServer world, NetherGenerator generator, NetherTerrainGenerator reference, int[] centre,
        byte biome, double millis, CRC32 sum, Map<String, Integer> histogram) {
        int different = 0;
        int unexplained = 0;
        int biomes = 0;
        int unstored = 0;
        // the chunks at the edge are not decorated
        for (int cx = centre[0] - RADIUS + 1; cx < centre[0] + RADIUS; cx++) {
            for (int cz = centre[1] - RADIUS + 1; cz < centre[1] + RADIUS; cz++) {
                Chunk chunk = world.getChunkFromChunkCoords(cx, cz);
                // asked below, a chunk without biomes would get them: look at what it has first
                byte[] raw = NetherGeneration.biome(biome).biomeID < 255 ? chunk.getBiomeArray() : null;
                if (raw != null) for (byte id : raw) if (id == -1) unstored++;
                byte[] codes = generator.terrain(cx, cz);
                int here = 0;
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        for (int y = 0; y < NetherChunk.HEIGHT; y++) {
                            String name = Block.blockRegistry.getNameForObject(chunk.getBlock(x, y, z)) + ":"
                                + chunk.getBlockMetadata(x, y, z);
                            histogram.merge(name, 1, Integer::sum);
                            sum.update(name.getBytes(StandardCharsets.UTF_8));
                            if (!name.equals(NAMES[codes[NetherChunk.index(x, y, z)]])) here++;
                        }
                        BiomeGenBase stored = chunk.getBiomeGenForWorldCoords(x, z, world.getWorldChunkManager());
                        sum.update(stored.biomeID);
                        byte expected = reference.biomes()
                            .at((cx << 4) + x, NetherBiomes.STORED_Y, (cz << 4) + z);
                        if (stored != NetherGeneration.biome(expected)) biomes++;
                    }
                }
                different += here;
                if (here > 0 && !this.hasFortress(world, generator.genNetherBridge, cx, cz)) {
                    unexplained += here;
                    VitaGenesis.LOG.error("[selftest] Nether chunk {} {}: {} blocks differ", cx, cz, here);
                }
            }
        }
        this.report.line(
            String.format(
                "%s at chunk %d %d: %.1f ms per chunk loaded, %d blocks of fortresses",
                NetherGeneration.biome(biome).biomeName,
                centre[0],
                centre[1],
                millis,
                different));
        this.report.check(unexplained == 0, unexplained + " blocks differ from the terrain outside of fortresses");
        this.report.check(biomes == 0, biomes + " columns with another biome");
        this.report.check(unstored == 0, unstored + " columns without a stored biome");
    }

    private boolean hasFortress(WorldServer world, MapGenNetherBridge fortresses, int cx, int cz) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < NetherChunk.HEIGHT; y++) {
                    int bx = (cx << 4) + x;
                    int bz = (cz << 4) + z;
                    if (world.getBlock(bx, y, bz) == Blocks.nether_brick || fortresses.func_142038_b(bx, y, bz)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Spawning and other mods ask for the fortress at a place, which fails if the generator did not prepare it. */
    private void fortresses(WorldServer world, NetherGenerator generator) {
        int inside = 0;
        int wrong = 0;
        for (Object loaded : world.theChunkProviderServer.loadedChunks) {
            Chunk chunk = (Chunk) loaded;
            for (int y = 40; y < 90; y += 2) {
                int x = (chunk.xPosition << 4) + 8;
                int z = (chunk.zPosition << 4) + 8;
                List<?> creatures = generator.getPossibleCreatures(EnumCreatureType.monster, x, y, z);
                if (!generator.genNetherBridge.hasStructureAt(x, y, z)) continue;
                inside++;
                if (creatures != generator.genNetherBridge.getSpawnList()) wrong++;
            }
        }
        this.report
            .check(inside > 0 && wrong == 0, inside + " places in fortresses, " + wrong + " without their creatures");
    }

    /** What else the game asks the chunk manager, against the biomes themselves. */
    private void managers(WorldServer world, NetherTerrainGenerator reference) {
        int wrong = 0;
        BiomeGenBase[] cells = world.getWorldChunkManager()
            .getBiomesForGeneration(null, -40, 25, 30, 20);
        BiomeGenBase[] blocks = world.getWorldChunkManager()
            .loadBlockGeneratorData(null, -407, 95, 30, 20);
        for (int x = 0; x < 30; x++) {
            for (int z = 0; z < 20; z++) {
                byte cell = reference.biomes()
                    .cell(x - 40, z + 25);
                byte block = reference.biomes()
                    .at(x - 407, NetherBiomes.STORED_Y, z + 95);
                if (cells[z * 30 + x] != NetherGeneration.biome(cell)) wrong++;
                if (blocks[z * 30 + x] != NetherGeneration.biome(block)) wrong++;
            }
        }
        this.report.check(wrong == 0, wrong + " wrong answers of the chunk manager");
    }
}
