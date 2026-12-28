package com.akashiic.vitagenesis.overworld;

import java.lang.reflect.InvocationTargetException;

import net.minecraft.world.WorldServer;

import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.overworld.terrain.OverworldChunk;

import cpw.mods.fml.relauncher.ReflectionHelper;

/**
 * Where a new world starts, as in 26.4: the climate names a place inland, and the first chunk around it with dry
 * ground has the spawn.
 * <p>
 * 1.7.10 generates chunks for its search, in the constructor of the world. The server does not know any world then, and
 * what other mods build into a chunk may need one: the server crashes. Here the ground is only computed.
 */
final class OverworldSpawn {

    private static final int RADIUS = 5;
    private static final int DEFAULT_HEIGHT = 64;

    private OverworldSpawn() {}

    static void set(WorldServer world, OverworldGenerator generator) {
        int[] climate = generator.spawnClimate();
        int centerX = climate[0] >> 4;
        int centerZ = climate[1] >> 4;
        int[] spawn = { (centerX << 4) + 8, DEFAULT_HEIGHT, (centerZ << 4) + 8 };
        int x = 0;
        int z = 0;
        int stepX = 0;
        int stepZ = -1;
        for (int i = 0; i < (2 * RADIUS + 1) * (2 * RADIUS + 1); i++) {
            int[] found = inChunk(generator, centerX + x, centerZ + z);
            if (found != null) {
                spawn = found;
                break;
            }
            if (x == z || x < 0 && x == -z || x > 0 && x == 1 - z) {
                int turned = stepX;
                stepX = -stepZ;
                stepZ = turned;
            }
            x += stepX;
            z += stepZ;
        }
        world.getWorldInfo()
            .setSpawnPosition(spawn[0], spawn[1], spawn[2]);
        VitaGenesis.LOG.info("The new world starts at {} {} {}", spawn[0], spawn[1], spawn[2]);
    }

    private static int[] inChunk(OverworldGenerator generator, int chunkX, int chunkZ) {
        byte[] codes = generator.terrain(chunkX, chunkZ);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int height = dryGround(codes, x, z);
                if (height > 0) return new int[] { (chunkX << 4) + x, height, (chunkZ << 4) + z };
            }
        }
        return null;
    }

    /** @return the height above the ground of a column, or 0 if it is under water or lava, or has none above 0 */
    private static int dryGround(byte[] codes, int x, int z) {
        int bottom = OverworldChunk.TOP - codes.length / 256;
        for (int y = 255; y >= 0; y--) {
            byte code = codes[OverworldChunk.index(bottom, x, y, z)];
            if (code == OverworldChunk.AIR || code == OverworldChunk.POWDER_SNOW) continue;
            return code == OverworldChunk.WATER || code == OverworldChunk.LAVA ? 0 : y + 1;
        }
        return 0;
    }

    /** The chest of a world made with a bonus chest; it generates chunks and has to wait for the world. */
    static void addBonusChest(WorldServer world) {
        try {
            ReflectionHelper.findMethod(WorldServer.class, world, new String[] { "createBonusChest", "func_73047_i" })
                .invoke(world);
        } catch (IllegalAccessException | InvocationTargetException e) {
            VitaGenesis.LOG.error("The bonus chest could not be placed", e);
        }
    }
}
