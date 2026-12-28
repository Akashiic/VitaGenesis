package com.akashiic.vitagenesis.overworld.decor;

import java.util.List;
import java.util.Random;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.WeightedRandom;
import net.minecraft.world.SpawnerAnimals;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.BiomeGenBase.SpawnListEntry;

import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.overworld.feature.ChunkAnimals;
import com.akashiic.vitagenesis.overworld.feature.ChunkAnimals.Animal;

/** Brings the animals of new chunks into the world. */
final class AnimalPlacer implements ChunkAnimals.Place {

    private static final int HORSE = 0;
    private static final int DONKEY = 1;
    private static final int HORSE_COLORS = 7;

    private final WorldServer world;

    AnimalPlacer(WorldServer world) {
        this.world = world;
    }

    @Override
    public int light(int x, int y, int z) {
        return this.world.getFullBlockLightValue(x, y, z);
    }

    private static AxisAlignedBB box(Animal animal, double x, int y, double z) {
        double half = animal.width / 2.0;
        return AxisAlignedBB.getBoundingBox(x - half, y, z - half, x + half, y + animal.height, z + half);
    }

    @Override
    public boolean isFree(Animal animal, double x, int y, double z) {
        return this.world.func_147461_a(box(animal, x, y, z))
            .isEmpty();
    }

    @Override
    public boolean isDry(Animal animal, double x, int y, double z) {
        return !this.world.isAnyLiquid(box(animal, x, y, z));
    }

    @Override
    public Object add(Animal animal, double x, int y, double z, float yaw, Object group) {
        // null if Et Futurum is missing or has it turned off
        Entity entity = EntityList.createEntityByName(name(animal), this.world);
        if (!(entity instanceof EntityLiving)) return group;
        IEntityLivingData data = (IEntityLivingData) group;
        if (data == null && entity instanceof EntityHorse) data = new EntityHorse.GroupData(
            animal == Animal.DONKEY ? DONKEY : HORSE,
            this.world.rand.nextInt(HORSE_COLORS));
        return this.add((EntityLiving) entity, x, y, z, yaw, data);
    }

    private IEntityLivingData add(EntityLiving entity, double x, int y, double z, float yaw, IEntityLivingData group) {
        entity.setLocationAndAngles(x, y, z, yaw, 0.0F);
        this.world.spawnEntityInWorld(entity);
        return entity.onSpawnWithEgg(group);
    }

    private static String name(Animal animal) {
        return switch (animal) {
            case SHEEP -> "Sheep";
            case PIG -> "Pig";
            case CHICKEN -> "Chicken";
            case COW -> "Cow";
            case MOOSHROOM -> "MushroomCow";
            case WOLF -> "Wolf";
            case HORSE, DONKEY -> "EntityHorse";
            case LLAMA -> "etfuturum.llama";
            case RABBIT -> "etfuturum.rabbit";
            case FOX -> "etfuturum.fox";
            case PANDA -> "etfuturum.panda";
            case PARROT -> "etfuturum.parrot";
            case FROG -> "etfuturum.frog";
            case GOAT -> "etfuturum.goat";
            case CAMEL -> "etfuturum.camel";
            case ARMADILLO -> "etfuturum.armadillo";
            case TURTLE -> "etfuturum.turtle";
            case POLAR_BEAR -> "etfuturum.polar_bear";
        };
    }

    /**
     * The animals of other mods, which 26.4 does not know: as many as if the ones of the game came the old way too, as
     * {@link SpawnerAnimals#performWorldGenSpawning} would place them.
     */
    void addOfOtherMods(BiomeGenBase biome, int minX, int minZ, Random random) {
        @SuppressWarnings("unchecked")
        List<SpawnListEntry> entries = biome.getSpawnableList(EnumCreatureType.creature);
        if (entries.stream()
            .allMatch(AnimalPlacer::isOwn)) return;
        while (random.nextFloat() < biome.getSpawningChance()) {
            SpawnListEntry entry = (SpawnListEntry) WeightedRandom.getRandomItem(random, entries);
            if (!isOwn(entry)) this.addGroup(entry, minX, minZ, random);
        }
    }

    private static boolean isOwn(SpawnListEntry entry) {
        String name = entry.entityClass.getName();
        return name.startsWith("net.minecraft.") || name.startsWith("ganymedes01.etfuturum.");
    }

    private void addGroup(SpawnListEntry entry, int minX, int minZ, Random random) {
        int count = entry.minGroupCount + random.nextInt(1 + entry.maxGroupCount - entry.minGroupCount);
        int startX = minX + random.nextInt(16);
        int startZ = minZ + random.nextInt(16);
        int x = startX;
        int z = startZ;
        IEntityLivingData group = null;
        for (int i = 0; i < count; i++) {
            boolean placed = false;
            for (int attempt = 0; !placed && attempt < 4; attempt++) {
                int y = this.world.getTopSolidOrLiquidBlock(x, z);
                if (SpawnerAnimals.canCreatureTypeSpawnAtLocation(EnumCreatureType.creature, this.world, x, y, z)) {
                    EntityLiving entity = this.create(entry);
                    if (entity == null) return;
                    group = this.add(entity, x + 0.5, y, z + 0.5, random.nextFloat() * 360.0F, group);
                    placed = true;
                }
                x += random.nextInt(5) - random.nextInt(5);
                z += random.nextInt(5) - random.nextInt(5);
                while (x < minX || x >= minX + 16 || z < minZ || z >= minZ + 16) {
                    x = startX + random.nextInt(5) - random.nextInt(5);
                    z = startZ + random.nextInt(5) - random.nextInt(5);
                }
            }
        }
    }

    private EntityLiving create(SpawnListEntry entry) {
        try {
            return (EntityLiving) entry.entityClass.getConstructor(World.class)
                .newInstance(this.world);
        } catch (ReflectiveOperationException e) {
            VitaGenesis.LOG.warn("Cannot create {}", entry.entityClass.getName(), e);
            return null;
        }
    }
}
