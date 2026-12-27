package com.akashiic.vitagenesis.overworld.blend;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import com.akashiic.vitagenesis.VitaGenesis;

/**
 * Which chunks of a world have old terrain. A new chunk is marked in its own data, but telling them apart by it means
 * reading every chunk near a new one, so what is known is kept in small files next to the world's data. They can be
 * deleted only together with the new chunks: without them all that is there counts as old.
 */
final class ChunkStates {

    /** Saved, but nobody knows with which terrain. */
    static final int UNKNOWN = 0;
    static final int OLD = 1;
    static final int NEW = 2;
    /** Not saved when its region was first looked at. If it is now, it was made since, and marked. */
    static final int ABSENT = 3;

    private static final int CHUNKS = 1024;
    private static final int FILE_SIZE = CHUNKS / 4;

    private final File regions;
    private final Path directory;
    /** When this world began to have new terrain, in seconds: what was last saved before is old. */
    private final long since;
    private final Map<Long, Region> known = new HashMap<>();
    private Region last;
    private long lastKey;

    /** @param world the directory with the {@code region} directory of the dimension */
    ChunkStates(File world, long now) throws IOException {
        this.regions = new File(world, "region");
        this.directory = world.toPath()
            .resolve("data")
            .resolve("vitagenesis_terrain");
        Path file = this.directory.resolve("since.dat");
        if (Files.exists(file)) {
            try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(Files.readAllBytes(file)))) {
                this.since = in.readLong();
            }
        } else {
            this.since = now;
            Files.createDirectories(this.directory);
            write(
                file,
                ByteBuffer.allocate(8)
                    .putLong(now)
                    .array());
        }
    }

    int get(int chunkX, int chunkZ) {
        return this.region(chunkX >> 5, chunkZ >> 5).states[index(chunkX, chunkZ)];
    }

    void set(int chunkX, int chunkZ, int state) {
        Region region = this.region(chunkX >> 5, chunkZ >> 5);
        int at = index(chunkX, chunkZ);
        if (region.states[at] == state) return;
        region.states[at] = (byte) state;
        region.changed = true;
    }

    private static int index(int chunkX, int chunkZ) {
        return (chunkZ & 31) << 5 | chunkX & 31;
    }

    private Region region(int x, int z) {
        long key = (long) x << 32 | z & 0xFFFFFFFFL;
        if (this.last == null || this.lastKey != key) {
            this.last = this.known.computeIfAbsent(key, k -> this.read(x, z));
            this.lastKey = key;
        }
        return this.last;
    }

    private Region read(int x, int z) {
        Region region = new Region(this.directory.resolve("r." + x + "." + z + ".dat"));
        Arrays.fill(region.states, (byte) ABSENT);
        File saved = new File(this.regions, "r." + x + "." + z + ".mca");
        // the table of the region: where each chunk is, and when it was saved
        byte[] table = new byte[2 * CHUNKS * 4];
        if (saved.length() < table.length) return region;
        byte[] kept = new byte[0];
        try (RandomAccessFile in = new RandomAccessFile(saved, "r")) {
            in.readFully(table);
            if (Files.exists(region.file)) kept = Files.readAllBytes(region.file);
        } catch (IOException e) {
            VitaGenesis.LOG.error("Could not read which chunks of region " + x + ", " + z + " are old", e);
        }
        ByteBuffer numbers = ByteBuffer.wrap(table);
        for (int i = 0; i < CHUNKS; i++) {
            if (numbers.getInt(i * 4) == 0) continue;
            if (Integer.toUnsignedLong(numbers.getInt((CHUNKS + i) * 4)) < this.since) region.states[i] = OLD;
            else if (kept.length != FILE_SIZE) region.states[i] = UNKNOWN;
            else {
                int state = kept[i >> 2] >> ((i & 3) << 1) & 3;
                region.states[i] = (byte) (state == ABSENT ? UNKNOWN : state);
            }
        }
        return region;
    }

    void save() {
        for (Region region : this.known.values()) {
            if (!region.changed) continue;
            byte[] packed = new byte[FILE_SIZE];
            for (int i = 0; i < CHUNKS; i++) packed[i >> 2] |= region.states[i] << ((i & 3) << 1);
            try {
                write(region.file, packed);
                region.changed = false;
            } catch (IOException e) {
                VitaGenesis.LOG.error("Could not write " + region.file, e);
            }
        }
    }

    private static void write(Path file, byte[] bytes) throws IOException {
        Path part = file.resolveSibling(file.getFileName() + ".part");
        Files.write(part, bytes);
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
    }

    private static final class Region {

        final Path file;
        final byte[] states = new byte[CHUNKS];
        boolean changed;

        Region(Path file) {
            this.file = file;
        }
    }
}
