package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Plans a woodland mansion: corridors and rooms on a grid of 8 block cells for each of the three floors, then the
 * pieces for them. Draw for draw the plan of the game ({@code WoodlandMansionPieces}).
 */
final class Mansion {

    // what a cell of a floor is
    private static final int CLEAR = 0;
    private static final int CORRIDOR = 1;
    private static final int ROOM = 2;
    private static final int START = 3;
    private static final int OUTSIDE = 5;

    // what is known of a room: its id in the low 16 bits, its size, and marks of single cells
    private static final int ID = 0xFFFF;
    private static final int ONE = 0x10000;
    private static final int TWO = 0x20000;
    private static final int FOUR = 0x40000;
    private static final int SIZE = 0xF0000;
    private static final int ORIGIN = 0x100000;
    private static final int DOOR = 0x200000;
    private static final int STAIRS = 0x400000;
    private static final int LANDING = 0x800000;

    private static final int GRID = 11;
    private static final int CELL = 8;
    private static final int ENTRANCE_X = 7;
    private static final int ENTRANCE_Y = 4;
    /** Order of the directions in random draws of the plan. */
    private static final Dir[] BY_NUMBER = { Dir.SOUTH, Dir.WEST, Dir.NORTH, Dir.EAST };

    private static final class Grid {

        final int[][] cells = new int[GRID][GRID];

        void set(int x, int y, int value) {
            if (x >= 0 && y >= 0 && x < GRID && y < GRID) this.cells[x][y] = value;
        }

        void fill(int x0, int y0, int x1, int y1, int value) {
            for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) this.set(x, y, value);
        }

        int get(int x, int y) {
            return x >= 0 && y >= 0 && x < GRID && y < GRID ? this.cells[x][y] : OUTSIDE;
        }

        void claim(int x, int y, int value) {
            if (this.get(x, y) == CLEAR) this.set(x, y, value);
        }

        boolean touches(int x, int y, int value) {
            return this.get(x - 1, y) == value || this.get(x + 1, y) == value
                || this.get(x, y + 1) == value
                || this.get(x, y - 1) == value;
        }

        boolean house(int x, int y) {
            int v = this.get(x, y);
            return v >= CORRIDOR && v < OUTSIDE;
        }
    }

    /** Where the walk along the outer walls is. */
    private static final class Walk {

        int x;
        int y;
        int z;
        Rotation rotation;
        String wall;

        Walk(int x, int y, int z, Rotation rotation, String wall) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.rotation = rotation;
            this.wall = wall;
        }

        void go(int east, int south) {
            Dir e = this.rotation.rotate(Dir.EAST);
            Dir s = this.rotation.rotate(Dir.SOUTH);
            this.x += e.dx * east + s.dx * south;
            this.z += e.dz * east + s.dz * south;
        }
    }

    private final GameData data;
    private final Random random;
    private final int x;
    private final int y;
    private final int z;
    private final Rotation rotation;
    private final List<MansionPiece> pieces = new ArrayList<>();
    private final Grid base = new Grid();
    private final Grid third = new Grid();
    private final Grid[] rooms = { new Grid(), new Grid(), new Grid() };

    private Mansion(GameData data, int x, int y, int z, Rotation rotation, Random random) {
        this.data = data;
        this.random = random;
        this.x = x;
        this.y = y;
        this.z = z;
        this.rotation = rotation;
    }

    static List<MansionPiece> plan(GameData data, int x, int y, int z, Rotation rotation, Random random) {
        Mansion m = new Mansion(data, x, y, z, rotation, random);
        m.planFloors();
        m.build();
        return m.pieces;
    }

    // the plan

    private void planFloors() {
        Grid g = this.base;
        int ex = ENTRANCE_X;
        int ey = ENTRANCE_Y;
        g.fill(ex, ey, ex + 1, ey + 1, START);
        g.fill(ex - 1, ey, ex - 1, ey + 1, ROOM);
        g.fill(ex + 2, ey - 2, ex + 3, ey + 3, OUTSIDE);
        g.fill(ex + 1, ey - 2, ex + 1, ey - 1, CORRIDOR);
        g.fill(ex + 1, ey + 2, ex + 1, ey + 3, CORRIDOR);
        g.set(ex - 1, ey - 1, CORRIDOR);
        g.set(ex - 1, ey + 2, CORRIDOR);
        g.fill(0, 0, GRID, 1, OUTSIDE);
        g.fill(0, 9, GRID, GRID, OUTSIDE);
        this.corridor(g, ex, ey - 2, Dir.WEST, 6);
        this.corridor(g, ex, ey + 3, Dir.WEST, 6);
        this.corridor(g, ex - 2, ey - 1, Dir.WEST, 3);
        this.corridor(g, ex - 2, ey + 2, Dir.WEST, 3);
        while (smooth(g));
        this.findRooms(g, this.rooms[0]);
        this.findRooms(g, this.rooms[1]);
        this.rooms[0].fill(ex + 1, ey, ex + 1, ey + 1, LANDING);
        this.rooms[1].fill(ex + 1, ey, ex + 1, ey + 1, LANDING);
        this.planThirdFloor();
        this.findRooms(this.third, this.rooms[2]);
    }

    private void corridor(Grid g, int x, int y, Dir heading, int depth) {
        if (depth <= 0) return;
        g.set(x, y, CORRIDOR);
        int nx = x + heading.dx;
        int ny = y + heading.dz;
        g.claim(nx, ny, CORRIDOR);
        for (int i = 0; i < 8; i++) {
            Dir next = BY_NUMBER[this.random.nextInt(4)];
            if (next == heading.opposite() || next == Dir.EAST && this.random.nextBoolean()) continue;
            if (g.get(nx + next.dx, ny + next.dz) != CLEAR || g.get(nx + next.dx * 2, ny + next.dz * 2) != CLEAR)
                continue;
            this.corridor(g, nx + next.dx, ny + next.dz, next, depth - 1);
            break;
        }
        Dir cw = heading.clockwise();
        Dir ccw = heading.counterClockwise();
        g.claim(x + cw.dx, y + cw.dz, ROOM);
        g.claim(x + ccw.dx, y + ccw.dz, ROOM);
        g.claim(nx + cw.dx, ny + cw.dz, ROOM);
        g.claim(nx + ccw.dx, ny + ccw.dz, ROOM);
        g.claim(x + heading.dx * 2, y + heading.dz * 2, ROOM);
        g.claim(x + cw.dx * 2, y + cw.dz * 2, ROOM);
        g.claim(x + ccw.dx * 2, y + ccw.dz * 2, ROOM);
    }

    /** Fills notches of the outline with rooms. */
    private static boolean smooth(Grid g) {
        boolean changed = false;
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                if (g.get(x, y) != CLEAR) continue;
                int sides = count(g.house(x + 1, y), g.house(x - 1, y), g.house(x, y + 1), g.house(x, y - 1));
                int corners = count(
                    g.house(x + 1, y + 1),
                    g.house(x - 1, y + 1),
                    g.house(x + 1, y - 1),
                    g.house(x - 1, y - 1));
                if (sides >= 3 || sides == 2 && corners <= 1) {
                    g.set(x, y, ROOM);
                    changed = true;
                }
            }
        }
        return changed;
    }

    private static int count(boolean... values) {
        int n = 0;
        for (boolean v : values) if (v) n++;
        return n;
    }

    private void planThirdFloor() {
        Grid second = this.rooms[1];
        List<int[]> candidates = new ArrayList<>();
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                int room = second.get(x, y);
                if ((room & SIZE) == TWO && (room & DOOR) != 0) candidates.add(new int[] { x, y });
            }
        }
        if (candidates.isEmpty()) {
            this.third.fill(0, 0, GRID, GRID, OUTSIDE);
            return;
        }
        int[] stairs = candidates.get(this.random.nextInt(candidates.size()));
        int sx = stairs[0];
        int sy = stairs[1];
        int room = second.get(sx, sy);
        second.set(sx, sy, room | STAIRS);
        Dir along = this.otherHalf(sx, sy, 1, room & ID);
        int lx = sx + along.dx;
        int ly = sy + along.dz;
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                if (!this.base.house(x, y)) {
                    this.third.set(x, y, OUTSIDE);
                } else if (x == sx && y == sy) {
                    this.third.set(x, y, START);
                } else if (x == lx && y == ly) {
                    this.third.set(x, y, START);
                    this.rooms[2].set(x, y, LANDING);
                }
            }
        }
        List<Dir> ways = new ArrayList<>();
        for (Dir d : Dir.HORIZONTAL) if (this.third.get(lx + d.dx, ly + d.dz) == CLEAR) ways.add(d);
        if (ways.isEmpty()) {
            this.third.fill(0, 0, GRID, GRID, OUTSIDE);
            second.set(sx, sy, room);
            return;
        }
        Dir way = ways.get(this.random.nextInt(ways.size()));
        this.corridor(this.third, lx + way.dx, ly + way.dz, way, 4);
        while (smooth(this.third));
    }

    /** Joins the cells of rooms into rooms of one, two or four cells and gives them a door to a corridor. */
    private void findRooms(Grid from, Grid to) {
        List<int[]> cells = new ArrayList<>();
        for (int y = 0; y < GRID; y++)
            for (int x = 0; x < GRID; x++) if (from.get(x, y) == ROOM) cells.add(new int[] { x, y });
        Rotation.shuffle(cells, this.random);
        int id = 10;
        for (int[] cell : cells) {
            int x = cell[0];
            int y = cell[1];
            if (to.get(x, y) != CLEAR) continue;
            int x0 = x;
            int x1 = x;
            int y0 = y;
            int y1 = y;
            int size = ONE;
            if (free(from, to, x + 1, y) && free(from, to, x, y + 1) && free(from, to, x + 1, y + 1)) {
                x1++;
                y1++;
                size = FOUR;
            } else if (free(from, to, x - 1, y) && free(from, to, x, y + 1) && free(from, to, x - 1, y + 1)) {
                x0--;
                y1++;
                size = FOUR;
            } else if (free(from, to, x - 1, y) && free(from, to, x, y - 1) && free(from, to, x - 1, y - 1)) {
                x0--;
                y0--;
                size = FOUR;
            } else if (free(from, to, x + 1, y)) {
                x1++;
                size = TWO;
            } else if (free(from, to, x, y + 1)) {
                y1++;
                size = TWO;
            } else if (free(from, to, x - 1, y)) {
                x0--;
                size = TWO;
            } else if (free(from, to, x, y - 1)) {
                y0--;
                size = TWO;
            }
            int dx = this.random.nextBoolean() ? x0 : x1;
            int dy = this.random.nextBoolean() ? y0 : y1;
            int door = DOOR;
            // the drawn corner, the opposite one, then the two others
            if (!from.touches(dx, dy, CORRIDOR)) {
                dx = x0 + x1 - dx;
                dy = y0 + y1 - dy;
                if (!from.touches(dx, dy, CORRIDOR)) {
                    dy = y0 + y1 - dy;
                    if (!from.touches(dx, dy, CORRIDOR)) {
                        dx = x0 + x1 - dx;
                        dy = y0 + y1 - dy;
                        if (!from.touches(dx, dy, CORRIDOR)) {
                            door = 0;
                            dx = x0;
                            dy = y0;
                        }
                    }
                }
            }
            for (int ry = y0; ry <= y1; ry++) for (int rx = x0; rx <= x1; rx++)
                to.set(rx, ry, size | id | (rx == dx && ry == dy ? ORIGIN | door : 0));
            id++;
        }
    }

    private static boolean free(Grid from, Grid to, int x, int y) {
        return to.get(x, y) == CLEAR && from.get(x, y) == ROOM;
    }

    private boolean isRoom(int x, int y, int floor, int id) {
        return (this.rooms[floor].get(x, y) & ID) == id;
    }

    /** Direction from one half of a room of two cells to the other. */
    private Dir otherHalf(int x, int y, int floor, int id) {
        for (Dir d : Dir.HORIZONTAL) if (this.isRoom(x + d.dx, y + d.dz, floor, id)) return d;
        return null;
    }

    // the pieces

    private void add(String name, int x, int y, int z, Rotation rotation, Mirror mirror) {
        this.pieces.add(new MansionPiece(this.data, name, x, y, z, rotation, mirror));
    }

    /**
     * Adds a piece at a cell of the grid.
     *
     * @param up    height above the ground of the mansion
     * @param east  blocks from the corner of the cell, before the mansion is rotated
     * @param south blocks from the corner of the cell, before the mansion is rotated
     */
    private void add(String name, int cellX, int cellY, int up, int east, int south, Rotation rotation, Mirror mirror) {
        Dir e = this.rotation.rotate(Dir.EAST);
        Dir s = this.rotation.rotate(Dir.SOUTH);
        int toEast = (cellX - (ENTRANCE_X + 1)) * CELL + east;
        int toSouth = CELL + (cellY - (ENTRANCE_Y + 1)) * CELL + south;
        this.add(
            name,
            this.x + e.dx * toEast + s.dx * toSouth,
            this.y + up,
            this.z + e.dz * toEast + s.dz * toSouth,
            this.rotation.then(rotation),
            mirror);
    }

    private void add(String name, int cellX, int cellY, int up, int east, int south, Rotation rotation) {
        this.add(name, cellX, cellY, up, east, south, rotation, Mirror.NONE);
    }

    private void build() {
        Walk first = new Walk(this.x, this.y, this.z, this.rotation, "wall_flat");
        Walk entrance = new Walk(this.x, this.y, this.z, this.rotation, "");
        entrance.go(-9, 0);
        this.add("entrance", entrance.x, entrance.y, entrance.z, this.rotation, Mirror.NONE);
        first.go(0, 16);
        Walk second = new Walk(first.x, first.y + 8, first.z, this.rotation, "wall_window");
        int startX = ENTRANCE_X + 1;
        int startY = ENTRANCE_Y + 1;
        this.outerWalls(first, this.base, startX, startY, startX, ENTRANCE_Y);
        this.outerWalls(second, this.base, startX, startY, startX, ENTRANCE_Y);
        this.thirdFloorWalls(new Walk(first.x, first.y + 19, first.z, first.rotation, "wall_window"));
        this.roof(16, this.base, this.third);
        this.roof(27, this.third, null);
        for (int floor = 0; floor < 3; floor++) {
            this.corridors(floor);
            this.roomsOf(floor);
        }
    }

    private void thirdFloorWalls(Walk walk) {
        for (int y = 0; y < GRID; y++) {
            for (int x = GRID - 1; x >= 0; x--) {
                if (!this.third.house(x, y)) continue;
                Dir s = this.rotation.rotate(Dir.SOUTH);
                Dir e = this.rotation.rotate(Dir.EAST);
                int south = CELL + (y - (ENTRANCE_Y + 1)) * CELL;
                int east = (x - (ENTRANCE_X + 1)) * CELL;
                walk.x += s.dx * south + e.dx * east;
                walk.z += s.dz * south + e.dz * east;
                this.wall(walk);
                this.outerWalls(walk, this.third, x, y, x, y);
                return;
            }
        }
    }

    /** Walks around a floor with the house on the right hand, from a cell until it is back at the end cell. */
    private void outerWalls(Walk walk, Grid g, int startX, int startY, int endX, int endY) {
        int cx = startX;
        int cy = startY;
        Dir heading = Dir.SOUTH;
        do {
            Dir left = heading.counterClockwise();
            if (!g.house(cx + heading.dx, cy + heading.dz)) {
                walk.go(0, -1);
                this.add("wall_corner", walk.x, walk.y, walk.z, walk.rotation, Mirror.NONE);
                walk.go(6, -7);
                walk.rotation = walk.rotation.then(Rotation.CLOCKWISE_90);
                heading = heading.clockwise();
                if (cx != endX || cy != endY || heading != Dir.SOUTH) this.wall(walk);
            } else if (g.house(cx + heading.dx + left.dx, cy + heading.dz + left.dz)) {
                walk.go(8, 6);
                walk.rotation = walk.rotation.then(Rotation.COUNTERCLOCKWISE_90);
                cx += heading.dx;
                cy += heading.dz;
                heading = left;
            } else {
                cx += heading.dx;
                cy += heading.dz;
                if (cx != endX || cy != endY || heading != Dir.SOUTH) this.wall(walk);
            }
        } while (cx != endX || cy != endY || heading != Dir.SOUTH);
    }

    private void wall(Walk walk) {
        Dir e = walk.rotation.rotate(Dir.EAST);
        this.add(walk.wall, walk.x + e.dx * 7, walk.y, walk.z + e.dz * 7, walk.rotation, Mirror.NONE);
        walk.go(0, CELL);
    }

    private void roof(int up, Grid g, Grid above) {
        Rotation none = Rotation.NONE;
        Rotation cw = Rotation.CLOCKWISE_90;
        Rotation half = Rotation.CLOCKWISE_180;
        Rotation ccw = Rotation.COUNTERCLOCKWISE_90;
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                if (!g.house(x, y) || above != null && above.house(x, y)) continue;
                this.add("roof", x, y, up + 3, 0, 0, none);
                if (!g.house(x + 1, y)) this.add("roof_front", x, y, up, 6, 0, none);
                if (!g.house(x - 1, y)) this.add("roof_front", x, y, up, 0, 7, half);
                if (!g.house(x, y - 1)) this.add("roof_front", x, y, up, -1, 0, ccw);
                if (!g.house(x, y + 1)) this.add("roof_front", x, y, up, 6, 6, cw);
            }
        }
        for (int y = 0; above != null && y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                if (!g.house(x, y) || !above.house(x, y)) continue;
                boolean east = !g.house(x + 1, y);
                boolean west = !g.house(x - 1, y);
                boolean north = !g.house(x, y - 1);
                boolean south = !g.house(x, y + 1);
                if (east) this.add("small_wall", x, y, up, 7, 0, none);
                if (west) this.add("small_wall", x, y, up, -1, 6, half);
                if (north) this.add("small_wall", x, y, up, 0, -1, ccw);
                if (south) this.add("small_wall", x, y, up, 6, 7, cw);
                if (east && north) this.add("small_wall_corner", x, y, up, 7, -2, none);
                if (east && south) this.add("small_wall_corner", x, y, up, 8, 7, cw);
                if (west && north) this.add("small_wall_corner", x, y, up, -2, -1, ccw);
                if (west && south) this.add("small_wall_corner", x, y, up, -1, 8, half);
            }
        }
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                if (!g.house(x, y) || above != null && above.house(x, y)) continue;
                if (!g.house(x + 1, y)) {
                    if (!g.house(x, y + 1)) this.add("roof_corner", x, y, up, 6, 6, none);
                    else if (g.house(x + 1, y + 1)) this.add("roof_inner_corner", x, y, up, 6, 5, none);
                    if (!g.house(x, y - 1)) this.add("roof_corner", x, y, up, 6, 0, ccw);
                    else if (g.house(x + 1, y - 1)) this.add("roof_inner_corner", x, y, up, 9, -2, cw);
                }
                if (!g.house(x - 1, y)) {
                    if (!g.house(x, y + 1)) this.add("roof_corner", x, y, up, 0, 6, cw);
                    else if (g.house(x - 1, y + 1)) this.add("roof_inner_corner", x, y, up, -3, 8, ccw);
                    if (!g.house(x, y - 1)) this.add("roof_corner", x, y, up, 0, 0, half);
                    else if (g.house(x - 1, y - 1)) this.add("roof_inner_corner", x, y, up, 0, 1, half);
                }
            }
        }
    }

    private static int height(int floor) {
        return floor == 2 ? 19 : 8 * floor;
    }

    private void corridors(int floor) {
        Grid g = floor == 2 ? this.third : this.base;
        Grid r = this.rooms[floor];
        int up = height(floor);
        String level = floor == 0 ? "1" : "2";
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                if (g.get(x, y) != CORRIDOR) continue;
                this.add("corridor_floor", x, y, up, 0, 0, Rotation.NONE);
                if (carpet(g, r, x, y - 1)) this.add("carpet_north", x, y, up + 1, 1, 0, Rotation.NONE);
                if (carpet(g, r, x + 1, y)) this.add("carpet_east", x, y, up + 1, 5, 1, Rotation.NONE);
                if (carpet(g, r, x, y + 1)) this.add("carpet_south_" + level, x, y, up, -1, 5, Rotation.NONE);
                if (carpet(g, r, x - 1, y)) this.add("carpet_west_" + level, x, y, up, -1, -1, Rotation.NONE);
            }
        }
    }

    private static boolean carpet(Grid g, Grid r, int x, int y) {
        return g.get(x, y) == CORRIDOR || (r.get(x, y) & LANDING) == LANDING;
    }

    private void roomsOf(int floor) {
        Grid g = floor == 2 ? this.third : this.base;
        int up = height(floor);
        String wall = floor == 0 ? "indoors_wall_1" : "indoors_wall_2";
        String door = floor == 0 ? "indoors_door_1" : "indoors_door_2";
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                boolean start = floor == 2 && g.get(x, y) == START;
                if (g.get(x, y) != ROOM && !start) continue;
                int room = this.rooms[floor].get(x, y);
                int id = room & ID;
                start = start && (room & LANDING) == LANDING;
                List<Dir> doors = new ArrayList<>();
                if ((room & DOOR) == DOOR)
                    for (Dir d : Dir.HORIZONTAL) if (g.get(x + d.dx, y + d.dz) == CORRIDOR) doors.add(d);
                Dir entry = null;
                if (!doors.isEmpty()) entry = doors.get(this.random.nextInt(doors.size()));
                else if ((room & ORIGIN) == ORIGIN) entry = Dir.UP;
                if (g.house(x - 1, y) && !this.isRoom(x - 1, y, floor, id))
                    this.add(entry == Dir.WEST ? door : wall, x, y, up, -1, 0, Rotation.NONE);
                if (g.get(x + 1, y) == CORRIDOR && !start)
                    this.add(entry == Dir.EAST ? door : wall, x, y, up, 7, 0, Rotation.NONE);
                if (g.house(x, y + 1) && !this.isRoom(x, y + 1, floor, id))
                    this.add(entry == Dir.SOUTH ? door : wall, x, y, up, 6, 7, Rotation.CLOCKWISE_90);
                if (g.get(x, y - 1) == CORRIDOR && !start)
                    this.add(entry == Dir.NORTH ? door : wall, x, y, up, 6, -1, Rotation.CLOCKWISE_90);
                int size = room & SIZE;
                if (size == ONE) {
                    this.room1(x, y, up, floor, entry);
                } else if (size == TWO && entry != null) {
                    this.room2(x, y, up, floor, this.otherHalf(x, y, floor, id), entry, (room & STAIRS) == STAIRS);
                } else if (size == FOUR && entry == Dir.UP) {
                    this.add("2x2_s1", x, y, up, 0, 0, Rotation.NONE);
                } else if (size == FOUR && entry != null) {
                    Dir side = entry.clockwise();
                    if (!this.isRoom(x + side.dx, y + side.dz, floor, id)) side = side.opposite();
                    this.room4(x, y, up, floor, side, entry);
                }
            }
        }
    }

    private String draw(String prefix, int count) {
        return prefix + (this.random.nextInt(count) + 1);
    }

    private void room1(int x, int y, int up, int floor, Dir entry) {
        String name = this.draw(floor == 0 ? "1x1_a" : "1x1_b", 5);
        if (entry == Dir.EAST) {
            this.add(name, x, y, up, 0, 0, Rotation.NONE);
        } else if (entry == Dir.NORTH) {
            this.add(name, x, y, up, 0, 6, Rotation.COUNTERCLOCKWISE_90);
        } else if (entry == Dir.WEST) {
            this.add(name, x, y, up, 6, 6, Rotation.CLOCKWISE_180);
        } else if (entry == Dir.SOUTH) {
            this.add(name, x, y, up, 6, 0, Rotation.CLOCKWISE_90);
        } else {
            this.add(this.draw("1x1_as", 4), x, y, up, 0, 0, Rotation.NONE);
        }
    }

    /** @param along direction to the other half of the room */
    private void room2(int x, int y, int up, int floor, Dir along, Dir entry, boolean stairs) {
        Rotation none = Rotation.NONE;
        Rotation cw = Rotation.CLOCKWISE_90;
        Rotation half = Rotation.CLOCKWISE_180;
        Rotation ccw = Rotation.COUNTERCLOCKWISE_90;
        if (along == null) return;
        if (entry == Dir.UP) {
            if (along != Dir.EAST && along != Dir.SOUTH) return;
            String name = floor == 0 ? this.draw("1x2_s", 2) : this.draw("1x2_se", 1);
            this.add(name, x, y, up, along == Dir.EAST ? 14 : 0, 0, along == Dir.EAST ? cw : none);
            return;
        }
        if (entry == along) return;
        if (entry == along.opposite()) {
            String name = floor == 0 ? this.draw("1x2_b", 5) : stairs ? "1x2_d_stairs" : this.draw("1x2_d", 5);
            switch (entry) {
                case SOUTH:
                    this.add(name, x, y, up, 0, -8, none);
                    break;
                case NORTH:
                    this.add(name, x, y, up, 6, 14, half);
                    break;
                case WEST:
                    this.add(name, x, y, up, 14, 0, cw);
                    break;
                default:
                    this.add(name, x, y, up, -8, 6, ccw);
            }
            return;
        }
        String name = floor == 0 ? this.draw("1x2_a", 9) : stairs ? "1x2_c_stairs" : this.draw("1x2_c", 4);
        if (entry == Dir.EAST && along == Dir.SOUTH) {
            this.add(name, x, y, up, 0, 0, none);
        } else if (entry == Dir.EAST) {
            this.add(name, x, y, up, 0, 6, none, Mirror.LEFT_RIGHT);
        } else if (entry == Dir.WEST && along == Dir.NORTH) {
            this.add(name, x, y, up, 6, 6, half);
        } else if (entry == Dir.WEST) {
            this.add(name, x, y, up, 6, 0, none, Mirror.FRONT_BACK);
        } else if (entry == Dir.SOUTH && along == Dir.EAST) {
            this.add(name, x, y, up, 0, 0, cw, Mirror.LEFT_RIGHT);
        } else if (entry == Dir.SOUTH) {
            this.add(name, x, y, up, 6, 0, cw);
        } else if (along == Dir.WEST) {
            this.add(name, x, y, up, 6, 6, cw, Mirror.FRONT_BACK);
        } else {
            this.add(name, x, y, up, 0, 6, ccw);
        }
    }

    /** @param side direction from the door to the wider part of the room */
    private void room4(int x, int y, int up, int floor, Dir side, Dir entry) {
        String name = this.draw(floor == 0 ? "2x2_a" : "2x2_b", floor == 0 ? 4 : 5);
        switch (entry) {
            case EAST:
                if (side == Dir.SOUTH) this.add(name, x, y, up, -8, 0, Rotation.NONE);
                else this.add(name, x, y, up, -8, 6, Rotation.NONE, Mirror.LEFT_RIGHT);
                break;
            case NORTH:
                if (side == Dir.EAST) this.add(name, x, y, up, 0, 14, Rotation.COUNTERCLOCKWISE_90);
                else this.add(name, x, y, up, 6, 14, Rotation.COUNTERCLOCKWISE_90, Mirror.LEFT_RIGHT);
                break;
            case SOUTH:
                if (side == Dir.WEST) this.add(name, x, y, up, 6, -8, Rotation.CLOCKWISE_90);
                else this.add(name, x, y, up, 0, -8, Rotation.CLOCKWISE_90, Mirror.LEFT_RIGHT);
                break;
            default:
                if (side == Dir.NORTH) this.add(name, x, y, up, 14, 6, Rotation.CLOCKWISE_180);
                else this.add(name, x, y, up, 14, 0, Rotation.NONE, Mirror.FRONT_BACK);
        }
    }
}
