package com.akashiic.vitagenesis.overworld.feature;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** The features that the villages, camps and outposts of 26.4.1 place as pieces, by their names in its data. */
public final class PoolFeatures {

    private static final Map<String, Feature> ALL = new HashMap<>();

    private PoolFeatures() {}

    static {
        add("acacia", Trees.ACACIA);
        add("bamboo_in_structure", Plants.BAMBOO_NO_PODZOL.at(Step.where(Plants.AIR)));
        add("birch_bees_002", Trees.BIRCH_BEES_002);
        add("birch", Trees.BIRCH);
        add("cherry_bees_005", Trees.CHERRY_BEES_005.at(Step.where(Check.canHold("cherry_sapling"))));
        add("cherry", Trees.CHERRY);
        add("fancy_oak_bees_002", Trees.FANCY_OAK_BEES_002);
        add("fancy_oak", Trees.FANCY_OAK);
        add("flower_plain", patch(Plants.FLOWER_PLAIN, 64, 6, 2, Plants.AIR));
        add("jungle_tree", Trees.JUNGLE);
        add("mega_jungle_tree", Trees.MEGA_JUNGLE);
        add("mega_pine", Trees.MEGA_PINE);
        add("mega_spruce", Trees.MEGA_SPRUCE);
        add("oak", Trees.OAK);
        add("orange_poplar", Trees.ORANGE_POPLAR);
        add("pale_oak", Trees.PALE_OAK);
        add("patch_berry_bush", patch(Plants.BERRY_BUSH, 96, 7, 3, Plants.IN_AIR_ON_GRASS));
        add("patch_cactus", patch(Plants.CACTUS, 10, 7, 3, Plants.FOR_CACTUS));
        add("patch_taiga_grass", patch(Plants.TAIGA_GRASS, 32, 7, 3, Plants.AIR));
        add("pile_hay", Plants.PILE_HAY);
        add("pile_ice", Plants.PILE_ICE);
        add("pile_melon", Plants.PILE_MELON);
        add("pile_pumpkin", Plants.PILE_PUMPKIN);
        add("pile_snow", Plants.PILE_SNOW);
        add("pine", Trees.PINE);
        add("red_poplar", Trees.RED_POPLAR);
        add("spruce", Trees.SPRUCE);
        add("spruce_on_snow", Trees.SPRUCE_ON_SNOW);
        add("super_birch_bees_0002", Trees.SUPER_BIRCH_BEES_0002);
        add("yellow_poplar", Trees.YELLOW_POPLAR);
    }

    private static void add(String name, Feature feature) {
        ALL.put(name, feature);
    }

    private static Feature patch(Feature plant, int tries, int sides, int height, Check where) {
        return plant.at(Step.count(tries), Step.scatter(sides, height), Step.where(where));
    }

    /** @return whether there is such a feature */
    public static boolean place(SurfaceArea area, String name, Random random, int x, int y, int z) {
        String checked = "_checked";
        Feature feature = ALL.get(name.endsWith(checked) ? name.substring(0, name.length() - checked.length()) : name);
        if (feature == null) return false;
        feature.place(area, random, new Pos(x, y, z));
        return true;
    }
}
