package com.akashiic.vitagenesis.selftest;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockMushroom;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.vitagenesis.GenStats;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.overworld.OverworldGenerator;
import com.akashiic.vitagenesis.overworld.WorldBiomes;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.terrain.OverworldChunk;

/**
 * The trees and plants of the new surface in the game, at a place of each biome: they are there, can stay where they
 * are by the rules of 1.7.10 and Et Futurum, and the light around them is right. The unit tests compare them with
 * 26.4.1 block by block.
 */
final class PlantsTest {

    /** How far the places are looked for, in steps of 4 chunks. */
    private static final int SEARCH = 220;
    /** What only the caves, geodes and mineshafts bring. */
    private static final Pattern UNDERGROUND = Pattern.compile(
        "etfuturum:(glow_lichen|cave_vine.*|.*amethyst.*|calcite|smooth_basalt|pointed_dripstone)|rail|torch|web");
    private static final List<String> WITH_DATA = Arrays.asList("etfuturum:bee_nest", "etfuturum:creaking_heart");
    private static final int[][] SIDES = { { -1, 0, 0 }, { 1, 0, 0 }, { 0, -1, 0 }, { 0, 1, 0 }, { 0, 0, -1 },
        { 0, 0, 1 } };

    private final StructureTest.Report report;
    private final WorldServer world;
    private final int minY;
    private final Map<String, Integer> falling = new TreeMap<>();
    private final Map<String, Integer> all = new TreeMap<>();
    private final int[] light = new int[5];

    PlantsTest(StructureTest.Report report, WorldServer world) {
        this.report = report;
        this.world = world;
        this.minY = BellowAPI.getMinY(world);
    }

    void run() {
        if (!(this.world.theChunkProviderServer.currentChunkProvider instanceof OverworldGenerator generator)) {
            this.report.check(false, "generator of the overworld");
            return;
        }
        Map<OverworldBiome, int[]> places = this.places();
        int undecorated = 0;
        for (OverworldBiome biome : OverworldBiome.values()) {
            if (biome.isCave()) continue;
            int[] place = places.get(biome);
            if (place == null) {
                this.report.line("not found: " + biome.id);
                continue;
            }
            SelfTest.load(this.world, place, 2);
            // what the ticks of the world would do
            for (int i = 0; i < 50; i++) generator.decoration()
                .tick();
            Map<String, Integer> placed = new TreeMap<>();
            for (int cx = place[0] - 1; cx <= place[0] + 1; cx++) {
                for (int cz = place[1] - 1; cz <= place[1] + 1; cz++) {
                    Chunk chunk = this.world.getChunkFromChunkCoords(cx, cz);
                    if (BellowAPI.getGeneratorData(chunk, VitaGenesis.GENERATOR_ID)
                        .hasKey("H")) undecorated++;
                    this.look(generator, chunk, placed);
                }
            }
            this.report.line(biome.id + " at " + place[0] + ", " + place[1] + ": " + placed);
        }
        this.report.check(undecorated == 0, "chunks without their plants: " + undecorated);
        this.report.line("all: " + this.all);
        this.report.check(this.falling.isEmpty(), "plants that cannot stay: " + this.falling);
        this.report.line(
            String.format(
                "light of the sky: %d too bright, %d too dark; of blocks: %d, %d; of %d places",
                this.light[0],
                this.light[1],
                this.light[2],
                this.light[3],
                this.light[4]));
        // the game itself leaves some behind, where it changes a block next to the trees later
        this.report.check(this.light[0] <= this.light[4] / 100000 && this.light[2] == 0, "no light without a source");
        this.report.line(GenStats.report());
    }

    /** For each biome, the chunk closest to the middle of the world that is well inside of it. */
    private Map<OverworldBiome, int[]> places() {
        Map<OverworldBiome, int[]> places = new TreeMap<>();
        for (int radius = 0; radius <= SEARCH; radius++) {
            for (int x = -radius; x <= radius; x++) {
                int step = Math.abs(x) == radius ? 1 : Math.max(1, 2 * radius);
                for (int z = -radius; z <= radius; z += step) {
                    OverworldBiome biome = this.biome(x * 4, z * 4);
                    if (biome == null || places.containsKey(biome)
                        || this.biome(x * 4 - 1, z * 4 - 1) != biome
                        || this.biome(x * 4 + 1, z * 4 + 1) != biome) continue;
                    places.put(biome, new int[] { x * 4, z * 4 });
                }
            }
        }
        return places;
    }

    private OverworldBiome biome(int chunkX, int chunkZ) {
        BiomeGenBase biome = this.world.getWorldChunkManager()
            .getBiomesForGeneration(null, (chunkX << 2) + 2, (chunkZ << 2) + 2, 1, 1)[0];
        return WorldBiomes.official(biome.biomeID);
    }

    private void look(OverworldGenerator generator, Chunk chunk, Map<String, Integer> placed) {
        byte[] codes = generator.terrain(chunk.xPosition, chunk.zPosition);
        int top = chunk.getTopFilledSegment() + 16;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 1; y < top; y++) {
                    int worldX = chunk.xPosition << 4 | x;
                    int worldZ = chunk.zPosition << 4 | z;
                    Block block = chunk.getBlock(x, y, z);
                    this.light(worldX, y, worldZ, block);
                    byte code = codes[OverworldChunk.index(this.minY, x, y, z)];
                    if (block == Blocks.air || code > OverworldChunk.LAVA) continue;
                    if (block instanceof BlockLiquid) continue;
                    String name = Block.blockRegistry.getNameForObject(block)
                        .replace("minecraft:", "");
                    if (UNDERGROUND.matcher(name)
                        .matches()) continue;
                    placed.merge(name, 1, Integer::sum);
                    this.all.merge(name, 1, Integer::sum);
                    Material material = block.getMaterial();
                    if (!block.isOpaqueCube() && material != Material.leaves
                        && !(block instanceof BlockMushroom)
                        && !block.canBlockStay(this.world, worldX, y, worldZ)) {
                        Block below = this.world.getBlock(worldX, y - 1, worldZ);
                        this.falling
                            .merge(name + " on " + Block.blockRegistry.getNameForObject(below), 1, Integer::sum);
                    }
                    if (WITH_DATA.contains(name)) {
                        TileEntity tile = this.world.getTileEntity(worldX, y, worldZ);
                        NBTTagCompound data = new NBTTagCompound();
                        tile.writeToNBT(data);
                        placed.merge(name + " " + data, 1, Integer::sum);
                    }
                }
            }
        }
    }

    private void light(int x, int y, int z, Block block) {
        if (block.isOpaqueCube()) return;
        this.light[4]++;
        int opacity = Math.max(1, block.getLightOpacity());
        int sky = 0;
        int blocks = 0;
        for (int[] side : SIDES) {
            if (y + side[1] > 255) continue;
            sky = Math.max(
                sky,
                this.world.getSavedLightValue(EnumSkyBlock.Sky, x + side[0], y + side[1], z + side[2]) - opacity);
            blocks = Math.max(
                blocks,
                this.world.getSavedLightValue(EnumSkyBlock.Block, x + side[0], y + side[1], z + side[2]) - opacity);
        }
        if (this.world.canBlockSeeTheSky(x, y, z)) sky = 15;
        blocks = Math.max(blocks, block.getLightValue(this.world, x, y, z));
        int isSky = this.world.getSavedLightValue(EnumSkyBlock.Sky, x, y, z);
        int isBlocks = this.world.getSavedLightValue(EnumSkyBlock.Block, x, y, z);
        if (isSky > sky) this.light[0]++;
        if (isSky < sky) this.light[1]++;
        if (isBlocks > blocks) this.light[2]++;
        if (isBlocks < blocks) this.light[3]++;
    }
}
