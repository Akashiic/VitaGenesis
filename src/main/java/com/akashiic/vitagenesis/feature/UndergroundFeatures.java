package com.akashiic.vitagenesis.feature;

import static com.akashiic.vitagenesis.overworld.biome.OverworldBiome.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.function.LongFunction;

import net.minecraft.init.Blocks;
import net.minecraftforge.common.util.ForgeDirection;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.CaveConfig;
import com.akashiic.vitagenesis.FeatureConfig;
import com.akashiic.vitagenesis.OverworldConfig;
import com.akashiic.vitagenesis.api.IDeepContext;
import com.akashiic.vitagenesis.api.Step;
import com.akashiic.vitagenesis.layer.LavaOres;
import com.akashiic.vitagenesis.layer.LayerConfig;
import com.akashiic.vitagenesis.layer.Ores;
import com.akashiic.vitagenesis.nether.noise.FeatureRandom;
import com.akashiic.vitagenesis.noise.FloatNoise;
import com.akashiic.vitagenesis.overworld.OverworldEvents;
import com.akashiic.vitagenesis.overworld.OverworldGenerator;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiomes;
import com.akashiic.vitagenesis.structure.DeepStructures;
import com.akashiic.vitagenesis.structure.StructureKind;
import com.akashiic.vitagenesis.structure.Structures;

/**
 * What 26.4 puts under the ground, in chunks that have its ground: the lakes, ores, caves and springs of all heights
 * with the seeds, the order and the biomes of the game, so that each feature draws the numbers that it draws there.
 * {@link CaveFeatures} is for the chunks of the old ground and stays as it was.
 * <p>
 * With another floor than -64, counts over heights from the bottom are scaled like there, and the ores below 0 are
 * those
 * of {@link Ores}. One instance per world seed; main thread only.
 */
final class UndergroundFeatures {

    /** The floor of 26.4. */
    private static final int FLOOR = -64;
    private static final int TOP = 319;
    private static final int MAX = Placement.MAX_TERRAIN_HEIGHT;
    /** The highest water of a spring. */
    private static final int SPRING_TOP = 192;
    private static final int NONE = Integer.MIN_VALUE;
    /** The height at which features of other mods get the biome of a column. */
    private static final int COLUMN_Y = -32;

    private static final long DARK = OverworldBiomes.mask(DEEP_DARK);
    private static final long LUSH = OverworldBiomes.mask(LUSH_CAVES);
    private static final long DRIPSTONE = OverworldBiomes.mask(DRIPSTONE_CAVES);
    private static final long SULFUR = OverworldBiomes.mask(SULFUR_CAVES);
    private static final long ICE = OverworldBiomes.mask(ICE_CAVES);
    private static final long FOSSILS = OverworldBiomes.mask(DESERT, SWAMP, MANGROVE_SWAMP);
    private static final long FROZEN = OverworldBiomes.mask(GROVE, SNOWY_SLOPES, FROZEN_PEAKS, JAGGED_PEAKS);

    /** Everything of a feature in a chunk, with the random that the game gives it there. */
    private interface Placer {

        void place(Level lv, Random r);
    }

    private interface At {

        void place(int x, int y, int z);
    }

    private interface Heights {

        int next();
    }

    static final class Feature {

        final String name;
        final int step;
        final int index;
        private final long biomes;
        private final BooleanSupplier enabled;
        private final Placer placer;

        private Feature(String name, int step, int index, long biomes, BooleanSupplier enabled, Placer placer) {
            this.name = name;
            this.step = step;
            this.index = index;
            this.biomes = biomes;
            this.enabled = enabled;
            this.placer = placer;
        }

        void place(Level lv, FeatureRandom random, long decorationSeed) {
            if (!this.enabled.getAsBoolean() || !lv.ground.hasAny(this.biomes)) return;
            random.setFeatureSeed(decorationSeed, this.index, this.step);
            this.placer.place(lv, random);
        }
    }

    private static final int LAKES = 1;
    private static final int LOCAL_MODIFICATIONS = 2;
    private static final int UNDERGROUND_STRUCTURES = 3;
    private static final int UNDERGROUND_ORES = 6;
    private static final int UNDERGROUND_DECORATION = 7;
    private static final int FLUID_SPRINGS = 8;
    private static final int VEGETAL_DECORATION = 9;

    private final FloatNoise geodeNoise;
    private final FeatureRandom random = new FeatureRandom();
    /** By step and index. */
    final List<Feature> features = new ArrayList<>();

    UndergroundFeatures(long seed) {
        this.geodeNoise = FloatNoise.geode(seed);
        this.lakes();
        this.localModifications();
        this.ores();
        this.decoration();
        this.springsAndPlants();
        this.features.sort((a, b) -> a.step != b.step ? a.step - b.step : a.index - b.index);
    }

    static boolean isIn(Level lv, int x, int y, int z, long biomes) {
        OverworldBiome biome = lv.ground.biome(x, y, z);
        return biome != null && (biomes >> biome.ordinal() & 1L) != 0L;
    }

    // --------------------------------------------------------------------------------------------- the decoration

    /**
     * @param old for what is the same over the old ground: the random of a chunk and the structures of other mods
     */
    void decorate(IDeepRegion below, OverworldGenerator generator, CaveFeatures old) {
        OverworldRegion region = new OverworldRegion(below, generator);
        Level lv = new Level(region, region);
        int cx = region.centerChunkX();
        int cz = region.centerChunkZ();
        int ceiling = CaveConfig.settings()
            .ceiling();
        IDeepContext context = context(region, ceiling);
        LongFunction<Random> external = salt -> old.random(cx, cz, salt);
        DeepStructures structures = CaveConfig.enabled ? Structures.deep(region.world(), old) : null;
        long seed = this.random.setDecorationSeed(region.seed(), cx << 4, cz << 4);
        try {
            this.run(LAKES, lv, seed);
            this.run(LOCAL_MODIFICATIONS, lv, seed);
            ExternalFeatures.run(Step.LOCAL_MODIFICATIONS, below, context, external);
            // the structures of a step come before its features: a dungeon may open into a trial chamber
            Structures.underground(region, region::flow, seed);
            if (structures != null) structures.place(StructureKind.TRIAL_CHAMBERS, region, ceiling, seed);
            this.run(UNDERGROUND_STRUCTURES, lv, seed);
            ExternalFeatures.run(Step.UNDERGROUND_STRUCTURES, below, context, external);
            Structures.decorate(region, region::flow, seed);
            Ores.Veins veins = OreVein.below(lv);
            Ores.IceCaves ice = (x, y, z) -> isIn(lv, x, y, z, ICE);
            if (isOfficial(lv)) Ores.placeModded(below, salt -> old.random(cx, cz, salt), ice, veins);
            else Ores.place(below, salt -> old.random(cx, cz, salt), ice, veins);
            LavaOres.place(below, salt -> old.random(cx, cz, salt));
            this.run(UNDERGROUND_ORES, lv, seed);
            ExternalFeatures.run(Step.UNDERGROUND_ORES, below, context, external);
            if (structures != null) structures.place(StructureKind.ANCIENT_CITY, region, ceiling, seed);
            this.run(UNDERGROUND_DECORATION, lv, seed);
            ExternalFeatures.run(Step.UNDERGROUND_DECORATION, below, context, external);
            this.run(FLUID_SPRINGS, lv, seed);
            ExternalFeatures.run(Step.FLUID_SPRINGS, below, context, external);
            this.run(VEGETAL_DECORATION, lv, seed);
            ExternalFeatures.run(Step.VEGETAL_DECORATION, below, context, external);
        } finally {
            region.finish();
        }
    }

    private void run(int step, Level lv, long seed) {
        for (Feature feature : this.features) if (feature.step == step) feature.place(lv, this.random, seed);
    }

    private static IDeepContext context(OverworldRegion region, int ceiling) {
        return new IDeepContext() {

            @Override
            public int ceiling() {
                return ceiling;
            }

            @Override
            public String caveBiome(int x, int z) {
                return this.caveBiome(x, COLUMN_Y, z);
            }

            @Override
            public String caveBiome(int x, int y, int z) {
                OverworldBiome biome = region.biome(x, y, z);
                return biome == null ? CAVE_NORMAL : CaveFeatures.name(CaveFeatures.cave(biome));
            }
        };
    }

    /** Whether the ores below 0 are those of the game too, block for block, and not those of {@link Ores}. */
    private static boolean isOfficial(Level lv) {
        return lv.minY == FLOOR && !OverworldConfig.oldOres
            && LayerConfig.ores
            && LayerConfig.oreCountMultiplier == 1.0D;
    }

    // ------------------------------------------------------------------------------------------------- placement

    private void add(String name, int step, int index, long biomes, BooleanSupplier enabled, Placer placer) {
        this.features
            .add(new Feature(name, step, index, biomes, () -> CaveConfig.enabled && enabled.getAsBoolean(), placer));
    }

    /** A count over heights from the bottom of the world to {@code top}. */
    private static int count(Level lv, Random r, int count, int top) {
        return lv.minY == FLOOR ? count : Placement.scaledCount(r, count, lv.minY, top);
    }

    /** How many monster rooms a chunk tries to place below 0. */
    static int deepRooms(Level lv, Random r) {
        return lv.minY == FLOOR ? 4 : Placement.stochastic(r, 4 * Placement.growth(lv.minY, 6, -1));
    }

    /** Somewhere in the chunk, {@code count} times. */
    private static void inSquare(Level lv, Random r, int count, Heights heights, At at) {
        int bx = lv.region.centerChunkX() << 4;
        int bz = lv.region.centerChunkZ() << 4;
        for (int i = 0; i < count; i++) {
            int x = bx + r.nextInt(16);
            int z = bz + r.nextInt(16);
            at.place(x, heights.next(), z);
        }
    }

    /** At heights from the bottom to 256, the most common ones. */
    private static void anywhere(Level lv, Random r, int min, int max, At at) {
        int count = count(lv, r, min == max ? min : Placement.uniform(r, min, max), MAX);
        inSquare(lv, r, count, () -> Placement.uniform(r, lv.minY, MAX), at);
    }

    private static void anywhere(Level lv, Random r, int min, int max, long biomes, At at) {
        anywhere(lv, r, min, max, (x, y, z) -> { if (isIn(lv, x, y, z, biomes)) at.place(x, y, z); });
    }

    private static void beside(Level lv, Random r, int count, int dy, Placement.Test wall, long biomes, At at) {
        beside(lv, r, count, count, dy, wall, biomes, at);
    }

    /** From heights in the air to the first solid block above or below, and back by one. */
    private static void beside(Level lv, Random r, int min, int max, int dy, Placement.Test wall, long biomes, At at) {
        anywhere(lv, r, min, max, (x, y, z) -> {
            int hit = Placement.scan(lv, x, y, z, dy, wall, lv::air, 12);
            if (hit != NONE && isIn(lv, x, hit - dy, z, biomes)) at.place(x, hit - dy, z);
        });
    }

    // ------------------------------------------------------------------------------------------------- the lists

    private void lakes() {
        Lake lava = new Lake(Blocks.lava, Blocks.stone, null, true);
        this.add("lake_lava_underground", LAKES, 0, ~DARK, () -> OverworldEvents.mayHaveLavaLakes(), (lv, r) -> {
            if (r.nextFloat() >= 1.0F / 9.0F) return;
            inSquare(lv, r, 1, () -> Placement.uniform(r, 0, TOP), (x, y, z) -> {
                Placement.Test wall = (a, b, c) -> b - 5 >= lv.minY && !lv.air(a, b, c);
                int hit = Placement.scan(lv, x, y, z, -1, wall, (a, b, c) -> true, 32);
                if (hit != NONE && hit <= lv.ground.oceanFloor(x, z) - 5 && isIn(lv, x, hit, z, ~DARK))
                    lava.place(lv, r, x, hit, z);
            });
        });
        this.add("lake_lava_surface", LAKES, 1, ~DARK, () -> OverworldEvents.mayHaveLavaLakes(), (lv, r) -> {
            if (r.nextFloat() >= 1.0F / 200.0F) return;
            inSquare(lv, r, 1, () -> 0, (x, y, z) -> {
                int surface = lv.ground.surface(x, z);
                if (surface > lv.minY && isIn(lv, x, surface, z, ~DARK)) lava.place(lv, r, x, surface, z);
            });
        });
        this.add(
            "rooted_sulfur_spring",
            LAKES,
            2,
            SULFUR,
            () -> hasSulfur() && FeatureConfig.caveMarkers && Structures.isOpen(),
            (lv, r) -> beside(lv, r, 1, 2, 1, lv::solid, SULFUR, (x, y, z) -> RootSystem.SULFUR.place(lv, r, x, y, z)));
        this.add("sulfur_pool", LAKES, 3, SULFUR, UndergroundFeatures::hasSulfur, (lv, r) -> {
            anywhere(lv, r, 256, 256, (x, y, z) -> {
                if (!lv.solid(x, y, z)) return;
                int hit = Placement.scan(lv, x, y, z, 1, lv::air, (a, b, c) -> true, 32);
                if (hit != NONE && lv.block(x, hit - 1, z) == CaveBlocks.sulfur && isIn(lv, x, hit - 1, z, SULFUR))
                    SulfurPool.place(lv, r, x, hit - 1, z);
            });
        });
    }

    private static boolean hasSulfur() {
        return FeatureConfig.sulfurCaves && CaveBlocks.sulfurCaves;
    }

    private static boolean hasIce() {
        return FeatureConfig.iceCaves && CaveBlocks.iceCaves;
    }

    private static boolean hasDripstone() {
        return FeatureConfig.dripstoneCaves && CaveBlocks.dripstone;
    }

    private static boolean hasLush() {
        return FeatureConfig.lushCaves && CaveBlocks.lush;
    }

    private void localModifications() {
        this.add(
            "amethyst_geode",
            LOCAL_MODIFICATIONS,
            2,
            -1L,
            () -> FeatureConfig.geodes && CaveBlocks.geodes,
            (lv, r) -> {
                if (r.nextFloat() >= 1.0F / 24.0F * Placement.growth(lv.minY, 6, 30)) return;
                inSquare(
                    lv,
                    r,
                    1,
                    () -> Placement.uniform(r, lv.minY + 6, 30),
                    (x, y, z) -> { Geode.place(lv, r, x, y, z, this.geodeNoise::get); });
            });
        this.add("large_icicle", LOCAL_MODIFICATIONS, 3, ICE, UndergroundFeatures::hasIce, (lv, r) -> {
            Speleothem icicle = Speleothem.largeIcicle();
            anywhere(lv, r, 48, 64, ICE, (x, y, z) -> icicle.large(lv, r, x, y, z));
        });
        this.add("large_dripstone", LOCAL_MODIFICATIONS, 4, DRIPSTONE, UndergroundFeatures::hasDripstone, (lv, r) -> {
            Speleothem dripstone = Speleothem.newDripstone();
            anywhere(lv, r, 10, 48, DRIPSTONE, (x, y, z) -> dripstone.large(lv, r, x, y, z));
        });
        BooleanSupplier fossils = () -> FeatureConfig.fossils && CaveBlocks.bone != null && Structures.isOpen();
        this.add("fossil_upper", UNDERGROUND_STRUCTURES, 0, FOSSILS, fossils, (lv, r) -> {
            if (r.nextFloat() >= 1.0F / 64.0F) return;
            inSquare(
                lv,
                r,
                1,
                () -> Placement.uniform(r, 0, TOP),
                (x, y, z) -> { if (isIn(lv, x, y, z, FOSSILS)) Fossil.place(lv, r, x, y, z, Blocks.coal_ore); });
        });
        this.add("fossil_lower", UNDERGROUND_STRUCTURES, 1, FOSSILS, fossils, (lv, r) -> {
            if (r.nextFloat() >= 1.0F / 64.0F * Placement.growth(lv.minY, 0, -8)) return;
            inSquare(
                lv,
                r,
                1,
                () -> Placement.uniform(r, lv.minY, -8),
                (x, y, z) -> { if (isIn(lv, x, y, z, FOSSILS)) Fossil.place(lv, r, x, y, z, Fossil.diamondOre()); });
        });
        BooleanSupplier rooms = () -> FeatureConfig.monsterRooms && OverworldEvents.mayHaveMonsterRooms();
        this.add(
            "monster_room",
            UNDERGROUND_STRUCTURES,
            2,
            -1L,
            rooms,
            (lv, r) -> {
                inSquare(lv, r, 10, () -> Placement.uniform(r, 0, TOP), (x, y, z) -> MonsterRoom.place(lv, r, x, y, z));
            });
        this.add("monster_room_deep", UNDERGROUND_STRUCTURES, 3, -1L, rooms, (lv, r) -> {
            inSquare(
                lv,
                r,
                deepRooms(lv, r),
                () -> Placement.uniform(r, lv.minY + 6, -1),
                (x, y, z) -> MonsterRoom.place(lv, r, x, y, z));
        });
    }

    private void ores() {
        for (OverworldOres.Ore ore : OverworldOres.create()) {
            this.features.add(
                new Feature(
                    ore.name,
                    UNDERGROUND_ORES,
                    ore.index,
                    ore.biomes,
                    () -> !OverworldConfig.oldOres && OverworldEvents.mayHave(ore.kind.name()),
                    (lv, r) -> ore.place(lv, r, isOfficial(lv) || LayerConfig.ores && ore.isOfAbove() ? lv.minY : 0)));
        }
        OverworldOres.Ore clay = OverworldOres.clay();
        this.add(
            clay.name,
            UNDERGROUND_ORES,
            clay.index,
            LUSH,
            UndergroundFeatures::hasLush,
            (lv, r) -> { clay.place(lv, r, lv.minY); });
        OverworldOres.Ore infested = OverworldOres.infested();
        this.features.add(
            new Feature(
                infested.name,
                UNDERGROUND_DECORATION,
                infested.index,
                infested.biomes,
                () -> !OverworldConfig.oldOres,
                (lv, r) -> infested.place(lv, r, lv.minY)));
        BooleanSupplier magma = () -> FeatureConfig.underwaterMagma && CaveBlocks.magma != null;
        this.add("underwater_magma", UNDERGROUND_ORES, 47, ~ICE, magma, (lv, r) -> {
            anywhere(lv, r, 44, 52, (x, y, z) -> {
                if (y <= lv.ground.oceanFloor(x, z) - 2 && isIn(lv, x, y, z, ~ICE)) {
                    UnderwaterMagma.place(lv, r, x, y, z);
                }
            });
        });
    }

    private void decoration() {
        this.iceCaves();
        BooleanSupplier dark = CaveFeatures::deepDark;
        this.add(
            "sculk_vein",
            UNDERGROUND_DECORATION,
            4,
            DARK,
            dark,
            (lv, r) -> { anywhere(lv, r, 204, 250, DARK, (x, y, z) -> SculkPatches.vein(lv, r, x, y, z)); });
        this.add(
            "sculk_patch_deep_dark",
            UNDERGROUND_DECORATION,
            5,
            DARK,
            dark,
            (lv, r) -> { anywhere(lv, r, 256, 256, DARK, (x, y, z) -> SculkPatches.deepDark(lv, r, x, y, z)); });
        this.add("sulfur_spike_cluster", UNDERGROUND_DECORATION, 6, SULFUR, UndergroundFeatures::hasSulfur, (lv, r) -> {
            Speleothem spikes = Speleothem.sulfur();
            anywhere(lv, r, 48, 96, SULFUR, (x, y, z) -> spikes.cluster(lv, r, x, y, z, Speleothem.Cluster.SULFUR));
        });
        this.add(
            "sulfur_spike",
            UNDERGROUND_DECORATION,
            7,
            SULFUR,
            UndergroundFeatures::hasSulfur,
            (lv, r) -> { pointed(lv, r, Speleothem.sulfur(), SULFUR); });
        this.add(
            "dripstone_cluster",
            UNDERGROUND_DECORATION,
            8,
            DRIPSTONE,
            UndergroundFeatures::hasDripstone,
            (lv, r) -> {
                Speleothem dripstone = Speleothem.newDripstone();
                anywhere(
                    lv,
                    r,
                    48,
                    96,
                    DRIPSTONE,
                    (x, y, z) -> dripstone.cluster(lv, r, x, y, z, Speleothem.Cluster.DRIPSTONE));
            });
        this.add(
            "pointed_dripstone",
            UNDERGROUND_DECORATION,
            9,
            DRIPSTONE,
            UndergroundFeatures::hasDripstone,
            (lv, r) -> { pointed(lv, r, Speleothem.newDripstone(), DRIPSTONE); });
    }

    /** Groups of 1 to 5 on floors and ceilings. */
    private static void pointed(Level lv, Random r, Speleothem kind, long biomes) {
        anywhere(lv, r, 192, 256, (x0, y0, z0) -> {
            int size = Placement.uniform(r, 1, 5);
            for (int i = 0; i < size; i++) {
                int x = x0 + Placement.clampedNormalInt(r, 0.0F, 3.0F, -10, 10);
                int y = y0 + Placement.clampedNormalInt(r, 0.0F, 0.6F, -2, 2);
                int z = z0 + Placement.clampedNormalInt(r, 0.0F, 3.0F, -10, 10);
                if (!isIn(lv, x, y, z, biomes)) continue;
                int dy = r.nextInt(2) == 0 ? -1 : 1;
                int hit = Placement.scan(lv, x, y, z, dy, lv::solid, lv::airOrWater, 12);
                if (hit != NONE) kind.pointed(lv, r, x, hit - dy, z);
            }
        });
    }

    private void iceCaves() {
        this.add("snow_layers", UNDERGROUND_DECORATION, 0, ICE, UndergroundFeatures::hasIce, (lv, r) -> {
            anywhere(lv, r, 16, 24, (x0, y0, z0) -> {
                for (int i = 0; i < 32; i++) {
                    int x = x0 + Placement.trapezoid(r, 4);
                    int y = y0 + Placement.trapezoid(r, 0);
                    int z = z0 + Placement.trapezoid(r, 4);
                    int hit = Placement.scan(lv, x, y, z, -1, lv::solid, lv::air, 32);
                    if (hit != NONE && isIn(lv, x, hit + 1, z, ICE)) IceCaves.snow(lv, x, hit + 1, z);
                }
            });
        });
        this.add("ice_crystals", UNDERGROUND_DECORATION, 1, ICE, UndergroundFeatures::hasIce, (lv, r) -> {
            Placement.Test packedIce = (x, y, z) -> lv.block(x, y, z) == Blocks.packed_ice;
            anywhere(lv, r, 48, 64, (x0, y0, z0) -> {
                for (int i = 0; i < 2; i++) {
                    int x = x0 + Placement.trapezoid(r, 2);
                    int y = y0 + Placement.trapezoid(r, 0);
                    int z = z0 + Placement.trapezoid(r, 2);
                    int hit = Placement.scan(lv, x, y, z, -1, packedIce, lv::air, 32);
                    if (hit != NONE && isIn(lv, x, hit + 1, z, ICE)) IceCaves.crystal(lv, x, hit + 1, z);
                }
            });
        });
        this.add("icicle_cluster", UNDERGROUND_DECORATION, 2, ICE, UndergroundFeatures::hasIce, (lv, r) -> {
            Speleothem icicle = Speleothem.icicle();
            anywhere(lv, r, 24, 64, ICE, (x, y, z) -> icicle.cluster(lv, r, x, y, z, Speleothem.Cluster.ICICLE));
        });
        this.add("ice_crevasse", UNDERGROUND_DECORATION, 3, ICE, UndergroundFeatures::hasIce, (lv, r) -> {
            int count = count(lv, r, 16, TOP - 64 - 24);
            inSquare(lv, r, count, () -> Placement.uniform(r, lv.minY + 24, TOP - 64), (x, y, z) -> {
                int hit = Placement.scan(lv, x, y, z, -1, (a, b, c) -> IceCaves.carvable(lv, a, b, c), lv::air, 8);
                if (hit != NONE && isIn(lv, x, hit, z, ICE)) IceCaves.crevasse(lv, r, x, hit, z);
            });
        });
    }

    private void springsAndPlants() {
        BooleanSupplier springs = () -> FeatureConfig.springs && OverworldEvents.mayHaveSprings();
        this.add("spring_water", FLUID_SPRINGS, 0, ~DARK, springs, (lv, r) -> {
            inSquare(
                lv,
                r,
                count(lv, r, 25, SPRING_TOP),
                () -> Placement.uniform(r, lv.minY, SPRING_TOP),
                (x, y, z) -> { if (isIn(lv, x, y, z, ~DARK)) Springs.water(lv, x, y, z); });
        });
        this.add("spring_lava", FLUID_SPRINGS, 1, ~DARK, springs, (lv, r) -> {
            inSquare(
                lv,
                r,
                20,
                () -> lavaHeight(lv, r),
                (x, y, z) -> { if (isIn(lv, x, y, z, ~DARK)) Springs.lava(lv, x, y, z); });
        });
        this.add("spring_lava_frozen", FLUID_SPRINGS, 2, FROZEN, springs, (lv, r) -> {
            inSquare(
                lv,
                r,
                20,
                () -> lavaHeight(lv, r),
                (x, y, z) -> { if (isIn(lv, x, y, z, FROZEN)) Springs.frozenLava(lv, x, y, z); });
        });
        BooleanSupplier lichen = () -> FeatureConfig.glowLichen && CaveBlocks.glowLichen != null;
        this.add("glow_lichen", VEGETAL_DECORATION, 0, ~ICE, lichen, (lv, r) -> {
            int bx = lv.region.centerChunkX() << 4;
            int bz = lv.region.centerChunkZ() << 4;
            int count = count(lv, r, Placement.uniform(r, 104, 157), MAX);
            for (int i = 0; i < count; i++) {
                int y = Placement.uniform(r, lv.minY, MAX);
                int x = bx + r.nextInt(16);
                int z = bz + r.nextInt(16);
                if (y <= lv.ground.oceanFloor(x, z) - 13 && isIn(lv, x, y, z, ~ICE)) GlowLichen.place(lv, r, x, y, z);
            }
        });
        BooleanSupplier lush = UndergroundFeatures::hasLush;
        this.add(
            "lush_caves_ceiling_vegetation",
            VEGETAL_DECORATION,
            30,
            LUSH,
            lush,
            (lv, r) -> {
                beside(lv, r, 125, 1, lv::solid, LUSH, (x, y, z) -> LushCaves.ceilingVegetation(lv, r, x, y, z));
            });
        this.add("cave_vines", VEGETAL_DECORATION, 31, LUSH, lush, (lv, r) -> {
            Placement.Test ceiling = (x, y, z) -> lv.sturdy(x, y, z, ForgeDirection.DOWN);
            beside(lv, r, 188, 1, ceiling, LUSH, (x, y, z) -> LushCaves.caveVinesColumn(lv, r, x, y, z));
        });
        this.add("lush_caves_clay", VEGETAL_DECORATION, 32, LUSH, lush, (lv, r) -> {
            boolean dripleaves = CaveFeatures.dripleaves();
            beside(lv, r, 62, -1, lv::solid, LUSH, (x, y, z) -> LushCaves.clay(lv, r, x, y, z, dripleaves));
        });
        this.add(
            "lush_caves_vegetation",
            VEGETAL_DECORATION,
            33,
            LUSH,
            lush,
            (lv, r) -> {
                beside(lv, r, 125, -1, lv::solid, LUSH, (x, y, z) -> LushCaves.floorVegetation(lv, r, x, y, z));
            });
        this.add(
            "rooted_azalea_tree",
            VEGETAL_DECORATION,
            34,
            LUSH,
            () -> hasLush() && FeatureConfig.caveMarkers && RootSystem.hasAzaleas(),
            (lv, r) -> beside(lv, r, 1, 2, 1, lv::solid, LUSH, (x, y, z) -> RootSystem.AZALEA.place(lv, r, x, y, z)));
        this.add(
            "spore_blossom",
            VEGETAL_DECORATION,
            35,
            LUSH,
            CaveFeatures::sporeBlossoms,
            (lv, r) -> { beside(lv, r, 25, 1, lv::solid, LUSH, (x, y, z) -> LushCaves.sporeBlossom(lv, x, y, z)); });
        this.add(
            "classic_vines_cave_feature",
            VEGETAL_DECORATION,
            36,
            LUSH,
            lush,
            (lv, r) -> { anywhere(lv, r, 256, 256, LUSH, (x, y, z) -> LushCaves.vines(lv, r, x, y, z)); });
    }

    private static int lavaHeight(Level lv, Random r) {
        return Placement.veryBiasedToBottom(r, lv.minY, Placement.BELOW_TOP_8, 8);
    }
}
