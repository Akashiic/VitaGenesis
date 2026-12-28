package com.akashiic.vitagenesis.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** Needs the files of the game, as the tags of 26.4 say what fits what. */
class EnchantingTest {

    private static final JsonElement LOOT = new JsonPrimitive("#minecraft:on_random_loot");
    private static final int TIMES = 20000;

    private static Set<String> withLevels(GameData data, String item, int levels) {
        Random random = new Random(3L);
        Set<String> names = new TreeSet<>();
        for (int i = 0; i < TIMES; i++)
            for (Enchanting.Pick pick : Enchanting.withLevels(data, item, levels, LOOT, name -> true, random))
                names.add(pick.name);
        return names;
    }

    @Test
    void lootHasWhatNoTableGives() throws IOException {
        GameData data = StructureCases.game();
        Set<String> leggings = withLevels(data, "diamond_leggings", 40);
        assertTrue(leggings.contains("mending") && leggings.contains("binding_curse"), leggings.toString());
        assertFalse(leggings.contains("swift_sneak") || leggings.contains("thorns"), leggings.toString());
        assertEquals(
            "[efficiency, fortune, mending, silk_touch, unbreaking, vanishing_curse]",
            withLevels(data, "diamond_hoe", 30).toString());
        assertFalse(withLevels(data, "iron_axe", 20).contains("sharpness"));
    }

    @Test
    void whatExcludesEachOtherIsNeverTogether() throws IOException {
        GameData data = StructureCases.game();
        Random random = new Random(5L);
        for (int i = 0; i < TIMES; i++) {
            Set<String> names = new TreeSet<>();
            for (Enchanting.Pick pick : Enchanting.withLevels(data, "book", 39, LOOT, name -> true, random))
                assertTrue(names.add(pick.name));
            assertFalse(names.contains("silk_touch") && names.contains("fortune"));
            assertFalse(names.contains("depth_strider") && names.contains("frost_walker"));
        }
    }

    @Test
    void oneOfSomeAtAnyLevel() throws IOException {
        GameData data = StructureCases.game();
        Random random = new Random(7L);
        JsonElement speed = new JsonPrimitive("minecraft:soul_speed");
        Set<Integer> levels = new TreeSet<>();
        for (int i = 0; i < 100; i++)
            levels.add(Enchanting.randomly(data, "golden_boots", speed, name -> true, random).level);
        assertEquals("[1, 2, 3]", levels.toString());
        assertNull(Enchanting.randomly(data, "golden_helmet", speed, name -> true, random));
        assertNull(Enchanting.randomly(data, "book", speed, name -> false, random));
    }
}
