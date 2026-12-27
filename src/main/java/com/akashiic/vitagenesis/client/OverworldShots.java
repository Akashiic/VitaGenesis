package com.akashiic.vitagenesis.client;

import java.io.File;

import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeGenBase;

import org.apache.commons.io.FileUtils;

import com.akashiic.vitagenesis.OverworldConfig;
import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.overworld.WorldBiomes;
import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.selftest.SelfTest;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * {@code tools/clienttest.sh overworld}: pictures of the new surface, one for each of some biomes, and one of a cave
 * above Y 0, as {@code run/client/screenshots/vita-overworld-*.png}.
 */
public final class OverworldShots {

    private static final String SAVE = "vitagenesis-overworld";
    private static final int CHUNKS = 10;
    /** Blocks from the camera to what it looks at. */
    private static final int DISTANCE = 72;
    private static final OverworldBiome[] BIOMES = { OverworldBiome.JAGGED_PEAKS, OverworldBiome.STONY_PEAKS,
        OverworldBiome.CHERRY_GROVE, OverworldBiome.MEADOW, OverworldBiome.WINDSWEPT_SAVANNA,
        OverworldBiome.ERODED_BADLANDS, OverworldBiome.MANGROVE_SWAMP, OverworldBiome.DARK_FOREST,
        OverworldBiome.PALE_GARDEN, OverworldBiome.DAPPLED_FOREST, OverworldBiome.JUNGLE,
        OverworldBiome.OLD_GROWTH_SPRUCE_TAIGA, OverworldBiome.SWAMP };

    private int state;
    private int timer;
    private volatile int wanted = -1;
    private volatile int ready = -1;
    private volatile boolean found;
    /** Where the camera is: x, y, z, yaw and pitch. */
    private double[] eye;
    private int ticks;

    public static void register() {
        OverworldConfig.enabled = true;
        FMLCommonHandler.instance()
            .bus()
            .register(new OverworldShots());
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (this.state == 0 && mc.currentScreen instanceof GuiMainMenu) {
            this.state = 1;
            FileUtils.deleteDirectory(new File(mc.mcDataDir, "saves/" + SAVE));
            mc.gameSettings.renderDistanceChunks = CHUNKS;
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
        } else if (this.state == 1 && mc.theWorld != null && mc.thePlayer != null && ++this.timer > 40) {
            this.state = 2;
            this.timer = 0;
            this.wanted = 0;
        } else if (this.state == 2 && this.ready == this.wanted && (!this.found || ++this.timer > 400)) {
            String name = this.wanted == BIOMES.length ? "cave" : BIOMES[this.wanted].id;
            if (this.found) {
                ScreenShotHelper.saveScreenshot(
                    mc.mcDataDir,
                    "vita-overworld-" + name + ".png",
                    mc.displayWidth,
                    mc.displayHeight,
                    mc.getFramebuffer());
            }
            VitaGenesis.LOG.info("[clienttest] {}: {}", name, this.found ? "picture taken" : "none near");
            this.timer = 0;
            if (this.wanted < BIOMES.length) {
                this.wanted++;
            } else {
                this.state = 3;
                mc.shutdown();
            }
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || this.wanted < 0) return;
        WorldServer world = MinecraftServer.getServer()
            .worldServerForDimension(0);
        if (world == null || world.playerEntities.isEmpty()) return;
        EntityPlayerMP player = (EntityPlayerMP) world.playerEntities.get(0);
        if (this.wanted != this.ready) {
            this.eye = this.wanted == BIOMES.length ? inCave(world) : over(world, BIOMES[this.wanted]);
            this.found = this.eye != null;
            this.ready = this.wanted;
            this.ticks = 0;
        }
        // again and again, because the player falls while the chunks are not there
        if (this.eye == null || this.ticks++ % 100 != 0) return;
        world.setWorldTime(4000L);
        player.capabilities.isFlying = true;
        player.capabilities.disableDamage = true;
        player.sendPlayerAbilities();
        if (this.wanted == BIOMES.length) {
            player.addPotionEffect(new PotionEffect(Potion.nightVision.id, 20 * 600, 0));
        }
        player.playerNetServerHandler
            .setPlayerLocation(this.eye[0], this.eye[1], this.eye[2], (float) this.eye[3], (float) this.eye[4]);
        // into the list of its new chunk, or it leaves the world with the old one, should that unload in the next tick
        world.updateEntityWithOptionalForce(player, false);
    }

    /** Looks at the nearest place of a biome from its lowest side. */
    private static double[] over(WorldServer world, OverworldBiome official) {
        BiomeGenBase biome = WorldBiomes.of(official);
        BiomeGenBase[] at = null;
        for (int ring = 1; ring < 160; ring++) {
            for (int i = -ring; i < ring; i++) {
                for (int[] cell : new int[][] { { i, -ring }, { ring, i }, { -i, ring }, { -ring, -i } }) {
                    int x = cell[0] * 64;
                    int z = cell[1] * 64;
                    at = world.getWorldChunkManager()
                        .getBiomesForGeneration(at, x >> 2, z >> 2, 1, 1);
                    if (at[0] != biome) continue;
                    SelfTest.load(world, new int[] { x >> 4, z >> 4 }, DISTANCE / 16 + 2);
                    double best = Double.MAX_VALUE;
                    double[] eye = null;
                    for (int turn = 0; turn < 16; turn++) {
                        double angle = Math.PI * turn / 8;
                        int cameraX = x + (int) (Math.sin(angle) * DISTANCE);
                        int cameraZ = z - (int) (Math.cos(angle) * DISTANCE);
                        int ground = world.getTopSolidOrLiquidBlock(cameraX, cameraZ);
                        if (ground >= best) continue;
                        best = ground;
                        int target = world.getTopSolidOrLiquidBlock(x, z);
                        double y = Math.max(ground + 24, target - 20);
                        float pitch = (float) Math.toDegrees(Math.atan2(y - target, DISTANCE));
                        eye = new double[] { cameraX + 0.5D, y, cameraZ + 0.5D, Math.toDegrees(angle),
                            Math.max(pitch, 8.0F) };
                    }
                    return eye;
                }
            }
        }
        return null;
    }

    /** The place above Y 0 with the most room around in some chunks. */
    private static double[] inCave(WorldServer world) {
        SelfTest.load(world, new int[] { 0, 0 }, 7);
        int most = 0;
        double[] eye = null;
        for (int x = -88; x < 88; x += 8) {
            for (int z = -88; z < 88; z += 8) {
                for (int y = 8; y < 44; y += 6) {
                    if (!open(world, x, y, z)) continue;
                    for (int turn = 0; turn < 8; turn++) {
                        double angle = Math.PI * turn / 4;
                        int room = 0;
                        for (int step = 1; step < 24; step++) {
                            int px = x - (int) (Math.sin(angle) * step * 2);
                            int pz = z + (int) (Math.cos(angle) * step * 2);
                            if (!open(world, px, y, pz)) break;
                            for (int side = -12; side <= 12; side += 4) if (open(world, px, y + side, pz)) room++;
                        }
                        if (room <= most) continue;
                        most = room;
                        eye = new double[] { x + 0.5D, y, z + 0.5D, Math.toDegrees(angle), 5.0D };
                    }
                }
            }
        }
        return eye;
    }

    private static boolean open(WorldServer world, int x, int y, int z) {
        return world.getBlock(x, y, z)
            .getMaterial() == Material.air;
    }
}
