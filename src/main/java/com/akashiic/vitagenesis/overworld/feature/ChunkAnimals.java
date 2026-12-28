package com.akashiic.vitagenesis.overworld.feature;

import java.util.Random;

import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;

/**
 * The animals that a new chunk comes with, {@code NaturalSpawner.spawnMobsForChunkGeneration}: for the same chunk the
 * same ones as in 26.4, at the same places.
 *
 * <p>
 * A place where the kind cannot live, such as grass for a camel, does not make the group look for another one. That is
 * how the official game does it, and why it has far fewer animals than 1.7.10, which asks for nothing but solid ground.
 */
public final class ChunkAnimals {

    private static final int SEA_LEVEL = 63;
    private static final int ATTEMPTS = 4;
    /** {@code isBrightEnoughToSpawn}: more than this. */
    private static final int DARK = 8;
    /** From here on {@code getPathfindingCostFromLightLevels} is not negative. */
    private static final int PLEASANT = 12;

    /** What lives in a biome, in the order of its file. */
    private static final Group[][] GROUPS = new Group[OverworldBiome.values().length][];

    static {
        Group sheep = new Group(Animal.SHEEP, 12, 4, 4);
        Group pig = new Group(Animal.PIG, 10, 4, 4);
        Group chicken = new Group(Animal.CHICKEN, 10, 4, 4);
        Group cow = new Group(Animal.COW, 8, 4, 4);
        Group[] farm = { sheep, pig, chicken, cow };
        Group rabbits = new Group(Animal.RABBIT, 4, 2, 3);
        Group parrots = new Group(Animal.PARROT, 40, 1, 2);
        Group armadillos = new Group(Animal.ARMADILLO, 10, 2, 3);
        Group fewArmadillos = new Group(Animal.ARMADILLO, 6, 1, 2);
        Group frogs = new Group(Animal.FROG, 10, 2, 5);
        Group goats = new Group(Animal.GOAT, 5, 1, 3);
        Group polarBears = new Group(Animal.POLAR_BEAR, 1, 1, 2);
        Group llamas = new Group(Animal.LLAMA, 5, 4, 6);
        Group[] taiga = with(farm, new Group(Animal.WOLF, 8, 4, 4), rabbits, new Group(Animal.FOX, 8, 2, 4));
        Group[] plains = with(farm, new Group(Animal.HORSE, 5, 2, 6), new Group(Animal.DONKEY, 1, 1, 3));
        Group[] savanna = with(farm, new Group(Animal.HORSE, 1, 2, 6), new Group(Animal.DONKEY, 1, 1, 1), armadillos);

        set(OverworldBiome.BADLANDS, with(farm, fewArmadillos));
        set(OverworldBiome.ERODED_BADLANDS, with(farm, fewArmadillos));
        set(OverworldBiome.WOODED_BADLANDS, with(farm, fewArmadillos, new Group(Animal.WOLF, 2, 4, 8)));
        set(OverworldBiome.BAMBOO_JUNGLE, with(farm, chicken, parrots, new Group(Animal.PANDA, 80, 1, 2)));
        set(OverworldBiome.JUNGLE, with(farm, chicken, parrots, new Group(Animal.PANDA, 1, 1, 2)));
        set(OverworldBiome.SPARSE_JUNGLE, with(farm, chicken, new Group(Animal.WOLF, 8, 2, 4)));
        set(OverworldBiome.BEACH, new Group(Animal.TURTLE, 5, 2, 5));
        set(OverworldBiome.BIRCH_FOREST, farm);
        set(OverworldBiome.OLD_GROWTH_BIRCH_FOREST, farm);
        set(OverworldBiome.DARK_FOREST, farm);
        set(
            OverworldBiome.DAPPLED_FOREST,
            with(farm, new Group(Animal.RABBIT, 4, 2, 4), new Group(Animal.FOX, 4, 2, 4)));
        set(OverworldBiome.FLOWER_FOREST, with(farm, rabbits));
        set(OverworldBiome.FOREST, with(farm, new Group(Animal.WOLF, 5, 4, 4)));
        set(
            OverworldBiome.CHERRY_GROVE,
            new Group(Animal.PIG, 1, 1, 2),
            new Group(Animal.RABBIT, 2, 2, 6),
            new Group(Animal.SHEEP, 2, 2, 4));
        set(
            OverworldBiome.MEADOW,
            new Group(Animal.DONKEY, 1, 1, 2),
            new Group(Animal.RABBIT, 2, 2, 6),
            new Group(Animal.SHEEP, 2, 2, 4));
        set(OverworldBiome.FROZEN_OCEAN, polarBears);
        set(OverworldBiome.DEEP_FROZEN_OCEAN, polarBears);
        set(OverworldBiome.DESERT, new Group(Animal.RABBIT, 12, 2, 3), new Group(Animal.CAMEL, 1, 1, 1));
        set(OverworldBiome.FROZEN_PEAKS, goats);
        set(OverworldBiome.JAGGED_PEAKS, goats);
        set(OverworldBiome.SNOWY_SLOPES, rabbits, goats);
        set(
            OverworldBiome.GROVE,
            new Group(Animal.WOLF, 1, 1, 1),
            new Group(Animal.RABBIT, 8, 2, 3),
            new Group(Animal.FOX, 4, 2, 4));
        set(OverworldBiome.ICE_SPIKES, new Group(Animal.RABBIT, 10, 2, 3), polarBears);
        set(OverworldBiome.SNOWY_PLAINS, new Group(Animal.RABBIT, 10, 2, 3), polarBears);
        set(OverworldBiome.MANGROVE_SWAMP, frogs);
        set(OverworldBiome.SWAMP, with(farm, frogs));
        set(OverworldBiome.MUSHROOM_FIELDS, new Group(Animal.MOOSHROOM, 8, 4, 8));
        set(OverworldBiome.TAIGA, taiga);
        set(OverworldBiome.SNOWY_TAIGA, taiga);
        set(OverworldBiome.OLD_GROWTH_PINE_TAIGA, taiga);
        set(OverworldBiome.OLD_GROWTH_SPRUCE_TAIGA, taiga);
        set(OverworldBiome.PLAINS, plains);
        set(OverworldBiome.SUNFLOWER_PLAINS, plains);
        set(OverworldBiome.SAVANNA, savanna);
        set(OverworldBiome.WINDSWEPT_SAVANNA, savanna);
        set(
            OverworldBiome.SAVANNA_PLATEAU,
            with(savanna, new Group(Animal.LLAMA, 8, 4, 4), new Group(Animal.WOLF, 8, 4, 8)));
        set(OverworldBiome.WINDSWEPT_HILLS, with(farm, llamas));
        set(OverworldBiome.WINDSWEPT_GRAVELLY_HILLS, with(farm, llamas));
        set(OverworldBiome.WINDSWEPT_FOREST, with(farm, llamas));
    }

    private ChunkAnimals() {}

    private static void set(OverworldBiome biome, Group... groups) {
        GROUPS[biome.ordinal()] = groups;
    }

    private static Group[] with(Group[] groups, Group... more) {
        Group[] all = new Group[groups.length + more.length];
        System.arraycopy(groups, 0, all, 0, groups.length);
        System.arraycopy(more, 0, all, groups.length, more.length);
        return all;
    }

    /** {@code creature_world_gen_spawn_probability}. */
    public static float probability(OverworldBiome biome) {
        return switch (biome) {
            case BADLANDS, ERODED_BADLANDS -> 0.03F;
            case WOODED_BADLANDS -> 0.04F;
            case SNOWY_PLAINS, ICE_SPIKES -> 0.07F;
            default -> 0.1F;
        };
    }

    /** @return the random numbers of a chunk; the first one says whether there are any animals */
    public static Random random(long seed, int chunkX, int chunkZ) {
        Random random = new Random(seed);
        long a = random.nextLong() | 1L;
        long b = random.nextLong() | 1L;
        random.setSeed((chunkX << 4) * a + (chunkZ << 4) * b ^ seed);
        return random;
    }

    /** Whether there may be any in the chunk, which takes the first random number. */
    public static boolean begins(OverworldBiome biome, Random random) {
        return GROUPS[biome.ordinal()] != null && random.nextFloat() < probability(biome);
    }

    /**
     * After {@link #begins}.
     *
     * @param area with the chunk in the middle, and the features of all of its chunks placed
     */
    public static void place(SurfaceArea area, OverworldBiome biome, Random random, int chunkX, int chunkZ,
        Place world) {
        Group[] groups = GROUPS[biome.ordinal()];
        int total = 0;
        for (Group group : groups) total += group.weight;
        do {
            int choice = random.nextInt(total);
            int i = 0;
            while ((choice -= groups[i].weight) >= 0) i++;
            place(area, groups[i], random, chunkX << 4, chunkZ << 4, world);
        } while (random.nextFloat() < probability(biome));
    }

    private static void place(SurfaceArea area, Group group, Random random, int minX, int minZ, Place world) {
        Animal animal = group.animal;
        int count = group.min == group.max ? group.min : group.min + random.nextInt(group.max - group.min + 1);
        int x = minX + random.nextInt(16);
        int z = minZ + random.nextInt(16);
        int startX = x;
        int startZ = z;
        Object data = null;
        for (int i = 0; i < count; i++) {
            boolean placed = false;
            for (int attempt = 0; !placed && attempt < ATTEMPTS; attempt++) {
                int y = area.height(animal.surface, x, z);
                if (animal.isAnywhere || isGround(area, animal, x, y, z)) {
                    double atX = Math
                        .min(Math.max((double) x, (double) minX + animal.width), minX + 16.0 - animal.width);
                    double atZ = Math
                        .min(Math.max((double) z, (double) minZ + animal.width), minZ + 16.0 - animal.width);
                    // the next attempt is at the same place
                    if (!world.isFree(animal, atX, y, atZ)
                        || !isHome(area, animal, (int) Math.floor(atX), y, (int) Math.floor(atZ), world)) continue;
                    float yaw = random.nextFloat() * 360.0F;
                    if (isPleasant(area, animal, (int) Math.floor(atX), y, (int) Math.floor(atZ), world)
                        && world.isDry(animal, atX, y, atZ)) {
                        data = world.add(animal, atX, y, atZ, yaw, data);
                        placed = true;
                    }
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

    /** {@code SpawnPlacementTypes.ON_GROUND}. */
    private static boolean isGround(SurfaceArea area, Animal animal, int x, int y, int z) {
        State below = area.get(x, y - 1, z);
        boolean valid = below.has(Traits.LEAVES) ? animal == Animal.PARROT
            : below.has(Traits.STURDY_TOP) && (animal == Animal.POLAR_BEAR || !isIce(below));
        return valid && isEmpty(area.get(x, y, z)) && isEmpty(area.get(x, y + 1, z));
    }

    /** Only polar bears spawn on these; packed ice is as any other block. */
    private static boolean isIce(State state) {
        return state.kind.name.equals("ice") || state.kind.name.equals("frosted_ice");
    }

    private static boolean isEmpty(State state) {
        if (state.has(Traits.OPAQUE | Traits.LEAVES | Traits.WATER | Traits.LIQUID | Traits.LAVA)) return false;
        return switch (state.kind.name) {
            case "sweet_berry_bush", "powder_snow", "cactus", "magma_block", "wither_rose", "fire" -> false;
            default -> true;
        };
    }

    /** The rules of {@code SpawnPlacements}. */
    private static boolean isHome(SurfaceArea area, Animal animal, int x, int y, int z, Place world) {
        State below = area.get(x, y - 1, z);
        String name = below.kind.name;
        boolean home = switch (animal) {
            case RABBIT -> switch (name) {
                    case "grass_block", "snow", "snow_block", "sand" -> true;
                    default -> false;
                };
            case ARMADILLO -> switch (name) {
                    case "grass_block", "red_sand", "coarse_dirt", "terracotta", "white_terracotta", "yellow_terracotta", "orange_terracotta", "red_terracotta", "brown_terracotta", "light_gray_terracotta" -> true;
                    default -> false;
                };
            case CAMEL -> isSand(name);
            case TURTLE -> y < SEA_LEVEL + 4 && isSand(name);
            case FROG -> switch (name) {
                    case "grass_block", "mud", "mangrove_roots", "muddy_mangrove_roots" -> true;
                    default -> false;
                };
            case FOX, WOLF -> switch (name) {
                    case "grass_block", "snow", "snow_block", "podzol", "coarse_dirt" -> true;
                    default -> false;
                };
            case PARROT -> name.equals("grass_block") || below.has(Traits.AIR | Traits.LEAVES | Traits.LOGS);
            case GOAT -> switch (name) {
                    case "grass_block", "stone", "snow", "snow_block", "packed_ice", "gravel" -> true;
                    default -> false;
                };
            case MOOSHROOM -> name.equals("mycelium");
            case POLAR_BEAR -> {
                OverworldBiome biome = area.biome(new Pos(x, y, z));
                boolean onIce = biome == OverworldBiome.FROZEN_OCEAN || biome == OverworldBiome.DEEP_FROZEN_OCEAN;
                yield name.equals(onIce ? "ice" : "grass_block");
            }
            default -> name.equals("grass_block");
        };
        return home && world.light(x, y, z) > DARK;
    }

    /** {@code getWalkTargetValue} is not negative. */
    private static boolean isPleasant(SurfaceArea area, Animal animal, int x, int y, int z, Place world) {
        String below = area.get(x, y - 1, z).kind.name;
        boolean likes = switch (animal) {
            case TURTLE -> isSand(below);
            case MOOSHROOM -> below.equals("mycelium");
            default -> below.equals("grass_block");
        };
        return likes || world.light(x, y, z) >= PLEASANT;
    }

    private static boolean isSand(String name) {
        return name.equals("sand") || name.equals("red_sand") || name.equals("suspicious_sand");
    }

    /** With the size of the grown ones. */
    public enum Animal {

        SHEEP(0.9F, 1.3F),
        PIG(0.9F, 0.9F),
        CHICKEN(0.4F, 0.7F),
        COW(0.9F, 1.4F),
        MOOSHROOM(0.9F, 1.4F),
        WOLF(0.6F, 0.85F),
        HORSE(1.3964844F, 1.6F),
        DONKEY(1.3964844F, 1.5F),
        LLAMA(0.9F, 1.87F),
        RABBIT(0.49F, 0.6F),
        FOX(0.6F, 0.7F, Surface.MOTION_BLOCKING_NO_LEAVES, true),
        PANDA(1.3F, 1.25F, Surface.MOTION_BLOCKING_NO_LEAVES, true),
        PARROT(0.5F, 0.9F, Surface.MOTION_BLOCKING, false),
        FROG(0.5F, 0.5F),
        GOAT(0.9F, 1.3F),
        CAMEL(1.7F, 2.375F),
        ARMADILLO(0.7F, 0.65F),
        TURTLE(1.2F, 0.4F),
        POLAR_BEAR(1.4F, 1.4F);

        public final float width;
        public final float height;
        final Surface surface;
        /** {@code NO_RESTRICTIONS}. */
        final boolean isAnywhere;

        Animal(float width, float height) {
            this(width, height, Surface.MOTION_BLOCKING_NO_LEAVES, false);
        }

        Animal(float width, float height, Surface surface, boolean isAnywhere) {
            this.width = width;
            this.height = height;
            this.surface = surface;
            this.isAnywhere = isAnywhere;
        }
    }

    private static final class Group {

        final Animal animal;
        final int weight;
        final int min;
        final int max;

        Group(Animal animal, int weight, int min, int max) {
            this.animal = animal;
            this.weight = weight;
            this.min = min;
            this.max = max;
        }
    }

    /** The world that they come to. The positions of animals are the middle of their feet. */
    public interface Place {

        /** The brighter one of both lights, as at noon. */
        int light(int x, int y, int z);

        /** Whether no block is in the way. */
        boolean isFree(Animal animal, double x, int y, double z);

        /** Whether there is no water or lava. */
        boolean isDry(Animal animal, double x, int y, double z);

        /**
         * @param group what this returned for the one before of the same group, first null
         */
        Object add(Animal animal, double x, int y, double z, float yaw, Object group);
    }
}
