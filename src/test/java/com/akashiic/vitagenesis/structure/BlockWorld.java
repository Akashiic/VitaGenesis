package com.akashiic.vitagenesis.structure;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderHell;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.chunk.IChunkProvider;

import cpw.mods.fml.common.Loader;
import sun.misc.Unsafe;

/** A world of 1.7.10 that has only blocks, over the terrain of a test: for pieces that ask for a world. */
final class BlockWorld extends World {

    private static final int HEIGHT = 128;
    private static final String[] STAIRS = { "east", "west", "south", "north" };
    private static final String[] SIDES = { "north", "north", "north", "south", "west", "east" };

    private NetherTerrain terrain;
    private Map<String, Integer> written;
    private Map<Long, byte[]> chunks;

    private BlockWorld() {
        super(null, null, (WorldSettings) null, null, null);
    }

    /** Before anything else touches the classes of the pieces, which keep the items that they find. */
    static void registerBlocks() {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            Field loader = Loader.class.getDeclaredField("instance"); // the blocks ask it who registers them
            loader.setAccessible(true);
            if (loader.get(null) == null) loader.set(null, ((Unsafe) field.get(null)).allocateInstance(Loader.class));
            if (!Block.blockRegistry.getKeys()
                .isEmpty()) return;
            Block.registerBlocks();
            Item.registerItems();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** Without the constructor, which wants a whole game. */
    static BlockWorld create(NetherTerrain terrain) {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            Unsafe unsafe = (Unsafe) field.get(null);
            registerBlocks();
            BlockWorld world = (BlockWorld) unsafe.allocateInstance(BlockWorld.class);
            Field provider = World.class.getField("provider");
            unsafe.putObject(world, unsafe.objectFieldOffset(provider), new WorldProviderHell());
            world.rand = new Random(0L);
            world.terrain = terrain;
            world.written = new HashMap<>();
            world.chunks = new HashMap<>();
            return world;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Override
    public Block getBlock(int x, int y, int z) {
        Integer id = this.written.get(x + " " + y + " " + z);
        if (id != null) return Block.getBlockById(id >> 4);
        if (y < 0 || y >= HEIGHT) return Blocks.air;
        byte[] chunk = this.chunks.computeIfAbsent((long) (x >> 4) << 32 | (z >> 4) & 0xFFFFFFFFL, k -> {
            byte[] codes = new byte[16 * 16 * HEIGHT];
            this.terrain.blocks(x >> 4, z >> 4, codes);
            return codes;
        });
        switch (chunk[((x & 15) << 4 | z & 15) << 7 | y]) {
            case NetherTerrain.AIR:
                return Blocks.air;
            case NetherTerrain.LAVA:
                return Blocks.lava;
            case NetherTerrain.BEDROCK:
                return Blocks.bedrock;
            default:
                return Blocks.netherrack;
        }
    }

    @Override
    public int getBlockMetadata(int x, int y, int z) {
        return this.written.getOrDefault(x + " " + y + " " + z, 0) & 15;
    }

    @Override
    public boolean isAirBlock(int x, int y, int z) {
        return this.getBlock(x, y, z) == Blocks.air;
    }

    @Override
    public boolean setBlock(int x, int y, int z, Block block, int meta, int flags) {
        // only the lava of the entrance flows at once, which in 26.4 comes after the structure
        if (!this.scheduledUpdatesAreImmediate)
            this.written.put(x + " " + y + " " + z, Block.getIdFromBlock(block) << 4 | meta);
        return true;
    }

    @Override
    public boolean setBlockMetadataWithNotify(int x, int y, int z, int meta, int flags) {
        return this.setBlock(x, y, z, this.getBlock(x, y, z), meta, flags);
    }

    @Override
    public TileEntity getTileEntity(int x, int y, int z) {
        return null;
    }

    @Override
    public void playSoundEffect(double x, double y, double z, String sound, float volume, float pitch) {}

    @Override
    public void spawnParticle(String particle, double x, double y, double z, double dx, double dy, double dz) {}

    /** What was written, with the names and properties of 26.4 as StructureReference writes them. */
    Collection<String> text() {
        Collection<String> found = new TreeSet<>();
        this.written.forEach((at, id) -> found.add(at + " " + text(Block.getBlockById(id >> 4), id & 15)));
        return found;
    }

    private static String text(Block block, int meta) {
        if (block == Blocks.air) return "air";
        if (block == Blocks.nether_brick) return "nether_bricks";
        if (block == Blocks.nether_brick_fence) return "nether_brick_fence";
        if (block == Blocks.soul_sand) return "soul_sand";
        if (block == Blocks.nether_wart) return "nether_wart";
        if (block == Blocks.mob_spawner) return "spawner";
        if (block == Blocks.lava || block == Blocks.flowing_lava) return "lava";
        if (block == Blocks.chest) return "chest" + facing(SIDES[meta]);
        if (block == Blocks.nether_brick_stairs)
            return "nether_brick_stairs" + facing(STAIRS[meta & 3]) + (meta < 4 ? "" : " half=top");
        return block.getUnlocalizedName() + ":" + meta;
    }

    private static String facing(String side) {
        return side.equals("north") ? "" : " facing=" + side;
    }

    @Override
    protected IChunkProvider createChunkProvider() {
        throw new UnsupportedOperationException();
    }

    @Override
    protected int func_152379_p() {
        throw new UnsupportedOperationException();
    }

    @Override
    public Entity getEntityByID(int id) {
        return null;
    }
}
