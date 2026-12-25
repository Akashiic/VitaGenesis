package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Ruins on the floor of the oceans ({@code OceanRuinPieces}), draw for draw as the game places them. */
final class OceanRuins {

    /** The floor of the sea. */
    interface Floor {

        /** Y of the first position above the ground, fluids not counted. */
        int above(int x, int z);
    }

    private static final int[] BIG = { 1, 2, 3, 8 };
    private static final int[] BIG_WARM = { 4, 5, 6, 7 };
    private static final int SMALL = 8;
    private static final float LARGE_PROBABILITY = 0.3F;
    private static final float CLUSTER_PROBABILITY = 0.9F;
    private static final int SUSPICIOUS_BLOCKS = 5;
    /** The highest water of the oceans. */
    private static final int SEA_LEVEL = 62;

    private final GameData data;
    private final boolean warm;
    private final Floor floor;
    private final Random random;
    private final List<TemplatePiece> pieces = new ArrayList<>();

    private OceanRuins(GameData data, boolean warm, Floor floor, Random random) {
        this.data = data;
        this.warm = warm;
        this.floor = floor;
        this.random = random;
    }

    static List<TemplatePiece> plan(GameData data, boolean warm, int x, int z, Floor floor, Random random) {
        OceanRuins ruins = new OceanRuins(data, warm, floor, random);
        Rotation rotation = Rotation.random(random);
        boolean large = random.nextFloat() <= LARGE_PROBABILITY;
        ruins.add(x, z, rotation, large, large ? 0.9F : 0.8F);
        if (large && random.nextFloat() <= CLUSTER_PROBABILITY) ruins.cluster(x, z, rotation);
        return ruins.pieces;
    }

    private void cluster(int x, int z, Rotation rotation) {
        Box parent = area(x, z, 15, 15, rotation);
        List<int[]> places = new ArrayList<>();
        this.place(places, parent, -16, 1, 8, 16, 1, 7);
        this.place(places, parent, -16, 1, 8, 0, 1, 7);
        this.place(places, parent, -16, 1, 8, -16, 4, 8);
        this.place(places, parent, 0, 1, 7, 16, 1, 7);
        this.place(places, parent, 0, 1, 7, -16, 4, 6);
        this.place(places, parent, 16, 1, 7, 16, 3, 8);
        this.place(places, parent, 16, 1, 7, 0, 1, 7);
        this.place(places, parent, 16, 1, 7, -16, 4, 8);
        int count = this.between(4, 8);
        for (int i = 0; i < count && !places.isEmpty(); i++) {
            int[] at = places.remove(this.random.nextInt(places.size()));
            Rotation next = Rotation.random(this.random);
            if (!area(at[0], at[1], 5, 6, next).intersects(parent)) this.add(at[0], at[1], next, false, 0.8F);
        }
    }

    private void place(List<int[]> places, Box parent, int dx, int minX, int maxX, int dz, int minZ, int maxZ) {
        int x = parent.minX + dx + this.between(minX, maxX);
        places.add(new int[] { x, parent.minZ + dz + this.between(minZ, maxZ) });
    }

    private int between(int min, int max) {
        return min + this.random.nextInt(max - min + 1);
    }

    private static Box area(int x, int z, int dx, int dz, Rotation rotation) {
        return Box.corners(x, 0, z, x + rotation.x(dx, dz, 0, 0), 0, z + rotation.z(dx, dz, 0, 0));
    }

    private void add(int x, int z, Rotation rotation, boolean large, float integrity) {
        String size = large ? "big_" : "";
        if (this.warm) {
            int n = large ? BIG_WARM[this.random.nextInt(BIG_WARM.length)] : 1 + this.random.nextInt(SMALL);
            this.add(size + "warm_" + n, x, z, rotation, large, integrity);
            return;
        }
        int n = large ? BIG[this.random.nextInt(BIG.length)] : 1 + this.random.nextInt(SMALL);
        this.add(size + "brick_" + n, x, z, rotation, large, integrity);
        this.add(size + "cracked_" + n, x, z, rotation, large, 0.7F);
        this.add(size + "mossy_" + n, x, z, rotation, large, 0.5F);
    }

    private void add(String name, int x, int z, Rotation rotation, boolean large, float integrity) {
        String file = "underwater_ruin/" + name;
        Template template = this.data.template(file);
        Template.Settings settings = TemplatePiece.settings(rotation, Mirror.NONE);
        settings.ignoreAir = true;
        String ground = this.warm ? "sand" : "gravel";
        settings.processors = Processors.ruin(
            integrity,
            new Processors.Cap(
                state -> state.is(ground),
                ModernState.parse("suspicious_" + ground),
                "minecraft:archaeology/ocean_ruin_" + (this.warm ? "warm" : "cold"),
                SUSPICIOUS_BLOCKS));
        int y = this.height(area(x, z, template.sizeX - 1, template.sizeZ - 1, rotation), x, z);
        this.pieces.add(new Ruin(this.data, file, x, y, z, settings, large));
    }

    /** On the ground at its corner, or lower where much of the piece would hang over deeper water. */
    private int height(Box area, int x, int z) {
        int y = this.floor.above(x, z);
        int top = y - 1;
        int lowest = Integer.MAX_VALUE;
        int hanging = 0;
        for (int px = area.minX; px <= area.maxX; px++) for (int pz = area.minZ; pz <= area.maxZ; pz++) {
            int ground = Math.min(this.floor.above(px, pz) - 1, top);
            lowest = Math.min(lowest, ground);
            if (ground < top - 2) hanging++;
        }
        return top - lowest > 2 && hanging > area.maxX - area.minX - 2 ? lowest + 1 : y;
    }

    private static final class Ruin extends TemplatePiece {

        private final boolean large;

        Ruin(GameData data, String name, int x, int y, int z, Template.Settings settings, boolean large) {
            super(data, name, x, y, z, settings);
            this.large = large;
        }

        @Override
        void marker(StructureLevel level, String marker, int x, int y, int z) {
            if (marker.equals("chest")) {
                level.set(
                    x,
                    y,
                    z,
                    ModernState.parse("chest"),
                    loot("minecraft:chests/underwater_ruin_" + (this.large ? "big" : "small")));
            } else if (marker.equals("drowned")) {
                level.set(x, y, z, y > SEA_LEVEL ? ModernState.AIR : ModernState.parse("water"), null);
                creature(level, "minecraft:drowned", x, y, z);
            }
        }
    }
}
