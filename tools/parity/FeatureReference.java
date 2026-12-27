import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import com.mojang.serialization.Lifecycle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ProtoChunk;

/**
 * Chunks of the Nether with their features, placed by {@code ChunkGenerator.applyBiomeDecoration} of 26.4.1. Instead of
 * a world the game gets a {@code WorldGenLevel} that answers only what features ask; anything else fails.
 */
final class FeatureReference {

    /** Chunks along each side of the terrain; all but the outermost ones are decorated, by x and then z. */
    static final int SIZE = 6;
    /** Mushrooms grow on the roof. */
    static final int HEIGHT = 136;

    /** The constants of {@code FeatureBlocks}, without those for blocks the game has not got. */
    private static final List<Block> BLOCKS = List.of(
        Blocks.AIR,
        Blocks.LAVA,
        Blocks.BEDROCK,
        Blocks.NETHERRACK,
        Blocks.BASALT,
        Blocks.BLACKSTONE,
        Blocks.SOUL_SAND,
        Blocks.SOUL_SOIL,
        Blocks.GRAVEL,
        Blocks.CRIMSON_NYLIUM,
        Blocks.WARPED_NYLIUM,
        Blocks.NETHER_WART_BLOCK,
        Blocks.WARPED_WART_BLOCK,
        Blocks.MAGMA_BLOCK,
        Blocks.ANCIENT_DEBRIS,
        Blocks.NETHER_GOLD_ORE,
        Blocks.NETHER_QUARTZ_ORE,
        Blocks.GLOWSTONE,
        Blocks.SHROOMLIGHT,
        Blocks.CRIMSON_STEM,
        Blocks.WARPED_STEM,
        Blocks.STRUCTURE_VOID,
        Blocks.STRUCTURE_BLOCK,
        Blocks.FIRE,
        Blocks.SOUL_FIRE,
        Blocks.BROWN_MUSHROOM,
        Blocks.RED_MUSHROOM,
        Blocks.CRIMSON_ROOTS,
        Blocks.WARPED_ROOTS,
        Blocks.NETHER_SPROUTS,
        Blocks.CRIMSON_FUNGUS,
        Blocks.WARPED_FUNGUS,
        Blocks.WEEPING_VINES_PLANT,
        Blocks.TWISTING_VINES_PLANT);

    private final ChunkGenerator generator;
    private final BiomeManager biomes;
    private final Collection<Holder<Biome>> allBiomes;
    private final long seed;
    private final RegistryAccess registries = new RegistryAccess.ImmutableRegistryAccess(
        List.of(
            new MappedRegistry<>(Registries.STRUCTURE, Lifecycle.stable()).freeze(),
            new MappedRegistry<>(Registries.PLACED_FEATURE, Lifecycle.stable()).freeze()));
    private final ProtoChunk[] chunks = new ProtoChunk[SIZE * SIZE];
    private final int minChunkX;
    private final int minChunkZ;

    FeatureReference(ChunkGenerator generator, BiomeManager biomes, long seed, int minChunkX, int minChunkZ) {
        this.generator = generator;
        this.biomes = biomes;
        this.allBiomes = generator.getBiomeSource()
            .possibleBiomes();
        this.seed = seed;
        this.minChunkX = minChunkX;
        this.minChunkZ = minChunkZ;
    }

    /** All biomes, so that the game tries every feature; each one still asks for the biome of its position. */
    Set<Holder<Biome>> addBiomes(Set<Holder<Biome>> output) {
        output.addAll(this.allBiomes);
        return output;
    }

    void setTerrain(int x, int z, ChunkAccess chunk) {
        this.chunks[x * SIZE + z] = (ProtoChunk) chunk;
    }

    void decorate(StructureManager noStructures) {
        WorldGenLevel level = (WorldGenLevel) Proxy.newProxyInstance(
            FeatureReference.class.getClassLoader(),
            new Class<?>[] { WorldGenLevel.class },
            new LevelHandler(fakeLevel(this.generator)));
        for (int x = 1; x < SIZE - 1; x++) {
            for (int z = 1; z < SIZE - 1; z++) {
                this.generator.applyBiomeDecoration(level, this.chunks[x * SIZE + z], noStructures);
            }
        }
    }

    int block(int x, int y, int z) {
        BlockState state = this.chunk(x >> 4, z >> 4)
            .getBlockState(new BlockPos(x, y, z));
        if (state.is(Blocks.WEEPING_VINES)) return BLOCKS.size() + state.getValue(GrowingPlantHeadBlock.AGE) - 17;
        if (state.is(Blocks.TWISTING_VINES)) return BLOCKS.size() + 9 + state.getValue(GrowingPlantHeadBlock.AGE) - 17;
        int i = BLOCKS.indexOf(state.getBlock());
        if (i < 0) throw new IllegalStateException("Not a block of the Nether: " + state);
        if (state != state.getBlock()
            .defaultBlockState()) throw new IllegalStateException("Not the default state: " + state);
        return i;
    }

    private ProtoChunk chunk(int chunkX, int chunkZ) {
        int x = chunkX - this.minChunkX;
        int z = chunkZ - this.minChunkZ;
        if (x < 0 || z < 0 || x >= SIZE || z >= SIZE) throw new IllegalStateException("Too far: " + chunkX + " " + chunkZ);
        return this.chunks[x * SIZE + z];
    }

    /** A predicate goes to the generator by the server level: one without its constructor is enough. */
    static ServerLevel fakeLevel(ChunkGenerator generator) {
        try {
            java.lang.reflect.Field field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            sun.misc.Unsafe unsafe = (sun.misc.Unsafe) field.get(null);
            FakeSource source = (FakeSource) unsafe.allocateInstance(FakeSource.class);
            source.theGenerator = generator;
            FakeLevel level = (FakeLevel) unsafe.allocateInstance(FakeLevel.class);
            level.source = source;
            return level;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private final class LevelHandler implements InvocationHandler {

        private final ServerLevel level;

        LevelHandler(ServerLevel level) {
            this.level = level;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            FeatureReference self = FeatureReference.this;
            switch (method.getName()) {
                case "getSeed":
                    return self.seed;
                case "getLevel":
                    return this.level;
                case "registryAccess":
                    return self.registries;
                case "getMinY":
                    return 0;
                case "getHeight":
                    if (args == null) return 256;
                    // the bedrock of the roof
                    return 128;
                case "getBiome":
                    return self.biomes.getBiome((BlockPos) args[0]);
                case "getChunk":
                    if (args[0] instanceof BlockPos pos) return self.chunk(pos.getX() >> 4, pos.getZ() >> 4);
                    return self.chunk((Integer) args[0], (Integer) args[1]);
                case "getBlockState":
                    return this.state((BlockPos) args[0]);
                case "getFluidState":
                    return this.state((BlockPos) args[0])
                        .getFluidState();
                case "isStateAtPosition":
                    @SuppressWarnings("unchecked")
                    java.util.function.Predicate<BlockState> predicate = (java.util.function.Predicate<BlockState>) args[1];
                    return predicate.test(this.state((BlockPos) args[0]));
                case "setBlock":
                    BlockPos at = (BlockPos) args[0];
                    self.chunk(at.getX() >> 4, at.getZ() >> 4)
                        .setBlockState(at, (BlockState) args[1], (Integer) args[2]);
                    return true;
                case "scheduleTick":
                    return null;
                case "getRandom":
                    return RandomSource.create(0L);
                default:
                    if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
                    throw new UnsupportedOperationException(method.toString());
            }
        }

        private BlockState state(BlockPos pos) {
            return FeatureReference.this.chunk(pos.getX() >> 4, pos.getZ() >> 4)
                .getBlockState(pos);
        }
    }

    private static final class FakeLevel extends ServerLevel {

        private ServerChunkCache source;

        private FakeLevel() {
            super(null, null, null, null, null, null, null, false);
        }

        @Override
        public ServerChunkCache getChunkSource() {
            return this.source;
        }
    }

    private static final class FakeSource extends ServerChunkCache {

        private ChunkGenerator theGenerator;

        private FakeSource() {
            super(null, null, null, null, null, null, 0, 0, false, null);
        }

        @Override
        public ChunkGenerator getGenerator() {
            return this.theGenerator;
        }
    }
}
