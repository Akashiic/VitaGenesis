package com.akashiic.vitagenesis.feature;

import java.util.Arrays;
import java.util.Random;
import java.util.function.LongFunction;

import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.ForgeDirection;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.CaveBlocks;
import com.akashiic.vitagenesis.FeatureConfig;
import com.akashiic.vitagenesis.api.IDeepContext;
import com.akashiic.vitagenesis.api.Step;
import com.akashiic.vitagenesis.layer.Ores;
import com.akashiic.vitagenesis.noise.Noises;
import com.akashiic.vitagenesis.noise.NormalNoise;
import com.akashiic.vitagenesis.overworld.OverworldGeneration;
import com.akashiic.vitagenesis.overworld.OverworldGenerator;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.structure.DeepStructures;
import com.akashiic.vitagenesis.structure.StructureKind;
import com.akashiic.vitagenesis.structure.Structures;
import com.akashiic.vitagenesis.terrain.DeepCaves;
import com.akashiic.vitagenesis.terrain.SectionTerrain;

/**
 * Decoration stage of one chunk: the 1.18 cave features, and those of the 26.4 sulfur and ice caves, in the order of
 * their generation steps (local modifications, underground structures, ores, underground decoration, fluid springs,
 * vegetal decoration), each with the placement of its version (count, in square, height range, environment scan, random
 * offset, biome filter). Origins are in the centre chunk; Below Core lets the writes reach the 8 neighbours. Heights
 * above the caves' ceiling are drawn as in 1.18 and dropped (that part of the world belongs to the 1.7.10 generators),
 * and counts over {@code uniform(bottom, top)} are scaled for floors other than -64 so the density per block is the
 * 1.18 one.
 * <p>
 * Each feature draws from its own random, seeded from the world seed, the chunk and the feature, so the result does not
 * depend on the order chunks are decorated in. One instance per world seed; main thread only.
 */
public final class CaveFeatures {

    // random salts of the features of 26.4; those of 1.18 are 0..13 below
    private static final int SALT_SULFUR_POOL = 14;
    private static final int SALT_SULFUR_CLUSTER = 15;
    private static final int SALT_SULFUR_SPIKE = 16;
    private static final int SALT_LARGE_ICICLE = 17;
    private static final int SALT_SNOW = 18;
    private static final int SALT_ICE_CRYSTAL = 19;
    private static final int SALT_ICICLE_CLUSTER = 20;
    private static final int SALT_CREVASSE = 21;
    private static final int SALT_SPORE_BLOSSOM = 22;
    private static final int SALT_SCULK_VEIN = 23;
    private static final int SALT_SCULK_PATCH = 24;
    static final int SALT_TRIAL_CHAMBERS = 25;
    static final int SALT_ANCIENT_CITY = 26;

    private final long seed;
    private final CaveBiomes biomes;
    private final CaveBands bands;
    private final NormalNoise geodeNoise;
    private UndergroundFeatures underground;

    public CaveFeatures(long seed) {
        this.seed = seed;
        Noises noises = new Noises(seed);
        this.biomes = new CaveBiomes(noises);
        this.bands = new CaveBands(noises);
        this.geodeNoise = noises.create(Noises.GEODE);
    }

    /** Cave biome of a column from the world's biome generator (no chunk is loaded); for tools and tests. */
    public int caveBiome(net.minecraft.world.World world, int x, int z) {
        BiomeGenBase biome = world.getWorldChunkManager()
            .getBiomeGenAt(x, z);
        return this.biomes.at(x, z, biome, CaveBiomes.Selection.configured());
    }

    /** The same at a height, which only matters over the ground of 26.4: its biomes are not those of a column. */
    public int caveBiome(net.minecraft.world.World world, int x, int y, int z) {
        OverworldGenerator generator = OverworldGeneration.generator(world);
        OverworldBiome biome = generator == null ? null : generator.biome(x, y, z);
        return biome == null ? this.caveBiome(world, x, z) : cave(biome);
    }

    static int cave(OverworldBiome biome) {
        switch (biome) {
            case LUSH_CAVES:
                return CaveBiomes.LUSH;
            case DRIPSTONE_CAVES:
                return CaveBiomes.DRIPSTONE;
            case ICE_CAVES:
                return CaveBiomes.ICE;
            case SULFUR_CAVES:
                return CaveBiomes.SULFUR;
            case DEEP_DARK:
                return CaveBiomes.DEEP_DARK;
            default:
                return CaveBiomes.NORMAL;
        }
    }

    /** Whether the climate of a column is that of the deep dark. */
    public boolean deepDarkClimate(int x, int z) {
        return this.biomes.deepDarkClimate(x, z, CaveBiomes.Selection.configured());
    }

    /** The terrain without structures: the deep dark has no water. */
    public DeepCaves.Shaper shaper() {
        return new DeepCaves.Shaper() {

            @Override
            public boolean shapes() {
                return false;
            }

            @Override
            public double density(int x, int y, int z) {
                return 0.0D;
            }

            @Override
            public boolean dry(int x, int z) {
                return CaveFeatures.this.deepDarkClimate(x, z);
            }
        };
    }

    /** Whether there is a deep dark at all. */
    public static boolean deepDark() {
        return FeatureConfig.deepDark && CaveBlocks.deepDark;
    }

    /** For {@code version()}: what the features of the cave biomes of 26.4 add; empty without their blocks. */
    public static String describe() {
        return CaveBiomes.describe() + (dripleaves() ? " dripleaves" : "") + (sporeBlossoms() ? " sporeBlossoms" : "");
    }

    static boolean dripleaves() {
        return FeatureConfig.lushCaves && CaveBlocks.lush && FeatureConfig.lushPlants && CaveBlocks.dripleaf;
    }

    static boolean sporeBlossoms() {
        return FeatureConfig.lushCaves && CaveBlocks.lush
            && FeatureConfig.lushPlants
            && CaveBlocks.sporeBlossom != null;
    }

    /** End of the terrain stage of a chunk: the rock of the sulfur and ice caves. Touches this chunk only. */
    public void paint(Chunk chunk, SectionTerrain terrain, int minY, DeepCaves.Settings settings) {
        CaveBiomes.Selection selection = CaveBiomes.Selection.configured();
        if (!selection.ice && !selection.sulfur) return;
        for (int i = 0; i < 256; i++) {
            int x = (chunk.xPosition << 4) + (i & 15);
            int z = (chunk.zPosition << 4) + (i >> 4);
            BiomeGenBase biome = chunk.getBiomeGenForWorldCoords(i & 15, i >> 4, chunk.worldObj.getWorldChunkManager());
            int cave = this.biomes.at(x, z, biome, selection);
            if (cave == CaveBiomes.ICE || cave == CaveBiomes.SULFUR)
                this.bands.paint(terrain, cave, x, z, minY, settings.ceiling());
        }
    }

    /** Biomes of the 3x3 region, computed on demand. */
    private final class BiomeMap {

        private final IDeepRegion region;
        private final int originX;
        private final int originZ;
        private final byte[] cache = new byte[48 * 48];
        final CaveBiomes.Selection selection = CaveBiomes.Selection.configured();

        BiomeMap(IDeepRegion region) {
            this.region = region;
            this.originX = (region.centerChunkX() - 1) << 4;
            this.originZ = (region.centerChunkZ() - 1) << 4;
            Arrays.fill(this.cache, (byte) -1);
        }

        int at(int x, int z) {
            int i = x - this.originX;
            int j = z - this.originZ;
            if (i < 0 || j < 0 || i >= 48 || j >= 48) return CaveBiomes.NORMAL;
            int k = j * 48 + i;
            if (this.cache[k] < 0) {
                Chunk chunk = this.region.chunkAt(x, z);
                BiomeGenBase biome = chunk == null ? null
                    : chunk.getBiomeGenForWorldCoords(
                        x & 15,
                        z & 15,
                        this.region.world()
                            .getWorldChunkManager());
                this.cache[k] = (byte) CaveFeatures.this.biomes.at(x, z, biome, this.selection);
            }
            return this.cache[k];
        }

        /** Without the ice caves (their blocks are missing) this answers at once: no noise is sampled. */
        boolean ice(int x, int z) {
            return this.selection.ice && this.at(x, z) == CaveBiomes.ICE;
        }
    }

    Random random(int cx, int cz, int feature) {
        long h = mix(this.seed ^ 0x5DEECE66DL * (feature + 1));
        h = mix(h ^ cx * 0x9E3779B97F4A7C15L);
        h = mix(h ^ cz * 0xC2B2AE3D27D4EB4FL);
        return new Random(h);
    }

    /** The random of a feature of another mod: its salt is a hash of its id. */
    Random random(int cx, int cz, long salt) {
        long h = mix(this.seed ^ salt * 0x9E3779B97F4A7C15L ^ 0x7F4A7C159E3779B9L);
        h = mix(h ^ cx * 0x9E3779B97F4A7C15L);
        h = mix(h ^ cz * 0xC2B2AE3D27D4EB4FL);
        return new Random(h);
    }

    /** What a feature of another mod sees of the region. */
    private static IDeepContext context(BiomeMap biomes, int ceiling) {
        return new IDeepContext() {

            @Override
            public int ceiling() {
                return ceiling;
            }

            @Override
            public String caveBiome(int x, int z) {
                return name(biomes.at(x, z));
            }
        };
    }

    /** The name of a cave biome for other mods. */
    static String name(int cave) {
        switch (cave) {
            case CaveBiomes.LUSH:
                return IDeepContext.CAVE_LUSH;
            case CaveBiomes.DRIPSTONE:
                return IDeepContext.CAVE_DRIPSTONE;
            case CaveBiomes.ICE:
                return IDeepContext.CAVE_ICE;
            case CaveBiomes.SULFUR:
                return IDeepContext.CAVE_SULFUR;
            case CaveBiomes.DEEP_DARK:
                return IDeepContext.CAVE_DEEP_DARK;
            default:
                return IDeepContext.CAVE_NORMAL;
        }
    }

    private static long mix(long z) {
        z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
        z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
        return z ^ z >>> 31;
    }

    /**
     * The features of a chunk with the ground of 26.4, up to the sky.
     *
     * @return false if the chunk has the old ground
     */
    public boolean decorateNew(IDeepRegion region) {
        OverworldGenerator generator = OverworldGeneration.generator(region.world());
        if (generator == null || generator.isOld(region.centerChunkX(), region.centerChunkZ())) return false;
        // not before the server has all blocks
        if (this.underground == null) this.underground = new UndergroundFeatures(this.seed);
        this.underground.decorate(region, generator, this);
        return true;
    }

    /** To be called when the chunks around are decorated too: the light of what {@link #decorateNew} did above 0. */
    public static void light(WorldServer world, Chunk chunk, NBTTagCompound data) {
        OverworldRegion.light(world, chunk, data);
    }

    /** Only the ores of the layer (and the features of other mods): the cave generator is switched off. */
    public void decorateOres(IDeepRegion region, int ceiling) {
        int cx = region.centerChunkX();
        int cz = region.centerChunkZ();
        Ores.place(region, salt -> this.random(cx, cz, salt), OreVein.below(new Level(region, -1)));
        if (!ExternalFeatures.any()) return;
        IDeepContext context = context(new BiomeMap(region), ceiling);
        for (Step step : Step.values()) ExternalFeatures.run(step, region, context, salt -> this.random(cx, cz, salt));
    }

    public void decorate(IDeepRegion region, DeepCaves.Settings settings) {
        DeepStructures structures = Structures.deep(region.world(), this);
        Level lv = new Level(region, settings.ceiling());
        BiomeMap biomes = new BiomeMap(region);
        int cx = region.centerChunkX();
        int cz = region.centerChunkZ();
        int bx = cx << 4;
        int bz = cz << 4;
        int minY = lv.minY;
        int top = Placement.MAX_TERRAIN_HEIGHT;
        IDeepContext context = context(biomes, lv.ceiling);
        LongFunction<Random> external = salt -> this.random(cx, cz, salt);

        // LAKES: the pools of sulfur caves
        boolean sulfur = biomes.selection.sulfur;
        boolean ice = biomes.selection.ice;
        if (sulfur) this.sulfurPools(lv, biomes, cx, cz);

        // LOCAL_MODIFICATIONS: amethyst geode, large dripstone, large icicles
        if (FeatureConfig.geodes && CaveBlocks.geodes) {
            Random r = this.random(cx, cz, 0);
            if (r.nextFloat() < 1.0F / 24.0F * Placement.growth(minY, 6, 30)) {
                int x = bx + r.nextInt(16);
                int z = bz + r.nextInt(16);
                int y = Placement.uniform(r, minY + 6, 30);
                if (y + Geode.TOP_REACH <= lv.ceiling) {
                    Geode.place(lv, r, x, y, z, this.geodeNoise::getValue);
                }
            }
        }
        boolean dripstone = FeatureConfig.dripstoneCaves && CaveBlocks.dripstone;
        Speleothem dripstones = dripstone ? Speleothem.dripstone() : null;
        if (dripstone) {
            Random r = this.random(cx, cz, 1);
            int count = Placement.scaledCount(r, Placement.uniform(r, 10, 48), minY, top);
            for (int i = 0; i < count; i++) {
                int x = bx + r.nextInt(16);
                int z = bz + r.nextInt(16);
                int y = Placement.uniform(r, minY, top);
                if (y <= lv.ceiling && biomes.at(x, z) == CaveBiomes.DRIPSTONE) dripstones.large(lv, r, x, y, z);
            }
        }
        if (ice) {
            Speleothem icicles = Speleothem.largeIcicle();
            Random r = this.random(cx, cz, SALT_LARGE_ICICLE);
            int count = Placement.scaledCount(r, Placement.uniform(r, 48, 64), minY, top);
            for (int i = 0; i < count; i++) {
                int x = bx + r.nextInt(16);
                int z = bz + r.nextInt(16);
                int y = Placement.uniform(r, minY, top);
                if (y <= lv.ceiling && biomes.at(x, z) == CaveBiomes.ICE) icicles.large(lv, r, x, y, z);
            }
        }

        ExternalFeatures.run(Step.LOCAL_MODIFICATIONS, region, context, external);

        // UNDERGROUND_STRUCTURES: the trial chambers, then monster_room_deep, which may open into one
        if (structures != null) structures
            .place(StructureKind.TRIAL_CHAMBERS, region, lv.ceiling, this.random(cx, cz, SALT_TRIAL_CHAMBERS));
        if (FeatureConfig.monsterRooms) {
            Random r = this.random(cx, cz, 2);
            for (int i = UndergroundFeatures.deepRooms(lv, r); i > 0; i--) {
                int x = bx + r.nextInt(16);
                int z = bz + r.nextInt(16);
                int y = Placement.uniform(r, minY + 6, -1);
                MonsterRoom.place(lv, r, x, y, z);
            }
        }

        ExternalFeatures.run(Step.UNDERGROUND_STRUCTURES, region, context, external);

        // UNDERGROUND_ORES: the ores of the layer (1.18 list and modded), underwater magma, ore_clay
        Ores.place(
            region,
            salt -> this.random(cx, cz, salt),
            (x, y, z) -> biomes.ice(x, z),
            OreVein.below(new Level(region, -1)));
        if (FeatureConfig.underwaterMagma && CaveBlocks.magma != null) {
            Random r = this.random(cx, cz, 3);
            int count = Placement.scaledCount(r, Placement.uniform(r, 44, 52), minY, top);
            for (int i = 0; i < count; i++) {
                int x = bx + r.nextInt(16);
                int z = bz + r.nextInt(16);
                int y = Placement.uniform(r, minY, top);
                if (y <= lv.ceiling && !biomes.ice(x, z)) UnderwaterMagma.place(lv, r, x, y, z);
            }
        }

        // ore_clay (lush caves only): count 46, uniform(bottom, 256), clay over base stone, size 33
        if (FeatureConfig.lushCaves && CaveBlocks.lush) {
            Random r = this.random(cx, cz, 13);
            int count = Placement.scaledCount(r, 46, minY, top);
            for (int i = 0; i < count; i++) {
                int x = bx + r.nextInt(16);
                int z = bz + r.nextInt(16);
                int y = Placement.uniform(r, minY, top);
                if (y < 0 && biomes.at(x, z) == CaveBiomes.LUSH) region.placeBlob(r, x, y, z, 33, 0.0F, Blocks.clay, 0);
            }
        }

        ExternalFeatures.run(Step.UNDERGROUND_ORES, region, context, external);

        // UNDERGROUND_DECORATION: ancient cities, sculk, glow lichen, dripstone clusters, pointed dripstone, sulfur
        // spikes, ice caves
        if (structures != null)
            structures.place(StructureKind.ANCIENT_CITY, region, lv.ceiling, this.random(cx, cz, SALT_ANCIENT_CITY));
        if (biomes.selection.deepDark) this.sculk(lv, biomes, cx, cz);
        if (FeatureConfig.glowLichen && CaveBlocks.glowLichen != null) {
            Random r = this.random(cx, cz, 4);
            int count = Placement.scaledCount(r, Placement.uniform(r, 104, 157), minY, top);
            for (int i = 0; i < count; i++) {
                int y = Placement.uniform(r, minY, top);
                int x = bx + r.nextInt(16);
                int z = bz + r.nextInt(16);
                if (y <= lv.ceiling && !biomes.ice(x, z)) GlowLichen.place(lv, r, x, y, z);
            }
        }
        if (dripstone) {
            Random r = this.random(cx, cz, 5);
            int count = Placement.scaledCount(r, Placement.uniform(r, 48, 96), minY, top);
            for (int i = 0; i < count; i++) {
                int x = bx + r.nextInt(16);
                int z = bz + r.nextInt(16);
                int y = Placement.uniform(r, minY, top);
                if (y <= lv.ceiling && biomes.at(x, z) == CaveBiomes.DRIPSTONE)
                    dripstones.dripstoneCluster(lv, r, x, y, z);
            }
            r = this.random(cx, cz, 6);
            pointed(lv, biomes, r, cx, cz, dripstones, CaveBiomes.DRIPSTONE);
        }
        if (sulfur) {
            Speleothem spikes = Speleothem.sulfur();
            Random r = this.random(cx, cz, SALT_SULFUR_CLUSTER);
            int count = Placement.scaledCount(r, Placement.uniform(r, 48, 96), minY, top);
            for (int i = 0; i < count; i++) {
                int x = bx + r.nextInt(16);
                int z = bz + r.nextInt(16);
                int y = Placement.uniform(r, minY, top);
                if (y <= lv.ceiling && biomes.at(x, z) == CaveBiomes.SULFUR) spikes.sulfurCluster(lv, r, x, y, z);
            }
            pointed(lv, biomes, this.random(cx, cz, SALT_SULFUR_SPIKE), cx, cz, spikes, CaveBiomes.SULFUR);
        }
        if (ice) this.iceCave(lv, biomes, cx, cz);

        ExternalFeatures.run(Step.UNDERGROUND_DECORATION, region, context, external);

        // FLUID_SPRINGS
        if (FeatureConfig.springs) {
            Random r = this.random(cx, cz, 7);
            int count = Placement.scaledCount(r, 25, minY, 192);
            for (int i = 0; i < count; i++) {
                int x = bx + r.nextInt(16);
                int z = bz + r.nextInt(16);
                int y = Springs.waterY(r, minY);
                if (y <= lv.ceiling) Springs.place(lv, x, y, z, Blocks.water);
            }
            for (int i = 0; i < 20; i++) {
                int x = bx + r.nextInt(16);
                int z = bz + r.nextInt(16);
                int y = Springs.lavaY(r, minY);
                if (y <= lv.ceiling) Springs.place(lv, x, y, z, Blocks.lava);
            }
        }

        ExternalFeatures.run(Step.FLUID_SPRINGS, region, context, external);

        // VEGETAL_DECORATION: lush caves
        if (FeatureConfig.lushCaves && CaveBlocks.lush) this.lush(lv, biomes, cx, cz, bx, bz, minY, top);
        ExternalFeatures.run(Step.VEGETAL_DECORATION, region, context, external);
    }

    /** {@code pointed_dripstone} and {@code sulfur_spike}: groups of 1..5 on floors and ceilings. */
    private static void pointed(Level lv, BiomeMap biomes, Random r, int cx, int cz, Speleothem kind, int biome) {
        int top = Placement.MAX_TERRAIN_HEIGHT;
        int count = Placement.scaledCount(r, Placement.uniform(r, 192, 256), lv.minY, top);
        for (int i = 0; i < count; i++) {
            int x0 = (cx << 4) + r.nextInt(16);
            int z0 = (cz << 4) + r.nextInt(16);
            int y0 = Placement.uniform(r, lv.minY, top);
            int n = Placement.uniform(r, 1, 5);
            for (int k = 0; k < n; k++) {
                int x = x0 + Placement.clampedNormalInt(r, 0.0F, 3.0F, -10, 10);
                int y = y0 + Placement.clampedNormalInt(r, 0.0F, 0.6F, -2, 2);
                int z = z0 + Placement.clampedNormalInt(r, 0.0F, 3.0F, -10, 10);
                if (y > lv.ceiling || y <= lv.minY || biomes.at(x, z) != biome) continue;
                boolean down = r.nextInt(2) == 0;
                int hit = Placement.scan(lv, x, y, z, down ? -1 : 1, lv::solid, lv::air, 12);
                if (hit == Integer.MIN_VALUE) continue;
                kind.pointed(lv, r, x, hit + (down ? 1 : -1), z);
            }
        }
    }

    /** {@code sculk_vein} and {@code sculk_patch_deep_dark}. */
    private void sculk(Level lv, BiomeMap biomes, int cx, int cz) {
        int top = Placement.MAX_TERRAIN_HEIGHT;
        for (int salt = SALT_SCULK_VEIN; salt <= SALT_SCULK_PATCH; salt++) {
            Random r = this.random(cx, cz, salt);
            boolean vein = salt == SALT_SCULK_VEIN;
            int count = Placement.scaledCount(r, vein ? Placement.uniform(r, 204, 250) : 256, lv.minY, top);
            for (int i = 0; i < count; i++) {
                int x = (cx << 4) + r.nextInt(16);
                int z = (cz << 4) + r.nextInt(16);
                int y = Placement.uniform(r, lv.minY, top);
                if (y > lv.ceiling || biomes.at(x, z) != CaveBiomes.DEEP_DARK) continue;
                if (vein) SculkPatches.vein(lv, r, x, y, z);
                else SculkPatches.deepDark(lv, r, x, y, z);
            }
        }
    }

    /** {@code sulfur_pool}: from a solid block up to the next air, where the ground is sulfur. */
    private void sulfurPools(Level lv, BiomeMap biomes, int cx, int cz) {
        Random r = this.random(cx, cz, SALT_SULFUR_POOL);
        int top = Placement.MAX_TERRAIN_HEIGHT;
        int count = Placement.scaledCount(r, 256, lv.minY, top);
        for (int i = 0; i < count; i++) {
            int x = (cx << 4) + r.nextInt(16);
            int z = (cz << 4) + r.nextInt(16);
            int y = Placement.uniform(r, lv.minY, top);
            if (y > lv.ceiling || !lv.solid(x, y, z) || biomes.at(x, z) != CaveBiomes.SULFUR) continue;
            int hit = Placement.scan(lv, x, y, z, 1, lv::air, (a, b, c) -> b <= lv.ceiling, 32);
            if (hit != Integer.MIN_VALUE && lv.block(x, hit - 1, z) == CaveBlocks.sulfur)
                SulfurPool.place(lv, r, x, hit - 1, z);
        }
    }

    /** {@code snow_layers}, {@code ice_crystals}, {@code icicle_cluster} and {@code ice_crevasse}, in this order. */
    private void iceCave(Level lv, BiomeMap biomes, int cx, int cz) {
        int bx = cx << 4;
        int bz = cz << 4;
        int top = Placement.MAX_TERRAIN_HEIGHT;
        Random r = this.random(cx, cz, SALT_SNOW);
        int count = Placement.scaledCount(r, Placement.uniform(r, 16, 24), lv.minY, top);
        for (int i = 0; i < count; i++) {
            int x0 = bx + r.nextInt(16);
            int z0 = bz + r.nextInt(16);
            int y = Placement.uniform(r, lv.minY, top);
            if (y > lv.ceiling) continue;
            for (int k = 0; k < 32; k++) {
                int x = x0 + Placement.triangle(r, 4);
                int z = z0 + Placement.triangle(r, 4);
                if (biomes.at(x, z) != CaveBiomes.ICE) continue;
                int hit = Placement.scan(lv, x, y, z, -1, lv::solid, lv::air, 32);
                if (hit != Integer.MIN_VALUE) IceCaves.snow(lv, x, hit + 1, z);
            }
        }
        r = this.random(cx, cz, SALT_ICE_CRYSTAL);
        count = Placement.scaledCount(r, Placement.uniform(r, 48, 64), lv.minY, top);
        for (int i = 0; i < count; i++) {
            int x0 = bx + r.nextInt(16);
            int z0 = bz + r.nextInt(16);
            int y = Placement.uniform(r, lv.minY, top);
            if (y > lv.ceiling) continue;
            for (int k = 0; k < 2; k++) {
                int x = x0 + Placement.triangle(r, 2);
                int z = z0 + Placement.triangle(r, 2);
                if (biomes.at(x, z) != CaveBiomes.ICE) continue;
                int hit = Placement
                    .scan(lv, x, y, z, -1, (a, b, c) -> lv.block(a, b, c) == Blocks.packed_ice, lv::air, 32);
                if (hit != Integer.MIN_VALUE) IceCaves.crystal(lv, x, hit + 1, z);
            }
        }
        Speleothem icicle = Speleothem.icicle();
        r = this.random(cx, cz, SALT_ICICLE_CLUSTER);
        count = Placement.scaledCount(r, Placement.uniform(r, 24, 64), lv.minY, top);
        for (int i = 0; i < count; i++) {
            int x = bx + r.nextInt(16);
            int z = bz + r.nextInt(16);
            int y = Placement.uniform(r, lv.minY, top);
            if (y <= lv.ceiling && biomes.at(x, z) == CaveBiomes.ICE) icicle.icicleCluster(lv, r, x, y, z);
        }
        r = this.random(cx, cz, SALT_CREVASSE);
        // uniform(above_bottom 24, below_top 64): 296 heights at the 1.18 floor
        count = Placement.scaledCount(r, 16, lv.minY, 231);
        for (int i = 0; i < count; i++) {
            int x = bx + r.nextInt(16);
            int z = bz + r.nextInt(16);
            int y = Placement.uniform(r, lv.minY + 24, 255);
            if (y > lv.ceiling || biomes.at(x, z) != CaveBiomes.ICE) continue;
            int hit = Placement.scan(lv, x, y, z, -1, (a, b, c) -> IceCaves.carvable(lv, a, b, c), lv::air, 8);
            if (hit != Integer.MIN_VALUE) IceCaves.crevasse(lv, r, x, hit, z);
        }
    }

    private void lush(Level lv, BiomeMap biomes, int cx, int cz, int bx, int bz, int minY, int top) {
        // lush_caves_ceiling_vegetation: scan up to a solid ceiling, then one below it
        Random r = this.random(cx, cz, 8);
        int count = Placement.scaledCount(r, 125, minY, top);
        for (int i = 0; i < count; i++) {
            int x = bx + r.nextInt(16);
            int z = bz + r.nextInt(16);
            int y = Placement.uniform(r, minY, top);
            if (y > lv.ceiling) continue;
            int hit = Placement.scan(lv, x, y, z, 1, lv::solid, lv::air, 12);
            if (hit != Integer.MIN_VALUE && biomes.at(x, z) == CaveBiomes.LUSH)
                LushCaves.ceilingVegetation(lv, r, x, hit - 1, z);
        }
        // cave_vines: scan up to a block whose bottom face is sturdy
        r = this.random(cx, cz, 9);
        count = Placement.scaledCount(r, 188, minY, top);
        for (int i = 0; i < count; i++) {
            int x = bx + r.nextInt(16);
            int z = bz + r.nextInt(16);
            int y = Placement.uniform(r, minY, top);
            if (y > lv.ceiling) continue;
            int hit = Placement.scan(lv, x, y, z, 1, (a, b, c) -> lv.sturdy(a, b, c, ForgeDirection.DOWN), lv::air, 12);
            if (hit != Integer.MIN_VALUE && biomes.at(x, z) == CaveBiomes.LUSH)
                LushCaves.caveVinesColumn(lv, r, x, hit - 1, z);
        }
        boolean dripleaves = dripleaves();
        // lush_caves_clay: scan down to a solid floor, then one above it
        r = this.random(cx, cz, 10);
        count = Placement.scaledCount(r, 62, minY, top);
        for (int i = 0; i < count; i++) {
            int x = bx + r.nextInt(16);
            int z = bz + r.nextInt(16);
            int y = Placement.uniform(r, minY, top);
            if (y > lv.ceiling) continue;
            int hit = Placement.scan(lv, x, y, z, -1, lv::solid, lv::air, 12);
            if (hit != Integer.MIN_VALUE && biomes.at(x, z) == CaveBiomes.LUSH)
                LushCaves.clay(lv, r, x, hit + 1, z, dripleaves);
        }
        // lush_caves_vegetation
        r = this.random(cx, cz, 11);
        count = Placement.scaledCount(r, 125, minY, top);
        for (int i = 0; i < count; i++) {
            int x = bx + r.nextInt(16);
            int z = bz + r.nextInt(16);
            int y = Placement.uniform(r, minY, top);
            if (y > lv.ceiling) continue;
            int hit = Placement.scan(lv, x, y, z, -1, lv::solid, lv::air, 12);
            if (hit != Integer.MIN_VALUE && biomes.at(x, z) == CaveBiomes.LUSH)
                LushCaves.floorVegetation(lv, r, x, hit + 1, z);
        }
        // classic_vines_cave_feature
        r = this.random(cx, cz, 12);
        count = Placement.scaledCount(r, 256, minY, top);
        for (int i = 0; i < count; i++) {
            int x = bx + r.nextInt(16);
            int z = bz + r.nextInt(16);
            int y = Placement.uniform(r, minY, top);
            if (y <= lv.ceiling && biomes.at(x, z) == CaveBiomes.LUSH) LushCaves.vines(lv, r, x, y, z);
        }
        // spore_blossom: scan up to a solid ceiling, then one below it
        if (!sporeBlossoms()) return;
        r = this.random(cx, cz, SALT_SPORE_BLOSSOM);
        count = Placement.scaledCount(r, 25, minY, top);
        for (int i = 0; i < count; i++) {
            int x = bx + r.nextInt(16);
            int z = bz + r.nextInt(16);
            int y = Placement.uniform(r, minY, top);
            if (y > lv.ceiling) continue;
            int hit = Placement.scan(lv, x, y, z, 1, lv::solid, lv::air, 12);
            if (hit != Integer.MIN_VALUE && biomes.at(x, z) == CaveBiomes.LUSH) {
                LushCaves.sporeBlossom(lv, x, hit - 1, z);
            }
        }
    }
}
