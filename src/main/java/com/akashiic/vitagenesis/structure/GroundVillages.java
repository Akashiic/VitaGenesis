package com.akashiic.vitagenesis.structure;

import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.structure.MapGenVillage;
import net.minecraft.world.gen.structure.StructureStart;

/**
 * The villages of 1.7.10 on the ground of 26.4: at the places of 26.4 that have no village of the current version, and
 * never in the way of an old chunk.
 */
final class GroundVillages extends MapGenVillage {

    private final StartPlans plans;

    GroundVillages(World world) {
        this.worldObj = world;
        this.plans = new StartPlans(world, this::plan);
        Structures.sharesVillages(world);
        Structures.old(world)
            .villages(this);
    }

    StructureStart at(int chunkX, int chunkZ) {
        return this.plans.at(chunkX, chunkZ);
    }

    private StructureStart plan(int chunkX, int chunkZ) {
        boolean place = !Structures.isOpen() ? super.canSpawnStructureAtCoords(chunkX, chunkZ)
            : GroundStructures.grid(StructureKind.VILLAGE)
                .isStart(this.worldObj.getSeed(), chunkX, chunkZ)
                && this.worldObj.getWorldChunkManager()
                    .areBiomesViable((chunkX << 4) + 8, (chunkZ << 4) + 8, 0, villageSpawnBiomes);
        if (!place || Structures.newVillage(this.worldObj, chunkX, chunkZ)) return null;
        this.plans.seed(this.rand, chunkX, chunkZ);
        return super.getStructureStart(chunkX, chunkZ);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void func_151539_a(IChunkProvider provider, World world, int chunkX, int chunkZ, Block[] blocks) {
        super.hasStructureAt(0, 0, 0); // loads the saved ones
        this.plans.clean(this.structureMap, chunkX, chunkZ);
        super.func_151539_a(provider, world, chunkX, chunkZ, blocks);
    }

    @Override
    protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
        return this.plans.at(chunkX, chunkZ) != null;
    }

    @Override
    protected StructureStart getStructureStart(int chunkX, int chunkZ) {
        return this.plans.at(chunkX, chunkZ);
    }
}
