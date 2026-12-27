package com.akashiic.vitagenesis.structure;

import java.io.IOException;

/** For the tests of the features that place structure files. */
public final class GameFiles {

    private GameFiles() {}

    /** @return whether tools/parity/parity.sh has left the files of the game */
    public static boolean open() throws IOException {
        if (!StructureCases.GAME.isFile()) return false;
        Structures.use(new GameData(StructureCases.GAME));
        return true;
    }
}
