package com.akashiic.vitagenesis.structure;

/** The structures that are generated. The names are those of the commands and the saved data. */
public enum StructureKind {

    ANCIENT_CITY("ancient_city", new StructureGrid(20083232, 24, 8, false), StructureKind.REACH),
    TRIAL_CHAMBERS("trial_chambers", new StructureGrid(94251327, 34, 12, false), StructureKind.REACH),
    MANSION("mansion", new StructureGrid(10387319, 80, 20, true), StructureKind.REACH),
    PILLAGER_OUTPOST("pillager_outpost", new StructureGrid(165745296, 32, 8, false), StructureKind.REACH),
    BASTION("bastion_remnant", new StructureGrid(30084232, 27, 4, false), StructureKind.REACH),
    /** At the places of the villages of 1.7.10, which it shares with them. */
    VILLAGE("village", new StructureGrid(10387312, 32, 8, false), StructureKind.REACH),
    TRAIL_RUINS("trail_ruins", new StructureGrid(83469867, 34, 8, false), StructureKind.REACH),
    ABANDONED_CAMP("abandoned_camp", new StructureGrid(91231127, 37, 8, false), StructureKind.REACH),
    OCEAN_RUIN("ocean_ruin", new StructureGrid(14357621, 20, 8, false), 3),
    IGLOO("igloo", new StructureGrid(14357618, 32, 8, false), 2),
    BURIED_TREASURE("buried_treasure", new StructureGrid(0, 1, 0, false), 0),
    NETHER_FOSSIL("nether_fossil", new StructureGrid(14357921, 2, 1, false), 2),
    /** At the places of the bastions: each of them has one of the two. */
    FORTRESS("fortress", BASTION.grid, StructureKind.REACH),
    RUINED_PORTAL_NETHER("ruined_portal_nether", new StructureGrid(34222645, 40, 15, false), 2),
    /** This and the next two only on the ground of 26.4, in the decoration of the chunk they belong to. */
    RUINED_PORTAL("ruined_portal", RUINED_PORTAL_NETHER.grid, 2),
    SHIPWRECK("shipwreck", new StructureGrid(165745295, 24, 4, false), 2),
    MONUMENT("monument", new StructureGrid(10387313, 32, 5, true), 2),
    END_CITY("end_city", new StructureGrid(10387313, 20, 11, true), StructureKind.REACH);

    /** Chunks the largest structures reach from the one they start in. */
    static final int REACH = 8;

    /** The file in {@code worldgen/structure}, for most of them. */
    public final String id;
    final StructureGrid grid;
    /** Chunks it reaches from the one it starts in. */
    final int reach;

    StructureKind(String id, StructureGrid grid, int reach) {
        this.id = id;
        this.grid = grid;
        this.reach = reach;
    }

    /** Whether it is built among the features of a chunk, as it asks for the blocks that are there. */
    boolean isDecoration() {
        return this == RUINED_PORTAL || this == SHIPWRECK || this == MONUMENT;
    }

    /** The {@code GenerationStep.Decoration} of those on the ground of the overworld. */
    int step() {
        return this == BURIED_TREASURE || this == TRAIL_RUINS || this == TRIAL_CHAMBERS ? Structures.UNDERGROUND
            : this == ANCIENT_CITY ? Structures.DEEP_STEP : Structures.SURFACE_STEP;
    }

    static StructureKind of(String id) {
        for (StructureKind kind : values()) if (kind.id.equals(id)) return kind;
        return null;
    }
}
