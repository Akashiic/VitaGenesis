package com.akashiic.vitagenesis.feature;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.IPlantable;
import net.minecraftforge.common.util.ForgeDirection;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.CaveConfig;
import com.akashiic.vitagenesis.FeatureConfig;
import com.akashiic.vitagenesis.layer.DeepLayer;
import com.akashiic.vitagenesis.layer.LayerConfig;
import com.akashiic.vitagenesis.overworld.OverworldBlocks;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;
import com.akashiic.vitagenesis.overworld.blend.Blender;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;
import com.akashiic.vitagenesis.overworld.terrain.OverworldChunk;
import com.akashiic.vitagenesis.overworld.terrain.OverworldTerrainGenerator;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.FMLRelaunchLog;
import cpw.mods.fml.relauncher.Side;
import sun.misc.Unsafe;

/** 3 x 3 chunks of the generator without a game around them, with stand-ins for the blocks of Et Futurum. */
final class TestGround implements IDeepRegion, Ground {

    private static final int MIN_Y = OverworldChunk.MIN_Y;
    private static final int SIZE = 48;
    private static final String[] FULL = { "stone", "deepslate", "tuff", "calcite", "smooth_basalt", "amethyst_block",
        "budding_amethyst", "dripstone_block", "sulfur", "cinnabar", "potent_sulfur", "brittle_ice", "moss_block",
        "magma", "sculk", "sculk_catalyst", "copper_ore", "raw_ore_block", "infested_deepslate", "mud", "red_sandstone",
        "coarse_dirt", "reinforced_deepslate", "deepslate_iron_ore", "deepslate_coal_ore", "deepslate_gold_ore",
        "deepslate_redstone_ore", "deepslate_diamond_ore", "deepslate_lapis_ore", "deepslate_copper_ore",
        "deepslate_emerald_ore", "bone", "rooted_dirt" };
    private static final String[] PLANTS = { "amethyst_cluster_1", "amethyst_cluster_2", "sulfur_spike", "icicle",
        "ice_crystal", "moss_carpet", "azalea", "cave_vine", "cave_vine_plant", "spore_blossom", "small_dripleaf",
        "big_dripleaf", "big_dripleaf_stem", "glow_lichen", "sculk_vein", "sculk_sensor", "sculk_shrieker",
        "powder_snow", "pointed_dripstone", "hanging_roots", "azalea_leaves" };
    private static final Map<Block, String> NAMES = new HashMap<>();
    private static final Map<Long, OverworldTerrainGenerator> GENERATORS = new HashMap<>();
    /** The chunks that were made last. */
    private static final Map<String, Made> CHUNKS = new LinkedHashMap<>();
    private static Unsafe unsafe;

    private final long seed;
    private final int chunkX;
    private final int chunkZ;
    private final TestWorld world;
    private final Made[] chunks = new Made[9];
    private final Map<Integer, Integer> written = new HashMap<>();
    private final Map<Integer, TileEntity> tiles = new HashMap<>();

    private static final class Made {

        final OverworldBiomes.Area biomes;
        final byte[] codes = new byte[OverworldChunk.size(MIN_Y)];

        Made(OverworldBiomes.Area biomes) {
            this.biomes = biomes;
        }
    }

    /** The class above that of pointed dripstone in Et Futurum Chrono, by which its shape is known. */
    private static class BaseSpeleothem extends Block {

        BaseSpeleothem() {
            super(Material.rock);
            this.setBlockBounds(0.2F, 0.0F, 0.2F, 0.8F, 1.0F, 0.8F);
        }

        @Override
        public boolean isOpaqueCube() {
            return false;
        }

        @Override
        public boolean renderAsNormalBlock() {
            return false;
        }

        @Override
        public boolean isSideSolid(IBlockAccess world, int x, int y, int z, ForgeDirection side) {
            return false;
        }
    }

    private static final class Pointed extends BaseSpeleothem {
    }

    private static final class Full extends Block {

        Full() {
            super(Material.rock);
        }

        @Override
        public boolean canSustainPlant(IBlockAccess world, int x, int y, int z, ForgeDirection side, IPlantable plant) {
            return true;
        }
    }

    private static final class Plant extends Block {

        private final boolean solid;

        /** @param material rock for sensors and shriekers, whole at the bottom */
        Plant(Material material) {
            super(material);
            this.solid = material == Material.rock;
        }

        @Override
        public boolean isOpaqueCube() {
            return false;
        }

        @Override
        public boolean renderAsNormalBlock() {
            return false;
        }

        @Override
        public boolean isSideSolid(IBlockAccess world, int x, int y, int z, ForgeDirection side) {
            return this.solid && side == ForgeDirection.DOWN;
        }
    }

    private static final class TestWorld extends WorldServer {

        TestGround ground;

        private TestWorld() {
            super(null, null, null, 0, null, null);
        }

        @Override
        public Block getBlock(int x, int y, int z) {
            Block block = this.ground.getBlock(x, y, z);
            return block == null ? Blocks.air : block;
        }

        @Override
        public int getBlockMetadata(int x, int y, int z) {
            return this.ground.getMeta(x, y, z);
        }

        @Override
        public boolean isAirBlock(int x, int y, int z) {
            return this.getBlock(x, y, z) == Blocks.air;
        }

        @Override
        public boolean blockExists(int x, int y, int z) {
            return true;
        }
    }

    private TestGround(long seed, int chunkX, int chunkZ) {
        this.seed = seed;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        for (int i = 0; i < 9; i++) this.chunks[i] = make(seed, chunkX - 1 + i / 3, chunkZ - 1 + i % 3);
        try {
            this.world = (TestWorld) unsafe.allocateInstance(TestWorld.class);
        } catch (InstantiationException e) {
            throw new AssertionError(e);
        }
        this.world.ground = this;
    }

    static TestGround of(long seed, int chunkX, int chunkZ) {
        prepare();
        return new TestGround(seed, chunkX, chunkZ);
    }

    private static void prepare() {
        if (unsafe != null) return;
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            unsafe = (Unsafe) field.get(null);
            Field loader = Loader.class.getDeclaredField("instance"); // the blocks ask it who registers them
            loader.setAccessible(true);
            if (loader.get(null) == null) loader.set(null, unsafe.allocateInstance(Loader.class));
            Field mods = Loader.class.getDeclaredField("namedMods");
            mods.setAccessible(true);
            if (mods.get(Loader.instance()) == null) mods.set(Loader.instance(), new HashMap<>());
            // the ore dictionary writes to the log
            Field side = FMLRelaunchLog.class.getDeclaredField("side");
            side.setAccessible(true);
            side.set(null, Side.SERVER);
            Field home = Class.forName("cpw.mods.fml.relauncher.FMLInjectionData")
                .getDeclaredField("minecraftHome"); // the configs ask where they are
            home.setAccessible(true);
            if (home.get(null) == null) home.set(null, new File("build/tmp/test"));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        if (Block.blockRegistry.getKeys()
            .isEmpty()) {
            Block.registerBlocks();
            Item.registerItems();
        }
        int id = 1000;
        for (String name : FULL) register(id++, name, new Full());
        for (String name : PLANTS) {
            boolean speleothem = name.equals("sulfur_spike") || name.equals("icicle")
                || name.equals("pointed_dripstone");
            Block block = speleothem ? new Pointed()
                : new Plant(
                    name.contains("sculk_s") ? Material.rock
                        : name.endsWith("leaves") ? Material.leaves : Material.circuits);
            register(id++, name, block);
        }
        LayerConfig.fillBlock = "auto";
        LayerConfig.ores = true;
        LayerConfig.oreCountMultiplier = 1.0D;
        CaveConfig.enabled = true;
        FeatureConfig.geodes = FeatureConfig.dripstoneCaves = FeatureConfig.lushCaves = FeatureConfig.lushPlants = true;
        FeatureConfig.sulfurCaves = FeatureConfig.iceCaves = FeatureConfig.deepDark = FeatureConfig.glowLichen = true;
        FeatureConfig.fossils = FeatureConfig.caveMarkers = true;
        FeatureConfig.underwaterMagma = FeatureConfig.monsterRooms = FeatureConfig.springs = true;
        ores();
        CaveBlocks.resolve();
        DeepLayer.resolve();
        OverworldBlocks.resolve();
        name("short_grass", Blocks.tallgrass);
        name("tall_grass", Blocks.double_plant);
        name("snow", Blocks.snow_layer);
        name("spawner", Blocks.mob_spawner);
        name("infested_stone", Blocks.monster_egg);
        name("cave_vines", CaveBlocks.caveVine);
        name("cave_vines_plant", CaveBlocks.caveVinePlant);
        name("magma_block", CaveBlocks.magma);
        name("bone_block", CaveBlocks.bone);
        name("oak_log", Blocks.log);
    }

    /** Not through the registry, which would give the block to the game. */
    private static void register(int id, String name, Block block) {
        try {
            Method add = Block.blockRegistry.getClass()
                .getDeclaredMethod("addObjectRaw", int.class, String.class, Object.class);
            add.setAccessible(true);
            add.invoke(Block.blockRegistry, id, "etfuturum:" + name, block);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void name(String name, Block block) {
        NAMES.put(block, name);
    }

    /** The variants for deepslate, as Et Futurum registers them. */
    private static void ores() {
        Block[] ores = { Blocks.coal_ore, Blocks.iron_ore, Blocks.gold_ore, Blocks.redstone_ore, Blocks.lapis_ore,
            Blocks.diamond_ore, Blocks.emerald_ore, GameRegistry.findBlock("etfuturum", "copper_ore") };
        String[] names = { "coal", "iron", "gold", "redstone", "lapis", "diamond", "emerald", "copper" };
        try {
            Method add = Class.forName("ganymedes01.etfuturum.api.DeepslateOreRegistry")
                .getMethod("addOre", Block.class, int.class, Block.class, int.class);
            for (int i = 0; i < ores.length; i++) {
                add.invoke(null, ores[i], 0, GameRegistry.findBlock("etfuturum", "deepslate_" + names[i] + "_ore"), 0);
            }
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static Made make(long seed, int chunkX, int chunkZ) {
        return CHUNKS.computeIfAbsent(seed + " " + chunkX + " " + chunkZ, k -> {
            OverworldTerrainGenerator generator = GENERATORS.computeIfAbsent(seed, s -> {
                OverworldNoises noises = new OverworldNoises(s);
                return new OverworldTerrainGenerator(s, noises, new OverworldBiomes(s, noises), MIN_Y);
            });
            Made chunk = new Made(generator.biomes(chunkX, chunkZ, Blender.EMPTY, id -> null));
            generator.generate(chunk.biomes, null, chunk.codes, new BitSet());
            return chunk;
        });
    }

    boolean isAt(long seed, int chunkX, int chunkZ) {
        return this.seed == seed && this.chunkX == chunkX && this.chunkZ == chunkZ;
    }

    void clear() {
        this.written.clear();
        this.tiles.clear();
    }

    private int chunk(int x, int z) {
        int i = (x >> 4) - this.chunkX + 1;
        int j = (z >> 4) - this.chunkZ + 1;
        return i < 0 || j < 0 || i > 2 || j > 2 ? -1 : i * 3 + j;
    }

    private byte code(int x, int y, int z) {
        return this.chunks[this.chunk(x, z)].codes[OverworldChunk.index(MIN_Y, x & 15, y, z & 15)];
    }

    private int position(int x, int y, int z) {
        return ((x - (this.chunkX - 1 << 4)) * SIZE + z - (this.chunkZ - 1 << 4)) * 512 + y - MIN_Y;
    }

    /** The blocks that are others than those of the ground, with their names in 26.4. */
    TreeMap<String, String> changes() {
        TreeMap<String, String> changes = new TreeMap<>();
        this.written.forEach((at, id) -> {
            int y = (at & 511) + MIN_Y;
            int x = (at >> 9) / SIZE + (this.chunkX - 1 << 4);
            int z = (at >> 9) % SIZE + (this.chunkZ - 1 << 4);
            byte code = this.code(x, y, z);
            Block block = Block.getBlockById(id >> 4);
            if (block == OverworldBlocks.block(code) && (id & 15) == OverworldBlocks.meta(code)) return;
            if (name(block, 0).contains("dripleaf")) return; // the pools have them beside the water here
            changes.put(x + " " + y + " " + z, name(block, id & 15));
        });
        return changes;
    }

    private static String name(Block block, int meta) {
        String name = NAMES.get(block);
        if (name != null) return name;
        name = Block.blockRegistry.getNameForObject(block);
        name = name.substring(name.indexOf(':') + 1);
        if (block == CaveBlocks.efrStone) return meta == 1 ? "granite" : meta == 3 ? "diorite" : "andesite";
        if (block == CaveBlocks.azalea && meta == 1) return "flowering_azalea";
        if (block == CaveBlocks.azaleaLeaves && meta == 1) return "flowering_azalea_leaves";
        if (block == CaveBlocks.amethystCluster1) return meta < 6 ? "small_amethyst_bud" : "medium_amethyst_bud";
        if (block == CaveBlocks.amethystCluster2) return meta < 6 ? "large_amethyst_bud" : "amethyst_cluster";
        return name;
    }

    // ----------------------------------------------------------------------------------------------- the region

    @Override
    public WorldServer world() {
        return this.world;
    }

    @Override
    public long seed() {
        return this.seed;
    }

    @Override
    public int minY() {
        return MIN_Y;
    }

    @Override
    public int centerChunkX() {
        return this.chunkX;
    }

    @Override
    public int centerChunkZ() {
        return this.chunkZ;
    }

    @Override
    public Chunk chunkAt(int x, int z) {
        try {
            return this.chunk(x, z) < 0 ? null : (Chunk) unsafe.allocateInstance(Chunk.class);
        } catch (InstantiationException e) {
            throw new AssertionError(e);
        }
    }

    @Override
    public byte genStateAt(int x, int z) {
        return 0;
    }

    @Override
    public Block getBlock(int x, int y, int z) {
        if (this.chunk(x, z) < 0 || y < MIN_Y || y > 255) return null;
        Integer id = this.written.get(this.position(x, y, z));
        return id == null ? OverworldBlocks.block(this.code(x, y, z)) : Block.getBlockById(id >> 4);
    }

    @Override
    public int getMeta(int x, int y, int z) {
        if (this.chunk(x, z) < 0 || y < MIN_Y || y > 255) return 0;
        Integer id = this.written.get(this.position(x, y, z));
        return id == null ? OverworldBlocks.meta(this.code(x, y, z)) : id & 15;
    }

    @Override
    public boolean setBlock(int x, int y, int z, Block block, int meta) {
        this.tiles.remove(this.position(x, y, z));
        this.written.put(this.position(x, y, z), Block.getIdFromBlock(block) << 4 | meta);
        return true;
    }

    /** Only for the faces of glow lichen and sculk veins. */
    @Override
    public TileEntity getTileEntity(int x, int y, int z) {
        Block block = this.getBlock(x, y, z);
        if (block != CaveBlocks.glowLichen && block != CaveBlocks.sculkVein) return null;
        return this.tiles.computeIfAbsent(this.position(x, y, z), k -> new Faces());
    }

    private static final class Faces extends TileEntity {

        private NBTTagCompound data = new NBTTagCompound();

        @Override
        public void writeToNBT(NBTTagCompound tag) {
            for (Object key : this.data.func_150296_c()) tag.setTag((String) key, this.data.getTag((String) key));
        }

        @Override
        public void readFromNBT(NBTTagCompound tag) {
            this.data = tag;
        }
    }

    @Override
    public int placeOre(Random random, int x, int y, int z, int size, float discardOnAir, Block ore, int meta) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int placeBlob(Random random, int x, int y, int z, int size, float discardOnAir, Block block, int meta) {
        throw new UnsupportedOperationException();
    }

    // ----------------------------------------------------------------------------------------------- the ground

    @Override
    public int oceanFloor(int x, int z) {
        return this.height(x, z, OverworldChunk.LAVA);
    }

    @Override
    public int surface(int x, int z) {
        return this.height(x, z, OverworldChunk.AIR);
    }

    /** Codes up to that of lava are not solid. */
    private int height(int x, int z, byte notHigherThan) {
        if (this.chunk(x, z) < 0) return MIN_Y;
        int y = OverworldChunk.TOP - 1;
        while (y >= MIN_Y && this.code(x, y, z) <= notHigherThan) y--;
        return y + 1;
    }

    @Override
    public OverworldBiome biome(int x, int y, int z) {
        int i = this.chunk(x, z);
        return i < 0 ? null : this.chunks[i].biomes.at(x, y, z);
    }

    @Override
    public boolean hasAny(long biomes) {
        for (Made chunk : this.chunks) if (chunk.biomes.hasAny(biomes)) return true;
        return false;
    }

    @Override
    public boolean isWritable(int x, int y, int z) {
        return true;
    }

    @Override
    public void flow(int x, int y, int z) {}
}
