package com.akashiic.vitagenesis.overworld.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.structure.LegacyBlocks;
import com.akashiic.vitagenesis.structure.LegacyBlocks.Legacy;

class StateListTest {

    private static final LegacyBlocks BLOCKS = new LegacyBlocks(name -> true);

    @Test
    void everyStateHasABlock() {
        List<State> all = StateList.all();
        Set<Kind> kinds = new HashSet<>();
        for (State state : all) {
            if (kinds.add(state.kind)) assertSame(state.kind.state(), state);
            if (state.has(Traits.PROTECTED)) continue;
            // no block of 1.7.10 or Et Futurum; no feature of the surface places them
            if (state.kind.name.endsWith("azalea_leaves")) continue;
            Legacy legacy = BLOCKS.get(state.toString());
            assertNotNull(legacy, state.toString());
            assertTrue(legacy.meta >= 0 && legacy.meta < 16, state + " " + legacy);
        }
        assertEquals(new HashSet<>(all).size(), all.size());
    }

    @Test
    void metadataOfPlants() {
        assertBlock("etfuturum:bamboo:13", "bamboo[age=1,leaves=large,stage=1]");
        assertBlock("etfuturum:hanging_propagule:3", "mangrove_propagule[age=3,hanging=true]");
        assertBlock("etfuturum:sapling:0", "mangrove_propagule[age=4]");
        assertBlock("etfuturum:horn_coral_fan:3", "horn_coral_wall_fan[facing=south]");
        assertBlock("etfuturum:coral_block:4", "horn_coral_block");
        assertBlock("etfuturum:pale_moss_carpet:10", "pale_moss_carpet[east=tall,west=low]");
        assertBlock("etfuturum:shelf_mushroom:7", "shelf_mushroom[age=1,facing=west]");
        assertBlock("etfuturum:bee_nest:3", "bee_nest[facing=south]");
        assertBlock("etfuturum:kelp:8", "kelp[age=22]");
        assertBlock("etfuturum:kelp:0", "kelp_plant");
        assertBlock("minecraft:snow_layer:7", "snow[layers=8]");
        assertBlock("minecraft:double_plant:8", "peony[half=upper]");
        assertBlock("minecraft:log2:9", "dark_oak_log[axis=z]");
    }

    private static void assertBlock(String expected, String state) {
        assertEquals(
            expected,
            BLOCKS.get(
                State.of(state)
                    .toString())
                .toString());
    }
}
