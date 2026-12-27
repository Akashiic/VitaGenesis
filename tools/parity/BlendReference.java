import java.io.DataOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.mojang.serialization.Lifecycle;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.blending.BlendingData;

/**
 * Leads new chunks over to made-up old ones with the {@code Blender} and {@code BlendingData} of the official 26.4.1
 * server. The old chunks are those of {@code BlendScene} in the unit tests, which has to stay the same as the one here.
 * The seed column of the file is the number of the scene. Usage as {@link Reference}.
 */
public final class BlendReference {

    private static final List<ResourceKey<Biome>> BIOMES = List.of(
        Biomes.PLAINS,
        Biomes.DESERT,
        Biomes.FOREST,
        Biomes.SWAMP,
        Biomes.TAIGA);
    private static final int RADIUS = 7;

    /** Not static: there are no blocks before the bootstrap. */
    private final Block[] blocks = { Blocks.AIR, Blocks.STONE, Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.WATER,
        Blocks.OAK_LOG, Blocks.OAK_LEAVES, Blocks.COBBLESTONE, Blocks.SHORT_GRASS, Blocks.BEDROCK };
    private final List<String> lines = new ArrayList<>();
    private final Path values;
    private final List<Holder<Biome>> biomes = new ArrayList<>();
    private final PalettedContainerFactory containers;
    private final Map<Long, ChunkAccess> chunks = new HashMap<>();
    private final Method calculate;
    private int scene;

    private BlendReference(Path values) throws ReflectiveOperationException {
        this.values = values;
        HolderLookup.RegistryLookup<Biome> lookup = VanillaRegistries.createWorldLookup()
            .lookupOrThrow(Registries.BIOME);
        MappedRegistry<Biome> registry = new MappedRegistry<>(Registries.BIOME, Lifecycle.stable());
        lookup.listElements()
            .forEach(b -> registry.register(b.key(), b.value(), RegistrationInfo.BUILT_IN));
        this.containers = PalettedContainerFactory.create(registry.freeze());
        for (ResourceKey<Biome> biome : BIOMES) this.biomes.add(lookup.getOrThrow(biome));
        this.calculate = BlendingData.class.getDeclaredMethod("calculateData", ChunkAccess.class, Set.class);
        this.calculate.setAccessible(true);
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        PrintStream out = System.out;
        Bootstrap.bootStrap();
        // the leaves and logs that are no ground are tags
        try (MultiPackResourceManager data = new MultiPackResourceManager(
            PackType.SERVER_DATA,
            List.of(ServerPacksSource.createVanillaPackSource().fullResources()))) {
            TagLoader.loadTagsForExistingRegistries(data, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY))
                .forEach(Registry.PendingTags::apply);
        }
        BlendReference reference = new BlendReference(args.length > 1 ? Files.createDirectories(Path.of(args[1])) : null);
        reference.lines.add("# Minecraft 26.4.1, written by tools/parity/parity.sh. Do not edit.");
        reference.lines.add("# kind scene minX minY minZ sizeX sizeY sizeZ stepX stepY stepZ hash");
        for (int scene = 0; scene < Scene.COUNT; scene++) {
            reference.scene = scene;
            reference.chunks.clear();
            for (int i = 0; i < 12; i++) reference.run(i % 4 * 3 - 5, i / 4 * 3 - 4);
        }
        Files.write(Files.createDirectories(Path.of(args[0])).resolve("blend.txt"), reference.lines);
        out.println(reference.lines.size() - 2 + " cases");
        System.exit(0);
    }

    private void run(int chunkX, int chunkZ) throws Exception {
        if (Scene.isOld(this.scene, chunkX, chunkZ)) return;
        Blender blender = this.blender(chunkX, chunkZ);
        int x = chunkX << 4;
        int z = chunkZ << 4;
        Method offsets = Blender.class.getDeclaredMethod("blendOffsetAndFactor", int.class, int.class);
        offsets.setAccessible(true);
        // the chunk block by block, and the cells as far as aquifers look and farther
        for (int[] area : new int[][] { { x, z, 17, 1 }, { x - 80, z - 80, 44, 4 } }) {
            for (String kind : new String[] { "alpha", "offset" }) {
                this.each(kind, area[0], 0, area[1], area[2], 1, area[2], area[3], 1, area[3], (bx, by, bz) -> {
                    // a record that is not public
                    Object output = offsets.invoke(blender, bx, bz);
                    Method value = output.getClass().getDeclaredMethod(kind.equals("alpha") ? "alpha" : "blendingOffset");
                    value.setAccessible(true);
                    return Float.floatToRawIntBits((Float) value.invoke(output));
                });
            }
        }
        this.each("density", x, -64, z, 5, 49, 5, 4, 8, 4,
            (bx, by, bz) -> Float.floatToRawIntBits(blender.blendDensity(bx, by, bz, Scene.noise(bx, by, bz))));
        this.each("old_biome", (x >> 2) - 1, -1, (z >> 2) - 1, 6, 4, 6, 1, 22, 1, (bx, by, bz) -> {
            Holder<Biome> biome = blender.getBiomeResolver((qx, qy, qz) -> null)
                .getNoiseBiome(bx, by, bz);
            return biome == null ? -1 : this.biomes.indexOf(biome);
        });
        CarvingMask.Filter filter = blender.getCarvingFilter();
        this.each("near_old", 0, -64, 0, 16, 340, 16, 1, 1, 1, chunkX + " " + chunkZ,
            (bx, by, bz) -> filter != null && filter.test(bx, by, bz) ? 1 : 0);
    }

    /** {@code Blender.of}, which wants the region of a running server. */
    private Blender blender(int chunkX, int chunkZ) throws ReflectiveOperationException {
        WorldGenLevel level = (WorldGenLevel) Proxy.newProxyInstance(
            WorldGenLevel.class.getClassLoader(),
            new Class<?>[] { WorldGenLevel.class },
            (proxy, method, args) -> {
                if (method.getName().equals("getChunk") && args.length == 2) return this.chunk((int) args[0], (int) args[1]);
                throw new UnsupportedOperationException(method.toString());
            });
        Long2ObjectOpenHashMap<BlendingData> heights = new Long2ObjectOpenHashMap<>();
        Long2ObjectOpenHashMap<BlendingData> densities = new Long2ObjectOpenHashMap<>();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                if (dx * dx + dz * dz > (RADIUS + 1) * (RADIUS + 1)) continue;
                int x = chunkX + dx;
                int z = chunkZ + dz;
                BlendingData data = this.chunk(x, z).getBlendingData();
                if (data == null) continue;
                this.calculate.invoke(data, this.chunk(x, z), BlendingData.sideByGenerationAge(level, x, z, false));
                heights.put(ChunkPos.pack(x, z), data);
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) densities.put(ChunkPos.pack(x, z), data);
            }
        }
        Method filter = Blender.class
            .getDeclaredMethod("createAroundOldChunksCarvingMaskFilter", WorldGenLevel.class, ChunkAccess.class);
        filter.setAccessible(true);
        Constructor<Blender> constructor = Blender.class.getDeclaredConstructor(
            Long2ObjectOpenHashMap.class,
            Long2ObjectOpenHashMap.class,
            CarvingMask.Filter.class);
        constructor.setAccessible(true);
        return constructor.newInstance(heights, densities, filter.invoke(null, level, this.chunk(chunkX, chunkZ)));
    }

    private ChunkAccess chunk(int chunkX, int chunkZ) {
        return this.chunks.computeIfAbsent(ChunkPos.pack(chunkX, chunkZ), k -> {
            boolean old = Scene.isOld(this.scene, chunkX, chunkZ);
            BlendingData data = old ? BlendingData.unpack(new BlendingData.Packed(0, 16, Optional.empty())) : null;
            ProtoChunk chunk = new ProtoChunk(new ChunkPos(chunkX, chunkZ), UpgradeData.EMPTY,
                LevelHeightAccessor.create(-64, 384), this.containers, data) {

                @Override
                public Holder<Biome> getBiome(int x, int y, int z) {
                    // the game asks for x + 2, which is 17 in the last column and wraps to the first one
                    int quartX = (chunkX << 2) + Math.min(x >> 2, 3);
                    int quartZ = (chunkZ << 2) + Math.min(z >> 2, 3);
                    return BlendReference.this.biomes.get(Scene.biome(quartX, quartZ));
                }
            };
            if (old) {
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        for (int y = 0; y < 256; y++) {
                            int block = Scene.block(this.scene, (chunkX << 4) + x, y, (chunkZ << 4) + z);
                            if (block != 0) chunk.setBlockState(pos.set(x, y, z), BlendReference.this.blocks[block].defaultBlockState(), 0);
                        }
                    }
                }
            }
            return chunk;
        });
    }

    private void each(String kind, int minX, int minY, int minZ, int sizeX, int sizeY, int sizeZ, int stepX, int stepY,
        int stepZ, IntAt function) throws Exception {
        this.each(kind, minX, minY, minZ, sizeX, sizeY, sizeZ, stepX, stepY, stepZ, null, function);
    }

    /** @param chunk the chunk whose own coordinates these are: it takes the place of x and z */
    private void each(String kind, int minX, int minY, int minZ, int sizeX, int sizeY, int sizeZ, int stepX, int stepY,
        int stepZ, String chunk, IntAt function) throws Exception {
        long hash = 0xcbf29ce484222325L;
        int keyX = chunk == null ? minX : Integer.parseInt(chunk.split(" ")[0]) << 4;
        int keyZ = chunk == null ? minZ : Integer.parseInt(chunk.split(" ")[1]) << 4;
        String key = kind + " " + this.scene + " " + keyX + " " + minY + " " + keyZ + " " + sizeX + " " + sizeY + " "
            + sizeZ + " " + stepX + " " + stepY + " " + stepZ;
        try (DataOutputStream raw = this.values == null ? null
            : new DataOutputStream(new java.io.BufferedOutputStream(
                Files.newOutputStream(this.values.resolve(key.replace(' ', '_') + ".bin"))))) {
            for (int x = 0; x < sizeX; x++) {
                for (int z = 0; z < sizeZ; z++) {
                    for (int y = 0; y < sizeY; y++) {
                        int value = function.at(minX + x * stepX, minY + y * stepY, minZ + z * stepZ);
                        hash = (hash ^ value) * 0x100000001b3L;
                        hash ^= hash >>> 32;
                        if (raw != null) raw.writeInt(value);
                    }
                }
            }
        }
        this.lines.add(key + " " + Long.toHexString(hash));
    }

    private interface IntAt {

        int at(int x, int y, int z) throws ReflectiveOperationException;
    }

    /** The same as {@code BlendScene} of the unit tests. */
    private static final class Scene {

        static final int COUNT = 5;

        static int mix(int a, int b, int c) {
            int h = a * 0x9E3779B1 ^ b * 0x85EBCA77 ^ c * 0xC2B2AE3D;
            h = (h ^ h >>> 15) * 0x27D4EB2F;
            return (h ^ h >>> 13) & 0x7FFFFFFF;
        }

        /** A straight edge, a corner, small islands, single chunks nearly everywhere and a hole among old chunks. */
        static boolean isOld(int scene, int chunkX, int chunkZ) {
            switch (scene) {
                case 0:
                    return chunkX < 0;
                case 1:
                    return chunkX >= 0 && chunkZ >= 0;
                case 2:
                    return mix(chunkX >> 1, chunkZ >> 1, 2) % 9 == 0;
                case 3:
                    return mix(chunkX, chunkZ, 3) % 3 == 0;
                default:
                    return chunkX < -5 || chunkX > 4 || chunkZ < -4 || chunkZ > 2;
            }
        }

        static int height(int scene, int x, int z) {
            int range = scene == 3 ? 200 : 40;
            return 45 + mix(x >> 4, z >> 4, 5) % range + (x >> 1 & 3) + (z >> 2 & 3);
        }

        /** Air, stone, dirt, grass, water, a log, leaves, cobblestone, tall grass or bedrock. */
        static int block(int scene, int x, int y, int z) {
            int height = height(scene, x, z);
            int kind = mix(x, z, 6) % 8;
            if (y == 0) return 9;
            if (y <= height) {
                if (y < height - 4 && mix(x >> 2, y >> 2, z >> 2) % 6 == 0) return 0;
                return y < height - 3 ? 1 : y == height && height >= 62 ? 3 : 2;
            }
            if (y <= 62) return 4;
            if (kind == 0) return y <= height + 4 ? 5 : y <= height + 7 ? 6 : 0;
            if (kind == 1) return y <= height + 9 ? 7 : 0;
            return kind < 4 && y == height + 1 ? 8 : 0;
        }

        static int biome(int quartX, int quartZ) {
            return mix(quartX >> 1, quartZ >> 1, 7) % 5;
        }

        static float noise(int x, int y, int z) {
            return (mix(x, y, z) % 2001 - 1000) / 1000.0F;
        }
    }
}
