package com.akashiic.vitagenesis.feature;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The sculk patches of 26.4: charges walk over sculk and sculk veins from an origin, turn the blocks behind the veins
 * into sculk and grow sensors and shriekers ({@code SculkSpreader} as world generation uses it). Directions are indices
 * of ForgeDirection.
 */
final class SculkSpread {

    /** The blocks around a patch. Writes that are out of reach are ignored. */
    interface Grid {

        /** Neither of the others. */
        int OTHER = 0;
        int AIR = 1;
        int VEIN = 2;
        int SCULK = 3;
        int CATALYST = 4;
        int GROWTH = 5;
        /** Turns into sculk. */
        int ROCK = 6;
        /** Turns into sculk, but does not draw charges: the bricks of ancient cities. */
        int BRICK = 7;

        int kind(int x, int y, int z);

        /** Sculk veins keep off sculk and go round no edge that a block fills. Glow lichen does not care. */
        default boolean isSculk() {
            return true;
        }

        /** Whether the side of the block that points to the direction is a whole face. */
        boolean sturdy(int x, int y, int z, int direction);

        /** Bits {@code 1 << direction} of the blocks that a vein lies on. */
        int faces(int x, int y, int z);

        /** Puts a vein there, or air if it has no faces. */
        void vein(int x, int y, int z, int faces);

        void sculk(int x, int y, int z);

        void sensor(int x, int y, int z);

        void shrieker(int x, int y, int z);
    }

    private static final int CHARGES = 10;
    private static final int CHARGE = 32;
    private static final int ATTEMPTS = 64;
    private static final int GROWTH_COST = 50;
    private static final int NO_GROWTH_RADIUS = 1;
    private static final int CHARGE_DECAY = 5;
    private static final int ADDITIONAL_DECAY = 10;
    private static final int SHRIEKER_RATE = 11;
    private static final int MAX_DISTANCE_SQ = 144;
    private static final int MAX_GROWTHS = 2;
    /** No faces are known yet; 0: there are none. */
    private static final int UNKNOWN = -1;
    private static final int[][] NEIGHBOURS = new int[18][];

    static {
        int n = 0;
        for (int z = -1; z <= 1; z++) for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
            int distance = Math.abs(x) + Math.abs(y) + Math.abs(z);
            if (distance == 1 || distance == 2) NEIGHBOURS[n++] = new int[] { x, y, z };
        }
    }

    private static final class Cursor {

        int x;
        int y;
        int z;
        int charge = CHARGE;
        int updateDelay;
        int decayDelay = 1;
        int facings = UNKNOWN;
    }

    private final Grid grid;
    private final Random random;
    private final int originX;
    private final int originY;
    private final int originZ;

    private SculkSpread(Grid grid, Random random, int x, int y, int z) {
        this.grid = grid;
        this.random = random;
        this.originX = x;
        this.originY = y;
        this.originZ = z;
    }

    /** @return false if no patch can start there */
    static boolean patch(Grid grid, Random random, int x, int y, int z) {
        int start = grid.kind(x, y, z);
        if (start != Grid.VEIN && start != Grid.SCULK) {
            if (start != Grid.AIR) return false;
            boolean wall = false;
            for (int d = 0; d < 6 && !wall; d++)
                wall = grid.sturdy(x + Geode.DX[d], y + Geode.DY[d], z + Geode.DZ[d], d ^ 1);
            if (!wall) return false;
        }
        new SculkSpread(grid, random, x, y, z).run();
        return true;
    }

    /** A new vein spreads once from its face, in the first direction that works. */
    static void spreadOnce(Grid grid, Random random, int x, int y, int z, int face) {
        SculkSpread s = new SculkSpread(grid, random, x, y, z);
        for (int to : s.shuffled()) if (to >> 1 != face >> 1 && s.spread(x, y, z, face, to, false)) return;
    }

    /** @return whether a vein could spread from one of its faces towards a direction */
    static boolean spreadTo(Grid grid, Random random, int x, int y, int z, int face, int to) {
        return new SculkSpread(grid, random, x, y, z).spread(x, y, z, face, to, false);
    }

    private void run() {
        List<Cursor> cursors = new ArrayList<>();
        for (int i = 0; i < CHARGES; i++) {
            Cursor c = new Cursor();
            c.x = this.originX;
            c.y = this.originY;
            c.z = this.originZ;
            cursors.add(c);
        }
        for (int i = 0; i < ATTEMPTS && !cursors.isEmpty(); i++) {
            for (Cursor c : cursors) this.update(c);
            cursors.removeIf(c -> c.charge <= 0);
        }
    }

    private void update(Cursor c) {
        if (c.updateDelay > 0) {
            c.updateDelay--;
            return;
        }
        int kind = this.grid.kind(c.x, c.y, c.z);
        if (this.spreadVein(c, kind) && kind != Grid.SCULK) kind = this.grid.kind(c.x, c.y, c.z);
        // the game goes on with these faces, whatever the charge grows here
        int faces = kind == Grid.VEIN ? this.grid.faces(c.x, c.y, c.z) : 0;
        c.charge = this.use(c, kind);
        if (c.charge <= 0) {
            this.discharged(kind, c.x, c.y, c.z, faces);
            return;
        }
        int[] to = this.movement(c);
        this.discharged(kind, c.x, c.y, c.z, faces);
        if (to == null) {
            c.charge = 0;
            return;
        }
        c.x = to[0];
        c.y = to[1];
        c.z = to[2];
        int there = this.grid.kind(c.x, c.y, c.z);
        if (there == Grid.VEIN) c.facings = this.grid.faces(c.x, c.y, c.z);
        else if (there == Grid.SCULK) c.facings = 0;
        c.decayDelay = kind == Grid.VEIN || kind == Grid.SCULK ? 1 : Math.max(c.decayDelay - 1, 0);
        c.updateDelay = 1;
    }

    private boolean spreadVein(Cursor c, int kind) {
        if (kind == Grid.VEIN || kind == Grid.SCULK || c.facings == 0)
            return this.spreadAll(kind, c.x, c.y, c.z, false);
        if (c.facings == UNKNOWN) return this.spreadAll(kind, c.x, c.y, c.z, true);
        if (kind != Grid.AIR) return false;
        int faces = 0;
        for (int d = 0; d < 6; d++) if ((c.facings & 1 << d) != 0 && this.canAttach(c.x, c.y, c.z, d)) faces |= 1 << d;
        if (faces == 0) return false;
        this.grid.vein(c.x, c.y, c.z, faces);
        return true;
    }

    /** What is left of the charge after the block used it. */
    private int use(Cursor c, int kind) {
        if (kind == Grid.VEIN) {
            if (this.placeSculk(c.x, c.y, c.z)) return c.charge - 1;
            return this.random.nextInt(CHARGE_DECAY) == 0 ? c.charge / 2 : c.charge;
        }
        if (kind != Grid.SCULK) return c.decayDelay > 0 ? c.charge : 0;
        if (this.random.nextInt(CHARGE_DECAY) != 0) return c.charge;
        double distance = Math
            .sqrt(square(c.x - this.originX) + square(c.y - this.originY) + square(c.z - this.originZ));
        boolean close = distance < NO_GROWTH_RADIUS;
        if (!close && this.canGrow(c.x, c.y, c.z)) {
            if (this.random.nextInt(GROWTH_COST) < c.charge) {
                if (this.random.nextInt(SHRIEKER_RATE) == 0) this.grid.shrieker(c.x, c.y + 1, c.z);
                else this.grid.sensor(c.x, c.y + 1, c.z);
            }
            return Math.max(0, c.charge - GROWTH_COST);
        }
        if (this.random.nextInt(ADDITIONAL_DECAY) != 0) return c.charge;
        if (close) return c.charge - 1;
        float outer = (float) distance - NO_GROWTH_RADIUS;
        float factor = Math.min(1.0F, outer * outer / ((24 - NO_GROWTH_RADIUS) * (24 - NO_GROWTH_RADIUS)));
        return c.charge - Math.max(1, (int) (c.charge * factor * 0.5F));
    }

    private static double square(double d) {
        return d * d;
    }

    private boolean canGrow(int x, int y, int z) {
        if (this.grid.kind(x, y + 1, z) != Grid.AIR) return false;
        int growths = 0;
        for (int gx = x - 4; gx <= x + 4; gx++)
            for (int gy = y; gy <= y + 2; gy++) for (int gz = z - 4; gz <= z + 4; gz++)
                if (this.grid.kind(gx, gy, gz) == Grid.GROWTH && ++growths > MAX_GROWTHS) return false;
        return true;
    }

    /** A vein turns one block behind it into sculk. */
    private boolean placeSculk(int x, int y, int z) {
        int faces = this.grid.faces(x, y, z);
        for (int d : this.shuffled()) {
            if ((faces & 1 << d) == 0) continue;
            int sx = x + Geode.DX[d];
            int sy = y + Geode.DY[d];
            int sz = z + Geode.DZ[d];
            int support = this.grid.kind(sx, sy, sz);
            if (support != Grid.ROCK && support != Grid.BRICK) continue;
            this.grid.sculk(sx, sy, sz);
            // out of reach
            if (this.grid.kind(sx, sy, sz) != Grid.SCULK) continue;
            this.spreadAll(Grid.SCULK, sx, sy, sz, false);
            for (int side = 0; side < 6; side++) {
                if (side == (d ^ 1)) continue;
                int vx = sx + Geode.DX[side];
                int vy = sy + Geode.DY[side];
                int vz = sz + Geode.DZ[side];
                if (this.grid.kind(vx, vy, vz) == Grid.VEIN)
                    this.discharged(Grid.VEIN, vx, vy, vz, this.grid.faces(vx, vy, vz));
            }
            return true;
        }
        return false;
    }

    /** A vein with these faces lets go of the blocks that are sculk now. */
    private void discharged(int kind, int x, int y, int z, int faces) {
        if (kind != Grid.VEIN) return;
        int left = faces;
        for (int d = 0; d < 6; d++)
            if (this.grid.kind(x + Geode.DX[d], y + Geode.DY[d], z + Geode.DZ[d]) == Grid.SCULK) left &= ~(1 << d);
        int there = this.grid.kind(x, y, z);
        if (there == Grid.VEIN ? left != this.grid.faces(x, y, z) : left != 0 && there == Grid.AIR)
            this.grid.vein(x, y, z, left);
    }

    /** {@code MultifaceSpreader.spreadAll}. */
    private boolean spreadAll(int kind, int x, int y, int z, boolean sameBlock) {
        boolean vein = kind == Grid.VEIN;
        int faces = vein ? this.grid.faces(x, y, z) : 0;
        boolean spread = false;
        for (int from = 0; from < 6; from++) {
            if (vein && (faces & 1 << from) == 0) continue;
            for (int to = 0; to < 6; to++) {
                if (to >> 1 == from >> 1 || vein && (faces & 1 << to) != 0) continue;
                spread |= this.spread(x, y, z, from, to, sameBlock);
            }
        }
        return spread;
    }

    private boolean spread(int x, int y, int z, int from, int to, boolean sameBlock) {
        if (this.grow(x, y, z, x, y, z, to)) return true;
        if (sameBlock) return false;
        int px = x + Geode.DX[to];
        int py = y + Geode.DY[to];
        int pz = z + Geode.DZ[to];
        return this.grow(x, y, z, px, py, pz, from)
            || this.grow(x, y, z, px + Geode.DX[from], py + Geode.DY[from], pz + Geode.DZ[from], to ^ 1);
    }

    private boolean grow(int sx, int sy, int sz, int x, int y, int z, int face) {
        int existing = this.grid.kind(x, y, z);
        if (existing != Grid.AIR && existing != Grid.VEIN) return false;
        int faces = existing == Grid.VEIN ? this.grid.faces(x, y, z) : 0;
        if ((faces & 1 << face) != 0 || !this.canAttach(x, y, z, face)) return false;
        int against = this.grid.kind(x + Geode.DX[face], y + Geode.DY[face], z + Geode.DZ[face]);
        if (this.grid.isSculk() && (against == Grid.SCULK || against == Grid.CATALYST)) return false;
        if (this.grid.isSculk() && Math.abs(x - sx) + Math.abs(y - sy) + Math.abs(z - sz) == 2) {
            int back = face ^ 1;
            if (this.grid.sturdy(sx + Geode.DX[back], sy + Geode.DY[back], sz + Geode.DZ[back], face)) return false;
        }
        this.grid.vein(x, y, z, faces | 1 << face);
        return this.grid.kind(x, y, z) == Grid.VEIN;
    }

    private boolean canAttach(int x, int y, int z, int face) {
        return this.grid.sturdy(x + Geode.DX[face], y + Geode.DY[face], z + Geode.DZ[face], face ^ 1);
    }

    /** The next block of a charge: sculk or a vein, best one with something behind it to turn into sculk. */
    private int[] movement(Cursor c) {
        int[] best = null;
        int[][] order = NEIGHBOURS.clone();
        for (int i = order.length - 1; i > 0; i--) {
            int j = this.random.nextInt(i + 1);
            int[] t = order[i];
            order[i] = order[j];
            order[j] = t;
        }
        for (int[] offset : order) {
            int x = c.x + offset[0];
            int y = c.y + offset[1];
            int z = c.z + offset[2];
            int dx = x - this.originX;
            int dz = z - this.originZ;
            if (dx * dx + dz * dz > MAX_DISTANCE_SQ) continue;
            int kind = this.grid.kind(x, y, z);
            if (kind != Grid.VEIN && kind != Grid.SCULK || !this.unobstructed(c, offset)) continue;
            best = new int[] { x, y, z };
            if (kind == Grid.VEIN && this.hasRockBehind(x, y, z)) break;
        }
        return best;
    }

    private boolean hasRockBehind(int x, int y, int z) {
        int faces = this.grid.faces(x, y, z);
        for (int d = 0; d < 6; d++)
            if ((faces & 1 << d) != 0 && this.grid.kind(x + Geode.DX[d], y + Geode.DY[d], z + Geode.DZ[d]) == Grid.ROCK)
                return true;
        return false;
    }

    /** A step over an edge needs one of the two blocks beside it to be open. */
    private boolean unobstructed(Cursor c, int[] offset) {
        if (Math.abs(offset[0]) + Math.abs(offset[1]) + Math.abs(offset[2]) == 1) return true;
        return offset[1] != 0 && this.open(c, offset[1] < 0 ? 0 : 1)
            || offset[2] != 0 && this.open(c, offset[2] < 0 ? 2 : 3)
            || offset[0] != 0 && this.open(c, offset[0] < 0 ? 4 : 5);
    }

    private boolean open(Cursor c, int d) {
        return !this.grid.sturdy(c.x + Geode.DX[d], c.y + Geode.DY[d], c.z + Geode.DZ[d], d ^ 1);
    }

    private int[] shuffled() {
        int[] out = { 0, 1, 2, 3, 4, 5 };
        for (int i = 5; i > 0; i--) {
            int j = this.random.nextInt(i + 1);
            int t = out[i];
            out[i] = out[j];
            out[j] = t;
        }
        return out;
    }
}
