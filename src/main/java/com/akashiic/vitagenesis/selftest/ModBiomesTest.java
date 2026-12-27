package com.akashiic.vitagenesis.selftest;

import java.util.Map;
import java.util.TreeMap;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.vitagenesis.overworld.OverworldGenerator;
import com.akashiic.vitagenesis.overworld.WorldBiomes;

/** The biomes of other mods on the new surface, at the closest place of each: with the pack they are for. */
final class ModBiomesTest {

    /** How far the places are looked for, in steps of 64 blocks. */
    private static final int SEARCH = 200;
    private static final int RADIUS = 4;

    private final StructureTest.Report report;
    private final WorldServer world;

    ModBiomesTest(StructureTest.Report report, WorldServer world) {
        this.report = report;
        this.world = world;
    }

    void run() {
        if (!(this.world.theChunkProviderServer.currentChunkProvider instanceof OverworldGenerator)) {
            this.report.check(false, "generator of the overworld");
            return;
        }
        Map<Integer, int[]> places = this.places();
        this.report.line(places.size() + " biomes of other mods");
        this.report.line("ids below 256 that no biome has:" + freeIds());
        for (Map.Entry<Integer, int[]> entry : places.entrySet()) this.look(entry.getKey(), entry.getValue());
    }

    /** By id, the closest chunk to the middle of the world with each biome. */
    private Map<Integer, int[]> places() {
        Map<Integer, int[]> places = new TreeMap<>();
        for (int radius = 0; radius <= SEARCH; radius++) {
            for (int x = -radius; x <= radius; x++) {
                int step = Math.abs(x) == radius ? 1 : Math.max(1, 2 * radius);
                for (int z = -radius; z <= radius; z += step) {
                    BiomeGenBase biome = this.world.getWorldChunkManager()
                        .getBiomesForGeneration(null, x << 4, z << 4, 1, 1)[0];
                    if (WorldBiomes.official(biome.biomeID) == null) {
                        places.putIfAbsent(biome.biomeID, new int[] { x * 4, z * 4 });
                    }
                }
            }
        }
        return places;
    }

    /** For the configurations of a pack: which ids below 256 no biome has. */
    private static String freeIds() {
        StringBuilder text = new StringBuilder();
        BiomeGenBase[] biomes = BiomeGenBase.getBiomeGenArray();
        for (int id = 0; id < 256; id++) {
            if (biomes[id] != null) continue;
            int first = id;
            while (id < 255 && biomes[id + 1] == null) id++;
            text.append(' ')
                .append(first)
                .append(id == first ? "" : "-" + id);
        }
        return text.toString();
    }

    private void look(int id, int[] place) {
        long start = System.nanoTime();
        SelfTest.load(this.world, place, RADIUS);
        double ms = (System.nanoTime() - start) / 1e6 / ((2 * RADIUS + 1) * (2 * RADIUS + 1));
        Map<String, Integer> biomes = new TreeMap<>();
        Map<String, Integer> tops = new TreeMap<>();
        int columns = 0;
        int bare = 0;
        int lowest = 255;
        int highest = 0;
        int steepest = 0;
        for (int x = (place[0] - RADIUS + 1) * 16; x < (place[0] + RADIUS) * 16; x++) {
            int last = -1;
            for (int z = (place[1] - RADIUS + 1) * 16; z < (place[1] + RADIUS) * 16; z++) {
                Chunk chunk = this.world.getChunkFromBlockCoords(x, z);
                BiomeGenBase biome = this.world.getBiomeGenForCoords(x, z);
                biomes.merge(biome.biomeName, 1, Integer::sum);
                int y = chunk.getTopFilledSegment() + 15;
                while (y > 0 && !isGround(chunk.getBlock(x & 15, y, z & 15))) y--;
                if (last >= 0) steepest = Math.max(steepest, Math.abs(y - last));
                last = y;
                if (biome.biomeID != id) continue;
                Block top = chunk.getBlock(x & 15, y, z & 15);
                tops.merge(Block.blockRegistry.getNameForObject(top), 1, Integer::sum);
                columns++;
                lowest = Math.min(lowest, y);
                highest = Math.max(highest, y);
                boolean dry = !chunk.getBlock(x & 15, y + 1, z & 15)
                    .getMaterial()
                    .isLiquid();
                if (dry && top.getMaterial() == Material.rock) bare++;
            }
        }
        String name = BiomeGenBase.getBiomeGenArray()[id].biomeName;
        this.report.line(
            String.format(
                "%s (%d) at %d, %d: %d columns from %d to %d, steepest step %d, %.1f ms per chunk",
                name,
                id,
                place[0] * 16,
                place[1] * 16,
                columns,
                lowest,
                highest,
                steepest,
                ms));
        this.report.line("  among " + biomes + ", ground " + tops);
        this.report
            .check(columns > 0 && bare <= columns / 10, name + ": bare rock at " + bare + " of " + columns + " places");
    }

    private static boolean isGround(Block block) {
        Material material = block.getMaterial();
        return block.isOpaqueCube() && material != Material.wood
            && material != Material.leaves
            && material != Material.plants;
    }
}
