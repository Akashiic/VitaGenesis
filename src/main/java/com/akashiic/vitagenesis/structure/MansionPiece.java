package com.akashiic.vitagenesis.structure;

import java.util.Locale;
import java.util.Random;

/** One room, wall or roof of a woodland mansion. */
final class MansionPiece extends TemplatePiece {

    static final String LOOT = "minecraft:chests/woodland_mansion";

    MansionPiece(GameData data, String name, int x, int y, int z, Rotation rotation, Mirror mirror) {
        super(data, "woodland_mansion/" + name, x, y, z, settings(rotation, mirror));
    }

    @Override
    void marker(StructureLevel level, String marker, int x, int y, int z) {
        if (marker.startsWith("Chest")) {
            Dir side = Dir.of(
                marker.substring("Chest".length())
                    .toLowerCase(Locale.ROOT));
            ModernState chest = ModernState.parse("chest");
            if (side != null) chest = chest.with("facing", this.settings.rotation.rotate(side).id);
            level.set(x, y, z, chest, loot(LOOT));
            return;
        }
        String mob;
        int count = 1;
        switch (marker) {
            case "Mage":
                mob = "minecraft:evoker";
                break;
            case "Warrior":
                mob = "minecraft:vindicator";
                break;
            case "Group of Allays":
                mob = "minecraft:allay";
                count = 1 + new Random(Mth.seed(x, y, z)).nextInt(3);
                break;
            default:
                return;
        }
        level.set(x, y, z, ModernState.AIR, null);
        for (int i = 0; i < count; i++) creature(level, mob, x, y, z);
    }
}
