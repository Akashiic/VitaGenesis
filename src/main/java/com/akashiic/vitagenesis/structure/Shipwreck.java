package com.akashiic.vitagenesis.structure;

import java.util.Random;

/** A ship on the floor of the sea or in a beach ({@code ShipwreckPieces}). */
final class Shipwreck extends TemplatePiece implements Decoration {

    private static final String FOLDER = "shipwreck/";
    private static final String[] BEACHED = { "with_mast", "sideways_full", "sideways_fronthalf", "sideways_backhalf",
        "rightsideup_full", "rightsideup_fronthalf", "rightsideup_backhalf", "with_mast_degraded",
        "rightsideup_full_degraded", "rightsideup_fronthalf_degraded", "rightsideup_backhalf_degraded" };
    private static final String[] SUNKEN = { "with_mast", "upsidedown_full", "upsidedown_fronthalf",
        "upsidedown_backhalf", "sideways_full", "sideways_fronthalf", "sideways_backhalf", "rightsideup_full",
        "rightsideup_fronthalf", "rightsideup_backhalf", "with_mast_degraded", "upsidedown_full_degraded",
        "upsidedown_fronthalf_degraded", "upsidedown_backhalf_degraded", "sideways_full_degraded",
        "sideways_fronthalf_degraded", "sideways_backhalf_degraded", "rightsideup_full_degraded",
        "rightsideup_fronthalf_degraded", "rightsideup_backhalf_degraded" };
    private static final int PIVOT_X = 4;
    private static final int PIVOT_Z = 15;
    /** The places of the two among the structures of their step. */
    private static final int INDEX = 35;
    private static final int INDEX_BEACHED = 36;
    private static final String CHEST = "_chest";

    private final GameData data;
    private final boolean beached;

    private Shipwreck(GameData data, String name, int x, int y, int z, Template.Settings settings, boolean beached) {
        super(data, name, x, y, z, settings);
        this.data = data;
        this.beached = beached;
    }

    static Shipwreck plan(GameData data, boolean beached, int chunkX, int chunkZ, OverworldGround ground,
        Random random) {
        Template.Settings settings = settings(Rotation.random(random), Mirror.NONE);
        settings.pivotX = PIVOT_X;
        settings.pivotZ = PIVOT_Z;
        settings.ignoreAir = true;
        String[] names = beached ? BEACHED : SUNKEN;
        String name = FOLDER + names[random.nextInt(names.length)];
        int x = chunkX << 4;
        int z = chunkZ << 4;
        // until the ground is there, about where it will be
        int y = height(data.template(name), x, z, beached, beached ? ground::surface : ground::floor, null);
        return new Shipwreck(data, name, x, y, z, settings, beached);
    }

    /** From the ground over the size of the file, whichever way the ship is turned. */
    private static int height(Template template, int x, int z, boolean beached, JigsawAssembler.Ground ground,
        Random random) {
        int lowest = Integer.MAX_VALUE;
        int sum = 0;
        for (int dx = 0; dx < template.sizeX; dx++) for (int dz = 0; dz < template.sizeZ; dz++) {
            int height = ground.firstFree(x + dx, z + dz);
            lowest = Math.min(lowest, height);
            sum += height;
        }
        return beached ? lowest - template.sizeY / 2 - (random == null ? 1 : random.nextInt(3))
            : sum / (template.sizeX * template.sizeZ);
    }

    @Override
    public boolean belongsTo(int chunkX, int chunkZ) {
        return this.x >> 4 == chunkX && this.z >> 4 == chunkZ;
    }

    @Override
    public int index() {
        return this.beached ? INDEX_BEACHED : INDEX;
    }

    @Override
    public Box build(DecorationLevel level, int chunkX, int chunkZ, Random random) {
        int y = height(
            this.data.template(this.name),
            this.x,
            this.z,
            this.beached,
            this.beached ? level::surface : level::floor,
            random);
        Shipwreck ship = new Shipwreck(this.data, this.name, this.x, y, this.z, this.settings, this.beached);
        ship.place(level, null, random);
        return ship.box;
    }

    @Override
    void marker(StructureLevel level, String marker, int x, int y, int z) {
        if (!marker.endsWith(CHEST)) return;
        String kind = marker.substring(0, marker.length() - CHEST.length());
        level.set(x, y - 1, z, this.state(x, y - 1, z), loot("minecraft:chests/shipwreck_" + kind));
    }
}
