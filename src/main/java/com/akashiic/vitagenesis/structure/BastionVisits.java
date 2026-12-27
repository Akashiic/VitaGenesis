package com.akashiic.vitagenesis.structure;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryLargeChest;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.MathHelper;
import net.minecraftforge.event.entity.player.PlayerOpenContainerEvent;

import com.akashiic.vitagenesis.VitaGenesis;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.ReflectionHelper;

/** Gives the advancements of Et Futurum for finding a bastion remnant and opening one of its chests. */
public final class BastionVisits {

    private static final String API = "ganymedes01.etfuturum.api.AdvancementAPI";
    /** The game looks where a player is once a second. */
    private static final int INTERVAL = 20;

    private Method award;

    private BastionVisits(Method award) {
        this.award = award;
    }

    /** @return null if the installed Et Futurum has no advancements for it */
    public static BastionVisits create() {
        try {
            return new BastionVisits(
                Class.forName(API)
                    .getMethod("award", EntityPlayer.class, String.class));
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent event) {
        EntityPlayer player = event.player;
        if (event.phase != TickEvent.Phase.END || !(player instanceof EntityPlayerMP)
            || player.ticksExisted % INTERVAL != 0) return;
        if (Structures.inside(
            player.worldObj,
            StructureKind.BASTION,
            MathHelper.floor_double(player.posX),
            MathHelper.floor_double(player.posY),
            MathHelper.floor_double(player.posZ))) this.award(player, "find_bastion");
    }

    /** Posted every tick for as long as the chest is open. */
    @SubscribeEvent
    public void opened(PlayerOpenContainerEvent event) {
        if (!(event.entityPlayer instanceof EntityPlayerMP)
            || !(event.entityPlayer.openContainer instanceof ContainerChest)) return;
        IInventory inventory = ((ContainerChest) event.entityPlayer.openContainer).getLowerChestInventory();
        // both halves are in the bastion
        if (inventory instanceof InventoryLargeChest) inventory = ReflectionHelper
            .getPrivateValue(InventoryLargeChest.class, (InventoryLargeChest) inventory, "upperChest", "field_70477_b");
        if (!(inventory instanceof TileEntityChest)) return;
        TileEntityChest chest = (TileEntityChest) inventory;
        if (Structures.inside(chest.getWorldObj(), StructureKind.BASTION, chest.xCoord, chest.yCoord, chest.zCoord))
            this.award(event.entityPlayer, "loot_bastion");
    }

    private void award(EntityPlayer player, String name) {
        if (this.award == null) return;
        try {
            this.award.invoke(null, player, name);
        } catch (IllegalAccessException | InvocationTargetException e) {
            this.award = null;
            VitaGenesis.LOG.warn("No advancements for bastion remnants", e);
        }
    }
}
