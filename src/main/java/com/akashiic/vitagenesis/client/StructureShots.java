package com.akashiic.vitagenesis.client;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.Teleporter;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

import org.apache.commons.io.FileUtils;

import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.feature.CaveFeatures;
import com.akashiic.vitagenesis.selftest.EndTest;
import com.akashiic.vitagenesis.selftest.SelfTest;
import com.akashiic.vitagenesis.selftest.StructureTest;
import com.akashiic.vitagenesis.structure.StructureKind;
import com.akashiic.vitagenesis.structure.Structures;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Pictures of the nearest structure of every kind ({@code tools/clienttest.sh structures}): from
 * outside, and from the spots with the most of some of its blocks in view.
 */
public final class StructureShots {

    private static final String SAVE = "vitagenesis-structures";

    private static final class View {

        final StructureKind kind;
        final String name;
        /** Distance and height of the camera for a view from outside, or null. */
        final int[] outside;
        final String[] markers;
        /** Whether to look at the blocks from three times as far. */
        final boolean far;
        volatile boolean requested;
        volatile boolean ready;
        volatile String failure;

        View(StructureKind kind, String name, int[] outside, String... markers) {
            this.kind = kind;
            this.name = name;
            this.outside = outside;
            this.markers = markers;
            this.far = name.endsWith("wide");
        }
    }

    private final List<View> views = new ArrayList<>();
    private final List<String> out = new ArrayList<>();
    private int state;
    private int timer;
    private int current;
    private int failures;

    private StructureShots() {
        StructureKind k = StructureKind.ANCIENT_CITY;
        this.views.add(new View(k, "city-center", null, "etfuturum:reinforced_deepslate"));
        this.views.add(new View(k, "city-street", null, "etfuturum:soul_lantern", "etfuturum:sculk_shrieker"));
        this.views.add(new View(k, "city-chest", null, "minecraft:chest", "minecraft:wool"));
        this.views.add(new View(k, "city-wide", null, "etfuturum:deepslate_bricks", "etfuturum:soul_lantern"));
        k = StructureKind.TRIAL_CHAMBERS;
        this.views.add(new View(k, "chambers-spawner", null, "etfuturum:trial_spawner"));
        this.views.add(new View(k, "chambers-vault", null, "etfuturum:vault", "etfuturum:copper_bulb"));
        this.views.add(new View(k, "chambers-pots", null, "etfuturum:decorated_pot"));
        k = StructureKind.MANSION;
        this.views.add(new View(k, "mansion-outside", new int[] { 58, 30 }));
        this.views.add(new View(k, "mansion-inside", null, "minecraft:carpet", "minecraft:bookshelf"));
        this.views.add(new View(k, "mansion-chests", null, "minecraft:chest"));
        k = StructureKind.PILLAGER_OUTPOST;
        this.views.add(new View(k, "outpost-outside", new int[] { 28, 14 }));
        k = StructureKind.BASTION;
        this.views.add(new View(k, "bastion-gold", null, "minecraft:gold_block", "etfuturum:gilded_blackstone"));
        this.views.add(new View(k, "bastion-wide", null, "etfuturum:blackstone", "etfuturum:basalt"));
        k = StructureKind.VILLAGE;
        for (String biome : new String[] { "Plains", "Desert", "Savanna", "Ice Plains", "Taiga" })
            this.views.add(new View(k, "village-" + biome, new int[] { 30, 24 }));
        k = StructureKind.NETHER_FOSSIL;
        this.views.add(new View(k, "fossil", null, "etfuturum:bone"));
        k = StructureKind.TRAIL_RUINS;
        this.views.add(new View(k, "trail-ruins", new int[] { 16, 16 }));
        this.views.add(new View(k, "trail-ruins-dug", new int[] { 14, 15 }));
        k = StructureKind.ABANDONED_CAMP;
        this.views.add(new View(k, "camp", new int[] { 9, 9 }));
        k = StructureKind.OCEAN_RUIN;
        this.views.add(new View(k, "ocean-ruin", new int[] { 9, 5 }));
        k = StructureKind.IGLOO;
        this.views.add(new View(k, "igloo", new int[] { 9, 12 }));
        this.views.add(new View(k, "igloo-laboratory", null, "minecraft:brewing_stand", "minecraft:monster_egg"));
        k = StructureKind.END_CITY;
        this.views.add(new View(k, "end-city", new int[] { 40, 24 }));
        this.views.add(new View(k, "end-ship-wide", null, "etfuturum:dragon_head", "minecraft:obsidian"));
        this.views.add(new View(k, "end-ship-chests", null, "minecraft:chest", "minecraft:brewing_stand"));
        this.views.add(new View(k, "end-city-tower", null, "etfuturum:banner", "etfuturum:end_rod"));
        // -Dvitagenesis.selftest.only=village,igloo looks at these alone
        String only = System.getProperty("vitagenesis.selftest.only", "");
        if (!only.isEmpty()) this.views.removeIf(
            v -> !Arrays.asList(only.split(","))
                .contains(v.kind.id));
    }

    public static void register() {
        FMLCommonHandler.instance()
            .bus()
            .register(new StructureShots());
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        try {
            this.step(mc);
        } catch (Exception e) {
            VitaGenesis.LOG.error("[clienttest] crashed", e);
            this.fail("exception: " + e);
            this.finish(mc);
        }
    }

    private void fail(String what) {
        this.failures++;
        this.out.add("FAIL " + what);
    }

    private void step(Minecraft mc) throws Exception {
        switch (this.state) {
            case 0:
                if (!(mc.currentScreen instanceof GuiMainMenu)) return;
                FileUtils.deleteDirectory(new File(mc.mcDataDir, "saves/" + SAVE));
                mc.gameSettings.renderDistanceChunks = 8;
                mc.gameSettings.hideGUI = true;
                mc.gameSettings.showInventoryAchievementHint = false;
                mc.launchIntegratedServer(
                    SAVE,
                    SAVE,
                    new WorldSettings(
                        "vitagenesis".hashCode(),
                        WorldSettings.GameType.CREATIVE,
                        true,
                        false,
                        WorldType.DEFAULT));
                this.state = 1;
                break;
            case 1:
                if (mc.theWorld == null || mc.thePlayer == null || ++this.timer < 40) return;
                this.timer = 0;
                if (this.current == this.views.size()) {
                    this.finish(mc);
                    return;
                }
                View next = this.views.get(this.current);
                // night vision turns the fog of the End pink, full brightness doesn't
                mc.gameSettings.gammaSetting = next.kind == StructureKind.END_CITY ? 1 : 0;
                next.requested = true;
                this.state = 2;
                break;
            case 2:
                View v = this.views.get(this.current);
                if (v.failure != null) this.fail(v.name + ": " + v.failure);
                else {
                    if (!v.ready || ++this.timer < 300) return;
                    ScreenShotHelper.saveScreenshot(
                        mc.mcDataDir,
                        "vita-" + v.name + ".png",
                        mc.displayWidth,
                        mc.displayHeight,
                        mc.getFramebuffer());
                    this.out.add("SHOT screenshots/vita-" + v.name + ".png");
                }
                this.current++;
                this.timer = 40;
                this.state = 1;
                break;
            default:
                break;
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        MinecraftServer server = MinecraftServer.getServer();
        if (event.phase != TickEvent.Phase.END || server.getConfigurationManager().playerEntityList.isEmpty()) return;
        for (View v : this.views) {
            if (!v.requested) continue;
            v.requested = false;
            try {
                this.prepare(server, (EntityPlayerMP) server.getConfigurationManager().playerEntityList.get(0), v);
            } catch (RuntimeException e) {
                VitaGenesis.LOG.error("[clienttest] " + v.name, e);
                v.failure = e.toString();
            }
        }
    }

    private void prepare(MinecraftServer server, EntityPlayerMP player, View v) {
        int dimension = v.kind == StructureKind.BASTION || v.kind == StructureKind.NETHER_FOSSIL ? -1
            : v.kind == StructureKind.END_CITY ? 1 : 0;
        WorldServer world = server.worldServerForDimension(dimension);
        world.setWorldTime(6000L);
        CaveFeatures caves = new CaveFeatures(world.getSeed());
        int[] at = v.kind == StructureKind.VILLAGE
            ? StructureTest.village(world, caves, v.name.substring("village-".length()))
            : v.kind == StructureKind.END_CITY ? EndTest.withShip(world, caves)
                : StructureTest.find(world, caves, v.kind);
        if (at == null) {
            v.failure = "not found";
            return;
        }
        SelfTest.load(world, new int[] { at[0] >> 4, at[2] >> 4 }, 8);
        if (v.name.endsWith("dug")) dig(world, at);
        double[] eye = v.outside == null ? this.best(world, caves, at, v) : outside(world, caves, at, v);
        if (eye == null) {
            v.failure = "no spot";
            return;
        }
        if (dimension != 1) player.addPotionEffect(new PotionEffect(Potion.nightVision.id, 20 * 6000, 0));
        if (player.dimension != dimension) {
            server.getConfigurationManager()
                .transferPlayerToDimension(player, dimension, new Teleporter(world) {

                    @Override
                    public void placeInPortal(Entity entity, double x, double y, double z, float yaw) {}
                });
        }
        player.capabilities.isFlying = true;
        player.capabilities.disableDamage = true;
        player.sendPlayerAbilities();
        player.playerNetServerHandler.setPlayerLocation(eye[0], eye[1], eye[2], (float) eye[3], (float) eye[4]);
        this.out.add(
            String.format(
                "%s: %s at %d %d %d, eye %.0f %.0f %.0f",
                v.name,
                v.kind.id,
                at[0],
                at[1],
                at[2],
                eye[0],
                eye[1],
                eye[2]));
        v.ready = true;
    }

    /** Takes away the ground around and in a buried structure. */
    private static void dig(WorldServer world, int[] at) {
        List<Block> ground = Arrays.asList(
            Blocks.stone,
            Blocks.dirt,
            Blocks.grass,
            Blocks.sand,
            Blocks.leaves,
            Blocks.leaves2,
            Blocks.log,
            Blocks.log2,
            Blocks.tallgrass,
            Blocks.snow_layer);
        for (int y = 160; y >= at[1]; y--)
            for (int x = at[0] - 24; x <= at[0] + 24; x++) for (int z = at[2] - 24; z <= at[2] + 24; z++)
                if (ground.contains(world.getBlock(x, y, z))) world.setBlock(x, y, z, Blocks.air, 0, 2);
    }

    /** From the diagonal, looking at the middle of the structure. */
    private static double[] outside(WorldServer world, CaveFeatures caves, int[] at, View v) {
        double sx = 0;
        double sy = 0;
        double sz = 0;
        int n = 0;
        for (int x = at[0] - 96; x <= at[0] + 96; x += 3) for (int z = at[2] - 96; z <= at[2] + 96; z += 3)
            for (int y = v.kind == StructureKind.IGLOO ? 62 : 40; y < 200; y += 3)
                if (Structures.at(world, caves, x, y, z) == v.kind) {
                    sx += x;
                    sy += y;
                    sz += z;
                    n++;
                }
        if (n == 0) return null;
        return look(sx / n + v.outside[0], sy / n + v.outside[1], sz / n + v.outside[0], sx / n, sy / n, sz / n);
    }

    private static double[] look(double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x;
        double dz = tz - z;
        return new double[] { x, y, z, Math.toDegrees(Math.atan2(-dx, dz)),
            -Math.toDegrees(Math.atan2(ty - y - 1.6D, Math.hypot(dx, dz))) };
    }

    /** The open spot of the structure with the most of the wanted blocks around it. */
    private double[] best(WorldServer world, CaveFeatures caves, int[] at, View v) {
        List<int[]> found = new ArrayList<>();
        List<Block> markers = new ArrayList<>();
        for (String name : v.markers) {
            Block b = Block.getBlockFromName(name);
            if (b != null) markers.add(b);
        }
        int minY = v.kind.id.equals("ancient_city") || v.kind.id.equals("trial_chambers") ? -62 : 20;
        for (int x = at[0] - 100; x <= at[0] + 100; x++) for (int z = at[2] - 100; z <= at[2] + 100; z++)
            for (int y = minY; y < minY + (v.kind == StructureKind.END_CITY ? 180 : 80); y++)
                if (markers.contains(world.getBlock(x, y, z)) && Structures.at(world, caves, x, y, z) == v.kind)
                    found.add(new int[] { x, y, z });
        double[] best = null;
        int bestScore = 0;
        int step = Math.max(1, found.size() / 200);
        for (int i = 0; i < found.size(); i += step) {
            int[] m = found.get(i);
            int far = v.far ? 3 : 1;
            for (int dx = -9; dx <= 9; dx += 3) for (int dy = 0; dy <= 4; dy += 2) for (int dz = -9; dz <= 9; dz += 3) {
                int x = m[0] + dx * far;
                int y = m[1] + dy * far;
                int z = m[2] + dz * far;
                if (dx * dx + dz * dz < 16 || !open(world, x, y, z) || !open(world, x, y + 1, z)) continue;
                if (!clear(world, x, y + 1, z, m)) continue;
                int score = 0;
                for (int[] o : found) if (Math.abs(o[0] - m[0]) < 7 * far && Math.abs(o[1] - m[1]) < 5 * far
                    && Math.abs(o[2] - m[2]) < 7 * far
                    && clear(world, x, y + 1, z, o)) score++;
                if (score <= bestScore) continue;
                bestScore = score;
                best = look(x + 0.5D, y, z + 0.5D, m[0] + 0.5D, m[1] + 0.5D, m[2] + 0.5D);
            }
        }
        return best;
    }

    private static boolean open(WorldServer world, int x, int y, int z) {
        return world.getBlock(x, y, z)
            .getMaterial() == Material.air;
    }

    private static boolean clear(WorldServer world, int x, int y, int z, int[] to) {
        int n = Math.max(Math.abs(to[0] - x), Math.max(Math.abs(to[1] - y), Math.abs(to[2] - z)));
        for (int i = 1; i < n; i++) if (!open(
            world,
            x + Math.round((to[0] - x) * i / (float) n),
            y + Math.round((to[1] - y) * i / (float) n),
            z + Math.round((to[2] - z) * i / (float) n))) return false;
        return true;
    }

    private void finish(Minecraft mc) {
        this.out.add(this.failures == 0 ? "RESULT PASS" : "RESULT FAIL (" + this.failures + ")");
        try {
            Files
                .write(new File(mc.mcDataDir, "vitagenesis-clienttest.txt").toPath(), this.out, StandardCharsets.UTF_8);
        } catch (IOException e) {
            VitaGenesis.LOG.error("Cannot write the client test report", e);
        }
        this.state = 99;
        mc.shutdown();
    }
}
