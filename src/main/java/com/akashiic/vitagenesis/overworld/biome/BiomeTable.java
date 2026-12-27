package com.akashiic.vitagenesis.overworld.biome;

import static com.akashiic.vitagenesis.overworld.biome.OverworldBiome.*;

import java.util.Arrays;

/**
 * {@code OverworldBiomeBuilder}: which biome each climate has. The surface is a table with a biome for every
 * combination of the ranges of the five noises; the biomes of the caves are boxes of their own.
 */
final class BiomeTable {

    private static final int[] TEMPERATURES = quantize(-1.0F, -0.45F, -0.15F, 0.2F, 0.55F, 1.0F);
    private static final int[] HUMIDITIES = quantize(-1.0F, -0.35F, -0.1F, 0.1F, 0.3F, 1.0F);
    /** Mushroom fields, deep ocean, ocean, coast, near inland, mid inland, far inland. */
    private static final int[] CONTINENTS = quantize(-1.2F, -1.05F, -0.455F, -0.19F, -0.11F, 0.03F, 0.3F, 1.0F);
    private static final int[] EROSIONS = quantize(-1.0F, -0.78F, -0.375F, -0.2225F, 0.05F, 0.45F, 0.55F, 1.0F);
    private static final int[] RIDGES = quantize(
        -1.0F,
        -0.93333334F,
        -0.7666667F,
        -0.56666666F,
        -0.4F,
        -0.26666668F,
        -0.05F,
        0.05F,
        0.26666668F,
        0.4F,
        0.56666666F,
        0.7666667F,
        0.93333334F,
        1.0F);

    private static final int DEEP = 1;
    private static final int OCEANIC = 2;
    private static final int COAST = 3;
    private static final int NEAR = 4;
    private static final int MID = 5;
    private static final int FAR = 6;
    private static final int VALLEY = 6;

    private static final OverworldBiome[][] OCEANS = {
        { DEEP_FROZEN_OCEAN, DEEP_COLD_OCEAN, DEEP_OCEAN, DEEP_LUKEWARM_OCEAN, WARM_OCEAN },
        { FROZEN_OCEAN, COLD_OCEAN, OCEAN, LUKEWARM_OCEAN, WARM_OCEAN } };
    private static final OverworldBiome[][] MIDDLE = { { SNOWY_PLAINS, SNOWY_PLAINS, SNOWY_PLAINS, SNOWY_TAIGA, TAIGA },
        { PLAINS, PLAINS, FOREST, TAIGA, OLD_GROWTH_SPRUCE_TAIGA },
        { FLOWER_FOREST, PLAINS, FOREST, BIRCH_FOREST, DARK_FOREST }, { SAVANNA, SAVANNA, FOREST, JUNGLE, JUNGLE },
        { DESERT, DESERT, DESERT, DESERT, DESERT } };
    private static final OverworldBiome[][] MIDDLE_VARIANT = { { ICE_SPIKES, null, SNOWY_TAIGA, null, null },
        { DAPPLED_FOREST, null, null, null, OLD_GROWTH_PINE_TAIGA },
        { SUNFLOWER_PLAINS, null, null, OLD_GROWTH_BIRCH_FOREST, null },
        { null, null, PLAINS, SPARSE_JUNGLE, BAMBOO_JUNGLE }, { null, null, null, null, null } };
    private static final OverworldBiome[][] PLATEAU = {
        { SNOWY_PLAINS, SNOWY_PLAINS, SNOWY_PLAINS, SNOWY_TAIGA, SNOWY_TAIGA },
        { MEADOW, MEADOW, FOREST, TAIGA, OLD_GROWTH_SPRUCE_TAIGA }, { MEADOW, MEADOW, MEADOW, MEADOW, PALE_GARDEN },
        { SAVANNA_PLATEAU, SAVANNA_PLATEAU, FOREST, FOREST, JUNGLE },
        { BADLANDS, BADLANDS, BADLANDS, WOODED_BADLANDS, WOODED_BADLANDS } };
    private static final OverworldBiome[][] PLATEAU_VARIANT = { { ICE_SPIKES, null, null, null, null },
        { CHERRY_GROVE, null, MEADOW, MEADOW, OLD_GROWTH_PINE_TAIGA },
        { CHERRY_GROVE, CHERRY_GROVE, FOREST, BIRCH_FOREST, null }, { null, null, null, null, null },
        { ERODED_BADLANDS, ERODED_BADLANDS, null, null, null } };
    private static final OverworldBiome[][] SHATTERED = {
        { WINDSWEPT_GRAVELLY_HILLS, WINDSWEPT_GRAVELLY_HILLS, WINDSWEPT_HILLS, WINDSWEPT_FOREST, WINDSWEPT_FOREST },
        { WINDSWEPT_GRAVELLY_HILLS, WINDSWEPT_GRAVELLY_HILLS, WINDSWEPT_HILLS, WINDSWEPT_FOREST, WINDSWEPT_FOREST },
        { WINDSWEPT_HILLS, WINDSWEPT_HILLS, WINDSWEPT_HILLS, WINDSWEPT_FOREST, WINDSWEPT_FOREST },
        { null, null, null, null, null }, { null, null, null, null, null } };

    private static final BiomeTable INSTANCE = new BiomeTable();

    private final byte[] surface = new byte[5 * 5 * 7 * 7 * 13];

    private BiomeTable() {
        Arrays.fill(this.surface, (byte) -1);
        this.oceans();
        for (int ridges = 0; ridges < 13; ridges++) {
            int fromValley = Math.abs(ridges - VALLEY);
            if (fromValley == 0) this.valleys();
            else if (fromValley == 1) this.lowSlice(ridges);
            else if (fromValley == 2 || fromValley == 6) this.midSlice(ridges);
            else if (fromValley == 4) this.peaks(ridges);
            else this.highSlice(ridges);
        }
        for (byte biome : this.surface) if (biome < 0) throw new IllegalStateException("A climate has no biome");
    }

    static int quantize(float value) {
        return (int) (value * 10000.0F);
    }

    private static int[] quantize(float... values) {
        int[] quantized = new int[values.length];
        for (int i = 0; i < values.length; i++) quantized[i] = quantize(values[i]);
        return quantized;
    }

    /** {@code Climate.Parameter.distance}: the end of a range is already outside of it. */
    private static long distance(int from, int to, int value) {
        long above = value - to + 1L;
        long distance = above > 0L ? above : Math.max(from - value, 0);
        return distance * distance;
    }

    private static int range(int[] limits, int value) {
        int range = 0;
        while (range < limits.length - 2 && value >= limits[range + 1]) range++;
        return range;
    }

    private static long outside(int[] limits, int value) {
        return distance(limits[0], limits[limits.length - 1], value);
    }

    /** The biomes of one column of cells; its climate is the same at every height. */
    static void find(int temperature, int humidity, int continents, int erosion, int ridges, Column column) {
        column.surface = INSTANCE.surface[index(
            range(TEMPERATURES, temperature),
            range(HUMIDITIES, humidity),
            range(CONTINENTS, continents),
            range(EROSIONS, erosion),
            range(RIDGES, ridges))];
        // beyond the ends of the table its last ranges are still the nearest
        column.surfaceDistance = outside(TEMPERATURES, temperature) + outside(HUMIDITIES, humidity)
            + outside(CONTINENTS, continents)
            + outside(EROSIONS, erosion)
            + outside(RIDGES, ridges);
        column.temperature = temperature;
        column.humidity = humidity;
        column.continents = continents;
        column.erosion = erosion;
        column.ridges = ridges;
        for (int i = 0; i < Column.CAVES; i++) column.caveDistances[i] = CAVES[i].distance(column);
    }

    private static final Cave[] CAVES = { new Cave(DRIPSTONE_CAVES, 0.2F, 0.9F).humidity(-1.0F, 0.7F)
        .continents(0.8F, 1.0F), new Cave(LUSH_CAVES, 0.2F, 0.9F).humidity(0.7F, 1.0F),
        new Cave(SULFUR_CAVES, 0.2F, 0.9F).humidity(-1.0F, 0.7F)
            .continents(-0.19F, 0.55F)
            .erosion(0.45F, 1.0F)
            .ridges(-1.1F, -0.85F),
        new Cave(DEEP_DARK, 1.1F, 1.1F).erosion(-1.0F, -0.375F),
        new Cave(ICE_CAVES, 0.2F, 0.9F).temperature(-1.0F, -0.8F)
            .humidity(-1.0F, 0.7F)
            .continents(-1.05F, -0.19F)
            .ridges(0.5F, 1.1F) };

    private static int index(int temperature, int humidity, int continents, int erosion, int ridges) {
        return (((temperature * 5 + humidity) * 7 + continents) * 7 + erosion) * 13 + ridges;
    }

    private void put(int t, int h, int continentsFrom, int continentsTo, int erosionFrom, int erosionTo, int ridges,
        OverworldBiome biome) {
        for (int c = continentsFrom; c <= continentsTo; c++) {
            for (int e = erosionFrom; e <= erosionTo; e++)
                this.surface[index(t, h, c, e, ridges)] = (byte) biome.ordinal();
        }
    }

    private void oceans() {
        for (int t = 0; t < 5; t++) {
            for (int h = 0; h < 5; h++) {
                for (int ridges = 0; ridges < 13; ridges++) {
                    this.put(t, h, 0, 0, 0, 6, ridges, MUSHROOM_FIELDS);
                    this.put(t, h, DEEP, DEEP, 0, 6, ridges, OCEANS[0][t]);
                    this.put(t, h, OCEANIC, OCEANIC, 0, 6, ridges, OCEANS[1][t]);
                }
            }
        }
    }

    private void peaks(int r) {
        for (int t = 0; t < 5; t++) {
            for (int h = 0; h < 5; h++) {
                OverworldBiome middle = middle(t, h, r);
                OverworldBiome peak = peak(t, h, r);
                OverworldBiome plateau = plateau(t, h, r);
                OverworldBiome shattered = shattered(t, h, r);
                this.put(t, h, COAST, FAR, 0, 0, r, peak);
                this.put(t, h, COAST, NEAR, 1, 1, r, middleOrBadlandsOrSlope(t, h, r));
                this.put(t, h, MID, FAR, 1, 1, r, peak);
                this.put(t, h, COAST, NEAR, 2, 3, r, middle);
                this.put(t, h, MID, FAR, 2, 2, r, plateau);
                this.put(t, h, MID, MID, 3, 3, r, middleOrBadlands(t, h, r));
                this.put(t, h, FAR, FAR, 3, 3, r, plateau);
                this.put(t, h, COAST, FAR, 4, 4, r, middle);
                this.put(t, h, COAST, NEAR, 5, 5, r, orWindsweptSavanna(t, h, r, shattered));
                this.put(t, h, MID, FAR, 5, 5, r, shattered);
                this.put(t, h, COAST, FAR, 6, 6, r, middle);
            }
        }
    }

    private void highSlice(int r) {
        for (int t = 0; t < 5; t++) {
            for (int h = 0; h < 5; h++) {
                OverworldBiome middle = middle(t, h, r);
                OverworldBiome slope = slope(t, h, r);
                OverworldBiome plateau = plateau(t, h, r);
                this.put(t, h, COAST, COAST, 0, 1, r, middle);
                this.put(t, h, NEAR, NEAR, 0, 0, r, slope);
                this.put(t, h, MID, FAR, 0, 0, r, peak(t, h, r));
                this.put(t, h, NEAR, NEAR, 1, 1, r, middleOrBadlandsOrSlope(t, h, r));
                this.put(t, h, MID, FAR, 1, 1, r, slope);
                this.put(t, h, COAST, NEAR, 2, 3, r, middle);
                this.put(t, h, MID, FAR, 2, 2, r, plateau);
                this.put(t, h, MID, MID, 3, 3, r, middleOrBadlands(t, h, r));
                this.put(t, h, FAR, FAR, 3, 3, r, plateau);
                this.put(t, h, COAST, FAR, 4, 4, r, middle);
                this.put(t, h, COAST, NEAR, 5, 5, r, orWindsweptSavanna(t, h, r, middle));
                this.put(t, h, MID, FAR, 5, 5, r, shattered(t, h, r));
                this.put(t, h, COAST, FAR, 6, 6, r, middle);
            }
        }
    }

    private void midSlice(int r) {
        for (int t = 0; t < 5; t++) {
            for (int h = 0; h < 5; h++) {
                OverworldBiome middle = middle(t, h, r);
                OverworldBiome middleOrBadlands = middleOrBadlands(t, h, r);
                OverworldBiome slope = slope(t, h, r);
                OverworldBiome plateau = plateau(t, h, r);
                OverworldBiome coast = isNegative(r) ? beach(t) : middle;
                this.put(t, h, COAST, COAST, 0, 2, r, STONY_SHORE);
                this.put(t, h, NEAR, FAR, 0, 0, r, slope);
                this.put(t, h, NEAR, MID, 1, 1, r, middleOrBadlandsOrSlope(t, h, r));
                this.put(t, h, FAR, FAR, 1, 1, r, t == 0 ? slope : plateau);
                this.put(t, h, NEAR, NEAR, 2, 2, r, middle);
                this.put(t, h, MID, MID, 2, 2, r, middleOrBadlands);
                this.put(t, h, FAR, FAR, 2, 2, r, plateau);
                this.put(t, h, COAST, NEAR, 3, 3, r, middle);
                this.put(t, h, MID, FAR, 3, 3, r, middleOrBadlands);
                this.put(t, h, COAST, COAST, 4, 4, r, coast);
                this.put(t, h, NEAR, FAR, 4, 4, r, middle);
                this.put(t, h, COAST, COAST, 5, 5, r, shatteredCoast(t, h, r));
                this.put(t, h, NEAR, NEAR, 5, 5, r, orWindsweptSavanna(t, h, r, middle));
                this.put(t, h, MID, FAR, 5, 5, r, shattered(t, h, r));
                this.put(t, h, COAST, COAST, 6, 6, r, coast);
                this.put(t, h, NEAR, FAR, 6, 6, r, wetland(t, middle));
            }
        }
    }

    private void lowSlice(int r) {
        for (int t = 0; t < 5; t++) {
            for (int h = 0; h < 5; h++) {
                OverworldBiome middle = middle(t, h, r);
                OverworldBiome middleOrBadlands = middleOrBadlands(t, h, r);
                this.put(t, h, COAST, COAST, 0, 2, r, STONY_SHORE);
                this.put(t, h, NEAR, NEAR, 0, 1, r, middleOrBadlands);
                this.put(t, h, MID, FAR, 0, 1, r, middleOrBadlandsOrSlope(t, h, r));
                this.put(t, h, NEAR, NEAR, 2, 3, r, middle);
                this.put(t, h, MID, FAR, 2, 3, r, middleOrBadlands);
                this.put(t, h, COAST, COAST, 3, 4, r, beach(t));
                this.put(t, h, NEAR, FAR, 4, 4, r, middle);
                this.put(t, h, COAST, COAST, 5, 5, r, shatteredCoast(t, h, r));
                this.put(t, h, NEAR, NEAR, 5, 5, r, orWindsweptSavanna(t, h, r, middle));
                this.put(t, h, MID, FAR, 5, 5, r, middle);
                this.put(t, h, COAST, COAST, 6, 6, r, beach(t));
                this.put(t, h, NEAR, FAR, 6, 6, r, wetland(t, middle));
            }
        }
    }

    private void valleys() {
        for (int t = 0; t < 5; t++) {
            OverworldBiome river = t == 0 ? FROZEN_RIVER : RIVER;
            for (int h = 0; h < 5; h++) {
                this.put(t, h, COAST, NEAR, 0, 1, VALLEY, river);
                this.put(t, h, MID, FAR, 0, 1, VALLEY, middleOrBadlands(t, h, VALLEY));
                this.put(t, h, COAST, FAR, 2, 5, VALLEY, river);
                this.put(t, h, COAST, COAST, 6, 6, VALLEY, river);
                this.put(t, h, NEAR, FAR, 6, 6, VALLEY, wetland(t, river));
            }
        }
    }

    private static boolean isNegative(int ridges) {
        return ridges < VALLEY;
    }

    private static OverworldBiome wetland(int t, OverworldBiome frozen) {
        return t == 0 ? frozen : t <= 2 ? SWAMP : MANGROVE_SWAMP;
    }

    private static OverworldBiome middle(int t, int h, int r) {
        return isNegative(r) || MIDDLE_VARIANT[t][h] == null ? MIDDLE[t][h] : MIDDLE_VARIANT[t][h];
    }

    private static OverworldBiome middleOrBadlands(int t, int h, int r) {
        return t == 4 ? badlands(h, r) : middle(t, h, r);
    }

    private static OverworldBiome middleOrBadlandsOrSlope(int t, int h, int r) {
        return t == 0 ? slope(t, h, r) : middleOrBadlands(t, h, r);
    }

    private static OverworldBiome orWindsweptSavanna(int t, int h, int r, OverworldBiome other) {
        return t > 1 && h < 4 && !isNegative(r) ? WINDSWEPT_SAVANNA : other;
    }

    private static OverworldBiome shatteredCoast(int t, int h, int r) {
        return orWindsweptSavanna(t, h, r, isNegative(r) ? beach(t) : middle(t, h, r));
    }

    private static OverworldBiome beach(int t) {
        return t == 0 ? SNOWY_BEACH : t == 4 ? DESERT : BEACH;
    }

    private static OverworldBiome badlands(int h, int r) {
        if (h < 2) return isNegative(r) ? BADLANDS : ERODED_BADLANDS;
        return h < 3 ? BADLANDS : WOODED_BADLANDS;
    }

    private static OverworldBiome plateau(int t, int h, int r) {
        return isNegative(r) || PLATEAU_VARIANT[t][h] == null ? PLATEAU[t][h] : PLATEAU_VARIANT[t][h];
    }

    private static OverworldBiome peak(int t, int h, int r) {
        if (t <= 2) return isNegative(r) ? JAGGED_PEAKS : FROZEN_PEAKS;
        return t == 3 ? STONY_PEAKS : badlands(h, r);
    }

    private static OverworldBiome slope(int t, int h, int r) {
        if (t >= 3) return plateau(t, h, r);
        return h <= 1 ? SNOWY_SLOPES : GROVE;
    }

    private static OverworldBiome shattered(int t, int h, int r) {
        return SHATTERED[t][h] == null ? middle(t, h, r) : SHATTERED[t][h];
    }

    /** The biomes of one column of cells, by depth. */
    static final class Column {

        private static final int CAVES = 5;
        private static final int SURFACE_DEPTH = quantize(0.0F);
        private static final int BOTTOM_DEPTH = quantize(1.0F);

        private int temperature;
        private int humidity;
        private int continents;
        private int erosion;
        private int ridges;
        /** The biome of the surface, which is also that of the depths far from any cave biome. */
        byte surface;
        private long surfaceDistance;
        private final long[] caveDistances = new long[CAVES];

        byte at(int depth) {
            long best = this.surfaceDistance
                + Math.min(distance(SURFACE_DEPTH, SURFACE_DEPTH, depth), distance(BOTTOM_DEPTH, BOTTOM_DEPTH, depth));
            byte biome = this.surface;
            for (int i = 0; i < CAVES; i++) {
                if (this.caveDistances[i] >= best) continue;
                Cave cave = BiomeTable.CAVES[i];
                long distance = this.caveDistances[i] + distance(cave.depthFrom, cave.depthTo, depth);
                if (distance < best) {
                    best = distance;
                    biome = cave.biome;
                }
            }
            return biome;
        }

        /**
         * The search of 26.4 starts with what it found last, and keeps it if nothing is nearer.
         *
         * @param last a biome, or -1
         */
        byte at(int depth, byte last) {
            byte biome = this.at(depth);
            return last >= 0 && last != biome && this.far(last, depth) == this.far(biome, depth) ? last : biome;
        }

        private long far(byte biome, int depth) {
            for (int i = 0; i < CAVES; i++) {
                Cave cave = BiomeTable.CAVES[i];
                if (cave.biome == biome)
                    return this.caveDistances[i] + BiomeTable.distance(cave.depthFrom, cave.depthTo, depth);
            }
            if (biome != this.surface) return Long.MAX_VALUE;
            return this.surfaceDistance + Math.min(
                BiomeTable.distance(SURFACE_DEPTH, SURFACE_DEPTH, depth),
                BiomeTable.distance(BOTTOM_DEPTH, BOTTOM_DEPTH, depth));
        }
    }

    /** The climates of a biome of the caves; without limits of its own, a noise can be anything from -1 to 1. */
    private static final class Cave {

        private final byte biome;
        private final int depthFrom;
        private final int depthTo;
        private int[] temperature = BiomeTable.quantize(-1.0F, 1.0F);
        private int[] humidity = this.temperature;
        private int[] continents = this.temperature;
        private int[] erosion = this.temperature;
        private int[] ridges = this.temperature;

        Cave(OverworldBiome biome, float depthFrom, float depthTo) {
            this.biome = (byte) biome.ordinal();
            this.depthFrom = BiomeTable.quantize(depthFrom);
            this.depthTo = BiomeTable.quantize(depthTo);
        }

        Cave temperature(float from, float to) {
            this.temperature = BiomeTable.quantize(from, to);
            return this;
        }

        Cave humidity(float from, float to) {
            this.humidity = BiomeTable.quantize(from, to);
            return this;
        }

        Cave continents(float from, float to) {
            this.continents = BiomeTable.quantize(from, to);
            return this;
        }

        Cave erosion(float from, float to) {
            this.erosion = BiomeTable.quantize(from, to);
            return this;
        }

        Cave ridges(float from, float to) {
            this.ridges = BiomeTable.quantize(from, to);
            return this;
        }

        long distance(Column c) {
            return outside(this.temperature, c.temperature) + outside(this.humidity, c.humidity)
                + outside(this.continents, c.continents)
                + outside(this.erosion, c.erosion)
                + outside(this.ridges, c.ridges);
        }
    }
}
