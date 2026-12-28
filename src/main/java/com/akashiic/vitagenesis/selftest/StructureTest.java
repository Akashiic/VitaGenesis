package com.akashiic.vitagenesis.selftest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.AchievementEvent;
import net.minecraftforge.event.entity.player.PlayerOpenContainerEvent;

import com.akashiic.vitagenesis.feature.CaveBiomes;
import com.akashiic.vitagenesis.feature.CaveFeatures;
import com.akashiic.vitagenesis.structure.StructureKind;
import com.akashiic.vitagenesis.structure.StructureVisits;
import com.akashiic.vitagenesis.structure.Structures;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** The nearest structure of every kind: what is in it, who lives there and who may spawn. */
public final class StructureTest {

    interface Report {

        void check(boolean ok, String what);

        void line(String text);
    }

    private static final int SULFUR_Y = -30;
    private static final int RADIUS = 9;
    private static final int SMALL_RADIUS = 4;

    private final Report report;

    StructureTest(Report report) {
        this.report = report;
    }

    void run() {
        this.runOverworld();
        this.runNether(
            new CaveFeatures(
                DimensionManager.getWorld(0)
                    .getSeed()));
    }

    void runOverworld() {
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
        this.structure(
            overworld,
            caves,
            StructureKind.VILLAGE,
            0,
            255,
            "etfuturum:bell",
            "etfuturum:grass_path",
            "minecraft:farmland",
            "minecraft:chest");
        this.structure(
            overworld,
            caves,
            StructureKind.TRAIL_RUINS,
            0,
            255,
            "etfuturum:packed_mud",
            "etfuturum:suspicious_gravel",
            "minecraft:gravel",
            "minecraft:stained_hardened_clay");
        this.structure(
            overworld,
            caves,
            StructureKind.ABANDONED_CAMP,
            0,
            255,
            "etfuturum:campfire",
            "etfuturum:white_wool_stairs",
            "etfuturum:straw_bed");
        this.structure(overworld, caves, StructureKind.OCEAN_RUIN, 0, 255, "minecraft:chest");
        this.structure(
            overworld,
            caves,
            StructureKind.IGLOO,
            0,
            255,
            "minecraft:snow",
            "minecraft:bed",
            "minecraft:furnace",
            "minecraft:monster_egg",
            "minecraft:brewing_stand",
            "minecraft:chest");
        this.structure(overworld, caves, StructureKind.BURIED_TREASURE, 0, 255, "minecraft:chest");
        this.sulfurCubes(overworld, caves);
    }

    /** Those of the Nether, whichever terrain it has. */
    void runNether(CaveFeatures caves) {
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
        this.structure(nether, caves, StructureKind.NETHER_FOSSIL, 0, 127, "etfuturum:bone");
        this.structure(
            nether,
            caves,
            StructureKind.FORTRESS,
            0,
            127,
            "minecraft:nether_brick",
            "minecraft:nether_brick_fence",
            "minecraft:nether_brick_stairs",
            "minecraft:mob_spawner",
            "minecraft:chest");
        this.structure(
            nether,
            caves,
            StructureKind.RUINED_PORTAL_NETHER,
            0,
            127,
            "minecraft:obsidian",
            "etfuturum:magma",
            "minecraft:chest");
        for (String table : new String[] { "nether_bridge", "ruined_portal", "bastion_bridge", "bastion_hoglin_stable",
            "bastion_other", "bastion_treasure" }) {
            Set<String> missing = Structures.missingLoot(nether, "chests/" + table);
            this.report.check(missing.isEmpty(), "loot of " + table + " without: " + missing);
        }
    }

    void runEnd(WorldServer end, CaveFeatures caves) {
        this.structure(
            end,
            caves,
            StructureKind.END_CITY,
            0,
            255,
            "etfuturum:purpur_block",
            "etfuturum:purpur_pillar",
            "etfuturum:purpur_stairs",
            "etfuturum:purpur_slab",
            "etfuturum:end_bricks",
            "etfuturum:end_rod",
            "minecraft:stained_glass");
    }

    /** The nearest one that has all its parts. */
    public static int[] find(WorldServer world, CaveFeatures caves, StructureKind kind) {
        // with fields and paths
        if (kind == StructureKind.VILLAGE) return village(world, caves, "Plains");
        int cells = kind == StructureKind.BURIED_TREASURE || kind == StructureKind.NETHER_FOSSIL ? 100 : 12;
        int[] at = null;
        for (int i = 0; i < 10; i++) {
            at = Structures.locate(world, caves, kind, i * 1500, 0, cells);
            // the laboratory below
            if (at == null || kind == StructureKind.IGLOO && at[1] > 50) continue;
            // lava takes the place of the chest of a portal, as in the game
            if (kind == StructureKind.RUINED_PORTAL_NETHER && at[1] < 32) continue;
            return at;
        }
        return at;
    }

    /** The nearest village in a biome, or null. */
    public static int[] village(WorldServer world, CaveFeatures caves, String biome) {
        for (int i = 0; i < 400; i++) {
            int x = (i % 20 - 10) * 512;
            int z = (i / 20 - 10) * 512;
            int[] at = Structures.locate(world, caves, StructureKind.VILLAGE, x, z, 0);
            if (at != null && world.getWorldChunkManager()
                .getBiomeGenAt(at[0], at[2]).biomeName.equals(biome)) return at;
        }
        return null;
    }

    private void structure(WorldServer world, CaveFeatures caves, StructureKind kind, int minY, int maxY,
        String... contents) {
        // -Dvitagenesis.selftest.only=village,igloo looks at these alone
        String only = System.getProperty("vitagenesis.selftest.only", "");
        if (!only.isEmpty() && !Arrays.asList(only.split(","))
            .contains(kind.id)) return;
        if (!Structures.enabled(kind)) {
            this.report.line(kind.id + " skipped: switched off, or its Et Futurum blocks and creatures are missing");
            return;
        }
        boolean large = kind.ordinal() <= StructureKind.ABANDONED_CAMP.ordinal() || kind == StructureKind.FORTRESS
            || kind == StructureKind.END_CITY;
        int radius = large ? RADIUS : SMALL_RADIUS;
        long t0 = System.nanoTime();
        int[] at = find(world, caves, kind);
        long t1 = System.nanoTime();
        if (at == null) {
            this.report.check(false, kind.id + " found");
            return;
        }
        int[] centre = { at[0] >> 4, at[2] >> 4 };
        SelfTest.load(world, centre, radius);
        long t2 = System.nanoTime();
        // one cell around: the middle of a fortress may lie beyond the edge of the cell it starts in
        int[] again = Structures.locate(world, caves, kind, at[0], at[2], 1);
        this.report.check(
            again != null && again[0] >> 8 == at[0] >> 8,
            String.format(
                "%s at %d %d %d (found in %.1f s, %.1f ms per chunk around it)",
                kind.id,
                at[0],
                at[1],
                at[2],
                (t1 - t0) / 1e9,
                (t2 - t1) / 1e6 / ((2 * radius + 1) * (2 * radius + 1))));
        Map<String, Integer> blocks = new HashMap<>();
        Map<String, Integer> tiles = new TreeMap<>();
        Map<String, Integer> living = new TreeMap<>();
        int empty = 0;
        int emptyPots = 0;
        int[] spawner = at;
        int[] chest = at;
        int containers = 0;
        int items = 0;
        for (int cx = centre[0] - radius; cx <= centre[0] + radius; cx++)
            for (int cz = centre[1] - radius; cz <= centre[1] + radius; cz++) {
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
                    if (name.contains("uspicious")) name += tag.hasKey("item") ? " with an item" : " empty";
                    if (name.contains("lichen")) name += " " + Block.blockRegistry.getNameForObject(b);
                    if (name.contains("vault")) name += tag.getBoolean("ominous") ? " ominous" : "";
                    if (name.equals("MobSpawner")) {
                        name += " " + tag.getString("EntityId");
                        spawner = new int[] { x, y, z };
                    }
                    tiles.merge(name, 1, Integer::sum);
                    if (name.equals("Chest") && te instanceof IInventory) {
                        containers++;
                        chest = new int[] { x, y, z };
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
        // the one of a new tile entity: the mob of the structure file has no name here
        this.report.check(!tiles.containsKey("MobSpawner Pig"), kind.id + " spawners have their mob");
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
        String chests = kind.id + " chests: " + containers + " with " + items + " stacks, " + empty + " empty";
        // the others have none, or not always
        if (kind.ordinal() <= StructureKind.BASTION.ordinal() || kind == StructureKind.BURIED_TREASURE
            || kind == StructureKind.OCEAN_RUIN
            || kind == StructureKind.FORTRESS
            || kind == StructureKind.RUINED_PORTAL_NETHER
            || kind == StructureKind.IGLOO) this.report.check(containers > empty, chests);
        else this.report.line(chests);
        int pots = tiles.getOrDefault("FlowerPot", 0);
        if (kind == StructureKind.MANSION) this.report
            .check(pots > 0 && emptyPots == 0, kind.id + " flower pots: " + pots + ", " + emptyPots + " empty");
        if (kind == StructureKind.BASTION) this.advancements(world, chest, "find_bastion", "loot_bastion");
        if (kind == StructureKind.END_CITY) this.advancements(world, chest, "find_end_city");
        if (kind == StructureKind.FORTRESS || kind == StructureKind.BASTION || kind == StructureKind.END_CITY)
            this.command(world, kind, at);
        this.spawns(world, kind, kind == StructureKind.FORTRESS ? spawner : at);
    }

    /** Those for being in a structure and for opening one of its chests, and none outside. */
    private void advancements(WorldServer world, int[] chest, String... expected) {
        StructureVisits visits = StructureVisits.create();
        if (visits == null) {
            this.report.line("no advancements: Et Futurum has none");
            return;
        }
        MinecraftServer server = MinecraftServer.getServer();
        EntityPlayerMP player = new EntityPlayerMP(
            server,
            world,
            new GameProfile(UUID.nameUUIDFromBytes(new byte[] { 1 }), "selftest"),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(server, new NetworkManager(false), player);
        List<String> awarded = new ArrayList<>();
        Object listener = new AchievementListener(player, awarded);
        MinecraftForge.EVENT_BUS.register(listener);
        TickEvent.PlayerTickEvent tick = new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player);
        player.setPosition(chest[0] + 0.5D, 250, chest[2] + 0.5D);
        visits.tick(tick);
        String before = awarded.toString();
        player.setPosition(chest[0] + 0.5D, chest[1], chest[2] + 0.5D);
        visits.tick(tick);
        player.openContainer = new ContainerChest(
            player.inventory,
            (IInventory) world.getTileEntity(chest[0], chest[1], chest[2]));
        visits.opened(new PlayerOpenContainerEvent(player, player.openContainer));
        MinecraftForge.EVENT_BUS.unregister(listener);
        this.report.check(
            before.equals("[]") && awarded.size() == expected.length
                && Arrays.stream(expected)
                    .allMatch(
                        name -> awarded.stream()
                            .anyMatch(id -> id.endsWith(name))),
            "advancements: " + awarded + ", outside " + before);
    }

    public static final class AchievementListener {

        private final EntityPlayerMP player;
        private final List<String> awarded;

        AchievementListener(EntityPlayerMP player, List<String> awarded) {
            this.player = player;
            this.awarded = awarded;
        }

        @SubscribeEvent
        public void awarded(AchievementEvent event) {
            if (event.entityPlayer == this.player) this.awarded.add(event.achievement.statId);
        }
    }

    /** The {@code /locate} of Et Futurum finds what is made here. */
    private void command(WorldServer world, StructureKind kind, int[] at) {
        List<String> answers = new ArrayList<>();
        ICommandSender sender = new ICommandSender() {

            @Override
            public String getCommandSenderName() {
                return "selftest";
            }

            @Override
            public IChatComponent func_145748_c_() {
                return new ChatComponentText("selftest");
            }

            @Override
            public void addChatMessage(IChatComponent message) {
                answers.add(message.getUnformattedText());
            }

            @Override
            public boolean canCommandSenderUseCommand(int level, String command) {
                return true;
            }

            @Override
            public ChunkCoordinates getPlayerCoordinates() {
                return new ChunkCoordinates(at[0], at[1], at[2]);
            }

            @Override
            public World getEntityWorld() {
                return world;
            }
        };
        String expected = kind.id + ": " + at[0] + " " + at[1] + " " + at[2];
        for (String command : new String[] { "locate " + kind.id, "locate structure minecraft:" + kind.id,
            "vitagenesis locate " + kind.id })
            MinecraftServer.getServer()
                .getCommandManager()
                .executeCommand(sender, command);
        this.report.check(
            answers.size() == 3 && answers.stream()
                .allMatch(expected::equals),
            "/locate " + kind.id + ": " + answers);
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
            case FORTRESS:
                ok = names.contains("EntityBlaze") && !names.contains("none");
                break;
            default:
                ok = !names.contains("none");
                break;
        }
        this.report.check(ok, kind.id + " spawns: " + names);
    }

    /** The nearest column with sulfur caves at {@link #SULFUR_Y}: on the new surface they are not those of a column. */
    private static int[] findSulfur(WorldServer world, CaveFeatures caves) {
        for (int r = 0; r <= 100; r++)
            for (int a = -r; a <= r; a++) for (int[] c : new int[][] { { a, -r }, { a, r }, { -r, a }, { r, a } }) {
                int x = (c[0] << 4) + 8;
                int z = (c[1] << 4) + 8;
                if (caves.caveBiome(world, x, SULFUR_Y, z) == CaveBiomes.SULFUR) return new int[] { x, z };
            }
        return null;
    }

    private void sulfurCubes(WorldServer world, CaveFeatures caves) {
        int[] at = findSulfur(world, caves);
        if (at == null) {
            this.report.line("no sulfur caves");
            return;
        }
        int cubes = 0;
        for (int i = 0; i < 200; i++) {
            BiomeGenBase.SpawnListEntry e = world.spawnRandomCreature(EnumCreatureType.monster, at[0], SULFUR_Y, at[1]);
            if (e != null && e.entityClass.getSimpleName()
                .equals("EntitySulfurCube")) cubes++;
        }
        this.report.check(cubes > 0, "sulfur cubes are " + cubes + " of 200 spawns in sulfur caves");
    }
}
