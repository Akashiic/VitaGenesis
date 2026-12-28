package com.akashiic.vitagenesis.selftest;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.CRC32;

import net.minecraft.block.Block;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Blocks;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.structure.MapGenNetherBridge;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.ForgeDirection;

import com.akashiic.vitagenesis.GenStats;
import com.akashiic.vitagenesis.NetherConfig;
import com.akashiic.vitagenesis.StructureConfig;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.feature.CaveFeatures;
import com.akashiic.vitagenesis.nether.NetherGeneration;
import com.akashiic.vitagenesis.nether.NetherGenerator;
import com.akashiic.vitagenesis.nether.biome.NetherBiomes;
import com.akashiic.vitagenesis.nether.decor.DecorBlocks;
import com.akashiic.vitagenesis.nether.feature.FeatureArea;
import com.akashiic.vitagenesis.nether.feature.FeatureBlocks;
import com.akashiic.vitagenesis.nether.feature.NetherFeatures;
import com.akashiic.vitagenesis.nether.terrain.NetherChunk;
import com.akashiic.vitagenesis.nether.terrain.NetherTerrainGenerator;

import cpw.mods.fml.common.FMLCommonHandler;

/**
 * The Nether in the game: its chunks have the blocks, features and biomes that the unit tests compare with 26.4.1,
 * except round the fortresses; it loads no chunk by accident, and a second server reads the same.
 */
final class NetherTest {

    private static final String CHECKSUM_FILE = "vitagenesis-selftest-nether-checksum.txt";
    private static final int RADIUS = 4;
    /** Most of a fortress is within so many chunks of its start. */
    private static final int FORTRESS_REACH = 7;
    private static final int SIZE = 2 * RADIUS + 1;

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

        if (!this.reload) {
            this.cascade(world);
            this.older(world, generator);
            this.row(world, -1);
            this.row(world, 0);
        } else this.waiting(world, generator);
        CRC32 sum = new CRC32();
        Map<String, Integer> blocks = new TreeMap<>();
        List<int[]> centres = new ArrayList<>();
        for (byte biome = 0; biome < NetherBiomes.COUNT; biome++) {
            int[] centre = find(world, generator, reference.biomes(), biome, centres);
            centres.add(centre);
            long start = System.nanoTime();
            SelfTest.load(world, centre, RADIUS);
            double millis = (System.nanoTime() - start) / 1e6 / (SIZE * SIZE);
            this.area(world, generator, reference, centre, biome, millis, sum, blocks);
        }
        this.report.line("blocks " + blocks);
        // the ages of vines differ, their middle does not
        for (byte code = 1; code <= FeatureBlocks.TWISTING_VINES_PLANT; code++) {
            if (code == FeatureBlocks.FOREIGN || code == FeatureBlocks.FOREIGN_SOLID) continue;
            this.report.check(blocks.containsKey(name(code)), name(code) + " generated");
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

    /** Three chunks beside each other of the 3 x 3 for {@link #waiting}. */
    private void row(WorldServer world, int z) {
        for (int x = -1; x <= 1; x++) world.theChunkProviderServer.loadChunk(6000 + x, 6000 + z);
    }

    /**
     * A chunk whose neighbours are never all there at once: the server before generated only two of the three rows. It
     * waits for its features although all of it is populated, and gets them when the chunks around come from the disk.
     */
    private void waiting(WorldServer world, NetherGenerator generator) {
        this.row(world, 0);
        this.row(world, 1);
        int before = this.changes(world, generator, 6000, 6000);
        boolean populated = world.getChunkFromChunkCoords(6000, 6000).isTerrainPopulated;
        boolean alone = !world.theChunkProviderServer.chunkExists(6000, 5999);
        this.row(world, -1);
        FMLCommonHandler.instance()
            .onPostWorldTick(world);
        int after = this.changes(world, generator, 6000, 6000);
        this.report.check(
            populated && alone && before == 0 && after > 0,
            "features of a chunk that had to wait: " + before + " blocks before, " + after + " after");
    }

    /** A chunk of before this generator is one without its mark. */
    private void older(WorldServer world, NetherGenerator generator) {
        int x = 7000;
        while (this.older(world, generator, x, 7000)) x += 100;
    }

    /** @return whether there is a fortress, which says nothing about the features */
    private boolean older(WorldServer world, NetherGenerator generator, int x, int z) {
        for (int cx = x - 1; cx <= x + 1; cx++) {
            for (int cz = z - 1; cz <= z + 1; cz++) {
                if (cx == x + 1 && cz == z + 1) {
                    try {
                        Field marks = Class.forName("com.akashiic.vitagenesis.nether.decor.ChunkMarks")
                            .getDeclaredField("MARKS");
                        marks.setAccessible(true);
                        ((Map<?, ?>) marks.get(null)).remove(world.getChunkFromChunkCoords(x, z - 1));
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                }
                world.theChunkProviderServer.loadChunk(cx, cz);
            }
        }
        for (int i = 0; i < 9; i++) {
            if (this.hasFortress(world, generator.genNetherBridge, x - 1 + i / 3, z - 1 + i % 3)) return true;
        }
        int old = this.changes(world, generator, x, z - 1);
        int others = this.changes(world, generator, x, z + 1) + this.changes(world, generator, x - 1, z)
            + this.changes(world, generator, x + 1, z);
        this.report
            .check(old == 0 && others > 0, "blocks changed in an old chunk: " + old + ", in those around: " + others);
        return false;
    }

    /** How many blocks of a chunk are not those of the terrain. */
    private int changes(WorldServer world, NetherGenerator generator, int cx, int cz) {
        byte[] codes = generator.terrain(cx, cz);
        Chunk chunk = world.getChunkFromChunkCoords(cx, cz);
        int changes = 0;
        for (int i = 0; i < codes.length; i++) {
            if (!name(chunk, i >> 11, i & 127, i >> 7 & 15).equals(name(codes[i]))) changes++;
        }
        return changes;
    }

    private static String name(byte code) {
        return Block.blockRegistry.getNameForObject(DecorBlocks.block(code)) + ":" + DecorBlocks.meta(code);
    }

    private static String name(Chunk chunk, int x, int y, int z) {
        Block block = chunk.getBlock(x, y, z);
        return Block.blockRegistry.getNameForObject(block) + ":" + chunk.getBlockMetadata(x, y, z);
    }

    /**
     * The chunk nearest to the origin whose corners are in a biome, with an area of its own. No fortress is so near
     * that
     * nothing could be compared there.
     */
    private static int[] find(WorldServer world, NetherGenerator generator, NetherBiomes biomes, byte biome,
        List<int[]> others) {
        for (int r = 0; r < 400; r++) {
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z += Math.abs(x) == r ? 1 : 2 * r) {
                    int cx = x << 2;
                    int cz = z << 2;
                    boolean free = true;
                    for (int[] other : others) {
                        free &= Math.max(Math.abs(other[0] - x), Math.abs(other[1] - z)) > SIZE;
                    }
                    if (!free) continue;
                    if (biomes.cell(cx, cz) == biome && biomes.cell(cx + 3, cz + 3) == biome
                        && biomes.cell(cx + 3, cz) == biome
                        && biomes.cell(cx, cz + 3) == biome
                        && !isNearFortress(world, generator, x, z)) return new int[] { x, z };
                }
            }
        }
        throw new IllegalStateException("No biome " + biome + " near the origin");
    }

    /** By the place where the nearest one starts, which does not depend on the chunks that are there. */
    private static boolean isNearFortress(WorldServer world, NetherGenerator generator, int chunkX, int chunkZ) {
        ChunkPosition nearest = generator.genNetherBridge.func_151545_a(world, chunkX << 4, 64, chunkZ << 4);
        return nearest != null
            && Math.max(Math.abs((nearest.chunkPosX >> 4) - chunkX), Math.abs((nearest.chunkPosZ >> 4) - chunkZ))
                < FORTRESS_REACH;
    }

    private void area(WorldServer world, NetherGenerator generator, NetherTerrainGenerator reference, int[] centre,
        byte biome, double millis, CRC32 sum, Map<String, Integer> histogram) {
        int minX = centre[0] - RADIUS;
        int minZ = centre[1] - RADIUS;
        Replay replay = new Replay(generator, reference.biomes(), world.getSeed(), minX, minZ);
        boolean[] fortress = new boolean[SIZE * SIZE];
        for (int i = 0; i < fortress.length; i++) {
            fortress[i] = this.hasFortress(world, generator.genNetherBridge, minX + i / SIZE, minZ + i % SIZE);
        }
        int compared = 0;
        int different = 0;
        Map<String, Integer> changes = new TreeMap<>();
        int biomes = 0;
        int unstored = 0;
        int dark = 0;
        // the chunks at the edge are not decorated
        for (int cx = 1; cx < SIZE - 1; cx++) {
            for (int cz = 1; cz < SIZE - 1; cz++) {
                Chunk chunk = world.getChunkFromChunkCoords(minX + cx, minZ + cz);
                // asked below, a chunk without biomes would get them: look at what it has first
                byte[] raw = NetherGeneration.biome(biome).biomeID < 255 ? biomes(chunk) : null;
                if (raw != null) for (byte id : raw) if (id == -1) unstored++;
                // the features of the chunks around write here, and what they do depends on the blocks around them
                boolean plain = true;
                for (int x = Math.max(cx - 2, 0); x <= Math.min(cx + 2, SIZE - 1); x++) {
                    for (int z = Math.max(cz - 2, 0); z <= Math.min(cz + 2, SIZE - 1); z++) {
                        plain &= !fortress[x * SIZE + z];
                    }
                }
                if (plain) compared++;
                int here = 0;
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        for (int y = 0; y < Replay.HEIGHT; y++) {
                            String name = name(chunk, x, y, z);
                            histogram.merge(name, 1, Integer::sum);
                            sum.update(name.getBytes(StandardCharsets.UTF_8));
                            sum.update(chunk.getSavedLightValue(EnumSkyBlock.Block, x, y, z));
                            if (!plain) continue;
                            // a spring is lava that flows
                            String wanted = name(replay.block((minX + cx << 4) + x, y, (minZ + cz << 4) + z));
                            if (!name.replace("flowing_", "")
                                .equals(wanted)) {
                                here++;
                                changes.merge(wanted + " -> " + name, 1, Integer::sum);
                            }
                        }
                        BiomeGenBase stored = chunk.getBiomeGenForWorldCoords(x, z, world.getWorldChunkManager());
                        sum.update(stored.biomeID);
                        byte expected = reference.biomes()
                            .at((minX + cx << 4) + x, NetherBiomes.STORED_Y, (minZ + cz << 4) + z);
                        if (stored != NetherGeneration.biome(expected)) biomes++;
                    }
                }
                different += here;
                if (here > 0) VitaGenesis.LOG.error("[selftest] Nether chunk {}: {} blocks differ", chunk, here);
                // light may come from the next chunk, and that of the outermost ones is not complete
                boolean inner = cx > 1 && cz > 1 && cx < SIZE - 2 && cz < SIZE - 2;
                if (plain && inner && !this.reload) dark += this.wrongLight(world, minX + cx << 4, minZ + cz << 4);
            }
        }
        this.report.line(
            String.format(
                "%s at chunk %d %d: %.1f ms per chunk loaded, %d of %d chunks away from fortresses",
                NetherGeneration.biome(biome).biomeName,
                centre[0],
                centre[1],
                millis,
                compared,
                (SIZE - 2) * (SIZE - 2)));
        // in a pack these are the ores and structures of the other mods
        changes.entrySet()
            .stream()
            .sorted((a, b) -> b.getValue() - a.getValue())
            .limit(12)
            .forEach(change -> this.report.line("  " + change.getValue() + " x " + change.getKey()));
        this.report.check(compared > 0 && different == 0, different + " blocks differ from the terrain and features");
        this.report.check(dark == 0, dark + " blocks with the wrong light");
        this.report.check(biomes == 0, biomes + " columns with another biome");
        this.report.check(unstored == 0, unstored + " columns without a stored biome");
    }

    /** @return null with EndlessIDs, which keeps them elsewhere and refuses this array */
    private static byte[] biomes(Chunk chunk) {
        try {
            return chunk.getBiomeArray();
        } catch (UnsupportedOperationException e) {
            return null;
        }
    }

    /** Each block has its own light, or what is left of the light of the brightest one beside it. */
    private int wrongLight(WorldServer world, int minX, int minZ) {
        int wrong = 0;
        for (int x = minX; x < minX + 16; x++) {
            for (int z = minZ; z < minZ + 16; z++) {
                for (int y = 1; y < NetherChunk.HEIGHT - 1; y++) {
                    Block block = world.getBlock(x, y, z);
                    int beside = 0;
                    for (ForgeDirection d : ForgeDirection.VALID_DIRECTIONS) {
                        beside = Math.max(
                            beside,
                            world.getSavedLightValue(EnumSkyBlock.Block, x + d.offsetX, y + d.offsetY, z + d.offsetZ));
                    }
                    int light = Math.max(
                        block.getLightValue(world, x, y, z),
                        beside - Math.max(1, block.getLightOpacity(world, x, y, z)));
                    if (world.getSavedLightValue(EnumSkyBlock.Block, x, y, z) != Math.max(0, light)) wrong++;
                }
            }
        }
        return wrong;
    }

    /** The same chunks without the game, with their features in the order in which the chunks were loaded. */
    private static final class Replay implements FeatureArea.Source {

        static final int HEIGHT = 136;
        private static final int WIDTH = SIZE * 16;

        private final byte[] blocks = new byte[WIDTH * WIDTH * 256];
        private final int minX;
        private final int minZ;

        Replay(NetherGenerator generator, NetherBiomes biomes, long seed, int minChunkX, int minChunkZ) {
            this.minX = minChunkX << 4;
            this.minZ = minChunkZ << 4;
            for (int cx = 0; cx < SIZE; cx++) {
                for (int cz = 0; cz < SIZE; cz++) {
                    byte[] codes = generator.terrain(minChunkX + cx, minChunkZ + cz);
                    for (int i = 0; i < codes.length; i++) {
                        this.blocks[this.index(
                            this.minX + (cx << 4 | i >> 11),
                            i & 127,
                            this.minZ + (cz << 4 | i >> 7 & 15))] = codes[i];
                    }
                }
            }
            NetherFeatures features = new NetherFeatures(seed);
            FeatureArea area = new FeatureArea();
            for (int cx = minChunkX + 1; cx < minChunkX + SIZE - 1; cx++) {
                for (int cz = minChunkZ + 1; cz < minChunkZ + SIZE - 1; cz++) {
                    area.reset(cx, cz, this);
                    features.decorate(area, biomes.chunk(cx, cz), cx, cz, 0);
                    area.changes((x, y, z, block) -> this.blocks[this.index(x, y, z)] = block);
                }
            }
        }

        @Override
        public byte block(int x, int y, int z) {
            return this.blocks[this.index(x, y, z)];
        }

        private int index(int x, int y, int z) {
            return ((x - this.minX) * WIDTH + z - this.minZ) << 8 | y;
        }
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
        ChunkPosition nearest = generator.genNetherBridge.func_151545_a(world, 0, 64, 0);
        SelfTest.load(world, new int[] { nearest.chunkPosX >> 4, nearest.chunkPosZ >> 4 }, 2);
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
