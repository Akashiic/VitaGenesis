package com.akashiic.vitagenesis.overworld.feature;

import static com.akashiic.vitagenesis.overworld.feature.Features.chance;
import static com.akashiic.vitagenesis.overworld.feature.Features.plant;

/** Everything but the trees themselves that grows or lies on the surface in 26.4.1, with the names of its data. */
final class Plants {

    private Plants() {}

    static final Check AIR = Check.has(Traits.AIR);
    static final Check IN_WATER = Check.is("water");
    static final Check IN_WATER_SOURCE = Check.has(Traits.WATER);
    static final Check BY_WATER = Check.any(
        IN_WATER_SOURCE.at(1, -1, 0),
        IN_WATER_SOURCE.at(-1, -1, 0),
        IN_WATER_SOURCE.at(0, -1, 1),
        IN_WATER_SOURCE.at(0, -1, -1));
    /** Sand without a cave under it. */
    static final Check FOR_WELL = Check.all(
        Check.is("sand"),
        Check.all(
            Pos.box(new Pos(-2, -2, -2), new Pos(2, -1, 2))
                .stream()
                .map(
                    pos -> Check.not(Check.has(Traits.AIR))
                        .at(pos.x, pos.y, pos.z))
                .toArray(Check[]::new)));
    private static final Check SHADED = Check.any(
        Check.below(Surface.MOTION_BLOCKING),
        Check.has(Traits.OVERRIDES_MUSHROOM_LIGHT_REQUIREMENT)
            .at(0, -1, 0));
    private static final Check ON_GRASS_BLOCK = Check.is("grass_block")
        .at(0, -1, 0);
    static final Check IN_AIR_ON_GRASS = Check.all(AIR, ON_GRASS_BLOCK);
    static final Check NOT_ON_PODZOL = Check.all(
        AIR,
        Check.not(
            Check.is("podzol")
                .at(0, -1, 0)));
    static final Check FOR_MUSHROOM = Check.all(AIR, SHADED);
    static final Check FOR_SUGAR_CANE = Check.all(AIR, Check.canHold("sugar_cane"), BY_WATER);
    static final Check FOR_FIREFLIES = Check.all(AIR, Check.canHold("firefly_bush"), BY_WATER);
    static final Check FOR_CACTUS = Check.all(AIR, Check.canHold("cactus"));
    static final Check FOR_MELON = Check
        .all(Check.has(Traits.REPLACEABLE), Check.not(Check.has(Traits.WATER | Traits.LIQUID)), ON_GRASS_BLOCK);
    static final Check FOR_KELP = Check.all(
        IN_WATER,
        IN_WATER.at(0, 1, 0),
        Check.has(Traits.STURDY_TOP)
            .at(0, -1, 0),
        Check.not(
            Check.has(Traits.CANNOT_SUPPORT_KELP)
                .at(0, -1, 0)));

    static final Feature FOREST_ROCK = Features.boulder("mossy_cobblestone", Traits.FOREST_ROCK_CAN_PLACE_ON);
    static final Feature ICEBERG_PACKED = new Iceberg("packed_ice");
    static final Feature ICEBERG_BLUE = new Iceberg("blue_ice");
    static final Feature BLUE_ICE = new BlueIce();
    static final Feature ICE_SPIKE = new IceSpike();
    static final Feature DESERT_WELL = new DesertWell();
    static final Feature ICE_PATCH = Features.disk(
        Pick.just("packed_ice"),
        Ints.uniform(2, 3),
        1,
        "dirt",
        "grass_block",
        "podzol",
        "coarse_dirt",
        "mycelium",
        "snow_block",
        "ice");
    static final Feature DISK_SAND = Features
        .disk(Pick.when(AIR.at(0, -1, 0), "sandstone", "sand"), Ints.uniform(2, 6), 2, "dirt", "grass_block");
    static final Feature DISK_CLAY = Features.disk(Pick.just("clay"), Ints.uniform(2, 3), 1, "dirt", "clay");
    static final Feature DISK_GRAVEL = Features.disk(Pick.just("gravel"), Ints.uniform(2, 5), 2, "dirt", "grass_block");
    static final Feature DISK_GRASS = Features.disk(
        Pick.when(
            Check.any(Check.has(Traits.SOLID), IN_WATER_SOURCE)
                .at(0, 1, 0),
            "dirt",
            "grass_block"),
        Ints.uniform(2, 6),
        2,
        "dirt",
        "mud");
    static final Feature FREEZE_TOP_LAYER = new SnowAndIce();

    static final Feature GRASS = plant("short_grass");
    static final Feature TALL_GRASS = plant("tall_grass");
    static final Feature TAIGA_GRASS = mix("short_grass", 1, "fern", 4);
    static final Feature GRASS_JUNGLE = mix("short_grass", 3, "fern", 1);
    static final Feature LARGE_FERN = plant("large_fern");
    static final Feature DRY_GRASS = mix("short_dry_grass", 1, "tall_dry_grass", 1);
    static final Feature DEAD_BUSH = plant("dead_bush");
    static final Feature BUSH = plant("bush");
    static final Feature RED_SHRUB = plant("red_shrub");
    static final Feature FIREFLY_BUSH = plant("firefly_bush");
    static final Feature BERRY_BUSH = plant("sweet_berry_bush[age=3]");
    static final Feature LEAF_LITTER = plant(Pick.scattered("leaf_litter", "segment_amount", 3));
    static final Feature BROWN_MUSHROOM = plant("brown_mushroom");
    static final Feature RED_MUSHROOM = plant("red_mushroom");
    static final Feature PUMPKIN = plant("pumpkin");
    static final Feature MELON = plant("melon");
    static final Feature WATERLILY = plant("lily_pad");
    static final Feature SUGAR_CANE = Features
        .column(AIR, false, Features.layer(Ints.biasedToBottom(2, 4), Pick.just("sugar_cane")));
    static final Feature CACTUS = Features.column(
        AIR,
        false,
        Features.layer(Ints.biasedToBottom(1, 3), Pick.just("cactus")),
        Features.layer(Ints.orOneMore(0, 4), Pick.just("cactus_flower")));

    static final Feature FLOWER_DEFAULT = mix("poppy", 2, "dandelion", 1);
    static final Feature FLOWER_SWAMP = plant("blue_orchid");
    static final Feature FLOWER_CHERRY = plant(Pick.scattered("pink_petals", "flower_amount", 4));
    static final Feature FLOWER_PALE_GARDEN = plant("closed_eyeblossom");
    static final Feature WILDFLOWER = plant(Pick.scattered("wildflowers", "flower_amount", 4));
    static final Feature SUNFLOWER = plant("sunflower");
    static final Feature FLOWER_PLAIN = plant(
        Pick.byThreshold(
            0.005F,
            -0.8F,
            0.33333334F,
            "dandelion",
            new String[] { "orange_tulip", "red_tulip", "pink_tulip", "white_tulip" },
            new String[] { "poppy", "azure_bluet", "oxeye_daisy", "cornflower" }));
    static final Feature FLOWER_FLOWER_FOREST = plant(
        Pick.byNoise(
            0.020833334F,
            "dandelion",
            "poppy",
            "allium",
            "azure_bluet",
            "red_tulip",
            "orange_tulip",
            "white_tulip",
            "pink_tulip",
            "oxeye_daisy",
            "cornflower",
            "lily_of_the_valley"));
    static final Feature FLOWER_MEADOW = plant(
        Pick.byTwoNoises(
            1,
            3,
            "tall_grass",
            "allium",
            "poppy",
            "azure_bluet",
            "dandelion",
            "cornflower",
            "oxeye_daisy",
            "short_grass"));
    static final Feature FOREST_FLOWERS = Features
        .anyOf(bunch("lilac"), bunch("rose_bush"), bunch("peony"), bunch("lily_of_the_valley"));

    static final Feature VINES = Features.VINES;
    static final Feature BAMBOO_NO_PODZOL = Features.bamboo(0.0F);
    static final Feature BAMBOO_SOME_PODZOL = Features.bamboo(0.2F);
    static final Feature PALE_MOSS_PATCH = new MossPatch(
        plant(
            Pick.weighted(
                new Weighted<State>().add(State.of("pale_moss_carpet"), 25)
                    .add(State.of("short_grass"), 25)
                    .add(State.of("tall_grass"), 10))));

    static final Feature SEAGRASS_SHORT = seagrass(30);
    static final Feature SEAGRASS_SLIGHTLY_LESS_SHORT = seagrass(40);
    static final Feature SEAGRASS_MID = seagrass(60);
    static final Feature SEAGRASS_TALL = seagrass(80);
    static final Feature KELP = Features.column(
        Check.all(IN_WATER, IN_WATER.at(0, 1, 0)),
        true,
        Features.layer(Ints.uniform(0, 9), Pick.just("kelp_plant")),
        Features.layer(Ints.constant(1), Pick.numbered("kelp", "age", Ints.uniform(20, 23))));
    static final Feature SEA_PICKLE = plant(
        Pick.numbered("sea_pickle[waterlogged=true]", "pickles", Ints.uniform(1, 4)));

    private static final Feature HUGE_BROWN_MUSHROOM = new HugeMushroom(false);
    private static final Feature HUGE_RED_MUSHROOM = new HugeMushroom(true);
    static final Feature MUSHROOM_ISLAND_VEGETATION = Features.either(HUGE_RED_MUSHROOM, HUGE_BROWN_MUSHROOM);

    static final Feature TREES_PLAINS = chance(0.33333334F, Trees.FANCY_OAK_BEES_005).chance(0.0125F, Trees.FALLEN_OAK)
        .orElse(Trees.OAK_BEES_005);
    static final Feature TREES_WATER = chance(0.1F, Trees.FANCY_OAK).orElse(Trees.OAK);
    static final Feature TREES_BADLANDS = chance(0.0125F, Trees.FALLEN_OAK).orElse(Trees.OAK_LEAF_LITTER);
    static final Feature TREES_SAVANNA = chance(0.8F, Trees.ACACIA).chance(0.0125F, Trees.FALLEN_OAK)
        .orElse(Trees.OAK);
    static final Feature TREES_BIRCH = chance(0.0125F, Trees.FALLEN_BIRCH).orElse(Trees.BIRCH_BEES_0002);
    static final Feature BIRCH_TALL = chance(0.00625F, Trees.FALLEN_SUPER_BIRCH)
        .chance(0.5F, Trees.SUPER_BIRCH_BEES_0002)
        .chance(0.0125F, Trees.FALLEN_BIRCH)
        .orElse(Trees.BIRCH_BEES_0002);
    static final Feature TREES_BIRCH_AND_OAK_LEAF_LITTER = chance(0.0025F, Trees.FALLEN_BIRCH)
        .chance(0.2F, Trees.BIRCH_BEES_0002_LEAF_LITTER)
        .chance(0.1F, Trees.FANCY_OAK_BEES_0002_LEAF_LITTER)
        .chance(0.0125F, Trees.FALLEN_OAK)
        .orElse(Trees.OAK_BEES_0002_LEAF_LITTER);
    static final Feature TREES_FLOWER_FOREST = chance(0.0025F, Trees.FALLEN_BIRCH).chance(0.2F, Trees.BIRCH_BEES_002)
        .chance(0.1F, Trees.FANCY_OAK_BEES_002)
        .orElse(Trees.OAK_BEES_002);
    static final Feature MEADOW_TREES = chance(0.5F, Trees.FANCY_OAK_BEES).orElse(Trees.SUPER_BIRCH_BEES);
    static final Feature DARK_FOREST_VEGETATION = chance(0.025F, HUGE_BROWN_MUSHROOM).chance(0.05F, HUGE_RED_MUSHROOM)
        .chance(0.6666667F, Trees.DARK_OAK_LEAF_LITTER)
        .chance(0.0025F, Trees.FALLEN_BIRCH)
        .chance(0.2F, Trees.BIRCH_LEAF_LITTER)
        .chance(0.0125F, Trees.FALLEN_OAK)
        .chance(0.1F, Trees.FANCY_OAK_LEAF_LITTER)
        .orElse(Trees.OAK_LEAF_LITTER);
    static final Feature PALE_GARDEN_VEGETATION = chance(0.1F, Trees.PALE_OAK_CREAKING).chance(0.9F, Trees.PALE_OAK)
        .orElse(Trees.PALE_OAK);
    static final Feature TREES_DAPPLED_FOREST = Features.weighted(
        new Weighted<Feature>().add(Trees.RED_POPLAR, 200)
            .add(Trees.ORANGE_POPLAR, 240)
            .add(Trees.YELLOW_POPLAR, 90)
            .add(Trees.SPRUCE, 27)
            .add(Trees.FALLEN_POPLAR, 120));
    static final Feature TREES_WINDSWEPT_HILLS = chance(0.008325F, Trees.FALLEN_SPRUCE).chance(0.666F, Trees.SPRUCE)
        .chance(0.1F, Trees.FANCY_OAK)
        .chance(0.0125F, Trees.FALLEN_OAK)
        .orElse(Trees.OAK);
    static final Feature TREES_TAIGA = chance(0.33333334F, Trees.PINE).chance(0.0125F, Trees.FALLEN_SPRUCE)
        .orElse(Trees.SPRUCE);
    static final Feature TREES_SNOWY = chance(0.0125F, Trees.FALLEN_SPRUCE).orElse(Trees.SPRUCE);
    static final Feature TREES_GROVE = chance(0.33333334F, Trees.PINE_ON_SNOW).orElse(Trees.SPRUCE_ON_SNOW);
    static final Feature TREES_OLD_GROWTH_PINE_TAIGA = chance(0.025641026F, Trees.MEGA_SPRUCE)
        .chance(0.30769232F, Trees.MEGA_PINE)
        .chance(0.33333334F, Trees.PINE)
        .chance(0.0125F, Trees.FALLEN_SPRUCE)
        .orElse(Trees.SPRUCE);
    static final Feature TREES_OLD_GROWTH_SPRUCE_TAIGA = chance(0.33333334F, Trees.MEGA_SPRUCE)
        .chance(0.33333334F, Trees.PINE)
        .chance(0.0125F, Trees.FALLEN_SPRUCE)
        .orElse(Trees.SPRUCE);
    static final Feature TREES_JUNGLE = chance(0.1F, Trees.FANCY_OAK).chance(0.5F, Trees.JUNGLE_BUSH)
        .chance(0.33333334F, Trees.MEGA_JUNGLE)
        .chance(0.0125F, Trees.FALLEN_JUNGLE)
        .orElse(Trees.JUNGLE);
    static final Feature TREES_SPARSE_JUNGLE = chance(0.1F, Trees.FANCY_OAK).chance(0.5F, Trees.JUNGLE_BUSH)
        .chance(0.0125F, Trees.FALLEN_JUNGLE)
        .orElse(Trees.JUNGLE);
    static final Feature BAMBOO_VEGETATION = chance(0.05F, Trees.FANCY_OAK).chance(0.15F, Trees.JUNGLE_BUSH)
        .chance(0.7F, Trees.MEGA_JUNGLE)
        .orElse(GRASS_JUNGLE.at(Step.count(32), Step.scatter(7, 3), Step.where(NOT_ON_PODZOL)));
    static final Feature MANGROVE_VEGETATION = chance(0.85F, Trees.TALL_MANGROVE).orElse(Trees.MANGROVE);

    private static final Feature CORAL_DECORATION = Features
        .together(coralOnTop(), coralFan(Dir.NORTH), coralFan(Dir.EAST), coralFan(Dir.SOUTH), coralFan(Dir.WEST));
    static final Feature WARM_OCEAN_VEGETATION = corals("tube", "brain", "bubble", "fire", "horn");

    static final Feature PILE_HAY = Features.pile(
        // a direction is drawn, not an axis
        Pick.oneOf(
            "hay_block",
            "hay_block",
            "hay_block[axis=z]",
            "hay_block[axis=z]",
            "hay_block[axis=x]",
            "hay_block[axis=x]"));
    static final Feature PILE_ICE = Features.pile(
        Pick.weighted(
            new Weighted<State>().add(State.of("blue_ice"), 1)
                .add(State.of("packed_ice"), 5)));
    static final Feature PILE_MELON = Features.pile(Pick.just("melon"));
    static final Feature PILE_PUMPKIN = Features.pile(
        Pick.weighted(
            new Weighted<State>().add(State.of("pumpkin"), 19)
                .add(State.of("jack_o_lantern"), 1)));
    static final Feature PILE_SNOW = Features.pile(Pick.just("snow"));

    private static Feature mix(String one, int oneWeight, String other, int otherWeight) {
        return plant(
            Pick.weighted(
                new Weighted<State>().add(State.of(one), oneWeight)
                    .add(State.of(other), otherWeight)));
    }

    private static Feature bunch(String flower) {
        return plant(flower).at(Step.count(96), Step.scatter(7, 3), Step.where(AIR));
    }

    /** @param tall how many of 100 have two blocks */
    private static Feature seagrass(int tall) {
        return Features.weighted(
            new Weighted<Feature>().add(plant("tall_seagrass").at(Step.where(IN_WATER.at(0, 1, 0))), tall)
                .add(plant("seagrass"), 100 - tall));
    }

    private static Feature coralOnTop() {
        Feature coral = plant(
            Pick.oneOf(
                "tube_coral",
                "brain_coral",
                "bubble_coral",
                "fire_coral",
                "horn_coral",
                "tube_coral_fan",
                "brain_coral_fan",
                "bubble_coral_fan",
                "fire_coral_fan",
                "horn_coral_fan"));
        return Features.weighted(
            new Weighted<Feature>().add(coral, 20)
                .add(SEA_PICKLE, 3)
                .add((area, random, pos) -> true, 57))
            .at(Step.offset(0, 1, 0));
    }

    private static Feature coralFan(Dir side) {
        Pick fan = Pick
            .oneOf(
                "tube_coral_wall_fan",
                "brain_coral_wall_fan",
                "bubble_coral_wall_fan",
                "fire_coral_wall_fan",
                "horn_coral_wall_fan")
            .facing(side);
        return plant(fan).at(Step.chance(0.2F), Step.offset(side.x, side.y, side.z), Step.where(IN_WATER));
    }

    /** A tree, a claw or a mushroom of one of the kinds. */
    private static Feature corals(String... kinds) {
        Step inSea = Step.where(Check.all(Check.any(IN_WATER, Check.has(Traits.CORALS)), IN_WATER.at(0, 1, 0)));
        Feature[] all = new Feature[kinds.length * 3];
        for (int i = 0; i < kinds.length; i++) {
            Feature block = Features.together(plant(kinds[i] + "_coral_block"), CORAL_DECORATION);
            all[i * 3] = Features.coralTree(block.at(inSea));
            all[i * 3 + 1] = Features.coralClaw(block.at(inSea));
            all[i * 3 + 2] = block.at(
                Step.offset(Ints.constant(0), Ints.uniform(-3, -1), Ints.constant(0)),
                Step.faces(Ints.uniform(4, 6), Ints.uniform(4, 6)),
                Step.chance(0.9F),
                inSea);
        }
        return Features.anyOf(all);
    }
}
