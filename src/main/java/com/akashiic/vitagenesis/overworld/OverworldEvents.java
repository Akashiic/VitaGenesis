package com.akashiic.vitagenesis.overworld;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.OreGenEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;

import com.akashiic.vitagenesis.CaveConfig;
import com.akashiic.vitagenesis.FeatureConfig;
import com.akashiic.vitagenesis.OverworldConfig;
import com.akashiic.vitagenesis.VitaGenesis;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Keeps the lakes, the dungeons and the ores of 1.7.10 out of the ground of 26.4, which has its own. What another mod
 * has turned down before stays away in its new form as well: that mod has its own ores or lakes, or wants none.
 */
public final class OverworldEvents {

    private static final String LAKES = "LAVA";
    private static final String DUNGEONS = "DUNGEON";
    private static final String SPRINGS = "SPRINGS";

    /** The ores of 1.7.10. No EnumSet: other mods add types while the game runs. */
    private static final Set<OreGenEvent.GenerateMinable.EventType> ORES = new HashSet<>(
        Arrays.asList(
            OreGenEvent.GenerateMinable.EventType.COAL,
            OreGenEvent.GenerateMinable.EventType.DIAMOND,
            OreGenEvent.GenerateMinable.EventType.DIRT,
            OreGenEvent.GenerateMinable.EventType.GOLD,
            OreGenEvent.GenerateMinable.EventType.GRAVEL,
            OreGenEvent.GenerateMinable.EventType.IRON,
            OreGenEvent.GenerateMinable.EventType.LAPIS,
            OreGenEvent.GenerateMinable.EventType.REDSTONE));

    /**
     * How often other mods were asked about something, and how often they turned it down. One that does not want it in
     * a
     * few places, such as those where it builds, has nothing against it elsewhere.
     */
    private static final Map<String, int[]> ANSWERS = new HashMap<>();

    private OverworldEvents() {}

    static void register() {
        OverworldEvents events = new OverworldEvents();
        MinecraftForge.TERRAIN_GEN_BUS.register(events);
        MinecraftForge.ORE_GEN_BUS.register(events);
    }

    public static boolean mayHaveLavaLakes() {
        return !isDenied(LAKES);
    }

    public static boolean mayHaveMonsterRooms() {
        return !isDenied(DUNGEONS);
    }

    public static boolean mayHaveSprings() {
        return !isDenied(SPRINGS);
    }

    /** @param ore a name of {@link OreGenEvent.GenerateMinable.EventType}, or of an ore that 1.7.10 does not have */
    public static boolean mayHave(String ore) {
        return !isDenied(ore);
    }

    private static boolean isDenied(String what) {
        int[] answers = ANSWERS.get(what);
        return answers != null && answers[1] * 2 > answers[0];
    }

    private static void deny(Event event, String what) {
        int[] answers = ANSWERS.computeIfAbsent(what, w -> new int[2]);
        answers[0]++;
        if (event.getResult() == Event.Result.DENY && ++answers[1] == 1) {
            VitaGenesis.LOG.info(
                "Another mod turns down {}: if it does so for most chunks, the ground of 26.4 does without it too",
                what);
        }
        event.setResult(Event.Result.DENY);
    }

    private static boolean isNew(World world, int chunkX, int chunkZ) {
        OverworldGenerator generator = OverworldGeneration.generator(world);
        return generator != null && !generator.isOld(chunkX, chunkZ);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPopulate(PopulateChunkEvent.Populate event) {
        if (!CaveConfig.enabled || !isNew(event.world, event.chunkX, event.chunkZ)) return;
        // Not a switch: its table is made once, and mods such as Forestry add types later on, which it would fail on.
        if (event.type == PopulateChunkEvent.Populate.EventType.LAKE) {
            // there are none any more
            event.setResult(Event.Result.DENY);
        } else if (event.type == PopulateChunkEvent.Populate.EventType.LAVA) {
            deny(event, LAKES);
        } else if (event.type == PopulateChunkEvent.Populate.EventType.DUNGEON && FeatureConfig.monsterRooms) {
            deny(event, DUNGEONS);
        }
    }

    /** The springs, which 1.7.10 calls lakes here. This event has the position of a block. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDecorate(DecorateBiomeEvent.Decorate event) {
        if (event.type != DecorateBiomeEvent.Decorate.EventType.LAKE || !CaveConfig.enabled
            || !FeatureConfig.springs
            || !isNew(event.world, event.chunkX >> 4, event.chunkZ >> 4)) return;
        deny(event, SPRINGS);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onOre(OreGenEvent.GenerateMinable event) {
        if (OverworldConfig.oldOres || !isNew(event.world, event.worldX >> 4, event.worldZ >> 4)) return;
        if (ORES.contains(event.type)) deny(event, event.type.name());
    }
}
