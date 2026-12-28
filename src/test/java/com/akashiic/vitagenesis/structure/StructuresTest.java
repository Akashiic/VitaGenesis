package com.akashiic.vitagenesis.structure;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

class StructuresTest {

    private static final long SEED = 123456789L;

    @Test
    void everyCellHasOneStartWithTheSeparationKept() {
        for (StructureKind kind : StructureKind.values()) {
            StructureGrid grid = kind.grid;
            for (int cx = -20; cx < 20; cx++) for (int cz = -20; cz < 20; cz++) {
                int[] at = grid.start(SEED, cx, cz);
                assertEquals(cx, Math.floorDiv(at[0], grid.spacing), kind.id);
                assertEquals(cz, Math.floorDiv(at[1], grid.spacing), kind.id);
                assertArrayEquals(at, grid.start(SEED, cx, cz), kind.id);
            }
        }
    }

    /** As that of Crucible. */
    public static final class OwnRandom extends Random {

        @Override
        protected int next(int bits) {
            return super.next(bits) ^ 1;
        }
    }

    @Test
    void theRandomOfTheWorldDecidesWhichNumbersAreDrawn() {
        Random own = new OwnRandom();
        own.setSeed(SEED);
        Random same = StructureGrid.seeded(new OwnRandom(), SEED);
        Random usual = new Random(SEED);
        Random vanilla = StructureGrid.seeded(new Random(), SEED);
        // a class that can't be made from here
        Random other = StructureGrid.seeded(new Random() {}, SEED);
        for (int i = 0; i < 20; i++) {
            assertEquals(own.nextInt(24), same.nextInt(24));
            int expected = usual.nextInt(24);
            assertEquals(expected, vanilla.nextInt(24));
            assertEquals(expected, other.nextInt(24));
        }
    }

    /** Every chunk a structure reaches has to find it, whichever chunk is generated first. */
    @Test
    void nearFindsTheStartsWithinReach() {
        StructureGrid grid = StructureKind.ANCIENT_CITY.grid;
        for (int cx = -40; cx < 40; cx += 7) for (int cz = -40; cz < 40; cz += 5) {
            List<String> found = new ArrayList<>();
            grid.near(SEED, cx, cz, StructureKind.REACH, (x, z) -> found.add(x + "," + z));
            List<String> expected = new ArrayList<>();
            for (int i = -5; i <= 5; i++) for (int j = -5; j <= 5; j++) {
                int[] at = grid.start(SEED, i, j);
                if (Math.abs(at[0] - cx) <= StructureKind.REACH && Math.abs(at[1] - cz) <= StructureKind.REACH)
                    expected.add(at[0] + "," + at[1]);
            }
            assertEquals(expected.size(), found.size());
            assertTrue(found.containsAll(expected));
        }
    }

    @Test
    void aTreasureIsKeptInOneOfAHundredChunks() {
        int kept = 0;
        for (int x = 0; x < 200; x++) for (int z = 0; z < 200; z++) if (StructureGrid.kept(SEED, x, z, 0.01F)) kept++;
        assertTrue(kept > 300 && kept < 500, "kept " + kept);
    }

    /** The suspicious blocks must not depend on the chunk that is written. */
    @Test
    void capsChangeSoManyOfTheMatchingBlocks() {
        ModernState gravel = ModernState.parse("gravel");
        Processors processors = Processors
            .ruin(1.0F, new Processors.Cap(s -> s.is("gravel"), ModernState.parse("suspicious_gravel"), "loot", 5));
        String first = null;
        for (int run = 0; run < 2; run++) {
            List<Processors.Block> blocks = new ArrayList<>();
            for (int i = 0; i < 40; i++) blocks
                .add(new Processors.Block(i, 0, 0, i % 2 == 0 ? gravel : ModernState.parse("bricks"), new int[3]));
            processors.cap(blocks, 7L);
            StringBuilder changed = new StringBuilder();
            int count = 0;
            for (Processors.Block b : blocks) if (b.loot != null) {
                assertTrue(b.state.is("suspicious_gravel") && b.x % 2 == 0);
                changed.append(b.x)
                    .append(' ');
                count++;
            }
            assertEquals(5, count);
            if (first != null) assertEquals(first, changed.toString());
            first = changed.toString();
        }
    }

    @Test
    void rareKeepsAboutOneOfFive() {
        int kept = 0;
        for (int x = 0; x < 200; x++)
            for (int z = 0; z < 200; z++) if (StructureGrid.rare(SEED, x << 4, z << 4, 5)) kept++;
        assertTrue(kept > 7000 && kept < 9000, "kept " + kept);
    }

    @Test
    void theGroundOfAPieceIsSolidAndTheSpaceAboveOpen() {
        assertTrue(Beard.beard(0, 0, 0, 2) < 0.0D);
        assertTrue(Beard.beard(0, 0, 0, -2) > 0.0D);
        assertEquals(0.0D, Beard.beard(Beard.REACH, 0, 0, 0));
        assertEquals(1.0D, Beard.bury(0.0D, 0.0D, 0.0D));
        assertEquals(0.0D, Beard.bury(6.0D, 0.0D, 0.0D));
    }

    @Test
    void statesTurnBackAfterFourTurns() {
        String[] states = { "oak_stairs[facing=east,half=bottom,shape=inner_left]", "oak_log[axis=x]",
            "rail[shape=ascending_north]", "vine[east=true,north=false,south=false,up=false,west=false]",
            "standing_banner[rotation=3]" };
        for (String text : states) {
            ModernState state = ModernState.parse(text);
            ModernState turned = state;
            for (int i = 0; i < 4; i++) turned = turned.rotate(Rotation.CLOCKWISE_90);
            assertEquals(state, turned);
            assertEquals(
                state.rotate(Rotation.CLOCKWISE_180)
                    .rotate(Rotation.CLOCKWISE_180),
                state);
            assertEquals(
                state.mirror(Mirror.FRONT_BACK)
                    .mirror(Mirror.FRONT_BACK),
                state);
        }
        assertEquals(
            Dir.SOUTH,
            ModernState.parse("chest[facing=east]")
                .rotate(Rotation.CLOCKWISE_90)
                .facing());
    }

    @Test
    void statesBecomeBlocksAndMetadata() {
        LegacyBlocks blocks = new LegacyBlocks(name -> true);
        assertEquals(
            "minecraft:oak_stairs:6",
            blocks.get(ModernState.parse("oak_stairs[facing=south,half=top]"))
                .toString());
        assertEquals(
            "minecraft:log2:5",
            blocks.get(ModernState.parse("dark_oak_log[axis=x]"))
                .toString());
        assertEquals(
            "minecraft:vine:4",
            blocks.get(ModernState.parse("vine[north=true]"))
                .toString());
        assertEquals(
            "minecraft:air:0",
            blocks.get(ModernState.parse("cave_air"))
                .toString());
        // what flower pots hold
        assertEquals(
            "minecraft:red_flower:8",
            blocks.get(ModernState.parse("oxeye_daisy"))
                .toString());
        assertEquals(
            "minecraft:sapling:2",
            blocks.get(ModernState.parse("birch_sapling"))
                .toString());
        assertEquals(
            "etfuturum:packed_mud:1",
            blocks.get(ModernState.parse("mud_bricks"))
                .toString());
        assertEquals(
            "etfuturum:wood_fence:5",
            blocks.get(ModernState.parse("pale_oak_fence"))
                .toString());
        assertEquals(
            "minecraft:red_mushroom_block:1",
            blocks.get(ModernState.parse("red_mushroom_block[north=true,west=true]"))
                .toString());
        assertEquals(
            "minecraft:double_plant:8",
            blocks.get(ModernState.parse("peony[half=upper]"))
                .toString());
        assertNull(blocks.get(ModernState.parse("no_such_block")));
        // without the block of Et Futurum the next best one is taken
        LegacyBlocks vanilla = new LegacyBlocks(name -> name.startsWith("minecraft:"));
        assertEquals(
            "etfuturum:reinforced_deepslate:0",
            blocks.get(ModernState.parse("reinforced_deepslate"))
                .toString());
        assertEquals(
            "minecraft:obsidian:0",
            vanilla.get(ModernState.parse("reinforced_deepslate"))
                .toString());
    }

    /** The random of a structure depends on the chunk and the seed only. */
    @Test
    void startsAreMadeWithTheirOwnRandom() {
        Random a = StructureGrid.random(SEED, 12, -7);
        Random b = StructureGrid.random(SEED, 12, -7);
        assertEquals(a.nextLong(), b.nextLong());
        assertTrue(
            StructureGrid.random(SEED, 13, -7)
                .nextLong()
                != StructureGrid.random(SEED, 12, -7)
                    .nextLong());
    }
}
