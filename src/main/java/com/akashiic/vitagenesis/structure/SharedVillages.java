package com.akashiic.vitagenesis.structure;

import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.structure.MapGenVillage;

/** The villages of 1.7.10, except where one of the current version stands. */
final class SharedVillages extends MapGenVillage {

    @Override
    public void func_151539_a(IChunkProvider provider, World world, int chunkX, int chunkZ, Block[] blocks) {
        Structures.sharesVillages(world);
        super.func_151539_a(provider, world, chunkX, chunkZ, blocks);
    }

    @Override
    protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
        return super.canSpawnStructureAtCoords(chunkX, chunkZ) && !Structures.newVillage(this.worldObj, chunkX, chunkZ);
    }
}
