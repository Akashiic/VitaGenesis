package com.akashiic.vitagenesis.nether;

import java.util.Random;

import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.feature.WorldGenMinable;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.OreGenEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent.Populate.EventType;
import net.minecraftforge.event.terraingen.TerrainGen;

import com.akashiic.vitagenesis.nether.feature.NetherFeatures;

/**
 * The events of the vanilla generator during the population of a chunk, in its order: other mods add their own things
 * to the Nether on them, and forbid what the generator would place.
 */
final class NetherEvents {

    private NetherEvents() {}

    /** @return what is forbidden, for {@link NetherFeatures#decorate} */
    static int post(IChunkProvider provider, World world, Random random, int chunkX, int chunkZ) {
        int x = chunkX << 4;
        int z = chunkZ << 4;
        int denied = 0;
        if (!TerrainGen.populate(provider, world, random, chunkX, chunkZ, false, EventType.NETHER_LAVA)) {
            denied |= NetherFeatures.SPRINGS;
        }
        if (!TerrainGen.populate(provider, world, random, chunkX, chunkZ, false, EventType.FIRE)) {
            denied |= NetherFeatures.FIRES;
        }
        if (!TerrainGen.populate(provider, world, random, chunkX, chunkZ, false, EventType.GLOWSTONE)) {
            denied |= NetherFeatures.GLOWSTONES;
        }
        MinecraftForge.EVENT_BUS.post(new DecorateBiomeEvent.Pre(world, random, x, z));
        if (!TerrainGen.decorate(world, random, x, z, DecorateBiomeEvent.Decorate.EventType.SHROOM)) {
            denied |= NetherFeatures.MUSHROOMS;
        }
        WorldGenMinable quartz = new WorldGenMinable(Blocks.quartz_ore, 13, Blocks.netherrack);
        if (!TerrainGen.generateOre(world, random, quartz, x, z, OreGenEvent.GenerateMinable.EventType.QUARTZ)) {
            denied |= NetherFeatures.QUARTZ;
        }
        MinecraftForge.EVENT_BUS.post(new DecorateBiomeEvent.Post(world, random, x, z));
        return denied;
    }
}
