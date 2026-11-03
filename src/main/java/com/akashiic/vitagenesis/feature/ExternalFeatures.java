package com.akashiic.vitagenesis.feature;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.LongFunction;

import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.bellow.api.IDeepRegion;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.api.IDeepContext;
import com.akashiic.vitagenesis.api.IDeepFeature;
import com.akashiic.vitagenesis.api.Step;

/**
 * Features of other mods registered through {@link com.akashiic.vitagenesis.api.VitaGenesisAPI}: run in their step of
 * the decoration, after VitaGenesis' own features of that step, among themselves by id. Each draws from a random
 * derived from the chunk and a hash of its id, so adding or removing a feature changes no other. Main thread only.
 */
public final class ExternalFeatures {

    static final class Entry {

        final String id;
        final String version;
        final Step step;
        final IDeepFeature feature;
        final long salt;
        long calls;
        long nanos;
        long blocks;
        int failures;

        Entry(String id, String version, Step step, IDeepFeature feature) {
            this.id = id;
            this.version = version;
            this.step = step;
            this.feature = feature;
            this.salt = fnv(id);
        }
    }

    private static final List<Entry> ENTRIES = new ArrayList<>();
    /** Per dimension: whether each entry applies (asked once per world). */
    private static final Map<Integer, boolean[]> APPLIES = new HashMap<>();
    private static boolean frozen;

    private ExternalFeatures() {}

    public static synchronized void register(String id, String version, Step step, IDeepFeature feature) {
        if (frozen) throw new IllegalStateException("VitaGenesis features must be registered before the server starts");
        if (id == null || version == null || step == null || feature == null) {
            throw new IllegalArgumentException("id, version, step and feature must not be null");
        }
        if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
            throw new IllegalArgumentException("feature id must be modid:name in lower case, got '" + id + "'");
        }
        for (Entry e : ENTRIES) {
            if (e.id.equals(id)) throw new IllegalArgumentException("feature " + id + " is already registered");
        }
        ENTRIES.add(new Entry(id, version, step, feature));
        ENTRIES.sort((a, b) -> a.id.compareTo(b.id));
    }

    /** No more registrations (the server is starting); logs the list. */
    public static synchronized void freeze() {
        frozen = true;
        if (ENTRIES.isEmpty()) return;
        List<String> list = new ArrayList<>();
        for (Entry e : ENTRIES) list.add(e.id + "@" + e.version + " (" + e.step + ")");
        VitaGenesis.LOG.info("Deep layer features of other mods: {}", list);
    }

    /** Server stopped: the next one may have other worlds. */
    public static synchronized void clearWorlds() {
        APPLIES.clear();
    }

    /** For {@code version()}: the registered features shape the world too. */
    public static synchronized String describe() {
        StringBuilder s = new StringBuilder();
        for (Entry e : ENTRIES) s.append(" +feature:")
            .append(e.id)
            .append('@')
            .append(e.version);
        return s.toString();
    }

    /** One line per feature: calls, mean time and blocks per call; empty without features. */
    public static synchronized List<String> report() {
        List<String> out = new ArrayList<>();
        for (Entry e : ENTRIES) {
            out.add(
                String.format(
                    "feature %s (%s): %d chunks, %.2f ms and %.1f blocks per chunk, %d failures",
                    e.id,
                    e.step,
                    e.calls,
                    e.calls == 0 ? 0.0D : e.nanos / 1e6 / e.calls,
                    e.calls == 0 ? 0.0D : e.blocks / (double) e.calls,
                    e.failures));
        }
        return Collections.unmodifiableList(out);
    }

    static boolean any() {
        return !ENTRIES.isEmpty();
    }

    private static boolean[] applies(WorldServer world) {
        return APPLIES.computeIfAbsent(world.provider.dimensionId, d -> {
            boolean[] a = new boolean[ENTRIES.size()];
            for (int i = 0; i < a.length; i++) {
                Entry e = ENTRIES.get(i);
                try {
                    a[i] = e.feature.appliesTo(world);
                } catch (RuntimeException | LinkageError ex) {
                    VitaGenesis.LOG.error("Feature {} failed in appliesTo; skipped in dimension {}", e.id, d, ex);
                }
            }
            return a;
        });
    }

    /** Runs the features of {@code step} for the centre chunk of {@code region}. */
    static void run(Step step, IDeepRegion region, IDeepContext context, LongFunction<Random> random) {
        if (ENTRIES.isEmpty()) return;
        boolean[] applies = applies(region.world());
        for (int i = 0; i < ENTRIES.size(); i++) {
            Entry e = ENTRIES.get(i);
            if (e.step != step || !applies[i]) continue;
            Counting counting = new Counting(region);
            long t = System.nanoTime();
            try {
                e.feature.place(counting, random.apply(e.salt), context);
            } catch (RuntimeException | LinkageError ex) {
                // a failing feature of another mod must not take the decoration of the chunk with it
                if (e.failures++ < 5) {
                    VitaGenesis.LOG.error(
                        "Feature {} failed in chunk {}, {}; keeping what it placed",
                        e.id,
                        region.centerChunkX(),
                        region.centerChunkZ(),
                        ex);
                }
            }
            e.nanos += System.nanoTime() - t;
            e.calls++;
            e.blocks += counting.blocks;
        }
    }

    /** 64-bit FNV-1a of the id: a stable salt, whatever else is registered. */
    static long fnv(String id) {
        long h = 0xcbf29ce484222325L;
        for (byte b : id.getBytes(StandardCharsets.UTF_8)) {
            h ^= b & 0xFF;
            h *= 0x100000001b3L;
        }
        return h;
    }

    /** The region, counting the blocks a feature places. */
    private static final class Counting implements IDeepRegion {

        private final IDeepRegion region;
        int blocks;

        Counting(IDeepRegion region) {
            this.region = region;
        }

        @Override
        public WorldServer world() {
            return this.region.world();
        }

        @Override
        public long seed() {
            return this.region.seed();
        }

        @Override
        public int minY() {
            return this.region.minY();
        }

        @Override
        public int centerChunkX() {
            return this.region.centerChunkX();
        }

        @Override
        public int centerChunkZ() {
            return this.region.centerChunkZ();
        }

        @Override
        public Chunk chunkAt(int x, int z) {
            return this.region.chunkAt(x, z);
        }

        @Override
        public byte genStateAt(int x, int z) {
            return this.region.genStateAt(x, z);
        }

        @Override
        public Block getBlock(int x, int y, int z) {
            return this.region.getBlock(x, y, z);
        }

        @Override
        public int getMeta(int x, int y, int z) {
            return this.region.getMeta(x, y, z);
        }

        @Override
        public boolean setBlock(int x, int y, int z, Block block, int meta) {
            boolean set = this.region.setBlock(x, y, z, block, meta);
            if (set) this.blocks++;
            return set;
        }

        @Override
        public TileEntity getTileEntity(int x, int y, int z) {
            return this.region.getTileEntity(x, y, z);
        }

        @Override
        public int placeOre(Random random, int x, int y, int z, int size, float discardOnAir, Block ore, int meta) {
            int n = this.region.placeOre(random, x, y, z, size, discardOnAir, ore, meta);
            this.blocks += n;
            return n;
        }

        @Override
        public int placeBlob(Random random, int x, int y, int z, int size, float discardOnAir, Block block, int meta) {
            int n = this.region.placeBlob(random, x, y, z, size, discardOnAir, block, meta);
            this.blocks += n;
            return n;
        }
    }
}
