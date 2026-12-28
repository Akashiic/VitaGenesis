package com.akashiic.vitagenesis.overworld.decor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.overworld.WorldBiomes;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.feature.PoolFeatures;
import com.akashiic.vitagenesis.overworld.feature.State;
import com.akashiic.vitagenesis.overworld.feature.SurfaceArea;
import com.akashiic.vitagenesis.surface.OceanLife;

/** The trees, flowers and piles that are pieces of a structure, in the chunks around the one that is decorated. */
public final class StructureFeatures {

    private static final int HEIGHT = 256;
    /** Kept, as it is large. Main thread only. */
    private static SurfaceArea area;
    private static int areaMinY;
    private static final Set<String> UNKNOWN = new HashSet<>();

    private StructureFeatures() {}

    /** Whether a block is of another mod, or one that no feature of 26.4 places or stands on. */
    public static boolean isForeign(Block block, int meta) {
        return SurfaceBlocks.isForeign(block, meta);
    }

    /** @param random of the structure */
    public static void place(IDeepRegion region, String feature, int x, int y, int z, Random random) {
        if (area == null || areaMinY != region.minY()) {
            areaMinY = region.minY();
            area = new SurfaceArea(areaMinY, HEIGHT);
        }
        area.reset(
            region.centerChunkX(),
            region.centerChunkZ(),
            new Region(region),
            new Random(region.seed() ^ (long) x << 32 ^ z));
        if (!PoolFeatures.place(area, feature, random, x, y, z)) {
            if (UNKNOWN.add(feature)) VitaGenesis.LOG.warn("Structures place an unknown feature: {}", feature);
            return;
        }
        List<int[]> tiles = new ArrayList<>();
        area.changes((bx, by, bz, state) -> {
            SurfaceBlocks.Placed placed = SurfaceBlocks.placed(state);
            if (placed.block == null || by <= region.minY()) return;
            region.setBlock(bx, by, bz, placed.block, placed.meta);
            // a road does not last under leaves
            if (CaveBlocks.grassPath != null && placed.block.getMaterial()
                .isSolid() && region.getBlock(bx, by - 1, bz) == CaveBlocks.grassPath)
                region.setBlock(bx, by - 1, bz, Blocks.dirt, 0);
            if (placed.inWater) OceanLife.fillWater(region.world(), bx, by, bz);
            if (placed.block.hasTileEntity(placed.meta)) tiles.add(new int[] { bx, by, bz });
        });
        for (int[] at : tiles) SurfaceTiles.fill(region.world(), at[0], at[1], at[2], random);
    }

    private static final class Region implements SurfaceArea.Source {

        private final IDeepRegion region;
        private final Map<Chunk, TerrainColumns> terrain = new IdentityHashMap<>();

        Region(IDeepRegion region) {
            this.region = region;
        }

        @Override
        public State state(int x, int y, int z) {
            Block block = this.region.getBlock(x, y, z);
            return SurfaceBlocks.state(block, this.region.getMeta(x, y, z));
        }

        @Override
        public int top(int x, int z) {
            return Math.min(
                HEIGHT,
                this.region.chunkAt(x, z)
                    .getTopFilledSegment() + 16);
        }

        @Override
        public int terrainHeight(boolean floor, int x, int z) {
            TerrainColumns columns = this.terrain.computeIfAbsent(this.region.chunkAt(x, z), TerrainColumns::of);
            if (columns != null) return floor ? columns.floor(x, z) : columns.surface(x, z);
            int y = this.top(x, z) - 1;
            while (y > 0) {
                Material material = this.region.getBlock(x, y, z)
                    .getMaterial();
                if (floor ? material.blocksMovement() : material != Material.air) break;
                y--;
            }
            return y + 1;
        }

        @Override
        public OverworldBiome biome(int x, int y, int z) {
            return WorldBiomes.official(
                this.region.world()
                    .getBiomeGenForCoords(x, z).biomeID);
        }
    }
}
