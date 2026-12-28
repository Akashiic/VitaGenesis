package com.akashiic.vitagenesis.structure;

import java.util.Map;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import com.akashiic.vitagenesis.overworld.WorldBiomes;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;

/**
 * A chunk that was generated just now and is not populated yet. Writes go straight into its sections: the light is
 * calculated once afterwards ({@link #finish}).
 */
final class ChunkLevel extends WorldLevel {

    /** Blocks around the pieces of a buried structure that are ground. */
    static final int BURIED = 3;
    private static final int SOIL = 4;
    private static final int SEA = 63;

    private final World world;
    private final Chunk chunk;
    private final int[] surface = new int[256];

    ChunkLevel(BlockWriter writer, World world, Chunk chunk) {
        super(writer, Box.chunk(chunk.xPosition, chunk.zPosition, 0, height(world)), world.getSeed());
        this.world = world;
        this.chunk = chunk;
    }

    /** The Nether ends at its ceiling, the End does not. */
    private static int height(World world) {
        return world.provider.hasNoSky && !Structures.isEnd(world) ? 127 : 255;
    }

    /** Remembers the ground as it is now for the pieces that follow it. */
    void measure() {
        for (int i = 0; i < 256; i++) this.surface[i] = ground(this.chunk, i & 15, i >> 4);
    }

    /** Y of the first free block above the highest one that is not air. */
    static int ground(Chunk chunk, int lx, int lz) {
        ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
        for (int s = sections.length - 1; s >= 0; s--) {
            if (sections[s] == null) continue;
            for (int y = 15; y >= 0; y--) if (sections[s].getBlockByExtId(lx, y, lz)
                .getMaterial() != Material.air) return (s << 4) + y + 1;
        }
        return 0;
    }

    @Override
    String biome(int x, int z) {
        OverworldBiome biome = WorldBiomes.official(this.world.getBiomeGenForCoords(x, z).biomeID);
        return biome == null ? null : biome.id;
    }

    @Override
    Chunk chunk(int x, int z) {
        return this.chunk;
    }

    @Override
    Block block(int x, int y, int z) {
        if (y < 0 || y > 255) return Blocks.air;
        ExtendedBlockStorage section = this.chunk.getBlockStorageArray()[y >> 4];
        return section == null ? Blocks.air : section.getBlockByExtId(x & 15, y & 15, z & 15);
    }

    @Override
    int meta(int x, int y, int z) {
        ExtendedBlockStorage section = this.chunk.getBlockStorageArray()[y >> 4];
        return section == null ? 0 : section.getExtBlockMetadata(x & 15, y & 15, z & 15);
    }

    @Override
    void put(int x, int y, int z, Block block, int meta) {
        ExtendedBlockStorage[] sections = this.chunk.getBlockStorageArray();
        ExtendedBlockStorage section = sections[y >> 4];
        if (section == null) {
            if (block == Blocks.air) return;
            section = sections[y >> 4] = new ExtendedBlockStorage(y & ~15, !this.world.provider.hasNoSky);
        }
        Block old = section.getBlockByExtId(x & 15, y & 15, z & 15);
        if (old.hasTileEntity(section.getExtBlockMetadata(x & 15, y & 15, z & 15)))
            this.chunk.removeTileEntity(x & 15, y, z & 15);
        section.func_150818_a(x & 15, y & 15, z & 15, block);
        section.setExtBlockMetadata(x & 15, y & 15, z & 15, meta);
        if (!block.hasTileEntity(meta)) return;
        TileEntity te = block.createTileEntity(this.world, meta);
        if (te == null) return;
        te.xCoord = x;
        te.yCoord = y;
        te.zCoord = z;
        this.chunk.addTileEntity(te);
    }

    @Override
    TileEntity tile(int x, int y, int z) {
        return this.chunk.getTileEntityUnsafe(x & 15, y, z & 15);
    }

    @Override
    public int surface(int x, int z) {
        return this.surface[(z & 15) << 4 | x & 15];
    }

    @Override
    public void entity(double x, double y, double z, Rotation rotation, Mirror mirror, Map<String, Object> nbt) {
        Entity entity = this.writer.entity(this.world, x, y, z, 90.0F * rotation.ordinal(), nbt);
        if (entity != null) this.world.spawnEntityInWorld(entity);
    }

    @Override
    public void itemFrame(int x, int y, int z, Dir facing, String item) {
        Entity frame = this.writer.itemFrame(this.world, x, y, z, facing, item);
        if (frame != null) this.world.spawnEntityInWorld(frame);
    }

    @Override
    public void feature(String feature, int x, int y, int z, Random random) {
        Features.place(this, feature, x, y, z, this.world.getSeed());
    }

    /**
     * Raises or lowers the ground of a column so that it is at most so many blocks away from a height, with the blocks
     * it already has.
     */
    void slope(int x, int z, int height, int tolerance) {
        int ground = this.surface(x, z);
        while (ground > 1 && !this.block(x, ground - 1, z)
            .getMaterial()
            .blocksMovement()) ground--;
        if (ground < 2) return;
        Block top = this.block(x, ground - 1, z);
        int topMeta = this.meta(x, ground - 1, z);
        Block below = this.block(x, ground - 2, z);
        int belowMeta = this.meta(x, ground - 2, z);
        if (ground > height + tolerance) {
            for (int y = height + tolerance; y < this.surface(x, z); y++) this.put(x, y, z, Blocks.air, 0);
            if (height + tolerance > 0) this.put(x, height + tolerance - 1, z, top, topMeta);
        } else if (ground < height - tolerance) {
            if (ground < SEA && height - tolerance >= SEA) { // the bed of a river that is land now
                BiomeGenBase biome = this.world.getBiomeGenForCoords(x, z);
                top = biome.topBlock;
                topMeta = biome.field_150604_aj;
                below = biome.fillerBlock;
                belowMeta = below == Blocks.sand ? topMeta : 0;
            }
            for (int y = ground - 1; y < height - tolerance - 1; y++) this.put(x, y, z, below, belowMeta);
            this.put(x, height - tolerance - 1, z, top, topMeta);
        }
    }

    /**
     * Fills what is open around the pieces of a structure that lies in the ground ({@code bury}): with stone, and with
     * the soil of the biome near the surface.
     */
    void bury(Start start) {
        for (int i = 0; i < 256; i++) {
            int x = this.area.minX + (i & 15);
            int z = this.area.minZ + (i >> 4);
            if (!start.box.grown(BURIED)
                .intersects(x, z, x, z)) continue;
            BiomeGenBase biome = this.world.getBiomeGenForCoords(x, z);
            int ground = this.surface(x, z);
            int raised = 0;
            for (int y = Math.max(start.box.minY - BURIED, 1); y <= start.box.maxY + BURIED * 2; y++) {
                Material material = this.block(x, y, z)
                    .getMaterial();
                if (material.blocksMovement() || !buried(start, x, y, z)) continue;
                boolean soil = y >= ground - SOIL;
                this.put(
                    x,
                    y,
                    z,
                    soil ? biome.fillerBlock : Blocks.stone,
                    soil && biome.fillerBlock == Blocks.sand ? biome.field_150604_aj : 0);
                if (y >= ground) raised = y;
            }
            if (raised == 0) continue;
            if (this.block(x, ground - 1, z) == Blocks.grass) this.put(x, ground - 1, z, biome.fillerBlock, 0);
            this.put(x, raised, z, biome.topBlock, biome.field_150604_aj);
        }
    }

    private static boolean buried(Start start, int x, int y, int z) {
        for (Piece piece : start.pieces) {
            if (!((PoolPiece) piece).element.rigid) continue;
            Box b = piece.box;
            double dx = Math.max(0, Math.max(b.minX - x, x - b.maxX));
            double dy = Math.max(0, Math.max(b.minY - y, y - b.maxY)) / 2.0D;
            double dz = Math.max(0, Math.max(b.minZ - z, z - b.maxZ));
            if (dx * dx + dy * dy + dz * dz < BURIED * BURIED) return true;
        }
        return false;
    }

    /** Light and heights of the chunk as it is now. */
    void finish() {
        this.chunk.generateSkylightMap(); // only the heights where there is no sky
        this.chunk.resetRelightChecks();
        this.chunk.setChunkModified();
    }
}
