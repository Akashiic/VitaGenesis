package com.akashiic.vitagenesis;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.World;
import net.minecraftforge.event.CommandEvent;

import com.akashiic.vitagenesis.structure.StructureKind;
import com.akashiic.vitagenesis.structure.Structures;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * {@code /vitagenesis locate <structure>}: the nearest structure of VitaGenesis, for operators. The {@code /locate} of
 * Et
 * Futurum finds them too, for those who may use it.
 */
public final class LocateCommand extends CommandBase {

    /** Cells of the grid of the structure in each direction. */
    private static final int CELLS = 8;

    private final VitaGenerator generator;

    LocateCommand(VitaGenerator generator) {
        this.generator = generator;
    }

    @Override
    public String getCommandName() {
        return "vitagenesis";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/vitagenesis locate <" + String.join("|", names()) + ">";
    }

    private static String[] names() {
        List<String> names = new ArrayList<>();
        for (StructureKind kind : StructureKind.values()) names.add(kind.id);
        names.addAll(Structures.oldIds());
        return names.toArray(new String[0]);
    }

    @Override
    public List addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, "locate");
        return args.length == 2 ? getListOfStringsMatchingLastWord(args, names()) : null;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        StructureKind kind = null;
        if (args.length == 2 && args[0].equals("locate"))
            for (StructureKind k : StructureKind.values()) if (k.id.equals(args[1])) kind = k;
        if (kind == null && args.length == 2 && args[0].equals("locate") && this.locateOld(sender, args[1])) return;
        if (kind == null) throw new WrongUsageException(this.getCommandUsage(sender));
        this.locate(sender, kind);
    }

    /** {@code /locate <structure>} and {@code /locate structure <structure>} for the structures that are made here. */
    @SubscribeEvent
    public void locate(CommandEvent event) {
        String[] args = event.parameters;
        if (!event.command.getCommandName()
            .equals("locate") || args.length == 0) return;
        String id = args[args.length == 2 && args[0].equals("structure") ? 1 : 0];
        if (id.startsWith("minecraft:")) id = id.substring("minecraft:".length());
        for (StructureKind kind : StructureKind.values())
            if (kind.id.equals(id) && Structures.isIn(event.sender.getEntityWorld(), kind)) {
                event.setCanceled(true);
                this.locate(event.sender, kind);
                return;
            }
        if (this.locateOld(event.sender, id)) event.setCanceled(true);
    }

    /** @return whether it is a structure of 1.7.10 in a world where VitaGenesis decides about their places */
    private boolean locateOld(ICommandSender sender, String id) {
        World world = sender.getEntityWorld();
        if (!Structures.oldIds()
            .contains(id) || !Structures.hasNewPlaces(world)) return false;
        answer(
            sender,
            id,
            Structures.locateOld(world, id, sender.getPlayerCoordinates().posX, sender.getPlayerCoordinates().posZ));
        return true;
    }

    private void locate(ICommandSender sender, StructureKind kind) {
        World world = sender.getEntityWorld();
        int[] at = Structures.locate(
            world,
            this.generator.features(world.getSeed()),
            kind,
            sender.getPlayerCoordinates().posX,
            sender.getPlayerCoordinates().posZ,
            CELLS);
        answer(sender, kind.id, at);
    }

    private static void answer(ICommandSender sender, String id, int[] at) {
        sender.addChatMessage(
            new ChatComponentText(
                at == null ? "No " + id + " found in this dimension" : id + ": " + at[0] + " " + at[1] + " " + at[2]));
    }
}
