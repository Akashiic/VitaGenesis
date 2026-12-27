package com.akashiic.netherbench;

import java.lang.management.ManagementFactory;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.ChunkProviderServer;

import com.sun.management.ThreadMXBean;

import cpw.mods.fml.common.IWorldGenerator;

/**
 * Called in place of the calls that make a chunk (see {@link ProbeTransformer}). Records only the Nether, and only on
 * the server thread.
 */
public final class Probe {

    /** The generator's own terrain, its own population, and the generators other mods registered. */
    public enum Stage {
        TERRAIN,
        POPULATE,
        MODS
    }

    /** One call of one stage. "Own" leaves out the chunks made inside it (cascades); "total" is what a tick waits. */
    public static final class Sample {

        public final Stage stage;
        public final int x, z;
        public final long own, total, bytes;
        /** Made while another chunk was being populated. */
        public final boolean cascaded;

        Sample(Stage stage, int x, int z, long own, long total, long bytes, boolean cascaded) {
            this.stage = stage;
            this.x = x;
            this.z = z;
            this.own = own;
            this.total = total;
            this.bytes = bytes;
            this.cascaded = cascaded;
        }
    }

    /** Time and cascades of one registered generator. */
    public static final class Cost {

        public long calls, nanos, cascades;
    }

    private static final class Frame {

        final Stage stage;
        final int x, z;
        final boolean cascaded;
        long nested, nestedBytes, bytes, start;

        Frame(Stage stage, int x, int z, boolean cascaded) {
            this.stage = stage;
            this.x = x;
            this.z = z;
            this.cascaded = cascaded;
        }
    }

    private static final ThreadMXBean THREADS = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final Deque<Frame> STACK = new ArrayDeque<>();
    private static List<Sample> samples = new ArrayList<>();
    private static Map<String, Cost> generators = new LinkedHashMap<>();
    /** Who loaded a chunk during a population: "stage | class.method", with the number of chunks. */
    private static Map<String, Integer> culprits = new TreeMap<>();
    private static Thread thread;
    private static Cost generator;
    /** Time of the generators run by the one that is running: some mods wrap all the others in one of theirs. */
    private static long inner;

    private Probe() {}

    /** Starts recording from zero, on the calling thread. */
    public static void reset() {
        thread = Thread.currentThread();
        samples = new ArrayList<>();
        generators = new LinkedHashMap<>();
        culprits = new TreeMap<>();
    }

    public static List<Sample> samples() {
        return samples;
    }

    public static Map<String, Cost> generators() {
        return generators;
    }

    public static Map<String, Integer> culprits() {
        return culprits;
    }

    // Called from the hooked classes

    public static Chunk provide(IChunkProvider provider, int x, int z, ChunkProviderServer server) {
        if (!records(server.worldObj)) return provider.provideChunk(x, z);
        boolean cascaded = !STACK.isEmpty();
        if (cascaded) blame();
        Frame frame = begin(Stage.TERRAIN, x, z, cascaded);
        try {
            return provider.provideChunk(x, z);
        } finally {
            end(frame);
        }
    }

    public static void populate(IChunkProvider provider, IChunkProvider with, int x, int z,
        ChunkProviderServer server) {
        if (!records(server.worldObj)) {
            provider.populate(with, x, z);
            return;
        }
        Frame frame = begin(Stage.POPULATE, x, z, !STACK.isEmpty());
        try {
            provider.populate(with, x, z);
        } finally {
            end(frame);
        }
    }

    public static void beginMods(ChunkProviderServer server, int x, int z) {
        if (records(server.worldObj)) begin(Stage.MODS, x, z, !STACK.isEmpty());
    }

    public static void endMods() {
        Frame frame = STACK.peek();
        if (frame != null && frame.stage == Stage.MODS && Thread.currentThread() == thread) end(frame);
    }

    public static void generator(IWorldGenerator target, Random random, int x, int z, World world,
        IChunkProvider generator, IChunkProvider provider) {
        if (!records(world)) {
            target.generate(random, x, z, world, generator, provider);
            return;
        }
        Cost outer = Probe.generator;
        Cost cost = generators.computeIfAbsent(
            target.getClass()
                .getName(),
            k -> new Cost());
        Frame frame = STACK.peek();
        long nested = frame == null ? 0L : frame.nested;
        long outerInner = inner;
        inner = 0L;
        long start = System.nanoTime();
        Probe.generator = cost;
        try {
            target.generate(random, x, z, world, generator, provider);
        } finally {
            Probe.generator = outer;
            cost.calls++;
            long time = System.nanoTime() - start - (frame == null ? 0L : frame.nested - nested);
            cost.nanos += time - inner;
            inner = outerInner + time;
        }
    }

    private static boolean records(World world) {
        return Thread.currentThread() == thread && world.provider.dimensionId == -1;
    }

    private static Frame begin(Stage stage, int x, int z, boolean cascaded) {
        Frame frame = new Frame(stage, x, z, cascaded);
        STACK.push(frame);
        frame.bytes = THREADS.getThreadAllocatedBytes(thread.getId());
        frame.start = System.nanoTime();
        return frame;
    }

    private static void end(Frame frame) {
        long total = System.nanoTime() - frame.start;
        long bytes = THREADS.getThreadAllocatedBytes(thread.getId()) - frame.bytes;
        STACK.pop();
        Frame outer = STACK.peek();
        if (outer != null) {
            outer.nested += total;
            outer.nestedBytes += bytes;
        }
        samples.add(
            new Sample(
                frame.stage,
                frame.x,
                frame.z,
                total - frame.nested,
                total,
                bytes - frame.nestedBytes,
                frame.cascaded));
    }

    /** Counts the cascade against the first caller that is not part of the game's chunk access. */
    private static void blame() {
        if (generator != null) generator.cascades++;
        String game = null;
        String mod = null;
        for (StackTraceElement e : new Throwable().getStackTrace()) {
            String c = e.getClassName();
            if (c.startsWith("com.akashiic.netherbench.")) {
                if (game != null) break; // the population that was running
                continue;
            }
            if (c.startsWith("java.") || c.startsWith("net.minecraft.world.gen.ChunkProviderServer")
                || c.startsWith("net.minecraft.world.World")
                || c.equals("net.minecraft.world.chunk.Chunk")) continue;
            String at = c + "." + e.getMethodName();
            if (game == null) game = at;
            if (!c.startsWith("net.minecraft.") && !c.startsWith("net.minecraftforge.")
                && !c.startsWith("cpw.mods.fml.")) {
                mod = at;
                break;
            }
        }
        String who = STACK.peek().stage + " | " + game + (mod == null || mod.equals(game) ? "" : " < " + mod);
        culprits.merge(who, 1, Integer::sum);
    }
}
