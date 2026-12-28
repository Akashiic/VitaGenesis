package com.akashiic.vitagenesis.selftest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.DamageSource;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.ForgeDirection;

import com.akashiic.vitagenesis.StructureConfig;
import com.akashiic.vitagenesis.end.EndGeneration;
import com.akashiic.vitagenesis.end.EndLight;
import com.akashiic.vitagenesis.feature.CaveFeatures;
import com.akashiic.vitagenesis.structure.StructureKind;
import com.akashiic.vitagenesis.structure.Structures;

import cpw.mods.fml.common.FMLCommonHandler;

/**
 * The end cities, on whichever End there is: with the outer islands of Et Futurum, or of VitaGenesis. The second run on
 * the same world reads them back, and then takes the elytra.
 */
public final class EndTest {

    private static final int END = 1;
    private static final int RADIUS = 9;
    private static final int CITIES = 12;
    private static final int TICKS = 300;
    private static final String SHULKER = "etfuturum.shulker";
    private static final String ELYTRA = "etfuturum:elytra";
    private static final String END_ROD = "etfuturum:end_rod";
    private static final String BANNER = "etfuturum:banner";
    private static final int MAGENTA = 2;
    private static final String DRAGON_HEAD = "etfuturum:dragon_head";

    private final StructureTest.Report report;
    private final WorldServer world;
    private final CaveFeatures caves;

    EndTest(StructureTest.Report report) {
        this.report = report;
        this.world = MinecraftServer.getServer()
            .worldServerForDimension(END);
        this.caves = new CaveFeatures(this.world.getSeed());
    }

    void run() {
        if (!Structures.enabled(StructureKind.END_CITY)) {
            this.report.check(false, "end cities are on");
            return;
        }
        this.report.line(
            "generator: " + this.world.theChunkProviderServer.currentChunkProvider.getClass()
                .getName());
        int[] near = this.locate(0, 0);
        if (near == null) {
            this.report.check(false, "an end city is found: is there an End with outer islands?");
            return;
        }
        this.report.check(
            Math.hypot(near[0], near[2]) > 1000,
            "the nearest city is on the outer islands: " + near[0] + " " + near[2]);
        new StructureTest(this.report).runEnd(this.world, this.caves);
        this.missingLoot();
        this.old(near);
        this.ship();
    }

    private int[] locate(int x, int z) {
        return Structures.locate(this.world, this.caves, StructureKind.END_CITY, x, z, 12);
    }

    private void missingLoot() {
        this.report.line(
            "loot of end_city_treasure without: " + Structures.missingLoot(this.world, "chests/end_city_treasure"));
    }

    /** A city never touches a chunk that is older than it. */
    private void old(int[] near) {
        int[] at = this.locate(-near[0], -near[2]);
        if (at == null) return;
        if (this.world.theChunkProviderServer.chunkExists(at[0] >> 4, at[2] >> 4)) return;
        StructureConfig.endCities = false;
        this.world.theChunkProviderServer.loadChunk(at[0] >> 4, at[2] >> 4);
        StructureConfig.endCities = true;
        int[] now = this.locate(at[0], at[2]);
        this.report.check(
            now == null || now[0] != at[0] || now[2] != at[2],
            "no city where a chunk was already, at " + at[0] + " " + at[2]);
    }

    private void ship() {
        int[] at = withShip(this.world, this.caves);
        this.report.check(at != null, "a city has a ship");
        if (at == null) return;
        this.report.line("ship of the city at " + at[0] + " " + at[1] + " " + at[2]);
        this.contents(at);
    }

    /** The first city with a ship among those around the middle of the End, with its chunks loaded, or null. */
    public static int[] withShip(WorldServer world, CaveFeatures caves) {
        for (int i = 0; i < CITIES; i++) {
            double angle = i * Math.PI * 2.0D / CITIES;
            int[] at = Structures.locate(
                world,
                caves,
                StructureKind.END_CITY,
                (int) (3000 * Math.cos(angle)),
                (int) (3000 * Math.sin(angle)),
                12);
            if (at == null) continue;
            SelfTest.load(world, new int[] { at[0] >> 4, at[2] >> 4 }, RADIUS);
            if (!entities(world, at, EntityItemFrame.class).isEmpty()) return at;
        }
        return null;
    }

    private void contents(int[] at) {
        // the light of new chunks comes after the tick of the world, some chunks at a time
        for (int i = 0; i < TICKS; i++) {
            // Opis wants both
            FMLCommonHandler.instance()
                .onPreWorldTick(this.world);
            FMLCommonHandler.instance()
                .onPostWorldTick(this.world);
        }
        Map<String, Integer> blocks = new TreeMap<>();
        int rods = 0;
        int magenta = 0;
        int dark = 0;
        int waiting = 0;
        for (int cx = (at[0] >> 4) - RADIUS; cx <= (at[0] >> 4) + RADIUS; cx++)
            for (int cz = (at[2] >> 4) - RADIUS; cz <= (at[2] >> 4) + RADIUS; cz++) for (int i = 0; i < 65536; i++) {
                int x = (cx << 4) + (i & 15);
                int z = (cz << 4) + (i >> 4 & 15);
                int y = i >> 8;
                Block b = this.world.getBlock(x, y, z);
                if (b == Blocks.air || b == Blocks.end_stone) continue;
                String name = Block.blockRegistry.getNameForObject(b);
                blocks.merge(name, 1, Integer::sum);
                if (name.equals(BANNER)) {
                    NBTTagCompound tag = new NBTTagCompound();
                    this.world.getTileEntity(x, y, z)
                        .writeToNBT(tag);
                    if (tag.getInteger("Base") == MAGENTA && tag.getTagList("Patterns", 10)
                        .tagCount() == 2) magenta++;
                }
                if (!name.equals(END_ROD)) continue;
                rods++;
                if (EndLight.isDark(this.world.getChunkFromChunkCoords(cx, cz))) waiting++;
                else if (this.world.getSavedLightValue(EnumSkyBlock.Block, x, y, z) < 14) dark++;
            }
        this.report.line("blocks of the city: " + blocks);
        this.report.check(blocks.containsKey(DRAGON_HEAD), "the ship has a dragon head");
        this.report.check(
            magenta > 0 && magenta == blocks.getOrDefault(BANNER, 0),
            "magenta banners with their two patterns: " + magenta);
        String light = "end rods: " + rods
            + ", without light: "
            + dark
            + ", at the edge of the loaded chunks: "
            + waiting;
        if (EndGeneration.isActive()) this.report.check(dark == 0 && waiting < rods, light);
        else this.report.line(light);
        List<Entity> shulkers = this.shulkers(at);
        this.report.check(shulkers.size() > 3, "shulkers: " + shulkers.size());
        Map<Integer, String> before = places(shulkers);
        for (int i = 0; i < TICKS; i++) this.world.updateEntities();
        List<Entity> after = this.shulkers(at);
        int moved = 0;
        for (Map.Entry<Integer, String> e : places(after).entrySet()) {
            String from = before.get(e.getKey());
            if (e.getValue()
                .equals(from)) continue;
            moved++;
            // the game sends away the ones in a gap with no room to open, too
            if (this.canStay(from)) this.report
                .check(false, "shulker went from " + from + " to " + e.getValue() + ", but could have stayed");
        }
        this.report.check(
            after.size() == shulkers.size(),
            "shulkers after " + TICKS + " ticks: " + after.size() + ", " + moved + " of them moved");
        List<Entity> frames = entities(this.world, at, EntityItemFrame.class);
        this.report.check(frames.size() == 1, "item frames that still hang: " + frames.size());
        if (frames.isEmpty()) return;
        EntityItemFrame frame = (EntityItemFrame) frames.get(0);
        ItemStack held = frame.getDisplayedItem();
        String name = held == null ? "nothing" : Item.itemRegistry.getNameForObject(held.getItem());
        this.report.check(
            name.equals(ELYTRA) && frame.onValidSurface(),
            "the frame of the ship has " + name + " at " + frame.posX + " " + frame.posY + " " + frame.posZ);
        this.report.line("frame read back from the disk: " + (frame.ticksExisted > TICKS || this.saved(frame)));
        if (!this.saved(frame)) {
            frame.getEntityData()
                .setBoolean("selftest", true);
            return;
        }
        frame.attackEntityFrom(DamageSource.generic, 1.0F);
        boolean dropped = false;
        for (Entity e : entities(this.world, at, EntityItem.class)) dropped |= ELYTRA.equals(
            Item.itemRegistry.getNameForObject(
                ((EntityItem) e).getEntityItem()
                    .getItem()));
        this.report.check(dropped && frame.getDisplayedItem() == null, "a hit takes the elytra out of the frame");
    }

    /** Whether the game would leave a shulker there: a solid side to sit on, and room to open on the other side. */
    private boolean canStay(String place) {
        String[] at = place.split(" ");
        int x = (int) Math.floor(Double.parseDouble(at[0]));
        int y = (int) Math.floor(Double.parseDouble(at[1]));
        int z = (int) Math.floor(Double.parseDouble(at[2]));
        for (ForgeDirection d : ForgeDirection.VALID_DIRECTIONS)
            if (this.world.isSideSolid(x + d.offsetX, y + d.offsetY, z + d.offsetZ, d.getOpposite())
                && !this.world.getBlock(x - d.offsetX, y - d.offsetY, z - d.offsetZ)
                    .isNormalCube())
                return true;
        return false;
    }

    private boolean saved(EntityItemFrame frame) {
        return frame.getEntityData()
            .getBoolean("selftest");
    }

    private static Map<Integer, String> places(List<Entity> entities) {
        Map<Integer, String> places = new TreeMap<>();
        for (Entity e : entities) places.put(e.getEntityId(), e.posX + " " + e.posY + " " + e.posZ);
        return places;
    }

    private List<Entity> shulkers(int[] at) {
        List<Entity> found = entities(this.world, at, Entity.class);
        found.removeIf(e -> !SHULKER.equals(EntityList.getEntityString(e)));
        return found;
    }

    private static List<Entity> entities(WorldServer world, int[] at, Class<? extends Entity> type) {
        List<Entity> found = new ArrayList<>();
        for (int cx = (at[0] >> 4) - RADIUS; cx <= (at[0] >> 4) + RADIUS; cx++)
            for (int cz = (at[2] >> 4) - RADIUS; cz <= (at[2] >> 4) + RADIUS; cz++) {
                Chunk chunk = world.getChunkFromChunkCoords(cx, cz);
                for (List<?> list : chunk.entityLists)
                    for (Object o : list) if (type.isInstance(o) && !((Entity) o).isDead) found.add((Entity) o);
            }
        return found;
    }
}
