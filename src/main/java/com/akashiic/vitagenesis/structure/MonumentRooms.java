package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The rooms of an ocean monument: three floors of cells that are joined at random, always with a way to the entrance.
 */
final class MonumentRooms {

    /** Sides of a cell. North is further into the building here. */
    static final int DOWN = 0;
    static final int UP = 1;
    static final int NORTH = 2;
    static final int SOUTH = 3;
    static final int WEST = 4;
    static final int EAST = 5;

    private static final int WIDTH = 5;
    private static final int DEPTH = 4;
    private static final int FLOORS = 3;
    private static final int CLOSED = 2;
    private static final int TRIES = 5;

    static final class Cell {

        final int x;
        final int floor;
        final int z;
        /** The roof and the wings, which are no cells, but ways out. */
        final boolean outside;
        final Cell[] next = new Cell[6];
        final boolean[] open = new boolean[6];
        boolean used;
        private int scan;

        private Cell(int x, int floor, int z, boolean outside) {
            this.x = x;
            this.floor = floor;
            this.z = z;
            this.outside = outside;
            this.used = outside;
        }

        private void join(int side, Cell other) {
            this.next[side] = other;
            other.next[side ^ 1] = this;
        }

        private void openAll() {
            for (int i = 0; i < 6; i++) this.open[i] = this.next[i] != null;
        }

        private void set(int side, boolean open) {
            this.open[side] = open;
            this.next[side].open[side ^ 1] = open;
        }

        private boolean reaches(Cell entrance, int scan) {
            if (this == entrance) return true;
            this.scan = scan;
            for (int i = 0; i < 6; i++)
                if (this.open[i] && this.next[i].scan != scan && this.next[i].reaches(entrance, scan)) return true;
            return false;
        }

        /** Whether the room could go on to a side. */
        boolean free(int side) {
            return this.open[side] && !this.next[side].used;
        }

        boolean top() {
            return this.next[UP] == null;
        }

        int openings() {
            int n = 0;
            for (boolean b : this.open) if (b) n++;
            return n;
        }
    }

    final Cell entrance;
    final Cell core;
    /** In the order in which they become rooms. */
    final List<Cell> cells = new ArrayList<>();

    MonumentRooms(Random random) {
        Cell[][][] grid = new Cell[FLOORS][DEPTH][WIDTH];
        for (int floor = 0; floor < FLOORS; floor++) for (int z = 0; z < DEPTH; z++) for (int x = 0; x < WIDTH; x++) {
            if (floor == 2 && (x == 0 || x == WIDTH - 1 || z > 1)) continue;
            Cell cell = grid[floor][z][x] = new Cell(x, floor, z, false);
            this.cells.add(cell);
            if (x > 0 && grid[floor][z][x - 1] != null) cell.join(WEST, grid[floor][z][x - 1]);
            if (z > 0) cell.join(SOUTH, grid[floor][z - 1][x]);
            if (floor > 0) cell.join(DOWN, grid[floor - 1][z][x]);
        }
        Cell roof = new Cell(0, 0, 0, true);
        Cell left = new Cell(0, 0, 0, true);
        Cell right = new Cell(0, 0, 0, true);
        grid[2][0][2].join(UP, roof);
        grid[1][0][0].join(SOUTH, left);
        grid[1][0][WIDTH - 1].join(SOUTH, right);
        this.entrance = grid[0][0][2];
        this.core = grid[0][2][random.nextInt(WIDTH - 1)];
        for (int floor = 0; floor < 2; floor++)
            for (int z = 2; z < DEPTH; z++) for (int x = 0; x < 2; x++) grid[floor][z][this.core.x + x].used = true;
        for (Cell cell : this.cells) cell.openAll();
        roof.openAll();
        for (int i = this.cells.size(); i > 1; i--) {
            int other = random.nextInt(i);
            this.cells.set(i - 1, this.cells.set(other, this.cells.get(i - 1)));
        }
        int scan = 1;
        for (Cell cell : this.cells) {
            int closed = 0;
            for (int i = 0; i < TRIES && closed < CLOSED; i++) {
                int side = random.nextInt(6);
                if (!cell.open[side]) continue;
                cell.set(side, false);
                if (cell.reaches(this.entrance, scan++) && cell.next[side].reaches(this.entrance, scan++)) closed++;
                else cell.set(side, true);
            }
        }
        this.entrance.used = true;
    }
}
