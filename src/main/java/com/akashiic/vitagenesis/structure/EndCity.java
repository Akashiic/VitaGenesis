package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Plans an end city: towers that grow out of towers, with bridges between them and at most one ship. */
final class EndCity {

    private static final int MIN_Y = 60;
    private static final int MAX_DEPTH = 8;
    /** The depth at which a tower without bridges gets a roof instead of a thicker tower. */
    private static final int LAST_TOWER = 7;
    private static final int SHIP_ONE_OF = 10;
    private static final int BRIDGE = -1;

    /** A bridge that may leave a tower: turned against it, and from which of its blocks. */
    private static final class Exit {

        final Rotation rotation;
        final int x;
        final int y;
        final int z;

        Exit(Rotation rotation, int x, int y, int z) {
            this.rotation = rotation;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private static final Exit[] TOWER_EXITS = { new Exit(Rotation.NONE, 1, -1, 0),
        new Exit(Rotation.CLOCKWISE_90, 6, -1, 1), new Exit(Rotation.COUNTERCLOCKWISE_90, 0, -1, 5),
        new Exit(Rotation.CLOCKWISE_180, 5, -1, 6) };
    private static final Exit[] FAT_TOWER_EXITS = { new Exit(Rotation.NONE, 4, -1, 0),
        new Exit(Rotation.CLOCKWISE_90, 12, -1, 4), new Exit(Rotation.COUNTERCLOCKWISE_90, 0, -1, 8),
        new Exit(Rotation.CLOCKWISE_180, 8, -1, 12) };

    /** What a branch begins with. It tells whether it could be built. */
    private interface Section {

        boolean plan(int depth, EndCityPiece parent, int x, int y, int z, List<EndCityPiece> pieces);
    }

    private final GameData data;
    private final Random random;
    /** Also true if the branch with the ship was given up, as in the game. */
    private boolean ship;

    private EndCity(GameData data, Random random) {
        this.data = data;
        this.random = random;
    }

    /** @return null if no city stands there */
    static List<EndCityPiece> plan(GameData data, long seed, int chunkX, int chunkZ, EndTerrain terrain) {
        Random random = StructureGrid.random(seed, chunkX, chunkZ);
        Rotation rotation = Rotation.random(random);
        int x = (chunkX << 4) + 7;
        int z = (chunkZ << 4) + 7;
        int dx = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.CLOCKWISE_180 ? -5 : 5;
        int dz = rotation == Rotation.COUNTERCLOCKWISE_90 || rotation == Rotation.CLOCKWISE_180 ? -5 : 5;
        int y = Math.min(
            Math.min(terrain.height(x, z), terrain.height(x, z + dz)),
            Math.min(terrain.height(x + dx, z), terrain.height(x + dx, z + dz))) - 1;
        if (y < MIN_Y || !inhabited(terrain.biome(x, y, z))) return null;
        return new EndCity(data, random).start(x, y, z, rotation);
    }

    private static boolean inhabited(String biome) {
        return "end_highlands".equals(biome) || "end_midlands".equals(biome);
    }

    private List<EndCityPiece> start(int x, int y, int z, Rotation rotation) {
        List<EndCityPiece> pieces = new ArrayList<>();
        EndCityPiece last = new EndCityPiece(this.data, "base_floor", x, y, z, rotation, true);
        pieces.add(last);
        last = this.add(pieces, last, -1, 0, -1, "second_floor_1", rotation, false);
        last = this.add(pieces, last, -1, 4, -1, "third_floor_1", rotation, false);
        last = this.add(pieces, last, -1, 8, -1, "third_roof", rotation, true);
        this.branch(this::tower, 1, last, 0, 0, 0, pieces);
        return pieces;
    }

    /** @param x place of the piece in the parent, turned with it */
    private EndCityPiece piece(EndCityPiece parent, int x, int y, int z, String name, Rotation rotation,
        boolean overwrite) {
        int[] at = parent.at(x, y, z);
        return new EndCityPiece(this.data, name, at[0], at[1], at[2], rotation, overwrite);
    }

    private EndCityPiece add(List<EndCityPiece> pieces, EndCityPiece parent, int x, int y, int z, String name,
        Rotation rotation, boolean overwrite) {
        EndCityPiece piece = this.piece(parent, x, y, z, name, rotation, overwrite);
        pieces.add(piece);
        return piece;
    }

    /** Adds a branch, unless it is too deep or runs into another one than that of its parent. */
    private boolean branch(Section section, int depth, EndCityPiece parent, int x, int y, int z,
        List<EndCityPiece> pieces) {
        if (depth > MAX_DEPTH) return false;
        List<EndCityPiece> added = new ArrayList<>();
        if (!section.plan(depth, parent, x, y, z, added)) return false;
        int branch = this.random.nextInt();
        for (EndCityPiece piece : added) {
            piece.branch = branch;
            EndCityPiece hit = colliding(pieces, piece.box);
            if (hit != null && hit.branch != parent.branch) return false;
        }
        pieces.addAll(added);
        return true;
    }

    private static EndCityPiece colliding(List<EndCityPiece> pieces, Box box) {
        for (EndCityPiece piece : pieces) if (piece.box.intersects(box)) return piece;
        return null;
    }

    private boolean house(int depth, EndCityPiece parent, int x, int y, int z, List<EndCityPiece> pieces) {
        if (depth > MAX_DEPTH) return false;
        Rotation rotation = parent.settings.rotation;
        EndCityPiece last = this.add(pieces, parent, x, y, z, "base_floor", rotation, true);
        int floors = this.random.nextInt(3);
        if (floors == 0) {
            this.add(pieces, last, -1, 4, -1, "base_roof", rotation, true);
            return true;
        }
        last = this.add(pieces, last, -1, 0, -1, "second_floor_2", rotation, false);
        if (floors == 1) {
            last = this.add(pieces, last, -1, 8, -1, "second_roof", rotation, false);
        } else {
            last = this.add(pieces, last, -1, 4, -1, "third_floor_2", rotation, false);
            last = this.add(pieces, last, -1, 8, -1, "third_roof", rotation, true);
        }
        this.branch(this::tower, depth + 1, last, 0, 0, 0, pieces);
        return true;
    }

    private boolean tower(int depth, EndCityPiece parent, int x, int y, int z, List<EndCityPiece> pieces) {
        Rotation rotation = parent.settings.rotation;
        int baseX = 3 + this.random.nextInt(2);
        int baseZ = 3 + this.random.nextInt(2);
        EndCityPiece last = this.add(pieces, parent, baseX, -3, baseZ, "tower_base", rotation, true);
        last = this.add(pieces, last, 0, 7, 0, "tower_piece", rotation, true);
        EndCityPiece bridges = this.random.nextInt(3) == 0 ? last : null;
        int height = 1 + this.random.nextInt(3);
        for (int i = 0; i < height; i++) {
            last = this.add(pieces, last, 0, 4, 0, "tower_piece", rotation, true);
            if (i < height - 1 && this.random.nextBoolean()) bridges = last;
        }
        if (bridges != null) this.bridges(TOWER_EXITS, depth, bridges, pieces);
        else if (depth != LAST_TOWER) return this.branch(this::fatTower, depth + 1, last, 0, 0, 0, pieces);
        this.add(pieces, last, -1, 4, -1, "tower_top", rotation, true);
        return true;
    }

    private boolean fatTower(int depth, EndCityPiece parent, int x, int y, int z, List<EndCityPiece> pieces) {
        Rotation rotation = parent.settings.rotation;
        EndCityPiece last = this.add(pieces, parent, -3, 4, -3, "fat_tower_base", rotation, true);
        last = this.add(pieces, last, 0, 4, 0, "fat_tower_middle", rotation, true);
        for (int i = 0; i < 2 && this.random.nextInt(3) != 0; i++) {
            last = this.add(pieces, last, 0, 8, 0, "fat_tower_middle", rotation, true);
            this.bridges(FAT_TOWER_EXITS, depth, last, pieces);
        }
        this.add(pieces, last, -2, 8, -2, "fat_tower_top", rotation, true);
        return true;
    }

    private void bridges(Exit[] exits, int depth, EndCityPiece tower, List<EndCityPiece> pieces) {
        for (Exit exit : exits) {
            if (!this.random.nextBoolean()) continue;
            EndCityPiece end = this.add(
                pieces,
                tower,
                exit.x,
                exit.y,
                exit.z,
                "bridge_end",
                tower.settings.rotation.then(exit.rotation),
                true);
            this.branch(this::bridge, depth + 1, end, 0, 0, 0, pieces);
        }
    }

    private boolean bridge(int depth, EndCityPiece parent, int x, int y, int z, List<EndCityPiece> pieces) {
        Rotation rotation = parent.settings.rotation;
        int length = this.random.nextInt(4) + 1;
        EndCityPiece last = this.add(pieces, parent, 0, 0, -4, "bridge_piece", rotation, true);
        last.branch = BRIDGE;
        int up = 0;
        for (int i = 0; i < length; i++) {
            if (this.random.nextBoolean()) {
                last = this.add(pieces, last, 0, up, -4, "bridge_piece", rotation, true);
                up = 0;
                continue;
            }
            last = this.random.nextBoolean() ? this.add(pieces, last, 0, up, -4, "bridge_steep_stairs", rotation, true)
                : this.add(pieces, last, 0, up, -8, "bridge_gentle_stairs", rotation, true);
            up = 4;
        }
        if (!this.ship && this.random.nextInt(SHIP_ONE_OF - depth) == 0) {
            int shipX = -8 + this.random.nextInt(8);
            int shipZ = -70 + this.random.nextInt(10);
            this.add(pieces, last, shipX, up, shipZ, "ship", rotation, true);
            this.ship = true;
        } else if (!this.branch(this::house, depth + 1, last, -3, up + 1, -11, pieces)) return false;
        last = this.add(pieces, last, 4, up, 0, "bridge_end", rotation.then(Rotation.CLOCKWISE_180), true);
        last.branch = BRIDGE;
        return true;
    }
}
