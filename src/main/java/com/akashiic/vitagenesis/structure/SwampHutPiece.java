package com.akashiic.vitagenesis.structure;

import java.util.Collections;
import java.util.Map;
import java.util.Random;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.gen.structure.StructureComponent;

/** The hut of a witch and its cat ({@code SwampHutPiece}). */
final class SwampHutPiece extends TemplePiece {

    /** Up to where only witches appear in it; 5 in 1.7.10. */
    static final int HEIGHT = 7;
    private static final ModernState SPRUCE_PLANKS = state("spruce_planks");
    private static final ModernState OAK_LOG = state("oak_log");
    private static final ModernState OAK_FENCE = state("oak_fence");
    private static final ModernState POTTED_RED_MUSHROOM = state("potted_red_mushroom");
    private static final ModernState CRAFTING_TABLE = state("crafting_table");
    private static final ModernState CAULDRON = state("cauldron");
    private static final String WITCH = "Witch";
    private static final Map<String, Object> CAT = Collections.singletonMap("id", "minecraft:cat");

    SwampHutPiece(StructureComponent old, NBTTagCompound data) {
        super(old, data);
    }

    @Override
    void draw(Random random) {
        this.fill(SPRUCE_PLANKS, 1, 1, 1, 5, 1, 7);
        this.fill(SPRUCE_PLANKS, 1, 4, 2, 5, 4, 7);
        this.fill(SPRUCE_PLANKS, 2, 1, 0, 4, 1, 0);
        this.fill(SPRUCE_PLANKS, 2, 2, 2, 3, 3, 2);
        this.fill(SPRUCE_PLANKS, 1, 2, 3, 1, 3, 6);
        this.fill(SPRUCE_PLANKS, 5, 2, 3, 5, 3, 6);
        this.fill(SPRUCE_PLANKS, 2, 2, 7, 4, 3, 7);
        this.fill(OAK_LOG, 1, 0, 2, 1, 3, 2);
        this.fill(OAK_LOG, 5, 0, 2, 5, 3, 2);
        this.fill(OAK_LOG, 1, 0, 7, 1, 3, 7);
        this.fill(OAK_LOG, 5, 0, 7, 5, 3, 7);
        this.set(OAK_FENCE, 2, 3, 2);
        this.set(OAK_FENCE, 3, 3, 7);
        this.set(AIR, 1, 3, 4);
        this.set(AIR, 5, 3, 4);
        this.set(AIR, 5, 3, 5);
        this.set(POTTED_RED_MUSHROOM, 1, 3, 5);
        this.set(CRAFTING_TABLE, 3, 2, 6);
        this.set(CAULDRON, 4, 2, 6);
        this.set(OAK_FENCE, 1, 2, 1);
        this.set(OAK_FENCE, 5, 2, 1);
        this.fill(this.facing("spruce_stairs", Dir.NORTH), 0, 4, 1, 6, 4, 1);
        this.fill(this.facing("spruce_stairs", Dir.EAST), 0, 4, 2, 0, 4, 7);
        this.fill(this.facing("spruce_stairs", Dir.WEST), 6, 4, 2, 6, 4, 7);
        this.fill(this.facing("spruce_stairs", Dir.SOUTH), 0, 4, 8, 6, 4, 8);
        for (int z = 2; z <= 7; z += 5) {
            for (int x = 1; x <= 5; x += 4) {
                this.column(OAK_LOG, x, -1, z);
            }
        }
        if (this.has(WITCH) || !this.isHere(2, 2, 5)) return;
        this.inhabit(new EntityWitch(this.level.world()));
        this.inhabit(this.level.writer.entity(this.level.world(), 0, 0, 0, 0.0F, CAT));
        this.once(WITCH, true);
    }

    /** @param entity null without the mod that has it */
    private void inhabit(Entity entity) {
        if (!(entity instanceof EntityLiving)) return;
        EntityLiving living = (EntityLiving) entity;
        living.setLocationAndAngles(this.x(2, 5) + 0.5D, this.y(2), this.z(2, 5) + 0.5D, 0.0F, 0.0F);
        living.onSpawnWithEgg(null);
        living.func_110163_bv(); // stays
        this.spawn(living);
    }
}
