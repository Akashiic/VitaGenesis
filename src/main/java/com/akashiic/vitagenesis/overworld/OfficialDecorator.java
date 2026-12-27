package com.akashiic.vitagenesis.overworld;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeDecorator;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.BiomeGenHills;
import net.minecraft.world.gen.feature.WorldGenMinable;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent.Decorate.EventType;
import net.minecraftforge.event.terraingen.TerrainGen;

import com.akashiic.vitagenesis.OverworldConfig;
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
        if (OverworldConfig.oldOres && biome instanceof BiomeGenHills) this.generateEmeralds();
        // the springs, which come from the underground now: this is where other mods forbid them
        TerrainGen.decorate(this.currentWorld, this.randomGenerator, this.chunk_X, this.chunk_Z, EventType.LAKE);
        for (int i = 0; i < EVENTS.length; i++) {
            if (!TerrainGen.decorate(this.currentWorld, this.randomGenerator, this.chunk_X, this.chunk_Z, EVENTS[i])) {
                this.denied |= 1 << GROUPS[i].ordinal();
            }
        }
        MinecraftForge.EVENT_BUS
            .post(new DecorateBiomeEvent.Post(this.currentWorld, this.randomGenerator, this.chunk_X, this.chunk_Z));
    }

    /** With the silverfish: what {@link BiomeGenHills} adds to the ores of 1.7.10. */
    private void generateEmeralds() {
        Random random = this.randomGenerator;
        for (int i = 3 + random.nextInt(6); i > 0; i--) {
            int x = this.chunk_X + random.nextInt(16);
            int y = random.nextInt(28) + 4;
            int z = this.chunk_Z + random.nextInt(16);
            Block block = this.currentWorld.getBlock(x, y, z);
            if (block.isReplaceableOreGen(this.currentWorld, x, y, z, Blocks.stone)) {
                this.currentWorld.setBlock(x, y, z, Blocks.emerald_ore, 0, 2);
            }
        }
        WorldGenMinable silverfish = new WorldGenMinable(Blocks.monster_egg, 8);
        for (int i = 0; i < 7; i++) {
            int x = this.chunk_X + random.nextInt(16);
            int y = random.nextInt(64);
            int z = this.chunk_Z + random.nextInt(16);
            silverfish.generate(this.currentWorld, random, x, y, z);
        }
    }
}
