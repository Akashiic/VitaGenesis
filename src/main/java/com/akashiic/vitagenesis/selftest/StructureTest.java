package com.akashiic.vitagenesis.selftest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.DimensionManager;

import com.akashiic.vitagenesis.feature.CaveBiomes;
import com.akashiic.vitagenesis.feature.CaveFeatures;
import com.akashiic.vitagenesis.structure.StructureKind;
import com.akashiic.vitagenesis.structure.Structures;

/** The nearest structure of every kind: what is in it, who lives there and who may spawn. */
final class StructureTest {

    interface Report {

        void check(boolean ok, String what);

        void line(String text);
    }

    private static final int RADIUS = 9;

    private final Report report;

    StructureTest(Report report) {
        this.report = report;
    }

    void run() {
        WorldServer overworld = DimensionManager.getWorld(0);
        CaveFeatures caves = new CaveFeatures(overworld.getSeed());
        this.structure(
            overworld,
            caves,
            StructureKind.ANCIENT_CITY,
            -64,
            -1,
            "etfuturum:reinforced_deepslate",
            "etfuturum:sculk",
            "etfuturum:sculk_shrieker",
            "etfuturum:sculk_catalyst",
            "etfuturum:sculk_sensor",
            "etfuturum:soul_lantern",
            "etfuturum:deepslate_bricks",
            "minecraft:chest");
        this.structure(
            overworld,
            caves,
            StructureKind.TRIAL_CHAMBERS,
            -64,
            -1,
            "etfuturum:trial_spawner",
            "etfuturum:vault",
            "etfuturum:tuff",
            "etfuturum:copper_block",
            "etfuturum:copper_bulb",
            "etfuturum:decorated_pot",
            "minecraft:chest",
            "minecraft:dispenser");
        this.structure(
            overworld,
            caves,
            StructureKind.MANSION,
            0,
            255,
            "minecraft:planks",
            "minecraft:log2",
            "minecraft:cobblestone",
            "minecraft:chest",
            "minecraft:carpet",
            "minecraft:glass_pane");
        this.structure(
            overworld,
            caves,
            StructureKind.PILLAGER_OUTPOST,
            0,
            255,
            "minecraft:log2",
            "minecraft:planks",
            "minecraft:cobblestone",
            "minecraft:chest",
            "etfuturum:banner");
        WorldServer nether = DimensionManager.getWorld(-1);
        this.structure(
            nether,
            caves,
            StructureKind.BASTION,
            0,
            127,
            "etfuturum:blackstone",
            "etfuturum:gilded_blackstone",
            "etfuturum:basalt",
            "minecraft:gold_block",
            "minecraft:chest");
        this.sulfurCubes(overworld, caves);
    }

    private void structure(WorldServer world, CaveFeatures caves, StructureKind kind, int minY, int maxY,
        String... contents) {
        if (!Structures.enabled(kind)) {
            this.report.line(kind.id + " skipped: switched off, or its Et Futurum blocks and creatures are missing");
            return;
        }
        long t0 = System.nanoTime();
        int[] at = Structures.locate(world, caves, kind, 0, 0, 12);
        long t1 = System.nanoTime();
        if (at == null) {
            this.report.check(false, kind.id + " found");
            return;
        }
        int[] centre = { at[0] >> 4, at[2] >> 4 };
        SelfTest.load(world, centre, RADIUS);
        long t2 = System.nanoTime();
        int[] again = Structures.locate(world, caves, kind, at[0], at[2], 0);
        this.report.check(
            again != null && again[0] >> 8 == at[0] >> 8,
            String.format(
                "%s at %d %d %d (found in %.1f s, %.1f ms per chunk around it)",
                kind.id,
                at[0],
                at[1],
                at[2],
                (t1 - t0) / 1e9,
                (t2 - t1) / 1e6 / ((2 * RADIUS + 1) * (2 * RADIUS + 1))));
        Map<String, Integer> blocks = new HashMap<>();
        Map<String, Integer> tiles = new TreeMap<>();
        Map<String, Integer> living = new TreeMap<>();
        int empty = 0;
        int emptyPots = 0;
        int containers = 0;
        int items = 0;
        for (int cx = centre[0] - RADIUS; cx <= centre[0] + RADIUS; cx++)
            for (int cz = centre[1] - RADIUS; cz <= centre[1] + RADIUS; cz++) {
                Chunk chunk = world.getChunkFromChunkCoords(cx, cz);
                for (int i = 0; i < 256; i++) for (int y = minY; y <= maxY; y++) {
                    int x = (cx << 4) + (i & 15);
                    int z = (cz << 4) + (i >> 4);
                    Block b = world.getBlock(x, y, z);
                    blocks.merge(Block.blockRegistry.getNameForObject(b), 1, Integer::sum);
                    if (!b.hasTileEntity(world.getBlockMetadata(x, y, z))) continue;
                    TileEntity te = world.getTileEntity(x, y, z);
                    if (te == null || Structures.at(world, caves, x, y, z) != kind) continue;
                    NBTTagCompound tag = new NBTTagCompound();
                    te.writeToNBT(tag);
                    String name = tag.getString("id");
                    if (name.contains("trial_spawner")) name += " " + tag.getTagList("spawn_potentials", 10)
                        .getCompoundTagAt(0)
                        .getCompoundTag("entity")
                        .getString("id");
                    if (name.equals("FlowerPot") && tag.getInteger("Item") == 0) emptyPots++;
                    if (name.contains("lichen")) name += " " + Block.blockRegistry.getNameForObject(b);
                    if (name.contains("vault")) name += tag.getBoolean("ominous") ? " ominous" : "";
                    if (name.equals("MobSpawner")) name += " " + tag.getString("EntityId");
                    tiles.merge(name, 1, Integer::sum);
                    if (name.equals("Chest") && te instanceof IInventory) {
                        containers++;
                        int n = tag.getTagList("Items", 10)
                            .tagCount();
                        items += n;
                        if (n == 0) empty++;
                    }
                }
                for (List<?> list : chunk.entityLists)
                    for (Object o : list) if (o instanceof EntityLiving && Structures.at(
                        world,
                        caves,
                        (int) Math.floor(((Entity) o).posX),
                        (int) Math.floor(((Entity) o).posY),
                        (int) Math.floor(((Entity) o).posZ)) == kind)
                        living.merge(EntityList.getEntityString((Entity) o), 1, Integer::sum);
            }
        StringBuilder found = new StringBuilder();
        boolean all = true;
        for (String name : contents) {
            int n = blocks.getOrDefault(name, 0);
            all &= n > 0;
            found.append(' ')
                .append(name)
                .append('=')
                .append(n);
        }
        this.report.check(all, kind.id + " blocks:" + found);
        this.report.line(kind.id + " tile entities: " + tiles);
        this.report.line(kind.id + " creatures: " + living);
        this.report.check(
            containers > empty,
            kind.id + " chests: " + containers + " with " + items + " stacks, " + empty + " empty");
        int pots = tiles.getOrDefault("FlowerPot", 0);
        if (kind == StructureKind.MANSION) this.report
            .check(pots > 0 && emptyPots == 0, kind.id + " flower pots: " + pots + ", " + emptyPots + " empty");
        this.spawns(world, kind, at);
    }

    private void spawns(WorldServer world, StructureKind kind, int[] at) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            BiomeGenBase.SpawnListEntry e = world
                .spawnRandomCreature(EnumCreatureType.monster, at[0], at[1] + 1, at[2]);
            String name = e == null ? "none" : e.entityClass.getSimpleName();
            if (!names.contains(name)) names.add(name);
        }
        boolean ok;
        switch (kind) {
            case ANCIENT_CITY:
            case TRIAL_CHAMBERS:
                ok = names.size() == 1 && names.contains("none");
                break;
            case PILLAGER_OUTPOST:
                ok = names.size() == 1 && names.contains("EntityPillager");
                break;
            default:
                ok = !names.contains("none");
                break;
        }
        this.report.check(ok, kind.id + " spawns: " + names);
    }

    private void sulfurCubes(WorldServer world, CaveFeatures caves) {
        int[] area = SelfTest.findArea(world, caves, CaveBiomes.SULFUR);
        if (area == null) {
            this.report.line("no sulfur caves");
            return;
        }
        int x = (area[0] << 4) + 8;
        int z = (area[1] << 4) + 8;
        for (int i = 0; i < 64 && caves.caveBiome(world, x, z) != CaveBiomes.SULFUR; i++) x++;
        int cubes = 0;
        for (int i = 0; i < 200; i++) {
            BiomeGenBase.SpawnListEntry e = world.spawnRandomCreature(EnumCreatureType.monster, x, -30, z);
            if (e != null && e.entityClass.getSimpleName()
                .equals("EntitySulfurCube")) cubes++;
        }
        this.report.check(cubes > 0, "sulfur cubes are " + cubes + " of 200 spawns in sulfur caves");
    }
}
