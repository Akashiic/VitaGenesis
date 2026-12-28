package com.akashiic.vitagenesis.overworld.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.feature.ChunkAnimals.Animal;

class ChunkAnimalsTest {

    private static final int GROUND = 70;
    private static final int CHUNKS = 2000;

    @Test
    void grassHasWholeGroupsOfTheBiome() {
        Animals animals = spawn(OverworldBiome.BIRCH_FOREST, "grass_block", 15);
        assertEquals(EnumSet.of(Animal.SHEEP, Animal.PIG, Animal.CHICKEN, Animal.COW), animals.kinds());
        // one of ten chunks has a group, one of ten of those another one
        assertEquals(CHUNKS / 9.0, animals.groups, CHUNKS / 40.0);
        assertEquals(4 * animals.groups, animals.all.size());
    }

    @Test
    void nothingLivesOnBareStone() {
        assertTrue(spawn(OverworldBiome.PLAINS, "stone", 15).all.isEmpty());
        assertEquals(EnumSet.of(Animal.GOAT), spawn(OverworldBiome.SNOWY_SLOPES, "stone", 15).kinds());
    }

    @Test
    void sandIsForRabbitsAndCamels() {
        assertEquals(EnumSet.of(Animal.RABBIT, Animal.CAMEL), spawn(OverworldBiome.DESERT, "sand", 15).kinds());
        assertEquals(EnumSet.of(Animal.CAMEL), spawn(OverworldBiome.DESERT, "red_sand", 15).kinds());
    }

    @Test
    void neitherInTheDarkNorInWater() {
        assertTrue(spawn(OverworldBiome.PLAINS, "grass_block", 8).all.isEmpty());
        assertTrue(spawn(OverworldBiome.PLAINS, "water", 15).all.isEmpty());
    }

    @Test
    void someBiomesHaveNone() {
        for (OverworldBiome biome : new OverworldBiome[] { OverworldBiome.OCEAN, OverworldBiome.RIVER,
            OverworldBiome.STONY_SHORE, OverworldBiome.PALE_GARDEN }) {
            for (int x = 0; x < 100; x++) assertFalse(ChunkAnimals.begins(biome, ChunkAnimals.random(42L, x, 0)));
        }
    }

    private static Animals spawn(OverworldBiome biome, String ground, int light) {
        Animals animals = new Animals(light);
        SurfaceArea area = new SurfaceArea(0, 128);
        for (int x = 0; x < CHUNKS; x++) {
            Random random = ChunkAnimals.random(42L, x, 0);
            if (!ChunkAnimals.begins(biome, random)) continue;
            area.reset(x, 0, new Flat(biome, State.of(ground)), random);
            animals.minX = x << 4;
            ChunkAnimals.place(area, biome, random, x, 0, animals);
        }
        return animals;
    }

    private static final class Flat implements SurfaceArea.Source {

        private final OverworldBiome biome;
        private final State ground;

        Flat(OverworldBiome biome, State ground) {
            this.biome = biome;
            this.ground = ground;
        }

        @Override
        public State state(int x, int y, int z) {
            return y < GROUND ? this.ground : State.AIR;
        }

        @Override
        public int top(int x, int z) {
            return GROUND;
        }

        @Override
        public int terrainHeight(boolean floor, int x, int z) {
            return GROUND;
        }

        @Override
        public OverworldBiome biome(int x, int y, int z) {
            return this.biome;
        }
    }

    private static final class Animals implements ChunkAnimals.Place {

        final List<Animal> all = new ArrayList<>();
        private final int light;
        int groups;
        int minX;

        Animals(int light) {
            this.light = light;
        }

        Set<Animal> kinds() {
            return EnumSet.copyOf(this.all);
        }

        @Override
        public int light(int x, int y, int z) {
            return this.light;
        }

        @Override
        public boolean isFree(Animal animal, double x, int y, double z) {
            return true;
        }

        @Override
        public boolean isDry(Animal animal, double x, int y, double z) {
            return true;
        }

        @Override
        public Object add(Animal animal, double x, int y, double z, float yaw, Object group) {
            assertEquals(GROUND, y);
            assertTrue(x >= this.minX + (double) animal.width && x <= this.minX + 16.0 - animal.width);
            assertTrue(z >= animal.width && z <= 16.0 - animal.width);
            this.all.add(animal);
            if (group == null) this.groups++;
            return this;
        }
    }
}
