package com.akashiic.vitagenesis.selftest;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;

import com.akashiic.bellow.api.BellowAPI;
import com.akashiic.vitagenesis.structure.BuriedLoot;
import com.akashiic.vitagenesis.structure.Structures;

/** The nearest structure of every kind of 1.7.10 on the ground of 26.4: that all of it is there, also below 0. */
final class OldStructureTest {

    private static final String FILE = "vitagenesis-selftest-old-structures-counts.txt";
    /** The chunks to load around one. */
    private static final int TEMPLE = 3;

    private final StructureTest.Report report;
    private final WorldServer world;
    private final List<String> counts = new ArrayList<>();

    OldStructureTest(StructureTest.Report report, WorldServer world) {
        this.report = report;
        this.world = world;
    }

    void run() throws IOException {
        this.report.check(Structures.hasNewPlaces(this.world), "the structures of 1.7.10 are at the places of 26.4");
        this.look("stronghold", 9, "end_portal_frame=12", "stonebrick", "mob_spawner", "iron_bars", "chest");
        this.look("mineshaft", 7, "rail", "planks", "fence", "web");
        this.look("mineshaft_mesa", 7, "rail", "planks", "fence");
        int[] pyramid = this.look(
            "desert_pyramid",
            TEMPLE,
            "tnt=9",
            "chest",
            "stone_pressure_plate=1",
            "sandstone",
            "stained_hardened_clay",
            "wool=0");
        if (pyramid != null && BuriedLoot.suspiciousSand() != null) this.buried(pyramid);
        this.look("jungle_pyramid", TEMPLE, "dispenser=2", "chest=2", "lever=3", "mossy_cobblestone");
        this.look("swamp_hut", TEMPLE, "cauldron=1", "flower_pot=1", "crafting_table=1", "planks");
        this.look("old_village", 7, "cobblestone", "planks", "fence");
        File file = new File(FILE);
        if (file.exists()) this.report.check(
            Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)
                .equals(this.counts),
            "the same after a restart");
        else Files.write(file.toPath(), this.counts, StandardCharsets.UTF_8);
        this.world.theChunkProviderServer.saveChunks(true, null);
    }

    /** @param contents blocks that are there, with how many if there is only one right number */
    private int[] look(String id, int radius, String... contents) {
        long t0 = System.nanoTime();
        int[] at = null;
        // badlands are rare
        for (int i = 0; i < 20 && at == null; i++) at = Structures.locateOld(this.world, id, i * 5000, 0);
        long t1 = System.nanoTime();
        if (at == null) {
            this.report.check(false, id + " found");
            return null;
        }
        SelfTest.load(this.world, new int[] { at[0] >> 4, at[2] >> 4 }, radius);
        BellowAPI.runDeepStages(this.world);
        long t2 = System.nanoTime();
        int size = 2 * radius + 1;
        StringBuilder found = new StringBuilder(id + " at " + at[0] + " " + at[1] + " " + at[2] + ":");
        boolean all = true;
        for (String content : contents) {
            String[] want = content.split("=");
            int[] n = this.count(Block.getBlockFromName(want[0]), at, radius);
            all &= want.length == 1 ? n[0] + n[1] > 0 : n[0] + n[1] == Integer.parseInt(want[1]);
            found.append(' ')
                .append(want[0])
                .append(' ')
                .append(n[0])
                .append(" + ")
                .append(n[1])
                .append(" below 0;");
        }
        this.counts.add(found.toString());
        this.report.check(
            all,
            found + String.format(
                " found in %.1f s, %.1f ms per chunk around it",
                (t1 - t0) / 1e9,
                (t2 - t1) / 1e6 / (size * size)));
        return at;
    }

    /** The suspicious sand in the buried room: 5 to 7 blocks and one in the roof, each with something in it. */
    private void buried(int[] at) {
        int found = 0;
        int filled = 0;
        for (int x = at[0] - 11; x <= at[0] + 11; x++) for (int z = at[2] - 11; z <= at[2] + 11; z++) {
            for (int y = at[1] - 32; y <= at[1] + 32; y++) {
                if (this.world.getBlock(x, y, z) != BuriedLoot.suspiciousSand()) continue;
                found++;
                NBTTagCompound saved = new NBTTagCompound();
                this.world.getTileEntity(x, y, z)
                    .writeToNBT(saved);
                if (saved.getString("LootTable")
                    .endsWith(BuriedLoot.DESERT_PYRAMID)) filled++;
            }
        }
        this.report.check(
            found >= 6 && found <= 8 && filled == found,
            "suspicious sand in the desert pyramid: " + found + ", with something in it: " + filled);
    }

    private int[] count(Block block, int[] at, int radius) {
        int[] count = new int[2];
        // a temple is one piece: what is around and under it, such as the chests of dungeons, is not its own
        boolean temple = radius == TEMPLE;
        int reach = temple ? 16 : (radius - 1) * 16 + 8;
        int minY = temple ? at[1] - 20 : BellowAPI.getMinY(this.world);
        for (int x = at[0] - reach; x <= at[0] + reach; x++) for (int z = at[2] - reach; z <= at[2] + reach; z++)
            for (int y = minY; y < 128; y++) if (this.world.getBlock(x, y, z) == block) count[y < 0 ? 1 : 0]++;
        return count;
    }
}
