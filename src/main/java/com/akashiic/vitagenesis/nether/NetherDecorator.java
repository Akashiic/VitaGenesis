package com.akashiic.vitagenesis.nether;

import java.util.Random;

import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.feature.WorldGenMinable;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.OreGenEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.event.terraingen.TerrainGen;

/**
 * What stands on the terrain of the Nether, after its structures. So far only the events of the vanilla generator, in
 * its order: other mods add their own things to the Nether on them. The features of 26.4 are to be placed between them,
 * each unless its event says no.
 */
final class NetherDecorator {

    private NetherDecorator() {}

    static void decorate(IChunkProvider provider, World world, Random random, int chunkX, int chunkZ) {
        int x = chunkX << 4;
        int z = chunkZ << 4;
        TerrainGen.populate(
            provider,
            world,
            random,
            chunkX,
            chunkZ,
            false,
            PopulateChunkEvent.Populate.EventType.NETHER_LAVA);
        TerrainGen.populate(provider, world, random, chunkX, chunkZ, false, PopulateChunkEvent.Populate.EventType.FIRE);
        TerrainGen
            .populate(provider, world, random, chunkX, chunkZ, false, PopulateChunkEvent.Populate.EventType.GLOWSTONE);
        MinecraftForge.EVENT_BUS.post(new DecorateBiomeEvent.Pre(world, random, x, z));
        try {
            TerrainGen.decorate(world, random, x, z, DecorateBiomeEvent.Decorate.EventType.SHROOM);
            WorldGenMinable quartz = new WorldGenMinable(Blocks.quartz_ore, 13, Blocks.netherrack);
            TerrainGen.generateOre(world, random, quartz, x, z, OreGenEvent.GenerateMinable.EventType.QUARTZ);
        } finally {
            MinecraftForge.EVENT_BUS.post(new DecorateBiomeEvent.Post(world, random, x, z));
        }
    }
}
