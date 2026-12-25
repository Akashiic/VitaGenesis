package com.akashiic.vitagenesis.structure;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/** One room, wall or roof of a woodland mansion. */
final class MansionPiece extends Piece {

    static final String LOOT = "minecraft:chests/woodland_mansion";

    private final GameData data;
    final String name;
    private final int x;
    private final int y;
    private final int z;
    private final Template.Settings settings = new Template.Settings();

    MansionPiece(GameData data, String name, int x, int y, int z, Rotation rotation, Mirror mirror) {
        super(null);
        this.data = data;
        this.name = name;
        this.x = x;
        this.y = y;
        this.z = z;
        this.settings.rotation = rotation;
        this.settings.mirror = mirror;
        this.box = this.template()
            .box(x, y, z, this.settings);
    }

    private Template template() {
        return this.data.template("woodland_mansion/" + this.name);
    }

    @Override
    void move(int dx, int dy, int dz) {
        throw new UnsupportedOperationException();
    }

    @Override
    void place(StructureLevel level, int[] reference, Random random) {
        Template template = this.template();
        template.placeBlocks(level, this.x, this.y, this.z, this.settings);
        for (Template.Marker marker : template.markers) {
            int[] at = Template.transform(this.x, this.y, this.z, marker.x, marker.y, marker.z, this.settings);
            if (level.contains(at[0], at[1], at[2])) this.marker(level, marker.data, at[0], at[1], at[2]);
        }
    }

    private void marker(StructureLevel level, String marker, int x, int y, int z) {
        if (marker.startsWith("Chest")) {
            Dir side = Dir.of(
                marker.substring("Chest".length())
                    .toLowerCase(java.util.Locale.ROOT));
            Map<String, Object> nbt = new LinkedHashMap<>();
            nbt.put("LootTable", LOOT);
            ModernState chest = ModernState.parse("chest");
            if (side != null) chest = chest.with("facing", this.settings.rotation.rotate(side).id);
            level.set(x, y, z, chest, nbt);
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
        Map<String, Object> nbt = Collections.singletonMap("id", mob);
        level.set(x, y, z, ModernState.AIR, null);
        for (int i = 0; i < count; i++) level.entity(x + 0.5D, y, z + 0.5D, Rotation.NONE, Mirror.NONE, nbt);
    }

    @Override
    public String toString() {
        return this.name + " " + this.settings.rotation + " " + this.settings.mirror + " " + this.box;
    }
}
