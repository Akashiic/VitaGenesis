package com.akashiic.vitagenesis.selftest;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.item.EntityEnderCrystal;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.NextTickListEntry;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.vitagenesis.end.EndChunks;
import com.akashiic.vitagenesis.end.biome.EndBiomes;
import com.akashiic.vitagenesis.end.feature.EndArea;
import com.akashiic.vitagenesis.end.feature.EndFeatures;
import com.akashiic.vitagenesis.end.terrain.EndTerrainGenerator;
import com.akashiic.vitagenesis.nether.noise.FeatureRandom;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameRegistry;

/** The features of the End in the game, against those that the unit tests compare with 26.4.1. */
final class EndDecorationTest {

    /** What tools/parity/EndDecorationReference.java prints for the world of tools/selftest.sh. */
    private static final long TEST_WORLD = "vitagenesis".hashCode();
    private static final int[][] PILLARS = { { 42, 0, 5, 103, 0 }, { 33, 24, 4, 100, 0 }, { 12, 39, 2, 82, 1 },
        { -13, 39, 3, 88, 0 }, { -34, 24, 4, 94, 0 }, { -42, -1, 2, 76, 0 }, { -34, -25, 3, 91, 0 },
        { -13, -40, 3, 85, 0 }, { 12, -40, 4, 97, 0 }, { 33, -25, 2, 79, 1 } };
    private static final int CAGE = 2;
    /** Blocks from the middle of the main island to the end of its pillars, and more. */
    private static final int ISLAND = 80;
    private static final int DEAD_FLOWER = 5;
    /** The chunks that must have their features before one of them gets its light, and those that these wait for. */
    private static final int GATEWAY_RADIUS = 3;
    private static final int LIGHT_TICKS = 200;
    private static final int[] PLATFORM = { 6, 0 };

    private final StructureTest.Report report;
    private final WorldServer world;
    private final EndTerrainGenerator reference;
    private final EndFeatures features;
    private final Block chorusPlant = GameRegistry.findBlock("etfuturum", "chorus_plant");
    private final Block chorusFlower = GameRegistry.findBlock("etfuturum", "chorus_flower");
    private final Block gateway = GameRegistry.findBlock("etfuturum", "end_gateway");

    EndDecorationTest(StructureTest.Report report, WorldServer world, EndTerrainGenerator reference) {
        this.report = report;
        this.world = world;
        this.reference = reference;
        this.features = new EndFeatures(world.getSeed(), reference.biomes());
    }

    /** What the chunks around one should have, those at the edge only from the others. */
    EndGrid expected(int[] centre, int radius) {
        return new EndGrid(this.reference, centre[0] - radius, centre[1] - radius, 2 * radius + 1)
            .decorate(this.features);
    }

    byte code(Block block) {
        if (block == Blocks.air) return EndArea.AIR;
        if (block == Blocks.end_stone) return EndArea.END_STONE;
        if (block == this.chorusPlant) return EndArea.CHORUS_PLANT;
        if (block == this.chorusFlower) return EndArea.CHORUS_FLOWER;
        if (block == Blocks.obsidian) return EndArea.OBSIDIAN;
        if (block == Blocks.bedrock) return EndArea.BEDROCK;
        return block == this.gateway ? EndArea.GATEWAY : EndArea.FOREIGN;
    }

    static boolean isNearPillar(int x, int z) {
        for (int[] pillar : PILLARS) {
            int reach = Math.max(pillar[2], CAGE);
            if (Math.abs(x - pillar[0]) <= reach && Math.abs(z - pillar[1]) <= reach) return true;
        }
        return false;
    }

    /** With the main island and its neighbours loaded. */
    void mainIsland() {
        if (this.world.getSeed() != TEST_WORLD) {
            this.report.line("pillars not compared: not the seed of tools/selftest.sh");
            return;
        }
        int wrong = 0;
        for (int[] p : PILLARS) {
            int reach = Math.max(p[2], CAGE);
            for (int x = -reach; x <= reach; x++) {
                for (int z = -reach; z <= reach; z++) {
                    boolean inside = x * x + z * z <= p[2] * p[2] + 1;
                    for (int y = 66; y < p[3] + 10; y++) {
                        Block block = this.world.getBlock(p[0] + x, y, p[1] + z);
                        if (block != pillarBlock(p, inside, x, y, z)) wrong++;
                    }
                }
            }
        }
        List<String> others = new ArrayList<>();
        int crystals = 0;
        int dragons = 0;
        for (Object o : this.world.loadedEntityList) {
            Entity entity = (Entity) o;
            if (entity instanceof EntityDragon) dragons++;
            if (!(entity instanceof EntityEnderCrystal) || entity.isDead) continue;
            // other mods have some in their own buildings, far away
            if (Math.abs(entity.posX) > ISLAND || Math.abs(entity.posZ) > ISLAND) continue;
            boolean placed = Arrays.stream(PILLARS)
                .anyMatch(
                    p -> entity.posX == p[0] + 0.5D && entity.posZ == p[1] + 0.5D && Math.abs(entity.posY - p[3]) < 2);
            if (placed) crystals++;
            else others.add((int) entity.posX + " " + (int) entity.posY + " " + (int) entity.posZ);
        }
        this.report.check(wrong == 0, wrong + " wrong blocks at the 10 pillars");
        this.report
            .check(crystals == PILLARS.length && others.isEmpty(), crystals + " crystals on them, others: " + others);
        boolean active;
        try {
            active = (Boolean) Class.forName("ganymedes01.etfuturum.api.EndFightAPI")
                .getMethod("isActive", World.class)
                .invoke(null, this.world);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        if (Loader.isModLoaded("waystones")) this.waystone();
        this.report.check(dragons == (active ? 0 : 1), dragons + " dragons, fight of Et Futurum: " + active);
    }

    private void waystone() {
        List<String> found = new ArrayList<>();
        for (int x = -ISLAND; x < ISLAND; x++) {
            for (int z = -ISLAND; z < ISLAND; z++) {
                for (int y = 0; y < 256; y++) {
                    String name = String.valueOf(Block.blockRegistry.getNameForObject(this.world.getBlock(x, y, z)));
                    if (name.startsWith("waystones:")) found.add(name + " " + x + " " + y + " " + z);
                }
            }
        }
        this.report.check(!found.isEmpty(), "waystone of the End: " + found);
    }

    private static Block pillarBlock(int[] pillar, boolean inside, int x, int y, int z) {
        int top = pillar[3];
        if (inside && y < top) return Blocks.obsidian;
        if (x == 0 && z == 0 && y == top) return Blocks.bedrock;
        if (x == 0 && z == 0 && y == top + 1) return Blocks.fire;
        int side = Math.max(Math.abs(x), Math.abs(z));
        boolean cage = pillar[4] == 1 && side <= CAGE && y >= top && (y < top + 3 && side == CAGE || y == top + 3);
        return cage ? Blocks.iron_bars : Blocks.air;
    }

    /** The chunk of the platform of arrival, whose neighbours are islands of nothing. */
    void platform() {
        SelfTest.load(this.world, PLATFORM, 1);
        int wrong = this.compare(PLATFORM, 1);
        Block floor = this.world.getBlock(102, 48, -2);
        this.report.check(wrong == 0 && floor == Blocks.obsidian, "platform on " + floor + ", " + wrong + " wrong");
    }

    /** Blocks unlike those expected. */
    private int compare(int[] centre, int radius) {
        EndGrid grid = this.expected(centre, radius);
        int minX = centre[0] - radius << 4;
        int minZ = centre[1] - radius << 4;
        int width = (2 * radius + 1) * 16;
        int wrong = 0;
        for (int x = minX; x < minX + width; x++) {
            for (int z = minZ; z < minZ + width; z++) {
                for (int y = 0; y < EndTerrainGenerator.HEIGHT; y++) {
                    if (this.code(this.world.getBlock(x, y, z)) != grid.block(x, y, z)) wrong++;
                }
            }
        }
        return wrong;
    }

    /** The plants stand by themselves, and the dead flowers ask for no ticks. */
    void plants(int[] centre, int radius) {
        List<int[]> plants = new ArrayList<>();
        for (int x = centre[0] - radius << 4; x < centre[0] + radius + 1 << 4; x++) {
            for (int z = centre[1] - radius << 4; z < centre[1] + radius + 1 << 4; z++) {
                for (int y = 0; y < EndTerrainGenerator.HEIGHT; y++) {
                    Block block = this.world.getBlock(x, y, z);
                    if (block == this.chorusPlant || block == this.chorusFlower) plants.add(new int[] { x, y, z });
                }
            }
        }
        int flowers = 0;
        int wrong = 0;
        for (int[] p : plants) {
            Block block = this.world.getBlock(p[0], p[1], p[2]);
            block.updateTick(this.world, p[0], p[1], p[2], this.world.rand);
            if (this.world.getBlock(p[0], p[1], p[2]) != block) wrong++;
            if (block != this.chorusFlower) continue;
            flowers++;
            if (this.world.getBlockMetadata(p[0], p[1], p[2]) != DEAD_FLOWER) wrong++;
        }
        this.report.check(
            plants.size() > flowers && flowers > 0 && wrong == 0,
            plants.size() + " chorus plants, " + flowers + " of them flowers, " + wrong + " fall or grow");
        this.report.check(this.pendingTicks(centre, radius) == 0, "no ticks of chorus plants wait");
    }

    private int pendingTicks(int[] centre, int radius) {
        int count = 0;
        for (int x = centre[0] - radius; x <= centre[0] + radius; x++) {
            for (int z = centre[1] - radius; z <= centre[1] + radius; z++) {
                List<?> ticks = this.world.getPendingBlockUpdates(this.world.getChunkFromChunkCoords(x, z), false);
                if (ticks == null) continue;
                for (Object tick : ticks) {
                    Block block = ((NextTickListEntry) tick).func_151351_a();
                    if (block == this.chorusPlant || block == this.chorusFlower) count++;
                }
            }
        }
        return count;
    }

    /** The nearest return gateway to the main island, on one side. */
    void returnGateway() {
        int[] at = this.findGateway();
        int[] chunk = { at[0] >> 4, at[2] >> 4 };
        SelfTest.load(this.world, chunk, GATEWAY_RADIUS);
        TileEntity tile = this.world.getTileEntity(at[0], at[1], at[2]);
        NBTTagCompound data = new NBTTagCompound();
        if (tile != null) tile.writeToNBT(data);
        NBTTagCompound exit = data.getCompoundTag("ExitPortal");
        boolean right = exit.getInteger("X") == 100 && exit.getInteger("Y") == 50
            && exit.getInteger("Z") == 0
            && data.getBoolean("ExactTeleport");
        this.report.check(right, "return gateway at " + Arrays.toString(at) + ": " + data);
        int wrong = this.compare(chunk, GATEWAY_RADIUS);
        this.report.check(wrong == 0, wrong + " wrong blocks around the return gateway");
        // the light of new chunks comes after the tick of the world, some chunks at a time
        // both halves of the tick: Opis fails on an end without its start
        for (int i = 0; i < LIGHT_TICKS; i++) {
            FMLCommonHandler.instance()
                .onPreWorldTick(this.world);
            FMLCommonHandler.instance()
                .onPostWorldTick(this.world);
        }
        int light = this.world.getSavedLightValue(EnumSkyBlock.Block, at[0] + 1, at[1], at[2]);
        this.report.check(light == 14, "light " + light + " next to the return gateway");
    }

    private int[] findGateway() {
        FeatureRandom random = new FeatureRandom();
        for (int x = 70; x < 4000; x++) {
            for (int z = 0; z < 40; z++) {
                long decoration = random.setDecorationSeed(this.world.getSeed(), x << 4, z << 4);
                random.setFeatureSeed(decoration, 0, 4);
                if (random.nextFloat() >= 1.0F / 700 || this.reference.biomes()
                    .ofChunk(x, z) != EndBiomes.END_HIGHLANDS) continue;
                EndGrid grid = this.expected(new int[] { x, z }, 2);
                for (int i = 0; i < 256 * EndTerrainGenerator.HEIGHT; i++) {
                    int blockX = x << 4 | i & 15;
                    int blockZ = z << 4 | i >> 4 & 15;
                    if (grid.block(blockX, i >> 8, blockZ) == EndArea.GATEWAY)
                        return new int[] { blockX, i >> 8, blockZ };
                }
            }
        }
        throw new IllegalStateException("No return gateway");
    }

    /** A chunk without the mark of the generator, into which the features of its neighbours reach, does not change. */
    void oldChunk() {
        int[] old = this.findShared();
        Chunk chunk = this.world.theChunkProviderServer.loadChunk(old[0], old[1]);
        try {
            for (String name : new String[] { "GENERATED", "BARE" }) {
                Field field = EndChunks.class.getDeclaredField(name);
                field.setAccessible(true);
                ((Set<?>) field.get(null)).remove(chunk);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        EndGrid before = new EndGrid(this.reference, old[0], old[1], 1);
        SelfTest.load(this.world, old, 3);
        int changed = 0;
        int around = 0;
        for (int x = old[0] - 1 << 4; x < old[0] + 2 << 4; x++) {
            for (int z = old[1] - 1 << 4; z < old[1] + 2 << 4; z++) {
                for (int y = 0; y < EndTerrainGenerator.HEIGHT; y++) {
                    byte code = this.code(this.world.getBlock(x, y, z));
                    if (x >> 4 != old[0] || z >> 4 != old[1]) {
                        if (code != EndArea.AIR && code != EndArea.END_STONE) around++;
                    } else if (code != before.block(x, y, z)) changed++;
                }
            }
        }
        this.report.check(
            changed == 0 && around > 0,
            changed + " blocks changed in an old chunk, " + around + " blocks of features around it");
    }

    /** A chunk of the highlands that gets something from the chunks around it. */
    private int[] findShared() {
        for (int x = 400; x < 4000; x += 3) {
            if (this.reference.biomes()
                .ofChunk(x, 500) != EndBiomes.END_HIGHLANDS) continue;
            EndGrid plain = new EndGrid(this.reference, x - 2, 498, 5);
            EndGrid grid = new EndGrid(this.reference, x - 2, 498, 5);
            for (int i = 0; i < 9; i++) if (i != 4) this.features.decorate(grid, x - 1 + i / 3, 499 + i % 3);
            for (int i = 0; i < 256 * EndTerrainGenerator.HEIGHT; i++) {
                int blockX = x << 4 | i & 15;
                int blockZ = 500 << 4 | i >> 4 & 15;
                if (grid.block(blockX, i >> 8, blockZ) != plain.block(blockX, i >> 8, blockZ))
                    return new int[] { x, 500 };
            }
        }
        throw new IllegalStateException("No chunk with something from its neighbours");
    }

    /** The chunks at the edge of an area waited for their neighbours, also in the save, and get their features now. */
    void waiting(int[] centre, int radius) {
        int waiting = this.bare(centre, radius);
        SelfTest.load(this.world, centre, radius + 1);
        EndGrid grid = new EndGrid(this.reference, centre[0] - radius - 1, centre[1] - radius - 1, 2 * radius + 3);
        for (int ring = 0; ring < 2; ring++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    boolean edge = Math.max(Math.abs(x), Math.abs(z)) == radius;
                    if (edge == (ring == 1)) this.features.decorate(grid, centre[0] + x, centre[1] + z);
                }
            }
        }
        int wrong = 0;
        for (int x = centre[0] - radius << 4; x < centre[0] + radius + 1 << 4; x++) {
            for (int z = centre[1] - radius << 4; z < centre[1] + radius + 1 << 4; z++) {
                for (int y = 0; y < EndTerrainGenerator.HEIGHT; y++) {
                    if (this.code(this.world.getBlock(x, y, z)) != grid.block(x, y, z)) wrong++;
                }
            }
        }
        int left = this.bare(centre, radius);
        this.report.check(
            waiting == 8 * radius && left == 0 && wrong == 0,
            waiting + " chunks waited in the save, " + left + " still do, " + wrong + " wrong blocks");
    }

    private int bare(int[] centre, int radius) {
        int bare = 0;
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (EndChunks.isBare(this.world.getChunkFromChunkCoords(centre[0] + x, centre[1] + z))) bare++;
            }
        }
        return bare;
    }

    /** A flower on end stone grows to a plant that stands, and stops: with random ticks alone. */
    void growth(int[] centre) {
        int x = (centre[0] << 4) + 8;
        int z = (centre[1] << 4) + 8;
        int y = 180;
        Random random = new Random(0L);
        this.world.setBlock(x, y - 1, z, Blocks.end_stone, 0, 2);
        this.world.setBlock(x, y, z, this.chorusFlower, 0, 2);
        int alive = 1;
        int plants = 0;
        for (int round = 0; round < 200 && alive > 0; round++) alive = this.tickFlowers(x, y, z, random);
        int wrong = 0;
        List<int[]> grown = this.plantBlocks(x, y, z);
        for (int[] p : grown) {
            Block block = this.world.getBlock(p[0], p[1], p[2]);
            block.updateTick(this.world, p[0], p[1], p[2], random);
            if (this.world.getBlock(p[0], p[1], p[2]) != block) wrong++;
            if (block == this.chorusPlant) plants++;
        }
        this.report.check(
            alive == 0 && plants > 1 && wrong == 0 && this.pendingTicks(centre, 1) == 0,
            "a flower grew to " + plants + " plants and " + (grown.size() - plants) + " dead flowers");
        for (int[] p : grown) this.world.setBlock(p[0], p[1], p[2], Blocks.air, 0, 2);
        this.world.setBlock(x, y - 1, z, Blocks.air, 0, 2);
    }

    /** @return the flowers that still grow */
    private int tickFlowers(int x, int y, int z, Random random) {
        int alive = 0;
        for (int[] p : this.plantBlocks(x, y, z)) {
            if (this.world.getBlock(p[0], p[1], p[2]) != this.chorusFlower) continue;
            this.chorusFlower.updateTick(this.world, p[0], p[1], p[2], random);
            if (this.world.getBlock(p[0], p[1], p[2]) != this.chorusFlower
                || this.world.getBlockMetadata(p[0], p[1], p[2]) < DEAD_FLOWER) alive++;
        }
        return alive;
    }

    private List<int[]> plantBlocks(int x, int y, int z) {
        List<int[]> blocks = new ArrayList<>();
        for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -10; dz <= 10; dz++) {
                for (int dy = 0; dy < 40; dy++) {
                    Block block = this.world.getBlock(x + dx, y + dy, z + dz);
                    if (block == this.chorusPlant || block == this.chorusFlower)
                        blocks.add(new int[] { x + dx, y + dy, z + dz });
                }
            }
        }
        return blocks;
    }
}
