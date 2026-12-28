package com.akashiic.vitagenesis.overworld.feature;

import static com.akashiic.vitagenesis.overworld.feature.Tree.height;

import com.akashiic.vitagenesis.overworld.feature.Tree.Space;

/** The trees of 26.4.1, with the names and numbers of its data. */
final class Trees {

    private Trees() {}

    private static final TreeDecoration LITTER = TreeDecoration
        .around(96, 4, 2, Pick.scattered("leaf_litter", "segment_amount", 3));
    private static final TreeDecoration MORE_LITTER = TreeDecoration
        .around(150, 2, 2, Pick.scattered("leaf_litter", "segment_amount", 4));
    private static final TreeDecoration MUSHROOMS_ON_LOG = TreeDecoration.onTop(
        0.1F,
        Pick.weighted(
            new Weighted<State>().add(State.of("red_mushroom"), 2)
                .add(State.of("brown_mushroom"), 1)));

    static final Placed OAK = sapling("oak_sapling", oak());
    static final Placed OAK_LEAF_LITTER = sapling("oak_sapling", oak().with(LITTER, MORE_LITTER));
    static final Feature OAK_BEES_005 = oak().with(TreeDecoration.beeNest(0.05F));
    static final Placed OAK_BEES_002 = sapling("oak_sapling", oak().with(TreeDecoration.beeNest(0.02F)));
    static final Placed OAK_BEES_0002_LEAF_LITTER = sapling(
        "oak_sapling",
        oak().with(TreeDecoration.beeNest(0.002F), LITTER, MORE_LITTER));
    static final Tree SWAMP_OAK = new Tree(
        "oak_log",
        "oak_leaves",
        height(5, 3, 0),
        Trunks.STRAIGHT,
        new Crown.Blob(3, 0, 3)).stoppedByVines()
            .with(TreeDecoration.leafVines(0.25F));
    static final Placed FALLEN_OAK = sapling(
        "oak_sapling",
        new FallenTree("oak_log", Ints.uniform(4, 7), TreeDecoration.TRUNK_VINES, MUSHROOMS_ON_LOG));

    static final Placed FANCY_OAK = sapling("oak_sapling", fancyOak());
    static final Placed FANCY_OAK_LEAF_LITTER = sapling("oak_sapling", fancyOak().with(LITTER, MORE_LITTER));
    static final Placed FANCY_OAK_BEES = sapling("oak_sapling", fancyOak().with(TreeDecoration.beeNest(1.0F)));
    static final Feature FANCY_OAK_BEES_005 = fancyOak().with(TreeDecoration.beeNest(0.05F));
    static final Placed FANCY_OAK_BEES_002 = sapling("oak_sapling", fancyOak().with(TreeDecoration.beeNest(0.02F)));
    static final Placed FANCY_OAK_BEES_0002_LEAF_LITTER = sapling(
        "oak_sapling",
        fancyOak().with(TreeDecoration.beeNest(0.002F), LITTER, MORE_LITTER));

    static final Placed BIRCH = sapling("birch_sapling", birch(0));
    static final Placed BIRCH_LEAF_LITTER = sapling("birch_sapling", birch(0).with(LITTER, MORE_LITTER));
    static final Placed BIRCH_BEES_0002 = sapling("birch_sapling", birch(0).with(TreeDecoration.beeNest(0.002F)));
    static final Placed BIRCH_BEES_002 = sapling("birch_sapling", birch(0).with(TreeDecoration.beeNest(0.02F)));
    static final Placed BIRCH_BEES_0002_LEAF_LITTER = sapling(
        "birch_sapling",
        birch(0).with(TreeDecoration.beeNest(0.002F), LITTER, MORE_LITTER));
    static final Placed SUPER_BIRCH_BEES = sapling("birch_sapling", birch(6).with(TreeDecoration.beeNest(1.0F)));
    static final Placed SUPER_BIRCH_BEES_0002 = sapling("birch_sapling", birch(6).with(TreeDecoration.beeNest(0.002F)));
    static final Placed FALLEN_BIRCH = sapling(
        "birch_sapling",
        new FallenTree("birch_log", Ints.uniform(5, 8), null, MUSHROOMS_ON_LOG));
    static final Placed FALLEN_SUPER_BIRCH = sapling(
        "birch_sapling",
        new FallenTree("birch_log", Ints.uniform(5, 15), null, MUSHROOMS_ON_LOG));

    private static final Check NOT_POWDER_SNOW = Check.not(Check.is("powder_snow"));
    private static final Check ON_SNOW = Check.is("snow_block", "powder_snow")
        .at(0, -1, 0);
    private static final Tree SPRUCE_TREE = new Tree(
        "spruce_log",
        "spruce_leaves",
        height(5, 2, 1),
        Trunks.STRAIGHT,
        new Crown.Spruce(Ints.uniform(2, 3), Ints.uniform(0, 2), Ints.uniform(1, 2))).space(Space.layers(2, 0, 2));
    private static final Tree PINE_TREE = new Tree(
        "spruce_log",
        "spruce_leaves",
        height(6, 4, 0),
        Trunks.STRAIGHT,
        new Crown.Pine(1, 1, Ints.uniform(3, 4))).space(Space.layers(2, 0, 2));
    static final Placed SPRUCE = sapling("spruce_sapling", SPRUCE_TREE);
    static final Placed SPRUCE_ON_SNOW = SPRUCE_TREE.at(Step.upTo(8, NOT_POWDER_SNOW), Step.where(ON_SNOW));
    static final Placed PINE = sapling("spruce_sapling", PINE_TREE);
    static final Placed PINE_ON_SNOW = PINE_TREE.at(Step.upTo(8, NOT_POWDER_SNOW), Step.where(ON_SNOW));
    static final Placed MEGA_SPRUCE = sapling("spruce_sapling", giantSpruce(Ints.uniform(13, 17)));
    static final Placed MEGA_PINE = sapling("spruce_sapling", giantSpruce(Ints.uniform(3, 7)));
    static final Placed FALLEN_SPRUCE = sapling(
        "spruce_sapling",
        new FallenTree("spruce_log", Ints.uniform(6, 10), null, MUSHROOMS_ON_LOG));

    static final Placed JUNGLE = sapling(
        "jungle_sapling",
        new Tree("jungle_log", "jungle_leaves", height(4, 8, 0), Trunks.STRAIGHT, new Crown.Blob(2, 0, 3))
            .with(TreeDecoration.cocoa(0.2F), TreeDecoration.TRUNK_VINES, TreeDecoration.leafVines(0.25F)));
    static final Placed MEGA_JUNGLE = sapling(
        "jungle_sapling",
        new Tree("jungle_log", "jungle_leaves", height(10, 2, 19), Trunks.JUNGLE, new Crown.GiantJungle(2, 2))
            .space(Space.layers(1, 1, 2))
            .stoppedByVines()
            .with(TreeDecoration.TRUNK_VINES, TreeDecoration.leafVines(0.25F)));
    static final Placed JUNGLE_BUSH = sapling(
        "oak_sapling",
        new Tree("jungle_log", "oak_leaves", height(1, 0, 0), Trunks.STRAIGHT, new Crown.Bush(2, 1, 2))
            .space(Space.layers(0, 0, 0))
            .stoppedByVines());
    static final Placed FALLEN_JUNGLE = sapling(
        "jungle_sapling",
        new FallenTree("jungle_log", Ints.uniform(4, 11), TreeDecoration.TRUNK_VINES, MUSHROOMS_ON_LOG));

    static final Placed ACACIA = sapling(
        "acacia_sapling",
        new Tree("acacia_log", "acacia_leaves", height(5, 2, 2), Trunks.FORKING, new Crown.Acacia(2))
            .space(Space.layers(1, 0, 2)));

    static final Placed DARK_OAK_LEAF_LITTER = sapling(
        "dark_oak_sapling",
        darkOak("dark_oak").with(LITTER, MORE_LITTER));
    static final Placed PALE_OAK = sapling("pale_oak_sapling", darkOak("pale_oak").with(paleMoss()));
    static final Placed PALE_OAK_CREAKING = sapling(
        "pale_oak_sapling",
        darkOak("pale_oak").with(paleMoss(), TreeDecoration.creakingHeart()));

    static final Placed CHERRY = sapling("cherry_sapling", cherry());
    static final Tree CHERRY_BEES_005 = cherry().with(TreeDecoration.beeNest(0.05F));

    static final Placed MANGROVE = sapling("mangrove_propagule", mangrove(height(2, 1, 4), 4, Ints.uniform(1, 3), 2));
    static final Placed TALL_MANGROVE = sapling(
        "mangrove_propagule",
        mangrove(height(4, 1, 9), 6, Ints.uniform(3, 7), 3));

    static final Placed RED_POPLAR = poplar("red_poplar_leaves");
    static final Placed ORANGE_POPLAR = poplar("orange_poplar_leaves");
    static final Placed YELLOW_POPLAR = poplar("yellow_poplar_leaves");
    static final Placed FALLEN_POPLAR = sapling(
        "poplar_sapling",
        new FallenTree(
            "poplar_log",
            Ints.uniform(4, 7),
            null,
            TreeDecoration.onTop(0.1F, Pick.just("brown_mushroom")),
            TreeDecoration.shelfMushrooms(0.8F)));

    /** Where a sapling could stand. */
    private static Placed sapling(String sapling, Feature tree) {
        return tree.at(Step.where(Check.canHold(sapling)));
    }

    private static Tree oak() {
        return new Tree("oak_log", "oak_leaves", height(4, 2, 0), Trunks.STRAIGHT, new Crown.Blob(2, 0, 3));
    }

    private static Tree fancyOak() {
        return new Tree("oak_log", "oak_leaves", height(3, 11, 0), Trunks.FANCY, new Crown.Fancy(2, 4, 4)).space(
            Space.layers(0, 0, 0)
                .cutTo(4));
    }

    private static Tree birch(int taller) {
        return new Tree("birch_log", "birch_leaves", height(5, 2, taller), Trunks.STRAIGHT, new Crown.Blob(2, 0, 3));
    }

    private static Tree cherry() {
        return new Tree(
            "cherry_log",
            "cherry_leaves",
            height(7, 1, 0),
            Trunks.cherry(
                Ints.weighted(
                    new Weighted<Integer>().add(1, 1)
                        .add(2, 1)
                        .add(3, 1)),
                Ints.uniform(2, 4),
                -4,
                -3,
                Ints.uniform(-1, 0)),
            new Crown.Cherry(4, 5)).space(Space.layers(1, 0, 2));
    }

    private static Tree giantSpruce(Ints crown) {
        return new Tree("spruce_log", "spruce_leaves", height(13, 2, 14), Trunks.GIANT, new Crown.GiantPine(crown))
            .space(Space.layers(1, 1, 2))
            .stoppedByVines()
            .with(TreeDecoration.podzol());
    }

    private static Tree darkOak(String wood) {
        return new Tree(wood + "_log", wood + "_leaves", height(6, 2, 1), Trunks.DARK_OAK, new Crown.DarkOak())
            .space(Space.layers(1, 0, 1, 1, 2));
    }

    private static TreeDecoration paleMoss() {
        return TreeDecoration.paleMoss(0.15F, 0.4F, 0.8F, Plants.PALE_MOSS_PATCH);
    }

    private static Tree mangrove(int[] height, int branchSteps, Ints rootHeight, int limit) {
        return new Tree(
            "mangrove_log",
            "mangrove_leaves",
            height,
            Trunks.branching(Ints.uniform(1, branchSteps), 0.5F, Ints.uniform(0, 1)),
            new Crown.Scattered(3, 2, 70)).on(new Roots(rootHeight), Traits.MANGROVE_LOGS_CAN_GROW_THROUGH)
                .space(Space.layers(limit, 0, 2))
                .with(
                    TreeDecoration.leafVines(0.125F),
                    TreeDecoration.hanging(
                        0.14F,
                        1,
                        2,
                        Pick.numbered("mangrove_propagule[hanging=true]", "age", Ints.uniform(0, 4))),
                    TreeDecoration.beeNest(0.01F));
    }

    private static Placed poplar(String leaves) {
        Ints radius = Ints.weighted(
            new Weighted<Integer>().add(5, 5)
                .add(6, 5)
                .add(7, 1)
                .add(8, 1));
        return sapling(
            "poplar_sapling",
            new Tree(
                "poplar_log",
                leaves,
                height(7, 4, 0),
                Trunks.poplar(4, Ints.uniform(1, 4)),
                new Crown.Poplar(radius, Ints.uniform(5, 6), 0.15F)).space(Space.layers(1, 0, 2))
                    .with(LITTER, MORE_LITTER, TreeDecoration.shelfMushrooms(0.4F)));
    }
}
