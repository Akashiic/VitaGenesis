package com.akashiic.vitagenesis.end;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Random;

import net.minecraft.world.World;

/** {@code EndFightAPI} of Et Futurum Chrono: the pillars, which its dragon fight builds again, and the gateways. */
final class EndFight {

    private static final String API = "ganymedes01.etfuturum.api.EndFightAPI";

    private static Method isActive;
    private static Method getSpikes;
    private static Method placeSpike;
    private static Method placeGateway;

    private EndFight() {}

    /** @return false if this Et Futurum does not have it */
    static boolean resolve() throws ReflectiveOperationException {
        Class<?> api;
        try {
            api = Class.forName(API);
        } catch (ClassNotFoundException e) {
            return false;
        }
        isActive = api.getMethod("isActive", World.class);
        getSpikes = api.getMethod("getSpikes", World.class);
        placeSpike = api.getMethod("placeSpike", World.class, int.class, Random.class);
        Class<?> i = int.class;
        placeGateway = api.getMethod("placeGateway", World.class, i, i, i, i, i, i, boolean.class);
        return true;
    }

    /** Whether the fight brings the dragon, the podium and the ring of gateways itself. */
    static boolean isActive(World world) {
        return (Boolean) call(isActive, world);
    }

    /** Of each pillar x and z of the middle, the radius, the height of the bedrock and 1 for one with a cage. */
    static int[][] pillars(World world) {
        return (int[][]) call(getSpikes, world);
    }

    static void placePillar(World world, int index, Random random) {
        call(placeSpike, world, index, random);
    }

    /** One that leads exactly to a place; none if gateways are disabled. */
    static boolean placeGateway(World world, int x, int y, int z, int exitX, int exitY, int exitZ) {
        return (Boolean) call(placeGateway, world, x, y, z, exitX, exitY, exitZ, true);
    }

    private static Object call(Method method, Object... args) {
        try {
            return method.invoke(null, args);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
