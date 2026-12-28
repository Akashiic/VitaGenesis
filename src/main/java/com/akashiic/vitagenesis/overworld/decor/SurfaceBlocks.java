package com.akashiic.vitagenesis.overworld.decor;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;

import com.akashiic.vitagenesis.VitaGenesis;
import com.akashiic.vitagenesis.overworld.feature.State;
import com.akashiic.vitagenesis.overworld.feature.StateList;
import com.akashiic.vitagenesis.structure.BuriedLoot;
import com.akashiic.vitagenesis.structure.LegacyBlocks;
import com.akashiic.vitagenesis.structure.LegacyBlocks.Legacy;

/**
 * The blocks of 1.7.10 and Et Futurum for the states that the features of the surface know, and the other way round.
 */
public final class SurfaceBlocks {

    /** Bit of leaves that wait for a check whether they decay. */
    private static final int DECAY = 8;

    private static final State CUBE = State.of("foreign");
    private static final State OPEN = State.of("foreign_open");

    private static final LegacyBlocks LEGACY = new LegacyBlocks(name -> Block.blockRegistry.containsKey(name));
    private static final Map<Block, State[]> STATES = new IdentityHashMap<>();
    /** Null without the block. */
    static Block beeNest;
    static Block creakingHeart;
    static Block suspiciousSand;
    /** By the number of the state; null where it was not asked for yet. */
    private static Placed[] placed = new Placed[0];

    /** What stands for a state. */
    static final class Placed {

        /** Null if there is nothing like it: the place stays as it is. */
        final Block block;
        final int meta;
        /** Whether the block is not water itself, but holds some. */
        final boolean inWater;

        private Placed(State state) {
            Legacy legacy = LEGACY.get(state.toString());
            this.block = legacy == null ? null : Block.getBlockFromName(legacy.name);
            this.meta = legacy == null ? 0 : legacy.meta;
            this.inWater = state.hasProperty("waterlogged") && state.get("waterlogged")
                .equals("true");
        }
    }

    private SurfaceBlocks() {}

    /** After all blocks are registered. */
    public static void resolve() {
        STATES.clear();
        placed = new Placed[0];
        beeNest = placed(State.of("bee_nest")).block;
        creakingHeart = placed(State.of("creaking_heart")).block;
        suspiciousSand = BuriedLoot.suspiciousSand();
        LegacyBlocks best = new LegacyBlocks(name -> true);
        List<State> all = StateList.all();
        TreeSet<String> missing = new TreeSet<>();
        TreeSet<String> replaced = new TreeSet<>();
        // a block that also stands for another one is itself when it is read
        for (int pass = 0; pass < 2; pass++) {
            for (State state : all) {
                if (state == CUBE || state == OPEN) continue;
                Placed found = placed(state);
                if (found.block == null) {
                    missing.add(state.kind.name);
                    continue;
                }
                boolean itself = best.get(state.toString()).name
                    .equals(Block.blockRegistry.getNameForObject(found.block));
                if (!itself) replaced.add(state.kind.name);
                if (itself == (pass == 0)) read(found.block, found.meta, state);
            }
        }
        State[] water = STATES.get(Blocks.water);
        STATES.put(Blocks.flowing_water, water);
        STATES.put(Blocks.flowing_lava, STATES.get(Blocks.lava));
        read(Blocks.dirt, 1, State.of("coarse_dirt"));
        for (int meta = 0; meta < 16; meta++) read(Blocks.pumpkin, meta, State.of("pumpkin"));
        read(Blocks.tallgrass, 0, State.of("dead_bush"));
        for (Map.Entry<Block, State[]> entry : STATES.entrySet()) {
            if (entry.getKey()
                .getMaterial() != Material.leaves) continue;
            State[] states = entry.getValue();
            for (int meta = 0; meta < DECAY; meta++)
                if (states[meta | DECAY] == null) states[meta | DECAY] = states[meta];
        }
        if (!missing.isEmpty() || !replaced.isEmpty()) {
            VitaGenesis.LOG
                .warn("Trees and plants of the new surface: no block for {}, others in place of {}", missing, replaced);
        }
    }

    private static void read(Block block, int meta, State state) {
        State[] states = STATES.computeIfAbsent(block, key -> new State[16]);
        if (states[meta] == null) states[meta] = state;
    }

    static Placed placed(State state) {
        if (state.id >= placed.length) placed = Arrays.copyOf(placed, Math.max(state.id + 1, placed.length * 2));
        Placed found = placed[state.id];
        return found == null ? placed[state.id] = new Placed(state) : found;
    }

    /** What the features see in a block; those that they do not know stay where they are. */
    static State state(Block block, int meta) {
        State[] states = STATES.get(block);
        State state = states == null ? null : states[meta & 15];
        if (state != null) return state;
        if (block.getMaterial() == Material.air) return State.AIR;
        return block.isOpaqueCube() ? CUBE : OPEN;
    }

    static boolean isForeign(Block block, int meta) {
        State state = state(block, meta);
        return state == CUBE || state == OPEN;
    }
}
