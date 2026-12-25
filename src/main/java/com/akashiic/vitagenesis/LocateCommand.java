package com.akashiic.vitagenesis;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.World;

import com.akashiic.vitagenesis.structure.StructureKind;
import com.akashiic.vitagenesis.structure.Structures;

/** {@code /vitagenesis locate <structure>}: the nearest structure of VitaGenesis, for operators. */
final class LocateCommand extends CommandBase {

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
        if (kind == null) throw new WrongUsageException(this.getCommandUsage(sender));
        World world = sender.getEntityWorld();
        int[] at = Structures.locate(
            world,
            this.generator.features(world.getSeed()),
            kind,
            sender.getPlayerCoordinates().posX,
            sender.getPlayerCoordinates().posZ,
            CELLS);
        sender.addChatMessage(
            new ChatComponentText(
                at == null ? "No " + kind.id + " found in this dimension"
                    : kind.id + ": " + at[0] + " " + at[1] + " " + at[2]));
    }
}
