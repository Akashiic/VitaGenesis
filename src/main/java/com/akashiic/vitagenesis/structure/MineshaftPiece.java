package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.material.Material;
import net.minecraft.entity.item.EntityMinecartChest;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.WeightedRandomChestContent;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraftforge.common.ChestGenHooks;
import net.minecraftforge.common.util.Constants;

import com.akashiic.vitagenesis.CaveBlocks;

/**
 * The blocks of a part of a mineshaft of 26.4 ({@code MineshaftPieces}), whose place and shape a piece of 1.7.10 or Et
 * Futurum Chrono has: they are drawn alike in both.
 */
final class MineshaftPiece {

    /** What the mineshafts of a kind are made of. */
    static final class Wood {

        static final Wood OAK = new Wood("oak");
        static final Wood DARK_OAK = new Wood("dark_oak");

        final ModernState planks;
        final ModernState log;
        final ModernState fence;

        private Wood(String wood) {
            this.planks = ModernState.parse(wood + "_planks");
            this.log = ModernState.parse(wood + "_log");
            this.fence = ModernState.parse(wood + "_fence");
        }
    }

    private enum Shape {
        CORRIDOR,
        CROSSING,
        ROOM,
        STAIRS
    }

    private static final ModernState AIR = ModernState.AIR;
    private static final ModernState WEB = ModernState.parse("cobweb");
    private static final ModernState CHAIN = ModernState.parse("iron_chain");
    private static final ModernState RAIL_NORTH = ModernState.parse("rail[shape=north_south]");
    private static final ModernState RAIL_EAST = ModernState.parse("rail[shape=east_west]");
    private static final ModernState SPAWNER = ModernState.parse("spawner");
    private static final Map<String, Object> SPIDER = Collections.singletonMap(
        "SpawnData",
        Collections.singletonMap("entity", Collections.singletonMap("id", "minecraft:cave_spider")));
    private static final int SECTION = 5;
    private static final int MAX_PILLAR = 20;
    private static final int MAX_CHAIN = 50;
    /** Order of the directions of 1.7.10. */
    private static final Dir[] DIRECTIONS = { Dir.SOUTH, Dir.WEST, Dir.NORTH, Dir.EAST };

    private final StructureComponent old;
    private final Shape shape;
    private final Wood wood;
    final Box box;
    /** Null for the pieces that look nowhere, which are drawn in the coordinates of the world. */
    private final Dir direction;
    private final int sections;
    private final boolean rails;
    private final boolean spiders;
    private boolean spawner;
    private final List<Box> entrances = new ArrayList<>();
    /** Of the chunk that is being built. */
    private DecorationLevel level;
    private int[] floors;

    private MineshaftPiece(StructureComponent old, Wood wood) {
        // the only way to what a piece knows, which has the same names in both mods
        NBTTagCompound data = old.func_143010_b();
        this.old = old;
        this.wood = wood;
        this.box = box(data.getIntArray("BB"));
        this.shape = data.hasKey("Num") ? Shape.CORRIDOR
            : data.hasKey("tf") ? Shape.CROSSING : data.hasKey("Entrances") ? Shape.ROOM : Shape.STAIRS;
        int direction = data.getInteger("O");
        this.direction = this.shape == Shape.CROSSING || this.shape == Shape.ROOM || direction < 0 ? null
            : DIRECTIONS[direction];
        this.sections = data.getInteger("Num");
        this.rails = data.getBoolean("hr");
        this.spiders = data.getBoolean("sc");
        this.spawner = data.getBoolean("hps");
        NBTTagList list = data.getTagList("Entrances", Constants.NBT.TAG_INT_ARRAY);
        for (int i = 0; i < list.tagCount(); i++) this.entrances.add(box(list.func_150306_c(i)));
    }

    static List<MineshaftPiece> of(List<?> pieces, Wood wood) {
        List<MineshaftPiece> all = new ArrayList<>();
        for (Object piece : pieces) all.add(new MineshaftPiece((StructureComponent) piece, wood));
        return all;
    }

    private static Box box(int[] b) {
        return new Box(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    /**
     * Builds what is in the chunk of a level.
     *
     * @param floors of its columns, by x and z, before there was any mineshaft
     * @param dark   whether a position is in the deep dark, where there are none
     * @return whether the piece remembers something new
     */
    boolean build(DecorationLevel level, int[] floors, DarkTest dark, Random random) {
        this.level = level;
        this.floors = floors;
        boolean before = this.spawner;
        try {
            if (this.isBlocked(dark)) return false;
            switch (this.shape) {
                case CORRIDOR:
                    this.corridor(random);
                    break;
                case CROSSING:
                    this.crossing();
                    break;
                case ROOM:
                    this.room();
                    break;
                default:
                    this.stairs();
                    break;
            }
        } finally {
            this.level = null;
            this.floors = null;
        }
        if (this.spawner == before) return false;
        NBTTagCompound data = this.old.func_143010_b();
        data.setBoolean("hps", true);
        this.old.func_143009_a(level.world(), data);
        return true;
    }

    interface DarkTest {

        boolean at(int x, int y, int z);
    }

    /** In the deep dark, or with a fluid in what the chunk has of the shell around the piece. */
    private boolean isBlocked(DarkTest dark) {
        Box area = this.level.area;
        int x0 = Math.max(this.box.minX - 1, area.minX);
        int y0 = Math.max(this.box.minY - 1, area.minY);
        int z0 = Math.max(this.box.minZ - 1, area.minZ);
        int x1 = Math.min(this.box.maxX + 1, area.maxX);
        int y1 = Math.min(this.box.maxY + 1, area.maxY);
        int z1 = Math.min(this.box.maxZ + 1, area.maxZ);
        if (dark.at((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2)) return true;
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) if (this.isFluid(x, y0, z) || this.isFluid(x, y1, z)) return true;
        for (int x = x0; x <= x1; x++)
            for (int y = y0; y <= y1; y++) if (this.isFluid(x, y, z0) || this.isFluid(x, y, z1)) return true;
        for (int z = z0; z <= z1; z++)
            for (int y = y0; y <= y1; y++) if (this.isFluid(x0, y, z) || this.isFluid(x1, y, z)) return true;
        return false;
    }

    private boolean isFluid(int x, int y, int z) {
        return this.level.block(x, y, z)
            .getMaterial()
            .isLiquid();
    }

    // the coordinates of a piece

    private int x(int x, int z) {
        if (this.direction == null) return x;
        return this.direction == Dir.WEST ? this.box.maxX - z : this.box.minX + (this.direction == Dir.EAST ? z : x);
    }

    private int y(int y) {
        return this.direction == null ? y : this.box.minY + y;
    }

    private int z(int x, int z) {
        if (this.direction == null) return z;
        return this.direction == Dir.NORTH ? this.box.maxZ - z : this.box.minZ + (this.direction == Dir.SOUTH ? z : x);
    }

    // drawing

    private void set(ModernState state, int x, int y, int z) {
        int wx = this.x(x, z);
        int wy = this.y(y);
        int wz = this.z(x, z);
        if (this.level.contains(wx, wy, wz) && !this.isOwn(wx, wy, wz)) this.level.set(wx, wy, wz, state, null);
    }

    /** The parts of mineshafts do not cut each other. */
    private boolean isOwn(int x, int y, int z) {
        return this.is(this.wood.planks, 15, x, y, z) || this.is(this.wood.log, 3, x, y, z)
            || this.is(this.wood.fence, 0, x, y, z)
            || this.is(CHAIN, 0, x, y, z);
    }

    private boolean is(ModernState state, int mask, int x, int y, int z) {
        BlockWriter.Placed placed = this.level.writer.resolve(state);
        return placed != null && this.level.block(x, y, z) == placed.block
            && (this.level.meta(x, y, z) & mask) == (placed.meta & mask);
    }

    private void fill(ModernState state, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) this.set(state, x, y, z);
    }

    /** Outside of the chunk everything is air to a piece. */
    private boolean isAir(int x, int y, int z) {
        int wx = this.x(x, z);
        int wy = this.y(y);
        int wz = this.z(x, z);
        return !this.level.contains(wx, wy, wz) || this.level.air(wx, wy, wz);
    }

    /** Whether the block above a place is in the chunk and below its ground. */
    private boolean isInside(int x, int y, int z) {
        int wx = this.x(x, z);
        int wy = this.y(y) + 1;
        int wz = this.z(x, z);
        return this.level.contains(wx, wy, wz) && wy < this.floors[(wx & 15) << 4 | wz & 15];
    }

    /** Planks where there is nothing to walk on. */
    private void floor(int x, int y, int z) {
        if (!this.isInside(x, y, z)) return;
        int wx = this.x(x, z);
        int wy = this.y(y);
        int wz = this.z(x, z);
        if (this.level.contains(wx, wy, wz) && !this.level.isFull(wx, wy, wz, Dir.UP))
            this.level.set(wx, wy, wz, this.wood.planks, null);
    }

    // the pieces

    private void stairs() {
        this.fill(AIR, 0, 5, 0, 2, 7, 1);
        this.fill(AIR, 0, 0, 7, 2, 2, 8);
        for (int i = 0; i < 5; i++) this.fill(AIR, 0, 5 - i - (i < 4 ? 1 : 0), 2 + i, 2, 7 - i, 2 + i);
    }

    private void room() {
        Box b = this.box;
        this.fill(AIR, b.minX, b.minY + 1, b.minZ, b.maxX, Math.min(b.minY + 3, b.maxY), b.maxZ);
        for (Box e : this.entrances) this.fill(AIR, e.minX, e.maxY - 2, e.minZ, e.maxX, e.maxY, e.maxZ);
        int bottom = b.minY + 4;
        float width = b.maxX - b.minX + 1;
        float height = b.maxY - bottom + 1;
        float depth = b.maxZ - b.minZ + 1;
        float cx = b.minX + width / 2.0F;
        float cz = b.minZ + depth / 2.0F;
        for (int y = bottom; y <= b.maxY; y++) {
            float dy = (y - bottom) / height;
            for (int x = b.minX; x <= b.maxX; x++) {
                float dx = (x - cx) / (width * 0.5F);
                for (int z = b.minZ; z <= b.maxZ; z++) {
                    float dz = (z - cz) / (depth * 0.5F);
                    if (dx * dx + dy * dy + dz * dz <= 1.05F) this.set(AIR, x, y, z);
                }
            }
        }
    }

    private void crossing() {
        Box b = this.box;
        if (b.maxY - b.minY + 1 > 3) {
            this.cross(b.minY, b.minY + 2);
            this.cross(b.maxY - 2, b.maxY);
            this.fill(AIR, b.minX + 1, b.minY + 3, b.minZ + 1, b.maxX - 1, b.minY + 3, b.maxZ - 1);
        } else {
            this.cross(b.minY, b.maxY);
        }
        for (int x : new int[] { b.minX + 1, b.maxX - 1 }) for (int z : new int[] { b.minZ + 1, b.maxZ - 1 })
            if (!this.isAir(x, b.maxY + 1, z)) this.fill(this.wood.planks, x, b.minY, z, x, b.maxY, z);
        for (int x = b.minX; x <= b.maxX; x++) for (int z = b.minZ; z <= b.maxZ; z++) this.floor(x, b.minY - 1, z);
    }

    private void cross(int y0, int y1) {
        Box b = this.box;
        this.fill(AIR, b.minX + 1, y0, b.minZ, b.maxX - 1, y1, b.maxZ);
        this.fill(AIR, b.minX, y0, b.minZ + 1, b.maxX, y1, b.maxZ - 1);
    }

    private void corridor(Random random) {
        int length = this.sections * SECTION - 1;
        this.fill(AIR, 0, 0, 0, 2, 1, length);
        for (int x = 0; x <= 2; x++)
            for (int z = 0; z <= length; z++) if (random.nextFloat() <= 0.8F) this.set(AIR, x, 2, z);
        if (this.spiders) for (int y = 0; y <= 1; y++) for (int x = 0; x <= 2; x++) for (int z = 0; z <= length; z++)
            if (random.nextFloat() <= 0.6F && this.isInside(x, y, z)) this.set(WEB, x, y, z);
        for (int section = 0; section < this.sections; section++) {
            int z = 2 + section * SECTION;
            this.support(z, random);
            for (int dz : new int[] { -1, 1, -2, 2 }) {
                float chance = Math.abs(dz) == 1 ? 0.1F : 0.05F;
                this.web(random, chance, 0, z + dz);
                this.web(random, chance, 2, z + dz);
            }
            if (random.nextInt(100) == 0) this.chest(random, 2, z - 1);
            if (random.nextInt(100) == 0) this.chest(random, 0, z + 1);
            if (this.spiders && !this.spawner) this.spawner(z - 1 + random.nextInt(3));
        }
        for (int x = 0; x <= 2; x++) for (int z = 0; z <= length; z++) this.floor(x, -1, z);
        this.hold(2);
        if (this.sections > 1) this.hold(length - 2);
        if (this.rails) for (int z = 0; z <= length; z++) {
            int wx = this.x(1, z);
            int wy = this.y(-1);
            int wz = this.z(1, z);
            if (!this.level.contains(wx, wy, wz) || !this.level.block(wx, wy, wz)
                .isOpaqueCube()) continue;
            if (random.nextFloat() < (this.isInside(1, 0, z) ? 0.7F : 0.9F)) this.set(this.rail(true), 1, 0, z);
        }
    }

    /** @param along whether it goes the way of the corridor */
    private ModernState rail(boolean along) {
        return along == (this.direction.dz != 0) ? RAIL_NORTH : RAIL_EAST;
    }

    /** Two fences and planks over them, below a full ceiling. */
    private void support(int z, Random random) {
        for (int x = 0; x <= 2; x++) if (this.isAir(x, 3, z)) return;
        this.fill(this.wood.fence, 0, 0, z, 0, 1, z);
        this.fill(this.wood.fence, 2, 0, z, 2, 1, z);
        if (random.nextInt(4) == 0) {
            this.set(this.wood.planks, 0, 2, z);
            this.set(this.wood.planks, 2, 2, z);
            return;
        }
        this.fill(this.wood.planks, 0, 2, z, 2, 2, z);
        if (random.nextFloat() < 0.05F) this.set(torch(this.direction.opposite()), 1, 2, z - 1);
        if (random.nextFloat() < 0.05F) this.set(torch(this.direction), 1, 2, z + 1);
    }

    private static ModernState torch(Dir facing) {
        return ModernState.parse("wall_torch[facing=" + facing.id + "]");
    }

    private void web(Random random, float chance, int x, int z) {
        if (!this.isInside(x, 2, z) || random.nextFloat() >= chance) return;
        int wx = this.x(x, z);
        int wy = this.y(2);
        int wz = this.z(x, z);
        int sides = 0;
        for (Dir d : Dir.values()) if (this.level.isFull(wx + d.dx, wy + d.dy, wz + d.dz, d.opposite())) sides++;
        if (sides >= 2) this.set(WEB, x, 2, z);
    }

    /** A minecart with the loot of {@code ChestGenHooks}, where other mods add theirs. */
    private void chest(Random random, int x, int z) {
        int wx = this.x(x, z);
        int wy = this.y(0);
        int wz = this.z(x, z);
        if (!this.level.air(wx, wy, wz) || !this.level.contains(wx, wy - 1, wz) || this.level.air(wx, wy - 1, wz))
            return;
        this.set(this.rail(random.nextBoolean()), x, 0, z);
        Random loot = new Random(random.nextLong());
        EntityMinecartChest cart = new EntityMinecartChest(this.level.world(), wx + 0.5D, wy + 0.5D, wz + 0.5D);
        ChestGenHooks info = ChestGenHooks.getInfo(ChestGenHooks.MINESHAFT_CORRIDOR);
        WeightedRandomChestContent.generateChestContents(loot, info.getItems(loot), cart, info.getCount(loot));
        this.level.world()
            .spawnEntityInWorld(cart);
    }

    private void spawner(int z) {
        int wx = this.x(1, z);
        int wy = this.y(0);
        int wz = this.z(1, z);
        if (!this.level.contains(wx, wy, wz) || !this.isInside(1, 0, z)) return;
        this.spawner = true;
        this.level.set(wx, wy, wz, SPAWNER, SPIDER);
    }

    /** Under planks at both sides, logs down to the ground, or chains up to a ceiling that is nearer. */
    private void hold(int z) {
        for (int x = 0; x <= 2; x += 2) {
            int wx = this.x(x, z);
            int wy = this.y(-1);
            int wz = this.z(x, z);
            if (this.level.contains(wx, wy, wz) && this.is(this.wood.planks, 15, wx, wy, wz)) this.hold(wx, wy, wz);
        }
    }

    private void hold(int x, int y, int z) {
        boolean down = true;
        boolean up = true;
        for (int d = 1; down || up; d++) {
            if (down) {
                int at = y - d;
                Block block = this.level.block(x, at, z);
                boolean free = isFree(block) && block.getMaterial() != Material.lava;
                if (!free && this.level.isFull(x, at, z, Dir.UP)) {
                    for (int h = at + 1; h < y; h++) this.level.set(x, h, z, this.wood.log, null);
                    return;
                }
                down = d <= MAX_PILLAR && free && at > this.level.area.minY;
            }
            if (up) {
                int at = y + d;
                Block block = this.level.block(x, at, z);
                boolean free = isFree(block);
                if (!free && this.level.isFull(x, at, z, Dir.DOWN) && !(block instanceof BlockFalling)) {
                    this.level.set(x, y + 1, z, this.wood.fence, null);
                    for (int h = y + 2; h < at; h++) this.level.set(x, h, z, CHAIN, null);
                    return;
                }
                up = d <= MAX_CHAIN && free && at < this.level.area.maxY;
            }
        }
    }

    private static boolean isFree(Block block) {
        Material material = block.getMaterial();
        return material == Material.air || material.isLiquid() || block == CaveBlocks.glowLichen;
    }
}
