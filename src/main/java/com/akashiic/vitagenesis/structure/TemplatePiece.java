package com.akashiic.vitagenesis.structure;

import java.util.Collections;
import java.util.Map;
import java.util.Random;

/** One structure file at a fixed place. The code of the structure answers to the markers in it. */
abstract class TemplatePiece extends Piece {

    private final GameData data;
    /** The file in {@code structure}. */
    final String name;
    final int x;
    final int y;
    final int z;
    final Template.Settings settings;

    TemplatePiece(GameData data, String name, int x, int y, int z, Template.Settings settings) {
        super(
            data.template(name)
                .box(x, y, z, settings));
        this.data = data;
        this.name = name;
        this.x = x;
        this.y = y;
        this.z = z;
        this.settings = settings;
    }

    static Template.Settings settings(Rotation rotation, Mirror mirror) {
        Template.Settings settings = new Template.Settings();
        settings.rotation = rotation;
        settings.mirror = mirror;
        settings.plainJigsaws = true;
        return settings;
    }

    @Override
    final void move(int dx, int dy, int dz) {
        throw new UnsupportedOperationException();
    }

    @Override
    void place(StructureLevel level, int[] reference, Random random) {
        Template template = this.data.template(this.name);
        template.place(level, this.x, this.y, this.z, this.settings);
        for (Template.Marker marker : template.markers) {
            int[] at = this.at(marker.x, marker.y, marker.z);
            if (level.contains(at[0], at[1], at[2])) this.marker(level, marker.data, at[0], at[1], at[2]);
        }
    }

    /** Place in the world of a position in the file. */
    final int[] at(int fx, int fy, int fz) {
        return Template.transform(this.x, this.y, this.z, fx, fy, fz, this.settings);
    }

    /** The block of the file that is written to a position in the world, or null. */
    final ModernState state(int bx, int by, int bz) {
        return this.data.template(this.name)
            .state(this.x, this.y, this.z, bx, by, bz, this.settings);
    }

    abstract void marker(StructureLevel level, String marker, int mx, int my, int mz);

    static Map<String, Object> loot(String table) {
        return Collections.singletonMap("LootTable", table);
    }

    static void creature(StructureLevel level, String id, int x, int y, int z) {
        level.entity(x + 0.5D, y, z + 0.5D, Rotation.NONE, Mirror.NONE, Collections.singletonMap("id", id));
    }

    @Override
    public String toString() {
        return this.name + " " + this.settings.rotation + " " + this.settings.mirror + " " + this.box;
    }
}
