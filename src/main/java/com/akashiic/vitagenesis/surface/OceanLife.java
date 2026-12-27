package com.akashiic.vitagenesis.surface;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;
import net.minecraftforge.common.util.ForgeDirection;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.vitagenesis.GenStats;
import com.akashiic.vitagenesis.SurfaceConfig;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.surface.OceanClimate.Sea;

import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.registry.GameRegistry;

/**
 * The oceans of newer versions in those of 1.7.10, with the blocks of Et Futurum Chrono: coral reefs, kelp, seagrass
 * and sea pickles, with the features and numbers of 26.4 ({@link OceanClimate} tells which ocean is where), and
 * seagrass in rivers and swamps. The biomes stay as they are. Only in {@link NewChunks}.
 */
public final class OceanLife implements IWorldGenerator {

    /** After {@link SurfacePlants}. */
    public static final int WEIGHT = SurfacePlants.WEIGHT + 10;

    private static final int CORALS = 5;
    private static final String[] FANS = { "tube_coral_fan", "brain_coral_fan", "bubble_coral_fan", "fire_coral_fan",
        "horn_coral_fan" };
    /** Root height between that of the ocean (-1) and the deep ocean (-1.8). */
    private static final float DEEP_BELOW = -1.4F;
    /** Metadata of kelp that has stopped growing. In newer versions the generated one is close to that. */
    private static final int KELP_FINISHED = 8;
    private static final int MAX_FLOOR_DEPTH = 4;
    private static final int SEA_PICKLE_RARITY = 16;
    private static final int SEA_PICKLE_TRIES = 20;
    /** Per-chunk data key: has sea pickles whose light is still to be spread. */
    private static final String UNLIT = "P";

    /** Horizontal directions as Et Futurum Chrono numbers them. */
    private static final ForgeDirection[] FACINGS = { ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH,
        ForgeDirection.WEST };

    /** The noise newer versions count kelp and corals with; it is the same in every world there too. */
    private static final NoiseGeneratorPerlin COUNT_NOISE = new NoiseGeneratorPerlin(new Random(2345L), 1);

    private static Block kelp;
    private static Block seagrass;
    private static Block tallSeagrass;
    private static Block seaPickle;
    private static Block coralBlock;
    /** The metadata is the type, as in the coral block. */
    private static Block coral;
    /** Meta: 0 on the ground, on a wall the direction it points in + 1. */
    private static final Block[] fans = new Block[CORALS];
    private static boolean reefs;
    private static List<Block> blocks = Collections.emptyList();
    /** Fills a block with water, with a mod that lets blocks hold it; null without a method for it. */
    private static MethodHandle fillWater;

    /** Climates per world seed. Main thread only. */
    private static final Map<Long, OceanClimate> CLIMATES = new HashMap<>();

    /** After Et Futurum registered its blocks (postInit). */
    public static void resolve() {
        kelp = efr("kelp");
        seagrass = efr("seagrass");
        tallSeagrass = efr("tall_seagrass");
        seaPickle = efr("sea_pickle");
        coralBlock = efr("coral_block");
        coral = efr("coral");
        List<Block> all = new ArrayList<>();
        Collections.addAll(all, kelp, seagrass, tallSeagrass, seaPickle, coralBlock, coral);
        for (int i = 0; i < CORALS; i++) all.add(fans[i] = efr(FANS[i]));
        reefs = !all.subList(4, all.size())
            .contains(null);
        int total = all.size();
        all.removeIf(b -> b == null);
        blocks = Collections.unmodifiableList(all);
        fillWater = all.isEmpty() ? null : findFillWater();
        VitaGenesis.LOG.info(
            "Ocean life: {} of {} blocks present, {}",
            all.size(),
            total,
            SurfaceConfig.oceans ? "generated in new chunks" : "switched off (surface.oceans)");
    }

    private static Block efr(String name) {
        return GameRegistry.findBlock("etfuturum", name);
    }

    private static MethodHandle findFillWater() {
        try {
            return MethodHandles.publicLookup()
                .findStatic(
                    Class.forName("ganymedes01.etfuturum.compat.CompatWater"),
                    "fillWater",
                    MethodType.methodType(void.class, World.class, int.class, int.class, int.class));
        } catch (ReflectiveOperationException | LinkageError e) {
            VitaGenesis.LOG.warn("Corals and sea pickles are generated without water in them: {}", e.toString());
            return null;
        }
    }

    /** Puts water into a block that is not water itself, where a mod allows that. */
    public static void fillWater(World world, int x, int y, int z) {
        if (fillWater == null) return;
        try {
            fillWater.invokeExact(world, x, y, z);
        } catch (Throwable t) {
            fillWater = null;
            VitaGenesis.LOG.error("Et Futurum could not fill a block with water; not tried again", t);
        }
    }

    /** The blocks of the oceans that the installed Et Futurum has. */
    public static List<Block> blocks() {
        return blocks;
    }

    public static void clearCaches() {
        CLIMATES.clear();
    }

    private static OceanClimate climate(World world) {
        return CLIMATES.computeIfAbsent(world.getSeed(), OceanClimate::new);
    }

    /** What newer versions have in place of the biome of this column. */
    static Sea sea(World world, int x, int z) {
        BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
        if (is(biome, Type.SNOWY)) return Sea.NONE;
        if (is(biome, Type.OCEAN)) {
            // a warm ocean of another mod
            if (is(biome, Type.HOT)) return Sea.WARM;
            return climate(world).ocean(x, z, biome.rootHeight < DEEP_BELOW);
        }
        if (is(biome, Type.RIVER)) return Sea.RIVER;
        return is(biome, Type.SWAMP) ? Sea.SWAMP : Sea.NONE;
    }

    /** Whether a column is in one of the warmer oceans, or null if it is in none. */
    public static Boolean warmOcean(World world, int x, int z) {
        BiomeGenBase biome = world.getWorldChunkManager()
            .getBiomeGenAt(x, z);
        if (!is(biome, Type.OCEAN)) return null;
        return !is(biome, Type.SNOWY) && (is(biome, Type.HOT) || climate(world).ocean(x, z, false)
            .sandy());
    }

    /** For the self test: the name of the {@link Sea} of this column. */
    public static String seaName(World world, int x, int z) {
        return sea(world, x, z).name();
    }

    private static boolean is(BiomeGenBase biome, Type type) {
        return BiomeDictionary.isBiomeOfType(biome, type);
    }

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world, IChunkProvider generator,
        IChunkProvider provider) {
        if (blocks.isEmpty() || !SurfaceConfig.oceans || !NewChunks.applies(world)) return;
        long t = System.nanoTime();
        new Area(world, new Random(random.nextLong() ^ 0x4F6365616EL), chunkX, chunkZ).generate();
        GenStats.add(GenStats.OCEANS, System.nanoTime() - t);
    }

    /**
     * Spreads the light of the sea pickles in a chunk. While it is populated the chunks around it are not all there,
     * and the game then leaves the light of a new block out.
     */
    public static void light(World world, Chunk chunk) {
        NBTTagCompound data = BellowAPI.getGeneratorData(chunk, VitaGenesis.GENERATOR_ID);
        if (!data.getBoolean(UNLIT)) return;
        data.removeTag(UNLIT);
        chunk.setChunkModified();
        for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
            if (section == null) continue;
            for (int i = 0; i < 4096; i++) {
                if (section.getBlockByExtId(i & 15, i >> 8, i >> 4 & 15) != seaPickle) continue;
                world.func_147451_t(
                    (chunk.xPosition << 4) + (i & 15),
                    section.getYLocation() + (i >> 8),
                    (chunk.zPosition << 4) + (i >> 4 & 15));
            }
        }
    }

    private static final class Area extends PopulatedArea {

        Area(World world, Random r, int chunkX, int chunkZ) {
            super(world, r, chunkX, chunkZ);
        }

        void generate() {
            if (!this.anyWritable()) return;
            EnumSet<Sea> seas = EnumSet.noneOf(Sea.class);
            for (int i = 0; i < 256; i++) {
                int x = this.minX + (i & 15);
                int z = this.minZ + (i >> 4);
                Sea sea = sea(this.world, x, z);
                seas.add(sea);
                if (sea.sandy() && SurfaceConfig.oceanSand) this.sandFloor(x, z);
            }
            // as in newer versions, each biome in the area places its features where it is
            for (Sea sea : seas) {
                if (sea == Sea.NONE) continue;
                if (sea == Sea.WARM && reefs) this.reefs();
                this.seagrass(sea);
                if (sea == Sea.WARM && seaPickle != null) this.seaPickles();
                if (sea.kelp > 0 && kelp != null) this.kelp(sea);
            }
        }

        // ------------------------------------------------------------------------------------------------ helpers

        /** Still water that is a full block. */
        private boolean isWater(int x, int y, int z) {
            Block b = this.world.getBlock(x, y, z);
            return (b == Blocks.water || b == Blocks.flowing_water) && this.world.getBlockMetadata(x, y, z) == 0;
        }

        /** The block above the floor of the water: {@code OCEAN_FLOOR} of newer versions. */
        private int aboveFloor(int x, int z) {
            return this.world.getTopSolidOrLiquidBlock(x, z);
        }

        private int spread() {
            return this.r.nextInt(8) - this.r.nextInt(8);
        }

        private int noiseCount(double scale, int ratio) {
            return (int) Math.ceil(COUNT_NOISE.func_151601_a(this.minX / scale, this.minZ / scale) * ratio);
        }

        /** Sets a block that is not water itself, and fills it with water where a mod allows that. */
        private void setInWater(int x, int y, int z, Block block, int meta) {
            if (this.set(x, y, z, block, meta)) fillWater(this.world, x, y, z);
        }

        // --------------------------------------------------------------------------------------------------- floor

        /** Gravel and dirt below the water become sand, if they rest on something: sand would fall into a cave. */
        private void sandFloor(int x, int z) {
            if (!this.writable(x, z)) return;
            int top = this.aboveFloor(x, z) - 1;
            while (top > 0 && blocks.contains(this.world.getBlock(x, top, z))) top--; // of a reef next to here
            if (!this.isWaterOrLife(x, top + 1, z)) return;
            int depth = 0;
            while (depth < MAX_FLOOR_DEPTH && this.isSoftFloor(x, top - depth, z)) depth++;
            if (depth == 0 || !this.world.getBlock(x, top - depth, z)
                .getMaterial()
                .blocksMovement()) return;
            for (int i = depth - 1; i >= 0; i--) this.set(x, top - i, z, Blocks.sand, 0);
        }

        private boolean isWaterOrLife(int x, int y, int z) {
            return this.isWater(x, y, z) || blocks.contains(this.world.getBlock(x, y, z));
        }

        private boolean isSoftFloor(int x, int y, int z) {
            Block b = this.world.getBlock(x, y, z);
            return b == Blocks.gravel || b == Blocks.dirt;
        }

        // -------------------------------------------------------------------------------------------------- plants

        private void seagrass(Sea sea) {
            if (seagrass == null) return;
            int x = this.minX + this.r.nextInt(16);
            int z = this.minZ + this.r.nextInt(16);
            for (int i = 0; i < sea.seagrass; i++) {
                int px = x + this.spread();
                int pz = z + this.spread();
                boolean tall = this.r.nextFloat() < sea.tallSeagrass;
                if (!this.writable(px, pz) || sea(this.world, px, pz) != sea) continue;
                int py = this.aboveFloor(px, pz);
                if (!this.isWater(px, py, pz)) continue;
                if (!tall) {
                    this.plant(px, py, pz, seagrass, 0);
                } else if (tallSeagrass != null && this.isWater(px, py + 1, pz)
                    && seagrass.canPlaceBlockAt(this.world, px, py, pz)) {
                        this.set(px, py, pz, tallSeagrass, 0);
                        this.set(px, py + 1, pz, tallSeagrass, 0);
                    }
            }
        }

        private void kelp(Sea sea) {
            for (int n = this.noiseCount(80.0D, sea.kelp); n > 0; n--) {
                int x = this.minX + this.r.nextInt(16);
                int z = this.minZ + this.r.nextInt(16);
                int length = 1 + this.r.nextInt(10);
                if (!this.writable(x, z) || sea(this.world, x, z) != sea) continue;
                int y = this.aboveFloor(x, z);
                if (!kelp.canPlaceBlockAt(this.world, x, y, z)) continue;
                int free = 0; // it ends two blocks below the surface
                while (free < length && this.isWater(x, y + free + 1, z) && this.isWater(x, y + free + 2, z)) free++;
                for (int i = 0; i < free; i++) this.set(x, y + i, z, kelp, i == free - 1 ? KELP_FINISHED : 0);
            }
        }

        private void seaPickles() {
            if (this.r.nextInt(SEA_PICKLE_RARITY) != 0) return;
            int x = this.minX + this.r.nextInt(16);
            int z = this.minZ + this.r.nextInt(16);
            for (int i = 0; i < SEA_PICKLE_TRIES; i++) {
                int px = x + this.spread();
                int pz = z + this.spread();
                if (this.writable(px, pz) && sea(this.world, px, pz) == Sea.WARM)
                    this.seaPickle(px, this.aboveFloor(px, pz), pz);
            }
        }

        private void seaPickle(int x, int y, int z) {
            int count = this.r.nextInt(4);
            if (seaPickle == null || !this.writable(x, z)
                || !this.isWater(x, y, z)
                || !seaPickle.canPlaceBlockAt(this.world, x, y, z)) return;
            this.setInWater(x, y, z, seaPickle, count);
            // it looks for the water in and around it, and glows
            seaPickle.onNeighborBlockChange(this.world, x, y, z, seaPickle);
            BellowAPI.getGeneratorData(this.world.getChunkFromBlockCoords(x, z), VitaGenesis.GENERATOR_ID)
                .setBoolean(UNLIT, true);
        }

        // --------------------------------------------------------------------------------------------------- reefs

        private void reefs() {
            for (int n = this.noiseCount(400.0D, 20); n > 0; n--) {
                int x = this.minX + this.r.nextInt(16);
                int z = this.minZ + this.r.nextInt(16);
                if (sea(this.world, x, z) != Sea.WARM) continue;
                int y = this.aboveFloor(x, z);
                int type = this.r.nextInt(CORALS);
                switch (this.r.nextInt(3)) {
                    case 0:
                        this.coralTree(x, y, z, type);
                        break;
                    case 1:
                        this.coralClaw(x, y, z, type);
                        break;
                    default:
                        this.coralMushroom(x, y, z, type);
                }
            }
        }

        /** A coral block in the water, which can take the place of a coral, with corals on it and at its sides. */
        private boolean coralBlock(int x, int y, int z, int type) {
            if (!this.writable(x, z) || !this.isWater(x, y + 1, z)) return false;
            if (!this.isWater(x, y, z) && !this.isCoral(x, y, z)) return false;
            this.set(x, y, z, coralBlock, type);
            int top = this.r.nextInt(80);
            if (top < 20) this.coral(x, y + 1, z);
            else if (top < 23) this.seaPickle(x, y + 1, z);
            for (int facing = 0; facing < 4; facing++) {
                if (this.r.nextFloat() >= 0.2F) continue;
                int wx = x + FACINGS[facing].offsetX;
                int wz = z + FACINGS[facing].offsetZ;
                Block fan = fans[this.r.nextInt(CORALS)];
                if (this.writable(wx, wz) && this.isWater(wx, y, wz)) this.setInWater(wx, y, wz, fan, facing + 1);
            }
            return true;
        }

        /** A coral or a fan that stands on the ground; one on a wall is not replaced. */
        private boolean isCoral(int x, int y, int z) {
            Block b = this.world.getBlock(x, y, z);
            if (b == coral) return true;
            for (Block fan : fans) if (b == fan) return this.world.getBlockMetadata(x, y, z) == 0;
            return false;
        }

        private void coral(int x, int y, int z) {
            int kind = this.r.nextInt(2 * CORALS);
            if (kind < CORALS) this.setInWater(x, y, z, coral, kind);
            else this.setInWater(x, y, z, fans[kind - CORALS], 0);
        }

        private void coralTree(int x, int y, int z, int type) {
            for (int height = 1 + this.r.nextInt(3); height > 0; height--) {
                if (!this.coralBlock(x, y, z, type)) return;
                y++;
            }
            int[] directions = { 0, 1, 2, 3 };
            this.shuffle(directions);
            int branches = 2 + this.r.nextInt(3);
            for (int b = 0; b < branches; b++) {
                ForgeDirection d = FACINGS[directions[b]];
                int bx = x + d.offsetX;
                int by = y;
                int bz = z + d.offsetZ;
                int height = 2 + this.r.nextInt(5);
                int segment = 0;
                for (int i = 0; i < height && this.coralBlock(bx, by, bz, type); i++) {
                    by++;
                    if (i != 0 && (++segment < 2 || this.r.nextFloat() >= 0.25F)) continue;
                    bx += d.offsetX;
                    bz += d.offsetZ;
                    segment = 0;
                }
            }
        }

        private void coralClaw(int x, int y, int z, int type) {
            if (!this.coralBlock(x, y, z, type)) return;
            int claw = this.r.nextInt(4);
            ForgeDirection inward = FACINGS[claw];
            int[] directions = { claw, claw + 1 & 3, claw + 3 & 3 };
            int branches = 2 + this.r.nextInt(2);
            this.shuffle(directions);
            for (int b = 0; b < branches; b++) {
                ForgeDirection branch = FACINGS[directions[b]];
                int sideways = 1 + this.r.nextInt(2);
                int px = x + branch.offsetX;
                int py = y;
                int pz = z + branch.offsetZ;
                ForgeDirection segment;
                int length;
                if (directions[b] == claw) {
                    segment = inward;
                    length = 2 + this.r.nextInt(3);
                } else {
                    py++;
                    segment = this.r.nextBoolean() ? branch : ForgeDirection.UP;
                    length = 3 + this.r.nextInt(3);
                }
                for (int i = 0; i < sideways && this.coralBlock(px, py, pz, type); i++) {
                    px += segment.offsetX;
                    py += segment.offsetY;
                    pz += segment.offsetZ;
                }
                px -= segment.offsetX;
                py -= segment.offsetY - 1;
                pz -= segment.offsetZ;
                for (int i = 0; i < length; i++) {
                    px += inward.offsetX;
                    pz += inward.offsetZ;
                    if (!this.coralBlock(px, py, pz, type)) break;
                    if (this.r.nextFloat() < 0.25F) py++;
                }
            }
        }

        /** The faces of a box, without its edges, sunk 1 to 3 blocks. */
        private void coralMushroom(int x, int y, int z, int type) {
            int bottom = y - 1 - this.r.nextInt(3);
            int height = 4 + this.r.nextInt(3);
            int width = 4 + this.r.nextInt(3);
            int length = 4 + this.r.nextInt(3);
            for (int dx = 0; dx < width; dx++) {
                for (int dy = 0; dy < height; dy++) {
                    for (int dz = 0; dz < length; dz++) {
                        int faces = (dx == 0 || dx == width - 1 ? 1 : 0) + (dy == 0 || dy == height - 1 ? 1 : 0)
                            + (dz == 0 || dz == length - 1 ? 1 : 0);
                        if (faces == 1 && this.r.nextFloat() < 0.9F) this.coralBlock(x + dx, bottom + dy, z + dz, type);
                    }
                }
            }
        }

        private void shuffle(int[] a) {
            for (int i = a.length - 1; i > 0; i--) {
                int j = this.r.nextInt(i + 1);
                int t = a[i];
                a[i] = a[j];
                a[j] = t;
            }
        }
    }
}
