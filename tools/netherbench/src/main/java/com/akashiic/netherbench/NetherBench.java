package com.akashiic.netherbench;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.WeightedRandom;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase.SpawnListEntry;
import net.minecraft.world.chunk.Chunk;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.ModContainer;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Measures whatever generates the Nether of this server, then stops it. Run by tools/netherbench.sh; what is measured
 * and how is in tools/netherbench/README.md. Does nothing without -Dnetherbench.out.
 */
@Mod(modid = "netherbench", name = "NetherBench", version = "1", acceptableRemoteVersions = "*")
public final class NetherBench {

    /** Far from the measured area, and from each other. */
    private static final int WARMUP_AT = -4000;
    /** Several squares apart from each other, for more biomes; {@link #PATCHES} by {@link #PATCHES} of them. */
    private static final int MEASURED_AT = 0;
    private static final int PATCH_GAP = 100;
    private static final int PLAYERS_AT = 4000;
    /** Between two players, in blocks: their view areas never touch. */
    private static final int PLAYER_GAP = 1024;
    private static final double PLAYER_Y = 70.5D;

    private static final int WARMUP = Integer.getInteger("netherbench.warmup", 24);
    private static final int PATCHES = Integer.getInteger("netherbench.patches", 3);
    private static final int SIDE = Integer.getInteger("netherbench.side", 12);
    private static final int TICKS = Integer.getInteger("netherbench.ticks", 200);
    private static final int SETTLE = Integer.getInteger("netherbench.settle", 100);
    /** The first player arrives in new terrain: its lava flows for a long while. */
    private static final int CALM = Integer.getInteger("netherbench.calm", 1200);
    private static final int MOBS = Integer.getInteger("netherbench.mobs", 200);
    /** Phases with more players than this are left out. */
    private static final int MOST_PLAYERS = Integer.getInteger("netherbench.players", 20);
    /** Blocks per tick: 0.55 is a player flying in creative mode. */
    private static final double SPEED = Double.parseDouble(System.getProperty("netherbench.speed", "0.55"));

    private enum Phase {

        /** Nobody online. */
        EMPTY(0, 0),
        /** One player standing still, mobs spawning by themselves. */
        STILL(1, 0),
        /** The same player with every mob gone, then with the mobs of the biome, and with every mob gone again. */
        NOMOBS(1, 0),
        MOBS(1, 0),
        NOMOBS2(1, 0),
        /** Players flying into new terrain, mobs spawning by themselves; last, for they leave thousands of chunks. */
        FLY1(1, 1),
        FLY10(10, 1),
        FLY20(20, 1);

        final int players, moves;

        Phase(int players, int moves) {
            this.players = players;
            this.moves = moves;
        }
    }

    private final File out = System.getProperty("netherbench.out") == null ? null
        : new File(System.getProperty("netherbench.out"));
    private final List<BenchPlayer> players = new ArrayList<>();
    private final Map<String, Integer> spawned = new TreeMap<>();
    private MinecraftServer server;
    private WorldServer nether;
    private PrintWriter summary, ticks;
    private int wait = 100;
    private int phase = -1;
    private int tick;
    private boolean measuring;
    private long tickStart, netherStart, netherNanos;
    private List<Double> tickMs, netherMs;
    private long gcMs, gcCount;

    @Mod.EventHandler
    public void started(FMLServerStartedEvent event) {
        if (this.out == null) return;
        this.server = MinecraftServer.getServer();
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void worldTick(TickEvent.WorldTickEvent event) {
        if (event.world != this.nether) return;
        if (event.phase == TickEvent.Phase.START) this.netherStart = System.nanoTime();
        else this.netherNanos = System.nanoTime() - this.netherStart;
    }

    @SubscribeEvent
    public void serverTick(TickEvent.ServerTickEvent event) {
        try {
            if (event.phase == TickEvent.Phase.START) {
                this.tickStart = System.nanoTime();
                this.netherNanos = 0L;
                this.move();
            } else this.endOfTick((System.nanoTime() - this.tickStart) / 1e6D);
        } catch (Exception e) {
            e.printStackTrace();
            this.line("RESULT FAIL " + e);
            this.stop();
        }
    }

    private void endOfTick(double ms) throws IOException {
        if (this.measuring) {
            this.tickMs.add(ms);
            this.netherMs.add(this.netherNanos / 1e6D);
            this.ticks.printf(
                Locale.ROOT,
                "%s,%d,%.3f,%.3f%n",
                Phase.values()[this.phase],
                this.tick,
                ms,
                this.netherNanos / 1e6D);
        }
        if (this.wait > 0) {
            this.wait--;
            return;
        }
        if (this.phase < 0) {
            this.generation();
            this.phase = 0;
            this.prepare();
            return;
        }
        if (!this.measuring) {
            this.beginPhase();
            return;
        }
        if (++this.tick < TICKS) return;
        this.endPhase();
        do this.phase++;
        while (this.phase < Phase.values().length && Phase.values()[this.phase].players > MOST_PLAYERS);
        if (this.phase == Phase.values().length) {
            this.line("RESULT OK");
            this.stop();
        } else this.prepare();
    }

    // Generation: rows of chunks, loaded one by one as the server would, with no tick in between

    private void generation() throws IOException {
        this.out.mkdirs();
        this.summary = new PrintWriter(new File(this.out, "summary.txt"), "UTF-8");
        this.ticks = new PrintWriter(new File(this.out, "ticks.csv"), "UTF-8");
        this.ticks.println("phase,tick,server_ms,nether_ms");
        this.nether = this.server.worldServerForDimension(-1);
        this.line("seed " + this.nether.getSeed());
        this.line(
            "provider " + this.nether.provider.getClass()
                .getName());
        this.line(
            "generator " + this.nether.theChunkProviderServer.currentChunkProvider.getClass()
                .getName());
        this.line(
            "java " + System.getProperty("java.version")
                + ", heap "
                + (Runtime.getRuntime()
                    .maxMemory() >> 20)
                + " MB");
        StringBuilder mods = new StringBuilder("mods");
        for (ModContainer mod : Loader.instance()
            .getActiveModList()) {
            mods.append(' ')
                .append(mod.getModId())
                .append('@')
                .append(mod.getVersion());
        }
        this.line(mods.toString());

        Probe.reset();
        this.generate(WARMUP_AT, WARMUP_AT, WARMUP);
        System.gc();
        Probe.reset();
        this.startGc();
        long start = System.nanoTime();
        for (int i = 0; i < PATCHES * PATCHES; i++) {
            this.generate(MEASURED_AT + i / PATCHES * PATCH_GAP, MEASURED_AT + i % PATCHES * PATCH_GAP, SIDE);
        }
        double wall = (System.nanoTime() - start) / 1e6D;
        int asked = PATCHES * PATCHES * SIDE * SIDE;
        this.line(String.format(Locale.ROOT, "GEN %d chunks asked, %.2f ms each%s", asked, wall / asked, this.gc()));
        List<Probe.Sample> samples = Probe.samples();
        try (PrintWriter w = new PrintWriter(new File(this.out, "chunks.csv"), "UTF-8")) {
            w.println("stage,x,z,own_ms,total_ms,kb,cascaded,biome");
            for (Probe.Sample s : samples) {
                w.printf(
                    Locale.ROOT,
                    "%s,%d,%d,%.4f,%.4f,%.1f,%d,%s%n",
                    s.stage,
                    s.x,
                    s.z,
                    s.own / 1e6D,
                    s.total / 1e6D,
                    s.bytes / 1024D,
                    s.cascaded ? 1 : 0,
                    this.nether.getBiomeGenForCoords(s.x * 16 + 8, s.z * 16 + 8).biomeName);
            }
        }
        for (Probe.Stage stage : Probe.Stage.values()) this.stage(stage, samples);
        try (PrintWriter w = new PrintWriter(new File(this.out, "generators.csv"), "UTF-8")) {
            w.println("class,calls,ms_per_chunk,cascades");
            for (Map.Entry<String, Probe.Cost> e : Probe.generators()
                .entrySet()) {
                Probe.Cost c = e.getValue();
                w.printf(Locale.ROOT, "%s,%d,%.4f,%d%n", e.getKey(), c.calls, c.nanos / 1e6D / c.calls, c.cascades);
            }
        }
        int cascades = 0;
        try (PrintWriter w = new PrintWriter(new File(this.out, "cascades.csv"), "UTF-8")) {
            w.println("chunks,stage,who");
            for (Map.Entry<String, Integer> e : Probe.culprits()
                .entrySet()) {
                cascades += e.getValue();
                w.println(
                    e.getValue() + ","
                        + e.getKey()
                            .replace(" | ", ","));
            }
        }
        this.line("CASCADES " + cascades + " chunks made while populating another");
        this.census();
    }

    private void generate(int atX, int atZ, int side) {
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) this.nether.theChunkProviderServer.loadChunk(atX + x, atZ + z);
        }
    }

    private void stage(Probe.Stage stage, List<Probe.Sample> samples) {
        List<Double> own = new ArrayList<>();
        double[] quarter = new double[4];
        double kb = 0D;
        for (Probe.Sample s : samples) {
            if (s.stage != stage) continue;
            own.add(s.own / 1e6D);
            kb += s.bytes / 1024D;
        }
        // a drift between the quarters would mean the compiler was still at work
        for (int i = 0; i < own.size(); i++) quarter[i * 4 / own.size()] += own.get(i) * 4D / own.size();
        this.line(
            String.format(
                Locale.ROOT,
                "GEN %s %s, %.0f KB each, quarters %.2f %.2f %.2f %.2f",
                stage,
                stats(own),
                own.isEmpty() ? 0D : kb / own.size(),
                quarter[0],
                quarter[1],
                quarter[2],
                quarter[3]));
    }

    /** What the populated chunks of the measured squares are made of, and a hash to tell two worlds apart. */
    private void census() throws IOException {
        long hash = 1125899906842597L;
        Map<String, Long> blocks = new TreeMap<>();
        Map<String, Long> biomes = new TreeMap<>();
        for (int cx = 0; cx < PATCHES * PATCH_GAP; cx++) {
            for (int cz = 0; cz < PATCHES * PATCH_GAP; cz++) {
                // the last row and column of a square wait for neighbours to be populated
                if (cx % PATCH_GAP >= SIDE - 1 || cz % PATCH_GAP >= SIDE - 1) continue;
                Chunk chunk = this.nether.getChunkFromChunkCoords(MEASURED_AT + cx, MEASURED_AT + cz);
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        // not Chunk.getBiomeArray(): it throws with EndlessIDs
                        biomes.merge(
                            this.nether
                                .getBiomeGenForCoords(chunk.xPosition * 16 + x, chunk.zPosition * 16 + z).biomeName,
                            1L,
                            Long::sum);
                        for (int y = 0; y < 256; y++) {
                            Block block = chunk.getBlock(x, y, z);
                            int meta = chunk.getBlockMetadata(x, y, z);
                            String name = String.valueOf(Block.blockRegistry.getNameForObject(block));
                            hash = 31L * (31L * hash + name.hashCode()) + meta;
                            blocks.merge(name, 1L, Long::sum);
                        }
                    }
                }
            }
        }
        int chunks = PATCHES * PATCHES * (SIDE - 1) * (SIDE - 1);
        try (PrintWriter w = new PrintWriter(new File(this.out, "blocks.csv"), "UTF-8")) {
            w.println("kind,name,per_chunk");
            for (Map.Entry<String, Long> e : biomes.entrySet()) {
                w.printf(Locale.ROOT, "biome,%s,%.3f%n", e.getKey(), e.getValue() / (double) chunks);
            }
            for (Map.Entry<String, Long> e : blocks.entrySet()) {
                w.printf(Locale.ROOT, "block,%s,%.3f%n", e.getKey(), e.getValue() / (double) chunks);
            }
        }
        this.line(String.format(Locale.ROOT, "WORLD hash %016x, %d kinds of block", hash, blocks.size()));
    }

    // Ticks

    private void prepare() {
        Phase next = Phase.values()[this.phase];
        this.wait = next == Phase.STILL ? CALM : SETTLE;
        this.measuring = false;
        while (this.players.size() > next.players) {
            BenchPlayer player = this.players.remove(this.players.size() - 1);
            this.server.getConfigurationManager().playerEntityList.remove(player);
            this.nether.removePlayerEntityDangerously(player);
            this.nether.getPlayerManager()
                .removePlayer(player);
        }
        while (this.players.size() < next.players) {
            int i = this.players.size();
            BenchPlayer player = new BenchPlayer(
                this.server,
                this.nether,
                i,
                PLAYERS_AT + 0.5D,
                PLAYER_Y,
                PLAYERS_AT + PLAYER_GAP * i + 0.5D);
            this.players.add(player);
            player.join();
        }
        if (next == Phase.NOMOBS || next == Phase.NOMOBS2 || next == Phase.FLY1) {
            this.nether.getGameRules()
                .setOrCreateGameRule("doMobSpawning", String.valueOf(next == Phase.FLY1));
            for (Object o : this.nether.loadedEntityList) if (o instanceof EntityLiving) ((Entity) o).setDead();
        }
        if (next == Phase.MOBS) this.spawnMobs();
    }

    private void beginPhase() {
        this.measuring = true;
        this.tick = 0;
        this.tickMs = new ArrayList<>();
        this.netherMs = new ArrayList<>();
        Probe.reset();
        this.startGc();
    }

    private void move() {
        if (!this.measuring || Phase.values()[this.phase].moves == 0) return;
        for (BenchPlayer p : this.players) p.moveTo(p.posX + SPEED, p.posY, p.posZ);
    }

    private void endPhase() {
        int made = 0;
        int cascaded = 0;
        for (Probe.Sample s : Probe.samples()) {
            if (s.stage != Probe.Stage.TERRAIN) continue;
            made++;
            if (s.cascaded) cascaded++;
        }
        int mobs = 0;
        for (Object o : this.nether.loadedEntityList) if (o instanceof EntityLiving) mobs++;
        Phase done = Phase.values()[this.phase];
        this.line(
            String.format(
                Locale.ROOT,
                "TICK %s server %s; nether %s; %d chunks made (%d in cascade), %d loaded, %d mobs%s",
                done,
                stats(this.tickMs),
                stats(this.netherMs),
                made,
                cascaded,
                this.nether.theChunkProviderServer.getLoadedChunkCount(),
                mobs,
                this.gc()));
        if (done == Phase.MOBS) this.line("MOBS " + this.spawned);
    }

    /** Mobs of the place's own spawn list, by its weights, on free ground up to 48 blocks from the player. */
    private void spawnMobs() {
        Random random = new Random(1L);
        BenchPlayer player = this.players.get(0);
        int left = MOBS;
        for (int tries = 0; left > 0 && tries < 200_000; tries++) {
            int x = (int) player.posX + random.nextInt(97) - 48;
            int z = (int) player.posZ + random.nextInt(97) - 48;
            int y = 20 + random.nextInt(100);
            if (!this.nether.isAirBlock(x, y, z) || !this.nether.isAirBlock(x, y + 1, z)
                || !this.nether.getBlock(x, y - 1, z)
                    .getMaterial()
                    .isSolid())
                continue;
            List<?> list = this.nether.theChunkProviderServer.getPossibleCreatures(EnumCreatureType.monster, x, y, z);
            if (list == null || list.isEmpty()) continue;
            SpawnListEntry entry = (SpawnListEntry) WeightedRandom.getRandomItem(random, list);
            EntityLiving mob;
            try {
                mob = (EntityLiving) entry.entityClass.getConstructor(net.minecraft.world.World.class)
                    .newInstance(this.nether);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(entry.entityClass.getName(), e);
            }
            mob.setLocationAndAngles(x + 0.5D, y, z + 0.5D, random.nextFloat() * 360F, 0F);
            if (!this.nether.getCollidingBoundingBoxes(mob, mob.boundingBox)
                .isEmpty()) continue;
            mob.onSpawnWithEgg(null);
            mob.func_110163_bv(); // never despawns
            if (!this.nether.spawnEntityInWorld(mob)) continue;
            this.spawned.merge(String.valueOf(EntityList.getEntityString(mob)), 1, Integer::sum);
            left--;
        }
        if (left > 0) this.line("only " + (MOBS - left) + " of " + MOBS + " mobs found a place");
    }

    // Report

    private void startGc() {
        this.gcMs = 0L;
        this.gcCount = 0L;
        for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans()) {
            this.gcMs -= b.getCollectionTime();
            this.gcCount -= b.getCollectionCount();
        }
    }

    private String gc() {
        for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans()) {
            this.gcMs += b.getCollectionTime();
            this.gcCount += b.getCollectionCount();
        }
        return String.format(Locale.ROOT, ", gc %d times %d ms", this.gcCount, this.gcMs);
    }

    private static String stats(List<Double> values) {
        if (values.isEmpty()) return "never called";
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        double sum = 0D;
        for (double v : sorted) sum += v;
        return String.format(
            Locale.ROOT,
            "mean %.2f p50 %.2f p95 %.2f p99 %.2f max %.2f ms (%d)",
            sum / sorted.size(),
            at(sorted, 0.50D),
            at(sorted, 0.95D),
            at(sorted, 0.99D),
            sorted.get(sorted.size() - 1),
            sorted.size());
    }

    private static double at(List<Double> sorted, double quantile) {
        return sorted.get((int) Math.ceil(quantile * sorted.size()) - 1);
    }

    private void line(String text) {
        System.out.println("[netherbench] " + text);
        if (this.summary == null) return;
        this.summary.println(text);
        this.summary.flush();
    }

    private void stop() {
        if (this.summary != null) this.summary.close();
        if (this.ticks != null) this.ticks.close();
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        this.server.initiateShutdown();
    }
}
