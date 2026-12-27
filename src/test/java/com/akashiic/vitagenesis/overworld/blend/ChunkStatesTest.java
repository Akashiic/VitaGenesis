package com.akashiic.vitagenesis.overworld.blend;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChunkStatesTest {

    @TempDir
    Path world;

    /** The table of region -1, 0 with these chunks: x, z and when it was saved. */
    private void saveRegion(int[]... chunks) throws IOException {
        ByteBuffer table = ByteBuffer.allocate(8192);
        for (int[] chunk : chunks) {
            int at = ((chunk[1] & 31) * 32 + (chunk[0] & 31)) * 4;
            table.putInt(at, 2 << 8 | 1);
            table.putInt(4096 + at, chunk[2]);
        }
        Files.createDirectories(this.world.resolve("region"));
        Files.write(this.world.resolve("region/r.-1.0.mca"), table.array());
    }

    private ChunkStates open(long now) throws IOException {
        return new ChunkStates(this.world.toFile(), now);
    }

    @Test
    void whatWasThereBeforeIsOld() throws IOException {
        this.saveRegion(new int[] { -1, 0, 100 }, new int[] { -32, 31, 99 });
        ChunkStates states = this.open(500L);
        assertEquals(ChunkStates.OLD, states.get(-1, 0));
        assertEquals(ChunkStates.OLD, states.get(-32, 31));
        assertEquals(ChunkStates.ABSENT, states.get(-2, 0));
        assertEquals(ChunkStates.ABSENT, states.get(0, 0));
    }

    @Test
    void whatIsKnownIsKept() throws IOException {
        this.saveRegion(new int[] { -1, 0, 100 });
        ChunkStates states = this.open(500L);
        states.set(-2, 0, ChunkStates.NEW);
        states.get(-1, 0);
        states.save();

        // later: both saved again, and one that was made without anybody knowing
        this.saveRegion(new int[] { -1, 0, 600 }, new int[] { -2, 0, 600 }, new int[] { -3, 0, 600 });
        states = this.open(700L);
        assertEquals(ChunkStates.OLD, states.get(-1, 0));
        assertEquals(ChunkStates.NEW, states.get(-2, 0));
        assertEquals(ChunkStates.UNKNOWN, states.get(-3, 0));
        assertEquals(ChunkStates.ABSENT, states.get(-4, 0));
    }

    @Test
    void anOlderCopyOfARegionIsOldAgain() throws IOException {
        ChunkStates states = this.open(500L);
        states.set(-1, 0, ChunkStates.NEW);
        states.save();
        this.saveRegion(new int[] { -1, 0, 100 });
        assertEquals(
            ChunkStates.OLD,
            this.open(700L)
                .get(-1, 0));
    }

    @Test
    void aDeletedChunkIsNotThere() throws IOException {
        ChunkStates states = this.open(500L);
        states.set(-1, 0, ChunkStates.NEW);
        states.save();
        this.saveRegion(new int[] { -9, 9, 600 });
        assertEquals(
            ChunkStates.ABSENT,
            this.open(700L)
                .get(-1, 0));
    }
}
