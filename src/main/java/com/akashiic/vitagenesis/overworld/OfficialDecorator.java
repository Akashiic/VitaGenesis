package com.akashiic.vitagenesis.overworld;

import java.util.Random;

import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeDecorator;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent.Decorate.EventType;
import net.minecraftforge.event.terraingen.TerrainGen;

import com.akashiic.vitagenesis.overworld.feature.SurfaceFeatures.Group;

/**
 * What is left of the decoration of 1.7.10 in a biome of 26.4: the ores, and the events, with which other mods add to
 * it or forbid parts of it. The features themselves come later, from {@code SurfaceDecoration}. For one use.
 */
final class OfficialDecorator extends BiomeDecorator {

    private static final EventType[] EVENTS = { EventType.SAND, EventType.CLAY, EventType.SAND_PASS2, EventType.TREE,
        EventType.BIG_SHROOM, EventType.FLOWERS, EventType.GRASS, EventType.DEAD_BUSH, EventType.LILYPAD,
        EventType.SHROOM, EventType.REED, EventType.PUMPKIN, EventType.CACTUS };
    private static final Group[] GROUPS = { Group.SAND, Group.CLAY, Group.GRAVEL, Group.TREES, Group.HUGE_MUSHROOMS,
        Group.FLOWERS, Group.GRASS, Group.DEAD_BUSHES, Group.LILY_PADS, Group.MUSHROOMS, Group.SUGAR_CANE,
        Group.PUMPKINS, Group.CACTI };

    private int denied;

    /** @return the groups of features that other mods forbid, one bit each */
    int decorate(World world, Random random, BiomeGenBase biome, int x, int z) {
        this.decorateChunk(world, random, biome, x, z);
        return this.denied;
    }

    @Override
    protected void genDecorations(BiomeGenBase biome) {
        MinecraftForge.EVENT_BUS
            .post(new DecorateBiomeEvent.Pre(this.currentWorld, this.randomGenerator, this.chunk_X, this.chunk_Z));
        this.generateOres();
        for (int i = 0; i < EVENTS.length; i++) {
            if (!TerrainGen
                .decorate(this.currentWorld, this.randomGenerator, this.chunk_X, this.chunk_Z, EVENTS[i])) {
                this.denied |= 1 << GROUPS[i].ordinal();
            }
        }
        MinecraftForge.EVENT_BUS
            .post(new DecorateBiomeEvent.Post(this.currentWorld, this.randomGenerator, this.chunk_X, this.chunk_Z));
    }
}
