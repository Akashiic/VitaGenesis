package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Igloos, half of them with a laboratory below ({@code IglooPieces}). */
final class Igloo extends TemplatePiece {

    private static final int MIN_Y = 2;
    private static final int LADDER = 3;
    /** The trapdoor in the floor of the top. */
    private static final int[] TRAPDOOR = { 3, 0, 5 };
    /** What all three files turn around, seen from the corner of the top. */
    private static final int PIVOT_X = 3;
    private static final int PIVOT_Z = 5;

    /** Whether the floor is closed: there is nothing below. */
    private final boolean closed;

    private Igloo(GameData data, String name, int x, int y, int z, Rotation rotation, int dx, int dz, boolean closed) {
        super(data, "igloo/" + name, x + dx, y, z + dz, turned(rotation, PIVOT_X - dx, PIVOT_Z - dz));
        this.closed = closed;
    }

    private static Template.Settings turned(Rotation rotation, int pivotX, int pivotZ) {
        Template.Settings settings = settings(rotation, Mirror.NONE);
        settings.pivotX = pivotX;
        settings.pivotZ = pivotZ;
        return settings;
    }

    /** @return null if there is no room */
    static List<Igloo> plan(GameData data, int x, int z, JigsawAssembler.Ground ground, Random random) {
        Rotation rotation = Rotation.random(random);
        // the entrance stands on the ground
        int y = ground
            .firstFree(x + rotation.x(PIVOT_X, 0, PIVOT_X, PIVOT_Z), z + rotation.z(PIVOT_X, 0, PIVOT_X, PIVOT_Z)) - 1;
        List<Igloo> pieces = new ArrayList<>();
        int depth = random.nextDouble() < 0.5D ? random.nextInt(8) + 4 : 0;
        if (y - LADDER - depth * LADDER < MIN_Y) return null;
        if (depth > 0) {
            pieces.add(new Igloo(data, "bottom", x, y - LADDER - depth * LADDER, z, rotation, 0, -2, false));
            for (int i = 0; i < depth - 1; i++)
                pieces.add(new Igloo(data, "middle", x, y - LADDER - i * LADDER, z, rotation, 2, 4, false));
        }
        pieces.add(new Igloo(data, "top", x, y, z, rotation, 0, 0, depth == 0));
        return pieces;
    }

    @Override
    void place(StructureLevel level, int[] reference, Random random) {
        super.place(level, reference, random);
        if (!this.closed) return;
        int[] at = this.at(TRAPDOOR[0], TRAPDOOR[1], TRAPDOOR[2]);
        level.set(at[0], at[1], at[2], ModernState.parse("snow_block"), null);
    }

    @Override
    void marker(StructureLevel level, String marker, int x, int y, int z) {
        if (!marker.equals("chest")) return;
        level.set(x, y, z, ModernState.AIR, null);
        ModernState chest = ModernState.parse("chest")
            .with("facing", this.settings.rotation.rotate(Dir.EAST).id);
        level.set(x, y - 1, z, chest, loot("minecraft:chests/igloo_chest"));
    }
}
