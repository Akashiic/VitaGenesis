package com.akashiic.vitagenesis.selftest;

import java.util.Arrays;

import net.minecraft.world.World;

import com.akashiic.vitagenesis.feature.CaveFeatures;
import com.akashiic.vitagenesis.selftest.StructureTest.Report;
import com.akashiic.vitagenesis.structure.ExplorationMaps;

/** What the exploration maps lead to, from several places: that there is something, and how long the search takes. */
final class MapsTest {

    private static final int[][] FROM = { { 0, 64, 0 }, { 3000, 64, -5000 }, { -9000, 64, 2500 },
        { 12000, 64, 12000 } };
    /** Radius of the maps of villagers and of those in chests. */
    private static final int SOLD = 100;
    private static final int FOUND = 50;
    /** Of the game thread. Longer than a tick, but it happens once for a map. */
    private static final double MAX_MILLIS = 1000;

    private final Report report;
    private final World world;
    private final CaveFeatures features;

    MapsTest(Report report, World world) {
        this.report = report;
        this.world = world;
        this.features = new CaveFeatures(world.getSeed());
    }

    void run() {
        for (String village : new String[] { "desert", "plains", "savanna", "snowy", "taiga" })
            this.find("#minecraft:on_" + village + "_village_maps", SOLD, true);
        this.find("#minecraft:on_jungle_pyramid_maps", SOLD, true);
        this.find("#minecraft:on_swamp_hut_maps", SOLD, true);
        this.find("#minecraft:on_buried_trial_chambers_maps", SOLD, true);
        this.find("#minecraft:on_woodland_mansion_maps", SOLD, true);
        for (String camp : new String[] { "bamboo_jungle", "birch_forest", "cherry_grove", "dappled_forest",
            "flower_forest", "pale_garden", "swamp", "windswept_forest" })
            this.find("#minecraft:on_abandoned_camp_" + camp, FOUND, true);
        this.find("#minecraft:on_ancient_city_maps", FOUND, true);
        this.find("#minecraft:on_mineshaft_maps", FOUND, true);
        this.find("#minecraft:on_desert_pyramid_maps", FOUND, true);
        this.find("#minecraft:on_ocean_ruin_warm_maps", FOUND, true);
        this.find("#minecraft:on_treasure_maps", FOUND, false);
    }

    private void find(String destination, int radius, boolean skipKnown) {
        StringBuilder places = new StringBuilder();
        int found = 0;
        double slowest = 0;
        double all = 0;
        boolean others = true;
        for (int[] from : FROM) {
            long start = System.nanoTime();
            int[] at = ExplorationMaps.find(this.world, this.features, destination, from, radius, skipKnown);
            double millis = (System.nanoTime() - start) / 1e6;
            slowest = Math.max(slowest, millis);
            all += millis;
            if (at == null) continue;
            found++;
            places.append(' ')
                .append(Arrays.toString(at));
            int[] next = ExplorationMaps.find(this.world, this.features, destination, from, radius, skipKnown);
            others &= next == null || Arrays.equals(next, at) != skipKnown;
        }
        this.report.check(
            found > 0 && others && slowest < MAX_MILLIS,
            String.format(
                "%s: %d of %d found at%s, %.0f ms each and %.0f ms at most, %s",
                destination,
                found,
                FROM.length,
                places,
                all / FROM.length,
                slowest,
                skipKnown ? "the next map leads to another one" : "the next map leads to the same one"));
    }
}
