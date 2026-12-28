package com.akashiic.vitagenesis.structure;

import static com.akashiic.vitagenesis.structure.MonumentRooms.DOWN;
import static com.akashiic.vitagenesis.structure.MonumentRooms.EAST;
import static com.akashiic.vitagenesis.structure.MonumentRooms.NORTH;
import static com.akashiic.vitagenesis.structure.MonumentRooms.SOUTH;
import static com.akashiic.vitagenesis.structure.MonumentRooms.UP;
import static com.akashiic.vitagenesis.structure.MonumentRooms.WEST;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.minecraft.block.material.Material;

import com.akashiic.vitagenesis.structure.MonumentRooms.Cell;

/**
 * An ocean monument ({@code OceanMonumentPieces}). Each chunk builds its part of all of it, so everything here is drawn
 * in the coordinates of the building, from its lowest corner at the left of the entrance, whichever way it looks.
 */
final class Monument extends Piece implements Decoration {

    static final int SIZE = 58;
    static final int BOTTOM = 39;
    private static final int HEIGHT = 23;
    private static final int SEA_LEVEL = 63;
    /** Water on the steps, which goes 1 above the sea of the game and becomes air there. */
    private static final int WATER = 64 - BOTTOM;
    private static final int INDEX = 24;
    /** The rooms begin here in the building. */
    private static final int ROOMS_X = 9;
    private static final int ROOMS_Z = 22;

    private static final ModernState ROUGH = ModernState.parse("prismarine");
    private static final ModernState BRICKS = ModernState.parse("prismarine_bricks");
    private static final ModernState DARK = ModernState.parse("dark_prismarine");
    private static final ModernState LAMP = ModernState.parse("sea_lantern");
    private static final ModernState GOLD = ModernState.parse("gold_block");
    private static final ModernState SPONGE = ModernState.parse("wet_sponge");
    private static final ModernState WATER_BLOCK = ModernState.parse("water");
    private static final Map<String, Object> ELDER = Collections.singletonMap("id", "minecraft:elder_guardian");

    private interface Drawing {

        void draw(Random random);
    }

    /** A part with its own place, whose random is only drawn from in the chunks that it touches. */
    private static final class Part {

        final int x;
        final int y;
        final int z;
        final int width;
        final int depth;
        final Drawing drawing;

        Part(int x, int y, int z, int width, int depth, Drawing drawing) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.width = width;
            this.depth = depth;
            this.drawing = drawing;
        }
    }

    private final int chunkX;
    private final int chunkZ;
    private final Dir direction;
    private final List<Part> parts = new ArrayList<>();
    /** Of the chunk that is being built. */
    private DecorationLevel level;
    private int offsetX;
    private int offsetY;
    private int offsetZ;

    Monument(int chunkX, int chunkZ, Random random) {
        super(
            new Box(
                (chunkX << 4) - SIZE / 2,
                BOTTOM,
                (chunkZ << 4) - SIZE / 2,
                (chunkX << 4) + SIZE / 2 - 1,
                BOTTOM + HEIGHT - 1,
                (chunkZ << 4) + SIZE / 2 - 1));
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.direction = Dir.HORIZONTAL[random.nextInt(4)];
        MonumentRooms rooms = new MonumentRooms(random);
        this.room(rooms.entrance, 1, 1, r -> this.entrance(rooms.entrance));
        this.room(rooms.core, 2, 2, r -> this.core());
        for (Cell cell : rooms.cells) if (!cell.used) this.fit(cell, random);
        int wings = random.nextInt();
        this.parts.add(new Part(1, 1, 1, 23, 21, r -> this.wing((wings & 1) == 0)));
        this.parts.add(new Part(34, 1, 1, 23, 21, r -> this.wing((wings & 1) != 0)));
        this.parts.add(new Part(22, 13, 22, 14, 14, r -> this.penthouse()));
    }

    private void room(Cell cell, int width, int depth, Drawing drawing) {
        this.parts
            .add(new Part(ROOMS_X + cell.x * 8, cell.floor * 4, ROOMS_Z + cell.z * 8, width * 8, depth * 8, drawing));
    }

    /** The largest room that begins in a cell. */
    private void fit(Cell cell, Random random) {
        cell.used = true;
        Cell up = cell.next[UP];
        Cell east = cell.next[EAST];
        Cell north = cell.next[NORTH];
        if (cell.free(EAST) && cell.free(UP) && east.free(UP)) {
            east.used = up.used = east.next[UP].used = true;
            this.room(cell, 2, 1, r -> this.wideAndHigh(cell, east));
        } else if (cell.free(NORTH) && cell.free(UP) && north.free(UP)) {
            north.used = up.used = north.next[UP].used = true;
            this.room(cell, 1, 2, r -> this.deepAndHigh(cell, north));
        } else if (cell.free(NORTH)) {
            north.used = true;
            this.room(cell, 1, 2, r -> this.deep(cell, north));
        } else if (cell.free(EAST)) {
            east.used = true;
            this.room(cell, 2, 1, r -> this.wide(cell, east));
        } else if (cell.free(UP)) {
            up.used = true;
            this.room(cell, 1, 1, r -> this.high(cell, up));
        } else if (cell.openings() == 0 || cell.openings() == 1 && cell.open[DOWN]) {
            this.room(cell, 1, 1, r -> this.sponges(cell, r));
        } else {
            int design = random.nextInt(3);
            this.room(cell, 1, 1, r -> this.simple(cell, design, r));
        }
    }

    // where it is

    @Override
    public boolean belongsTo(int chunkX, int chunkZ) {
        return this.box.intersectsChunk(chunkX, chunkZ);
    }

    @Override
    public int index() {
        return INDEX;
    }

    @Override
    void place(StructureLevel level, int[] reference, Random random) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Box build(DecorationLevel level, int chunkX, int chunkZ, Random random) {
        this.level = level.only(chunkX, chunkZ);
        this.offset(0, 0, 0);
        this.building();
        for (Part part : this.parts) {
            this.offset(0, 0, 0);
            if (!this.near(part.x, part.z, part.x + part.width - 1, part.z + part.depth - 1)) continue;
            this.offset(part.x, part.y, part.z);
            part.drawing.draw(random);
        }
        this.level = null;
        if (chunkX == this.chunkX && chunkZ == this.chunkZ)
            Structures.monument(level.world(), chunkX, chunkZ, this.box.minX, this.box.minY, this.box.minZ);
        return this.box;
    }

    private void offset(int x, int y, int z) {
        this.offsetX = x;
        this.offsetY = y;
        this.offsetZ = z;
    }

    private int worldX(int x, int z) {
        int ax = x + this.offsetX;
        int az = z + this.offsetZ;
        return this.direction == Dir.WEST ? this.box.maxX - az : this.box.minX + (this.direction == Dir.EAST ? az : ax);
    }

    private int worldZ(int x, int z) {
        int ax = x + this.offsetX;
        int az = z + this.offsetZ;
        return this.direction == Dir.NORTH ? this.box.maxZ - az
            : this.box.minZ + (this.direction == Dir.SOUTH ? az : ax);
    }

    /** Whether the chunk has a part of an area; some parts are cut by it at the border of a chunk in the game too. */
    private boolean near(int x0, int z0, int x1, int z1) {
        Box area = this.level.area;
        int ax = this.worldX(x0, z0);
        int az = this.worldZ(x0, z0);
        int bx = this.worldX(x1, z1);
        int bz = this.worldZ(x1, z1);
        return Math.max(ax, bx) >= area.minX && Math.min(ax, bx) <= area.maxX
            && Math.max(az, bz) >= area.minZ
            && Math.min(az, bz) <= area.maxZ;
    }

    // drawing

    private interface Dot {

        void at(int x, int y, int z);
    }

    private void each(int x0, int y0, int z0, int x1, int y1, int z1, Dot dot) {
        Box area = this.level.area;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            int wx = this.worldX(x, z);
            int wz = this.worldZ(x, z);
            if (wx < area.minX || wx > area.maxX || wz < area.minZ || wz > area.maxZ) continue;
            for (int y = y0; y <= y1; y++) dot.at(wx, this.box.minY + this.offsetY + y, wz);
        }
    }

    private void fill(ModernState state, int x0, int y0, int z0, int x1, int y1, int z1) {
        this.each(x0, y0, z0, x1, y1, z1, (x, y, z) -> this.level.set(x, y, z, state, null));
    }

    /** The same at both sides of a part of some width. */
    private void both(int width, ModernState state, int x0, int y0, int z0, int x1, int y1, int z1) {
        this.fill(state, x0, y0, z0, x1, y1, z1);
        this.fill(state, width - 1 - x1, y0, z0, width - 1 - x0, y1, z1);
    }

    private void dot(ModernState state, int x, int y, int z) {
        this.fill(state, x, y, z, x, y, z);
    }

    private void dots(int width, ModernState state, int x, int y, int z) {
        this.dot(state, x, y, z);
        this.dot(state, width - 1 - x, y, z);
    }

    /** Water up to the level of the sea and air above it; ice stays. */
    private void water(int x0, int y0, int z0, int x1, int y1, int z1) {
        this.each(x0, y0, z0, x1, y1, z1, (x, y, z) -> {
            Material material = this.level.block(x, y, z)
                .getMaterial();
            if (material == Material.ice || material == Material.packedIce || this.isWater(x, y, z)) return;
            this.level.set(x, y, z, y >= SEA_LEVEL ? ModernState.AIR : WATER_BLOCK, null);
        });
    }

    private void waters(int width, int x0, int y0, int z0, int x1, int y1, int z1) {
        this.water(x0, y0, z0, x1, y1, z1);
        this.water(width - 1 - x1, y0, z0, width - 1 - x0, y1, z1);
    }

    /** Only where there is water. */
    private void ceiling(int x0, int y, int z0, int x1, int z1) {
        this.each(
            x0,
            y,
            z0,
            x1,
            y,
            z1,
            (x, h, z) -> { if (this.isWater(x, h, z)) this.level.set(x, h, z, ROUGH, null); });
    }

    private boolean isWater(int x, int y, int z) {
        return this.level.block(x, y, z)
            .getMaterial() == Material.water && this.level.meta(x, y, z) == 0;
    }

    /** The walls around a part. */
    private void ring(ModernState state, int y0, int y1, int maxX, int maxZ) {
        this.fill(state, 0, y0, 0, 0, y1, maxZ);
        this.fill(state, maxX, y0, 0, maxX, y1, maxZ);
        this.fill(state, 1, y0, 0, maxX - 1, y1, 0);
        this.fill(state, 1, y0, maxZ, maxX - 1, y1, maxZ);
    }

    private void floor(Cell cell, int x, int z) {
        if (cell.floor == 0) return;
        if (!cell.open[DOWN]) {
            this.fill(ROUGH, x, 0, z, x + 7, 0, z + 7);
            return;
        }
        this.fill(ROUGH, x, 0, z, x + 2, 0, z + 7);
        this.fill(ROUGH, x + 5, 0, z, x + 7, 0, z + 7);
        this.fill(ROUGH, x + 3, 0, z, x + 4, 0, z + 1);
        this.fill(ROUGH, x + 3, 0, z + 6, x + 4, 0, z + 7);
        this.fill(BRICKS, x + 3, 0, z + 2, x + 4, 0, z + 2);
        this.fill(BRICKS, x + 3, 0, z + 5, x + 4, 0, z + 5);
        this.fill(BRICKS, x + 2, 0, z + 3, x + 2, 0, z + 4);
        this.fill(BRICKS, x + 5, 0, z + 3, x + 5, 0, z + 4);
    }

    /** The doors of a cell that begins at a place in its room. */
    private void doors(Cell cell, int x, int y, int z, int... sides) {
        for (int side : sides) {
            if (!cell.open[side]) continue;
            if (side == SOUTH) this.water(x + 3, y + 1, z, x + 4, y + 2, z);
            else if (side == NORTH) this.water(x + 3, y + 1, z + 7, x + 4, y + 2, z + 7);
            else if (side == WEST) this.water(x, y + 1, z + 3, x, y + 2, z + 4);
            else if (side == EAST) this.water(x + 7, y + 1, z + 3, x + 7, y + 2, z + 4);
        }
    }

    // outside

    private void building() {
        this.water(0, 0, 0, SIZE, WATER, SIZE);
        this.wingOutside(0, false);
        this.wingOutside(33, true);
        this.arches();
        this.front();
        this.roof();
        this.lowerWall();
        this.middleWall();
        this.upperWall();
        for (int i = 0; i < 7; i++) for (int k = 0; k < 7; k++) {
            boolean corner = i == 0 || i == 6;
            if (!corner && k != 0 && k != 6 || i == 3 && k == 0) continue;
            this.pillar(i * 9, k * 9);
        }
        for (int i = 0; i < 5; i++) {
            int y = i * 2;
            this.water(-1 - i, y, -1 - i, -1 - i, HEIGHT, SIZE + i);
            this.water(SIZE + i, y, -1 - i, SIZE + i, HEIGHT, SIZE + i);
            this.water(-i, y, -1 - i, SIZE - 1 + i, HEIGHT, -1 - i);
            this.water(-i, y, SIZE + i, SIZE - 1 + i, HEIGHT, SIZE + i);
        }
    }

    private void pillar(int x, int z) {
        this.each(x, 0, z, x + 3, 0, z + 3, (wx, wy, wz) -> {
            this.level.set(wx, wy, wz, BRICKS, null);
            for (int y = wy - 1; y > this.level.area.minY; y--) {
                Material material = this.level.block(wx, y, wz)
                    .getMaterial();
                if (material != Material.air && !material.isLiquid()) break;
                this.level.set(wx, y, wz, BRICKS, null);
            }
        });
    }

    private void wingOutside(int x, boolean right) {
        if (!this.near(x, 0, x + 23, 20)) return;
        this.offset(x, 0, 0);
        this.fill(ROUGH, 0, 0, 0, 24, 0, 20);
        this.water(0, 1, 0, 24, 10, 20);
        for (int i = 0; i < 4; i++) {
            this.both(25, BRICKS, i, i + 1, i, i, i + 1, 20);
            this.both(25, BRICKS, i + 7, i + 5, i + 7, i + 7, i + 5, 20);
            this.fill(BRICKS, i + 1, i + 1, i, 23 - i, i + 1, i);
            this.fill(BRICKS, i + 8, i + 5, i + 7, 16 - i, i + 5, i + 7);
        }
        this.both(25, ROUGH, 4, 4, 4, 6, 4, 20);
        this.fill(ROUGH, 7, 4, 4, 17, 4, 6);
        this.fill(ROUGH, 11, 8, 11, 13, 8, 20);
        for (int z = 12; z <= 18; z += 3) this.dot(BRICKS, 12, 9, z);
        int outer = right ? 19 : 5;
        for (int z = 20; z >= 5; z -= 3) this.dot(BRICKS, outer, 5, z);
        for (int z = 19; z >= 7; z -= 3) this.dot(BRICKS, 24 - outer, 5, z);
        for (int i = 0; i < 4; i++) this.dot(BRICKS, right ? 7 + i * 3 : 17 - i * 3, 5, 5);
        this.dot(BRICKS, 24 - outer, 5, 5);
        this.fill(ROUGH, 11, 1, 12, 13, 7, 12);
        this.fill(ROUGH, 12, 1, 11, 12, 7, 13);
        this.offset(0, 0, 0);
    }

    private void arches() {
        if (!this.near(22, 5, 35, 17)) return;
        this.water(25, 0, 0, 32, 8, 20);
        for (int z = 5; z <= 17; z += 4) {
            this.both(SIZE, BRICKS, 24, 2, z, 24, 4, z);
            this.both(SIZE, BRICKS, 22, 4, z, 23, 4, z);
            this.dots(SIZE, BRICKS, 25, 5, z);
            this.dots(SIZE, BRICKS, 26, 6, z);
            this.dots(SIZE, LAMP, 26, 5, z);
            this.fill(ROUGH, 27, 6, z, 30, 6, z);
        }
    }

    private void front() {
        if (!this.near(15, 20, 42, 21)) return;
        this.fill(ROUGH, 15, 0, 21, 42, 0, 21);
        this.water(26, 1, 21, 31, 3, 21);
        this.fill(ROUGH, 21, 12, 21, 36, 12, 21);
        this.fill(ROUGH, 17, 11, 21, 40, 11, 21);
        this.fill(ROUGH, 16, 10, 21, 41, 10, 21);
        this.fill(ROUGH, 15, 7, 21, 42, 9, 21);
        this.fill(ROUGH, 16, 6, 21, 41, 6, 21);
        this.fill(ROUGH, 17, 5, 21, 40, 5, 21);
        this.fill(ROUGH, 21, 4, 21, 36, 4, 21);
        this.both(SIZE, ROUGH, 22, 3, 21, 26, 3, 21);
        this.both(SIZE, ROUGH, 23, 2, 21, 25, 2, 21);
        this.fill(BRICKS, 28, 4, 20, 29, 4, 21);
        for (int i = 0; i < 3; i++) this.dots(SIZE, BRICKS, 27 - i, 3 - i, 21);
        for (int i = 0; i < 7; i++) this.dots(SIZE, DARK, 28 - i, 6 + i, 21);
        for (int i = 0; i < 4; i++) this.dots(SIZE, DARK, 28 - i, 9 + i, 21);
        this.dots(SIZE, DARK, 28, 12, 21);
        for (int x = 18; x <= 22; x += 2) this.both(SIZE, DARK, x, 8, 21, x, 9, 21);
        this.water(15, 13, 21, 42, 15, 21);
        this.waters(SIZE, 15, 1, 21, 15, 6, 21);
        this.waters(SIZE, 16, 1, 21, 16, 5, 21);
        this.waters(SIZE, 17, 1, 21, 20, 4, 21);
        this.waters(SIZE, 21, 1, 21, 21, 3, 21);
        this.waters(SIZE, 22, 1, 21, 22, 2, 21);
        this.waters(SIZE, 23, 1, 21, 24, 1, 21);
    }

    private void roof() {
        if (!this.near(21, 21, 36, 36)) return;
        this.fill(ROUGH, 21, 0, 22, 36, 0, 36);
        this.water(21, 1, 22, 36, HEIGHT, 36);
        for (int i = 0; i < 4; i++) {
            int y = 13 + i;
            this.fill(BRICKS, 21 + i, y, 21 + i, 36 - i, y, 21 + i);
            this.fill(BRICKS, 21 + i, y, 36 - i, 36 - i, y, 36 - i);
            this.both(SIZE, BRICKS, 21 + i, y, 22 + i, 21 + i, y, 35 - i);
        }
        this.fill(ROUGH, 25, 16, 25, 32, 16, 32);
        for (int z : new int[] { 0, 7 }) {
            int inwards = z == 0 ? 1 : -1;
            this.both(SIZE, BRICKS, 25, 17, 25 + z, 25, 19, 25 + z);
            this.dots(SIZE, BRICKS, 26, 20, 25 + z + inwards);
            this.dots(SIZE, BRICKS, 27, 21, 25 + z + 2 * inwards);
            this.dots(SIZE, LAMP, 27, 20, 25 + z + 2 * inwards);
        }
        this.fill(ROUGH, 28, 21, 27, 29, 21, 27);
        this.fill(ROUGH, 28, 21, 30, 29, 21, 30);
        this.both(SIZE, ROUGH, 27, 21, 28, 27, 21, 29);
    }

    private void lowerWall() {
        if (this.near(0, 21, 6, 58)) this.lowerSide(false);
        if (this.near(51, 21, 58, 58)) this.lowerSide(true);
        if (!this.near(0, 51, 57, 57)) return;
        this.fill(ROUGH, 7, 0, 51, 50, 0, 57);
        this.water(7, 1, 51, 50, 10, 57);
        for (int i = 0; i < 4; i++) this.fill(BRICKS, i + 1, i + 1, 57 - i, 56 - i, i + 1, 57 - i);
    }

    private void side(boolean right, ModernState state, int x0, int y0, int z0, int x1, int y1, int z1) {
        if (right) this.fill(state, SIZE - 1 - x1, y0, z0, SIZE - 1 - x0, y1, z1);
        else this.fill(state, x0, y0, z0, x1, y1, z1);
    }

    private void sideWater(boolean right, int x0, int y0, int z0, int x1, int y1, int z1) {
        if (right) this.water(SIZE - 1 - x1, y0, z0, SIZE - 1 - x0, y1, z1);
        else this.water(x0, y0, z0, x1, y1, z1);
    }

    private void lowerSide(boolean right) {
        this.side(right, ROUGH, 0, 0, 21, 6, 0, 57);
        this.sideWater(right, 0, 1, 21, 6, 7, 57);
        this.side(right, ROUGH, 4, 4, 21, 6, 4, 53);
        for (int i = 0; i < 4; i++) this.side(right, BRICKS, i, i + 1, 21, i, i + 1, 57 - i);
        for (int z = 23; z < 53; z += 3) this.side(right, BRICKS, 5, 5, z, 5, 5, z);
        this.side(right, BRICKS, 5, 5, 52, 5, 5, 52);
        this.side(right, ROUGH, 4, 1, 52, 6, 3, 52);
        this.side(right, ROUGH, 5, 1, 51, 5, 3, 53);
    }

    private void middleWall() {
        if (this.near(7, 21, 13, 50)) this.middleSide(false);
        if (this.near(44, 21, 50, 54)) this.middleSide(true);
        if (!this.near(8, 44, 49, 54)) return;
        this.fill(ROUGH, 14, 0, 44, 43, 0, 50);
        this.water(14, 1, 44, 43, 10, 50);
        for (int x = 12; x <= 45; x += 3) {
            this.dot(BRICKS, x, 9, 45);
            this.dot(BRICKS, x, 9, 52);
            if (x != 12 && x != 18 && x != 24 && x != 33 && x != 39 && x != 45) continue;
            this.dot(BRICKS, x, 9, 47);
            this.dot(BRICKS, x, 9, 50);
            this.fill(BRICKS, x, 10, 45, x, 10, 46);
            this.fill(BRICKS, x, 10, 51, x, 10, 52);
            this.dot(BRICKS, x, 11, 47);
            this.dot(BRICKS, x, 11, 50);
            this.fill(BRICKS, x, 12, 48, x, 12, 49);
        }
        for (int i = 0; i < 3; i++) this.fill(ROUGH, 8 + i, 5 + i, 54, 49 - i, 5 + i, 54);
        this.fill(BRICKS, 11, 8, 54, 46, 8, 54);
        this.fill(ROUGH, 14, 8, 44, 43, 8, 53);
    }

    private void middleSide(boolean right) {
        this.side(right, ROUGH, 7, 0, 21, 13, 0, 50);
        this.sideWater(right, 7, 1, 21, 13, 10, 50);
        this.side(right, ROUGH, 11, 8, 21, 13, 8, 53);
        for (int i = 0; i < 4; i++) this.side(right, BRICKS, i + 7, i + 5, 21, i + 7, i + 5, 54);
        for (int z = 21; z <= 45; z += 3) this.side(right, BRICKS, 12, 9, z, 12, 9, z);
    }

    private void upperWall() {
        if (this.near(14, 21, 20, 43)) this.upperSide(false);
        if (this.near(37, 21, 43, 43)) this.upperSide(true);
        if (!this.near(15, 37, 42, 43)) return;
        this.fill(ROUGH, 21, 0, 37, 36, 0, 43);
        this.water(21, 1, 37, 36, 14, 43);
        this.fill(ROUGH, 21, 12, 37, 36, 12, 39);
        for (int i = 0; i < 4; i++) this.fill(BRICKS, 15 + i, i + 9, 43 - i, 42 - i, i + 9, 43 - i);
        for (int x = 21; x <= 36; x += 3) this.dot(BRICKS, x, 13, 38);
    }

    private void upperSide(boolean right) {
        this.side(right, ROUGH, 14, 0, 21, 20, 0, 43);
        this.sideWater(right, 14, 1, 22, 20, 14, 43);
        this.side(right, ROUGH, 18, 12, 22, 20, 12, 39);
        this.side(right, BRICKS, 18, 12, 21, 20, 12, 21);
        for (int i = 0; i < 4; i++) this.side(right, BRICKS, i + 14, i + 9, 21, i + 14, i + 9, 43 - i);
        for (int z = 23; z <= 39; z += 3) this.side(right, BRICKS, 19, 13, z, 19, 13, z);
    }

    // inside

    private void entrance(Cell cell) {
        this.both(8, BRICKS, 0, 3, 0, 2, 3, 7);
        this.both(8, BRICKS, 0, 2, 0, 1, 2, 7);
        this.both(8, BRICKS, 0, 1, 0, 0, 1, 7);
        this.fill(BRICKS, 0, 1, 7, 7, 3, 7);
        this.both(8, BRICKS, 1, 1, 0, 2, 3, 0);
        this.doors(cell, 0, 0, 0, NORTH);
        if (cell.open[WEST]) this.water(0, 1, 3, 1, 2, 4);
        if (cell.open[EAST]) this.water(6, 1, 3, 7, 2, 4);
    }

    /** The gold is here. */
    private void core() {
        this.ceiling(1, 8, 0, 14, 14);
        this.ring(BRICKS, 7, 7, 15, 15);
        for (int y = 1; y <= 6; y++) {
            ModernState state = y == 2 || y == 6 ? ROUGH : BRICKS;
            this.both(16, state, 0, y, 0, 0, y, 1);
            this.both(16, state, 0, y, 6, 0, y, 9);
            this.both(16, state, 0, y, 14, 0, y, 15);
            this.both(16, state, 1, y, 0, 1, y, 0);
            this.fill(state, 6, y, 0, 9, y, 0);
            this.fill(state, 1, y, 15, 14, y, 15);
        }
        this.fill(DARK, 6, 3, 6, 9, 6, 9);
        this.fill(GOLD, 7, 4, 7, 8, 5, 8);
        for (int y = 3; y <= 6; y += 3) for (int z = 6; z <= 9; z += 3) this.dots(16, LAMP, 6, y, z);
        for (int z : new int[] { 6, 9 }) this.both(16, BRICKS, 5, 1, z, 5, 2, z);
        for (int z : new int[] { 5, 10 }) {
            this.both(16, BRICKS, 6, 1, z, 6, 2, z);
            this.both(16, BRICKS, 5, 2, z, 5, 6, z);
            this.both(16, BRICKS, 1, 7, z, 6, 7, z);
        }
        this.both(16, BRICKS, 5, 7, 1, 5, 7, 6);
        this.both(16, BRICKS, 5, 7, 9, 5, 7, 14);
        this.both(16, BRICKS, 2, 1, 2, 2, 1, 3);
        this.dots(16, BRICKS, 3, 1, 2);
        this.both(16, BRICKS, 2, 1, 12, 2, 1, 13);
        this.dots(16, BRICKS, 3, 1, 13);
    }

    private void wide(Cell west, Cell east) {
        this.floor(east, 8, 0);
        this.floor(west, 0, 0);
        if (west.top()) this.ceiling(1, 4, 1, 7, 6);
        if (east.top()) this.ceiling(8, 4, 1, 14, 6);
        this.ring(BRICKS, 3, 3, 15, 7);
        this.ring(ROUGH, 2, 2, 15, 7);
        this.ring(BRICKS, 1, 1, 15, 7);
        this.fill(BRICKS, 5, 1, 0, 10, 1, 4);
        this.fill(ROUGH, 6, 2, 0, 9, 2, 3);
        this.fill(BRICKS, 5, 3, 0, 10, 3, 4);
        this.dots(16, LAMP, 6, 2, 3);
        this.doors(west, 0, 0, 0, SOUTH, NORTH, WEST);
        this.doors(east, 8, 0, 0, SOUTH, NORTH, EAST);
    }

    private void wideAndHigh(Cell west, Cell east) {
        Cell westUp = west.next[UP];
        Cell eastUp = east.next[UP];
        this.floor(east, 8, 0);
        this.floor(west, 0, 0);
        if (westUp.top()) this.ceiling(1, 8, 1, 7, 6);
        if (eastUp.top()) this.ceiling(8, 8, 1, 14, 6);
        for (int y = 1; y <= 7; y++) this.ring(y == 2 || y == 6 ? ROUGH : BRICKS, y, y, 15, 7);
        this.both(16, BRICKS, 2, 1, 3, 2, 7, 4);
        this.both(16, BRICKS, 3, 1, 2, 4, 7, 2);
        this.both(16, BRICKS, 3, 1, 5, 4, 7, 5);
        this.both(16, BRICKS, 5, 1, 3, 5, 3, 4);
        this.fill(BRICKS, 5, 7, 2, 10, 7, 5);
        for (int z : new int[] { 2, 5 }) {
            this.both(16, BRICKS, 5, 5, z, 5, 7, z);
            this.dots(16, BRICKS, 6, 6, z);
        }
        this.both(16, BRICKS, 5, 4, 3, 6, 4, 4);
        this.dots(16, LAMP, 5, 4, 2);
        this.dots(16, LAMP, 5, 4, 5);
        this.doors(west, 0, 0, 0, SOUTH, NORTH, WEST);
        this.doors(east, 8, 0, 0, SOUTH, NORTH, EAST);
        this.doors(westUp, 0, 4, 0, SOUTH, NORTH, WEST);
        this.doors(eastUp, 8, 4, 0, SOUTH, NORTH, EAST);
    }

    private void high(Cell cell, Cell up) {
        this.floor(cell, 0, 0);
        if (up.top()) this.ceiling(1, 8, 1, 6, 6);
        this.ring(BRICKS, 4, 4, 7, 7);
        this.both(8, BRICKS, 2, 4, 1, 2, 4, 2);
        this.dots(8, BRICKS, 1, 4, 2);
        this.both(8, BRICKS, 2, 4, 5, 2, 4, 6);
        this.dots(8, BRICKS, 1, 4, 5);
        for (int y = 1; y <= 5; y += 4) {
            Cell floor = y == 1 ? cell : up;
            for (int z : new int[] { 0, 7 }) {
                if (floor.open[z == 0 ? SOUTH : NORTH]) {
                    this.both(8, BRICKS, 2, y, z, 2, y + 2, z);
                    this.fill(BRICKS, 3, y + 2, z, 4, y + 2, z);
                } else {
                    this.fill(BRICKS, 0, y, z, 7, y + 2, z);
                    this.fill(ROUGH, 0, y + 1, z, 7, y + 1, z);
                }
            }
            for (int x : new int[] { 0, 7 }) {
                if (floor.open[x == 0 ? WEST : EAST]) {
                    this.fill(BRICKS, x, y, 2, x, y + 2, 2);
                    this.fill(BRICKS, x, y, 5, x, y + 2, 5);
                    this.fill(BRICKS, x, y + 2, 3, x, y + 2, 4);
                } else {
                    this.fill(BRICKS, x, y, 0, x, y + 2, 7);
                    this.fill(ROUGH, x, y + 1, 0, x, y + 1, 7);
                }
            }
        }
    }

    private void deepAndHigh(Cell south, Cell north) {
        Cell southUp = south.next[UP];
        Cell northUp = north.next[UP];
        this.floor(north, 0, 8);
        this.floor(south, 0, 0);
        if (southUp.top()) this.ceiling(1, 8, 1, 6, 7);
        if (northUp.top()) this.ceiling(1, 8, 8, 6, 14);
        for (int y = 1; y <= 7; y++) {
            boolean stripe = y == 2 || y == 6;
            this.ring(stripe ? ROUGH : BRICKS, y, y, 7, 15);
            this.fill(stripe ? LAMP : DARK, 3, y, 7, 4, y, 8);
        }
        this.doors(south, 0, 0, 0, SOUTH, EAST, WEST);
        this.doors(north, 0, 0, 8, NORTH, WEST, EAST);
        this.doors(southUp, 0, 4, 0, SOUTH, EAST, WEST);
        this.balconies(southUp, 2);
        this.doors(northUp, 0, 4, 8, NORTH, WEST, EAST);
        this.balconies(northUp, 10);
    }

    /** Under the doors of the upper floor. */
    private void balconies(Cell cell, int z) {
        for (int side : new int[] { WEST, EAST }) {
            if (!cell.open[side]) continue;
            int x = side == WEST ? 1 : 6;
            this.fill(BRICKS, side == WEST ? 1 : 5, 4, z, side == WEST ? 2 : 6, 4, z + 3);
            this.fill(BRICKS, x, 1, z, x, 3, z);
            this.fill(BRICKS, x, 1, z + 3, x, 3, z + 3);
        }
    }

    private void deep(Cell south, Cell north) {
        this.floor(north, 0, 8);
        this.floor(south, 0, 0);
        if (south.top()) this.ceiling(1, 4, 1, 6, 7);
        if (north.top()) this.ceiling(1, 4, 8, 6, 14);
        this.ring(BRICKS, 3, 3, 7, 15);
        this.ring(ROUGH, 2, 2, 7, 15);
        this.ring(BRICKS, 1, 1, 7, 15);
        for (int z : new int[] { 1, 13 }) for (int y = 1; y <= 3; y += 2) this.both(8, BRICKS, 1, y, z, 1, y, z + 1);
        for (int z : new int[] { 6, 9 }) {
            this.both(8, BRICKS, 2, 1, z, 2, 3, z);
            this.fill(BRICKS, 3, 2, z, 4, 2, z);
        }
        this.both(8, BRICKS, 2, 2, 7, 2, 2, 8);
        for (int z : new int[] { 5, 10 }) {
            this.dots(8, LAMP, 2, 2, z);
            this.dots(8, BRICKS, 2, 3, z);
        }
        this.doors(south, 0, 0, 0, SOUTH, EAST, WEST);
        this.doors(north, 0, 0, 8, NORTH, WEST, EAST);
    }

    private void simple(Cell cell, int design, Random random) {
        this.floor(cell, 0, 0);
        if (cell.top()) this.ceiling(1, 4, 1, 6, 6);
        boolean pillar = design != 0 && random.nextBoolean()
            && !cell.open[DOWN]
            && !cell.open[UP]
            && cell.openings() > 1;
        if (design == 0) this.corners(cell);
        else if (design == 1) this.pillars(cell);
        else {
            this.striped();
            this.doors(cell, 0, 0, 0, SOUTH, NORTH, WEST, EAST);
        }
        if (!pillar) return;
        this.fill(BRICKS, 3, 1, 3, 4, 3, 4);
        this.fill(ROUGH, 3, 2, 3, 4, 2, 4);
    }

    /** Walls of bricks with a dark stripe, and dark frames for doors. */
    private void striped() {
        this.ring(BRICKS, 1, 1, 7, 7);
        this.ring(DARK, 2, 2, 7, 7);
        this.ring(BRICKS, 3, 3, 7, 7);
        this.both(8, DARK, 0, 1, 3, 0, 2, 4);
        this.fill(DARK, 3, 1, 0, 4, 2, 0);
        this.fill(DARK, 3, 1, 7, 4, 2, 7);
    }

    private void corners(Cell cell) {
        for (int z : new int[] { 0, 5 }) {
            int wall = z == 0 ? 0 : 7;
            this.both(8, BRICKS, 0, 1, z, 2, 1, z + 2);
            this.both(8, BRICKS, 0, 3, z, 2, 3, z + 2);
            this.both(8, ROUGH, 0, 2, z, 0, 2, z + 2);
            this.both(8, ROUGH, 1, 2, wall, 2, 2, wall);
            this.dots(8, LAMP, 1, 2, z + 1);
            if (cell.open[z == 0 ? SOUTH : NORTH]) {
                this.fill(BRICKS, 3, 3, wall, 4, 3, wall);
            } else {
                int inner = z == 0 ? 0 : 6;
                this.fill(BRICKS, 3, 3, inner, 4, 3, inner + 1);
                this.fill(ROUGH, 3, 2, wall, 4, 2, wall);
                this.fill(BRICKS, 3, 1, inner, 4, 1, inner + 1);
            }
        }
        for (int x : new int[] { 0, 7 }) {
            if (cell.open[x == 0 ? WEST : EAST]) {
                this.fill(BRICKS, x, 3, 3, x, 3, 4);
            } else {
                int inner = x == 0 ? 0 : 6;
                this.fill(BRICKS, inner, 3, 3, inner + 1, 3, 4);
                this.fill(ROUGH, x, 2, 3, x, 2, 4);
                this.fill(BRICKS, inner, 1, 3, inner + 1, 1, 4);
            }
        }
    }

    private void pillars(Cell cell) {
        for (int z : new int[] { 2, 5 }) {
            this.both(8, BRICKS, 2, 1, z, 2, 3, z);
            this.dots(8, LAMP, 2, 2, z);
        }
        for (int z : new int[] { 0, 7 }) {
            int inner = z == 0 ? 1 : 6;
            this.both(8, BRICKS, 0, 1, z, 1, 3, z);
            this.both(8, BRICKS, 0, 1, inner, 0, 3, inner);
            this.dots(8, ROUGH, 1, 2, z);
            this.dots(8, ROUGH, 0, 2, inner);
            if (cell.open[z == 0 ? SOUTH : NORTH]) continue;
            this.fill(BRICKS, 1, 1, z, 6, 3, z);
            this.fill(ROUGH, 1, 2, z, 6, 2, z);
        }
        for (int x : new int[] { 0, 7 }) {
            if (cell.open[x == 0 ? WEST : EAST]) continue;
            this.fill(BRICKS, x, 1, 1, x, 3, 6);
            this.fill(ROUGH, x, 2, 1, x, 2, 6);
        }
    }

    private void sponges(Cell cell, Random random) {
        this.floor(cell, 0, 0);
        if (cell.top()) this.ceiling(1, 4, 1, 6, 6);
        for (int x = 1; x <= 6; x++) for (int z = 1; z <= 6; z++) {
            if (random.nextInt(3) == 0) continue;
            this.fill(SPONGE, x, random.nextInt(4) == 0 ? 2 : 3, z, x, 3, z);
        }
        this.striped();
        this.doors(cell, 0, 0, 0, SOUTH);
    }

    private void wing(boolean closed) {
        if (closed) this.closedWing();
        else this.openWing();
    }

    private void closedWing() {
        for (int i = 0; i < 4; i++) this.fill(BRICKS, 10 - i, 3 - i, 20 - i, 12 + i, 3 - i, 20);
        this.fill(BRICKS, 7, 0, 6, 15, 0, 16);
        this.both(23, BRICKS, 6, 0, 6, 6, 3, 20);
        this.both(23, BRICKS, 7, 1, 7, 7, 1, 20);
        this.both(23, BRICKS, 7, 1, 6, 9, 3, 6);
        this.both(23, BRICKS, 8, 1, 7, 9, 1, 7);
        this.fill(BRICKS, 9, 0, 5, 13, 0, 5);
        this.fill(DARK, 10, 0, 7, 12, 0, 7);
        this.both(23, DARK, 8, 0, 10, 8, 0, 12);
        for (int z = 18; z >= 7; z -= 3) this.dots(23, LAMP, 6, 3, z);
        this.dots(23, LAMP, 10, 0, 10);
        this.dots(23, LAMP, 10, 0, 12);
        this.dots(23, LAMP, 8, 3, 6);
        for (int z : new int[] { 4, 18 }) {
            this.both(23, BRICKS, 4, 0, z, 4, 2, z);
            this.dots(23, LAMP, 4, 1, z);
        }
        this.dots(23, BRICKS, 9, 7, 20);
        this.both(23, BRICKS, 6, 0, 21, 7, 4, 21);
        this.elder(11, 2, 16);
    }

    private void openWing() {
        this.fill(BRICKS, 9, 3, 18, 13, 3, 20);
        this.both(23, BRICKS, 9, 0, 18, 9, 2, 18);
        this.both(23, BRICKS, 9, 4, 20, 9, 6, 20);
        this.dots(23, LAMP, 9, 5, 20);
        this.fill(BRICKS, 7, 3, 7, 15, 3, 14);
        for (int z : new int[] { 10, 12 }) {
            this.both(23, BRICKS, 10, 0, z, 10, 6, z);
            this.dots(23, LAMP, 10, 0, z);
            this.dots(23, LAMP, 10, 4, z);
        }
        for (int z : new int[] { 7, 14 }) this.both(23, BRICKS, 8, 0, z, 8, 2, z);
        this.both(23, DARK, 8, 3, 8, 8, 3, 13);
        this.elder(11, 5, 13);
    }

    private void penthouse() {
        this.fill(BRICKS, 2, -1, 2, 11, -1, 11);
        this.both(14, ROUGH, 0, -1, 0, 1, -1, 11);
        this.fill(ROUGH, 2, -1, 0, 11, -1, 1);
        this.fill(ROUGH, 2, -1, 12, 11, -1, 13);
        this.ring(BRICKS, 0, 0, 13, 13);
        for (int i = 2; i <= 11; i += 3) {
            this.dots(14, LAMP, 0, 0, i);
            this.dot(LAMP, i, 0, 0);
        }
        this.both(14, BRICKS, 2, 0, 3, 4, 0, 9);
        this.fill(BRICKS, 4, 0, 9, 9, 0, 11);
        this.dots(14, BRICKS, 5, 0, 8);
        this.dots(14, BRICKS, 3, 0, 10);
        this.both(14, DARK, 3, 0, 3, 3, 0, 7);
        this.fill(DARK, 6, 0, 10, 7, 0, 10);
        for (int z = 2; z <= 8; z += 3) this.both(14, BRICKS, 3, 0, z, 3, 2, z);
        this.both(14, BRICKS, 5, 0, 10, 5, 2, 10);
        this.fill(DARK, 6, -1, 7, 7, -1, 8);
        this.water(6, -1, 3, 7, -1, 4);
        this.elder(6, 1, 6);
    }

    private void elder(int x, int y, int z) {
        this.each(
            x,
            y,
            z,
            x,
            y,
            z,
            (wx, wy, wz) -> this.level.entity(wx + 0.5D, wy, wz + 0.5D, Rotation.NONE, Mirror.NONE, ELDER));
    }
}
