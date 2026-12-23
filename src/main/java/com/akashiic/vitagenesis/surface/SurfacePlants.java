package com.akashiic.vitagenesis.surface;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;
import net.minecraftforge.common.util.ForgeDirection;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.vitagenesis.SurfaceConfig;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.feature.TileData;
import com.akashiic.vitagenesis.layer.LayerConfig;

import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.registry.GameRegistry;

/**
 * Plants that newer versions added to old biomes, or to new biomes that have something similar in 1.7.10, with the
 * blocks of Et Futurum Chrono. The only part of VitaGenesis that writes at Y >= 0, so it keeps the golden rule another
 * way: it writes only in chunks that were new when VitaGenesis made their deep layer ({@link #markNew}). The population
 * of a chunk reaches 8 blocks into its neighbours, which may be old and lived in; those keep every block.
 * <p>
 * Runs after the generator of Et Futurum, whose pale oaks and poplars it decorates.
 */
public final class SurfacePlants implements IWorldGenerator {

    /** After Et Futurum's trees (weight 0). */
    public static final int WEIGHT = 100;

    /** Per-chunk data key: the chunk was generated, not loaded from an older save. */
    private static final String NEW = "N";

    private static final int MAX_SPREAD = 7;
    private static final int SHELF_MUSHROOM_GROWN = 4;
    private static final float HANGING_MOSS_CHANCE = 0.12F;
    private static final int MAX_HANGING_MOSS = 4;
    private static final int HANGING_MOSS_BODY = 1;
    private static final int RESIN_TRIES = 24;
    /** From the top of a tree down to the ground it stands on. */
    private static final int MAX_TREE_HEIGHT = 32;

    /** Horizontal directions as Et Futurum Chrono numbers them. */
    private static final ForgeDirection[] FACINGS = { ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH,
        ForgeDirection.WEST };

    private static Block bush;
    private static Block fireflyBush;
    private static Block shortDryGrass;
    private static Block tallDryGrass;
    private static Block cactusFlower;
    private static Block leafLitter;
    private static Block wildflowers;
    private static Block redShrub;
    private static Block eyeblossom;
    private static Block paleMoss;
    private static Block paleMossCarpet;
    private static Block paleHangingMoss;
    private static Block resinClump;
    private static Block shelfMushroom;
    private static Block paleOakLog;
    private static Block poplarLog;
    private static List<Block> plants = Collections.emptyList();

    /** After Et Futurum registered its blocks (postInit). */
    public static void resolve() {
        bush = efr("bush");
        fireflyBush = efr("firefly_bush");
        shortDryGrass = efr("short_dry_grass");
        tallDryGrass = efr("tall_dry_grass");
        cactusFlower = efr("cactus_flower");
        leafLitter = efr("leaf_litter");
        wildflowers = efr("wildflowers");
        redShrub = efr("red_shrub");
        eyeblossom = efr("closed_eyeblossom");
        paleMoss = efr("pale_moss_block");
        paleMossCarpet = efr("pale_moss_carpet");
        paleHangingMoss = efr("pale_hanging_moss");
        resinClump = efr("resin_clump");
        shelfMushroom = efr("shelf_mushroom");
        paleOakLog = efr("pale_oak_log");
        poplarLog = efr("poplar_log");
        Block[] all = { bush, fireflyBush, shortDryGrass, tallDryGrass, cactusFlower, leafLitter, wildflowers, redShrub,
            eyeblossom, paleMoss, paleMossCarpet, paleHangingMoss, resinClump, shelfMushroom };
        List<Block> found = new ArrayList<>();
        for (Block b : all) if (b != null) found.add(b);
        plants = Collections.unmodifiableList(found);
        VitaGenesis.LOG.info(
            "Surface plants: {} of {} blocks present, {}",
            found.size(),
            all.length,
            SurfaceConfig.plants ? "generated in new chunks" : "switched off (surface.plants)");
    }

    private static Block efr(String name) {
        return GameRegistry.findBlock("etfuturum", name);
    }

    /** The plants the installed Et Futurum has. */
    public static List<Block> plants() {
        return plants;
    }

    /** Terrain stage of a chunk that is not a retrogen one: plants may be put in it, now or by its neighbours later. */
    public static void markNew(Chunk chunk) {
        if (plants.isEmpty()) return;
        BellowAPI.getGeneratorData(chunk, VitaGenesis.GENERATOR_ID)
            .setBoolean(NEW, true);
        chunk.setChunkModified();
    }

    public static boolean isNew(Chunk chunk) {
        return BellowAPI.getGeneratorData(chunk, VitaGenesis.GENERATOR_ID)
            .getBoolean(NEW);
    }

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world, IChunkProvider generator,
        IChunkProvider provider) {
        if (plants.isEmpty() || !SurfaceConfig.plants || !applies(world) || !BellowAPI.hasDeepLayers(world)) return;
        new Area(world, new Random(random.nextLong() ^ 0x56697461L), chunkX, chunkZ).generate();
    }

    private static boolean applies(World world) {
        if (LayerConfig.dimensions == null) return false;
        for (int d : LayerConfig.dimensions) if (d == world.provider.dimensionId) return true;
        return false;
    }

    private static boolean is(BiomeGenBase biome, Type type) {
        return BiomeDictionary.isBiomeOfType(biome, type);
    }

    static boolean birchForest(BiomeGenBase biome) {
        int id = biome.biomeID % 128; // the mutated biomes are 128 higher
        return id == BiomeGenBase.birchForest.biomeID || id == BiomeGenBase.birchForestHills.biomeID;
    }

    private interface Placer {

        void place(int x, int y, int z);
    }

    /** The four chunks around the corner that the population of a chunk is centred on. */
    private static final class Area {

        private final World world;
        private final Random r;
        private final int chunkX;
        private final int chunkZ;
        /** The 16x16 columns that are populated now: 8 blocks from each edge of the four chunks. */
        private final int minX;
        private final int minZ;
        private final boolean[] writable = new boolean[4];

        Area(World world, Random r, int chunkX, int chunkZ) {
            this.world = world;
            this.r = r;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.minX = (chunkX << 4) + 8;
            this.minZ = (chunkZ << 4) + 8;
            for (int i = 0; i < 4; i++)
                this.writable[i] = isNew(world.getChunkFromChunkCoords(chunkX + (i & 1), chunkZ + (i >> 1)));
        }

        /** Inside the four chunks (which are loaded), and in one that was not there before. */
        private boolean writable(int x, int z) {
            int dx = (x >> 4) - this.chunkX;
            int dz = (z >> 4) - this.chunkZ;
            return dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1 && this.writable[dz << 1 | dx];
        }

        private boolean set(int x, int y, int z, Block block, int meta) {
            return y >= 0 && this.writable(x, z) && this.world.setBlock(x, y, z, block, meta, 2);
        }

        /** Sets a plant where it could be planted; a missing block is skipped. */
        private void plant(int x, int y, int z, Block block, int meta) {
            if (block != null && block.canPlaceBlockAt(this.world, x, y, z)) this.set(x, y, z, block, meta);
        }

        void generate() {
            if (!this.writable[0] && !this.writable[1] && !this.writable[2] && !this.writable[3]) return;
            int x = this.minX + this.r.nextInt(16);
            int z = this.minZ + this.r.nextInt(16);
            this.biomePlants(this.world.getBiomeGenForCoords(x, z), x, z);
            this.trees();
        }

        private void biomePlants(BiomeGenBase biome, int x, int z) {
            Random r = this.r;
            boolean cold = is(biome, Type.SNOWY);
            boolean jungle = is(biome, Type.JUNGLE);
            boolean forest = is(biome, Type.FOREST) && !jungle;
            boolean mesa = is(biome, Type.MESA);
            if (mesa || is(biome, Type.SANDY)) {
                if (r.nextInt(mesa ? 6 : 3) == 0) {
                    this.patch(
                        x,
                        z,
                        64,
                        MAX_SPREAD,
                        (a, b, c) -> this.plant(a, b, c, r.nextInt(4) == 0 ? tallDryGrass : shortDryGrass, 0));
                }
                this.cactusFlowers();
                return;
            }
            if (cold) return;
            if (!jungle && (forest || is(biome, Type.PLAINS) || is(biome, Type.RIVER)) && r.nextInt(4) == 0)
                this.patch(x, z, 24, 5, (a, b, c) -> this.plant(a, b, c, bush, 0));
            if (r.nextInt(is(biome, Type.SWAMP) ? 2 : 3) == 0) {
                this.patch(
                    x,
                    z,
                    40,
                    MAX_SPREAD,
                    (a, b, c) -> {
                        if (this.besideWater(a, b - 1, c) && r.nextInt(3) != 0) this.plant(a, b, c, fireflyBush, 0);
                    });
            }
            if (forest && !is(biome, Type.CONIFEROUS)) {
                boolean dense = is(biome, Type.SPOOKY);
                if (dense || r.nextInt(4) == 0) {
                    this.patch(
                        x,
                        z,
                        dense ? 64 : 32,
                        MAX_SPREAD,
                        (a, b, c) -> this.plant(a, b, c, leafLitter, r.nextInt(16)));
                }
                if (!dense && r.nextInt(8) == 0)
                    this.patch(x, z, 8, MAX_SPREAD, (a, b, c) -> this.plant(a, b, c, redShrub, 0));
            }
            if (birchForest(biome) && r.nextInt(2) == 0)
                this.patch(x, z, 64, 6, (a, b, c) -> this.plant(a, b, c, wildflowers, r.nextInt(16)));
        }

        /** Calls the placer for random free positions on the ground. */
        private void patch(int x, int z, int tries, int spread, Placer placer) {
            for (int i = 0; i < tries; i++) {
                int px = x + this.r.nextInt(spread + 1) - this.r.nextInt(spread + 1);
                int pz = z + this.r.nextInt(spread + 1) - this.r.nextInt(spread + 1);
                int py = this.world.getTopSolidOrLiquidBlock(px, pz);
                if (py > 0 && this.world.isAirBlock(px, py, pz)) placer.place(px, py, pz);
            }
        }

        private boolean besideWater(int x, int y, int z) {
            for (ForgeDirection d : FACINGS) {
                if (this.world.getBlock(x + d.offsetX, y, z + d.offsetZ)
                    .getMaterial() == Material.water) return true;
            }
            return false;
        }

        private void cactusFlowers() {
            if (cactusFlower == null) return;
            for (int i = 0; i < 256; i++) {
                int x = this.minX + (i & 15);
                int z = this.minZ + (i >> 4);
                int ground = this.world.getHeightValue(x, z); // a cactus lets light through: it is not counted
                int y = ground;
                while (this.world.getBlock(x, y, z) == Blocks.cactus) y++;
                if (y > ground && this.world.isAirBlock(x, y, z) && this.r.nextInt(4) == 0)
                    this.set(x, y, z, cactusFlower, 0);
            }
        }

        // ------------------------------------------------------------------------------------ trees of Et Futurum

        /** Finds the pale oaks and poplars that stand in the populated columns: Et Futurum has just grown them. */
        private void trees() {
            if (paleOakLog == null && poplarLog == null) return;
            for (int i = 0; i < 256; i++) {
                int x = this.minX + (i & 15);
                int z = this.minZ + (i >> 4);
                int y = this.trunk(x, z);
                if (y < 0) continue;
                Block log = this.world.getBlock(x, y, z);
                if (log == poplarLog) this.poplar(x, y, z);
                // the trunk of a pale oak is two blocks wide: once, from its north-west corner
                else if (this.world.getBlock(x - 1, y, z) != log && this.world.getBlock(x, y, z - 1) != log)
                    this.paleOak(x, y, z);
            }
        }

        /** Height of the lowest log of a pale oak or poplar that stands on soil in this column, or -1. */
        private int trunk(int x, int z) {
            int y = this.world.getHeightValue(x, z) - 1;
            for (int end = Math.max(y - MAX_TREE_HEIGHT, 1); y >= end; y--) {
                Block b = this.world.getBlock(x, y, z);
                if (b != null && (b == paleOakLog || b == poplarLog)) {
                    Block below = this.world.getBlock(x, y - 1, z);
                    if (below == Blocks.dirt || below == Blocks.grass || below == paleMoss) return y;
                } else if (b.getMaterial() != Material.air && !b.isLeaves(this.world, x, y, z)) {
                    return -1;
                }
            }
            return -1;
        }

        /** Pale oaks stand alone in roofed forests, so each of them has a small pale garden of its own. */
        private void paleOak(int x, int y, int z) {
            this.resin(x, y, z);
            if (paleMoss != null) {
                this.patch(x, z, 110, 5, (a, b, c) -> {
                    Block ground = this.world.getBlock(a, b - 1, c);
                    if (ground == Blocks.grass || ground == Blocks.dirt) this.set(a, b - 1, c, paleMoss, 0);
                });
                this.patch(
                    x,
                    z,
                    40,
                    5,
                    (a, b, c) -> { if (this.world.getBlock(a, b - 1, c) == paleMoss) this.carpet(a, b, c); });
            }
            this.hangingMoss(x, y, z);
            this.patch(x, z, 24, MAX_SPREAD, (a, b, c) -> this.plant(a, b, c, eyeblossom, 0));
        }

        /** Bit per horizontal side whose neighbour has a solid face: what a carpet can climb. */
        private int walls(int x, int y, int z) {
            int sides = 0;
            for (int i = 0; i < 4; i++) {
                ForgeDirection d = FACINGS[i];
                if (this.world.isSideSolid(x + d.offsetX, y, z + d.offsetZ, d.getOpposite())) sides |= 1 << i;
            }
            return sides;
        }

        /** The carpet and, above it, the part that covers the walls next to it. */
        private void carpet(int x, int y, int z) {
            if (paleMossCarpet == null || !this.set(x, y, z, paleMossCarpet, this.walls(x, y, z))) return;
            if (!this.world.isAirBlock(x, y + 1, z)) return;
            int tall = this.walls(x, y, z) & this.walls(x, y + 1, z) & this.r.nextInt(16);
            if (tall != 0) this.set(x, y + 1, z, paleMossCarpet, tall);
        }

        private void hangingMoss(int x, int y, int z) {
            if (paleHangingMoss == null) return;
            for (int px = x - 4; px <= x + 5; px++) {
                for (int pz = z - 4; pz <= z + 5; pz++) {
                    if (!this.writable(px, pz)) continue;
                    for (int py = y + 12; py > y + 2; py--) {
                        Block above = this.world.getBlock(px, py + 1, pz);
                        if (above != paleOakLog && !above.isLeaves(this.world, px, py + 1, pz)) continue;
                        if (!this.world.isAirBlock(px, py, pz) || this.r.nextFloat() >= HANGING_MOSS_CHANCE) continue;
                        int length = 1 + this.r.nextInt(MAX_HANGING_MOSS);
                        int free = 1;
                        while (free < length && this.world.isAirBlock(px, py - free, pz)) free++;
                        for (int i = 0; i < free; i++)
                            this.set(px, py - i, pz, paleHangingMoss, i == free - 1 ? 0 : HANGING_MOSS_BODY);
                    }
                }
            }
        }

        private void resin(int x, int y, int z) {
            if (resinClump == null) return;
            for (int i = 0; i < RESIN_TRIES; i++) {
                ForgeDirection d = FACINGS[this.r.nextInt(4)];
                int lx = x + this.r.nextInt(2);
                int ly = y + this.r.nextInt(6);
                int lz = z + this.r.nextInt(2);
                int rx = lx + d.offsetX;
                int rz = lz + d.offsetZ;
                if (this.world.getBlock(lx, ly, lz) != paleOakLog || !this.world.isAirBlock(rx, ly, rz)) continue;
                int support = d.getOpposite()
                    .ordinal();
                if (this.set(rx, ly, rz, resinClump, support))
                    TileData.setInt(this.world.getTileEntity(rx, ly, rz), "State", 1 << support);
            }
        }

        /** Leaf litter below the leaves; shelf mushrooms on two in five trunks. */
        private void poplar(int x, int y, int z) {
            this.patch(x, z, 48, 5, (a, b, c) -> this.plant(a, b, c, leafLitter, this.r.nextInt(16)));
            if (shelfMushroom == null || this.r.nextInt(5) >= 2) return;
            for (int n = 1 + this.r.nextInt(3); n > 0; n--) {
                int facing = this.r.nextInt(4);
                ForgeDirection d = FACINGS[facing];
                int px = x + d.offsetX;
                int py = y + 1 + this.r.nextInt(3);
                int pz = z + d.offsetZ;
                if (this.world.isAirBlock(px, py, pz) && this.world.isSideSolid(x, py, z, d))
                    this.set(px, py, pz, shelfMushroom, facing | (this.r.nextBoolean() ? SHELF_MUSHROOM_GROWN : 0));
            }
        }
    }
}
