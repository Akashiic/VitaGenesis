package com.akashiic.vitagenesis.structure;

/** One floor, roof or bridge of an end city, or its ship. */
final class EndCityPiece extends TemplatePiece {

    static final String LOOT = "minecraft:chests/end_city_treasure";

    /** Tells the pieces of a branch from those of the others while a city is planned; bridges have -1. */
    int branch;

    /** @param overwrite whether the air of the file replaces what is there */
    EndCityPiece(GameData data, String name, int x, int y, int z, Rotation rotation, boolean overwrite) {
        super(data, "end_city/" + name, x, y, z, settings(rotation, Mirror.NONE));
        this.settings.ignoreAir = !overwrite;
    }

    @Override
    void marker(StructureLevel level, String marker, int mx, int my, int mz) {
        if (marker.startsWith("Chest")) {
            // the chest of the file is below, and keeps its direction
            ModernState chest = this.state(mx, my - 1, mz);
            if (chest != null && chest.is("chest")) level.set(mx, my - 1, mz, chest, loot(LOOT));
        } else if (marker.startsWith("Sentry")) {
            creature(level, "minecraft:shulker", mx, my, mz);
        } else if (marker.startsWith("Elytra")) {
            level.itemFrame(mx, my, mz, this.settings.rotation.rotate(Dir.SOUTH), "minecraft:elytra");
        }
    }
}
