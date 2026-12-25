package com.akashiic.vitagenesis.structure;

/** The structures that are generated. The names are those of the commands and the saved data. */
public enum StructureKind {

    ANCIENT_CITY("ancient_city", new StructureGrid(20083232, 24, 8, false)),
    TRIAL_CHAMBERS("trial_chambers", new StructureGrid(94251327, 34, 12, false)),
    MANSION("mansion", new StructureGrid(10387319, 80, 20, true)),
    PILLAGER_OUTPOST("pillager_outpost", new StructureGrid(165745296, 32, 8, false)),
    BASTION("bastion_remnant", new StructureGrid(30084232, 27, 4, false));

    /** Chunks a structure reaches from the one it starts in. */
    static final int REACH = 8;

    /** The file in {@code worldgen/structure}. */
    public final String id;
    final StructureGrid grid;

    StructureKind(String id, StructureGrid grid) {
        this.id = id;
        this.grid = grid;
    }

    static StructureKind of(String id) {
        for (StructureKind kind : values()) if (kind.id.equals(id)) return kind;
        return null;
    }
}
