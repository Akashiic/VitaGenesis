package com.akashiic.netherbench;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import net.minecraft.launchwrapper.IClassTransformer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Times the three calls that make a chunk through {@link Probe}. Wrapping the chunk provider instead would hide its
 * class from the mods that look at it (Mekanism skips the Nether that way). -Dnetherbench.dump=true writes the classes
 * as they were found, to see why a call was not hooked.
 */
public final class ProbeTransformer implements IClassTransformer {

    private static final String PROBE = "com/akashiic/netherbench/Probe";
    private static final String PROVIDER = "net/minecraft/world/chunk/IChunkProvider";
    private static final String SERVER = "net/minecraft/world/gen/ChunkProviderServer";
    private static final String GENERATOR = "cpw/mods/fml/common/IWorldGenerator";
    /** Of GameRegistry.generateWorld, and of what DragonAPI calls in its place. */
    private static final String GENERATE_WORLD = "(IILnet/minecraft/world/World;L" + PROVIDER + ";L" + PROVIDER + ";)V";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null) return null;
        boolean server = transformedName.equals("net.minecraft.world.gen.ChunkProviderServer");
        // the registry, and the mods that run the generators in its place (DragonAPI, Akashic ATM Family)
        if (!server && (transformedName.startsWith("com.akashiic.netherbench.") || !mentions(bytes, GENERATOR))) {
            return bytes;
        }
        if (Boolean.getBoolean("netherbench.dump")) dump(transformedName, bytes);
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        int hooks = 0;
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) insn;
                if (server ? this.hookServer(method, call) : this.hookGenerator(call)) hooks++;
            }
        }
        if (hooks == 0 && !server) return bytes;
        System.out.println("[netherbench] " + transformedName + ": " + hooks + " calls hooked");
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static boolean mentions(byte[] bytes, String text) {
        byte[] name = text.getBytes(StandardCharsets.US_ASCII);
        search: for (int i = 0; i <= bytes.length - name.length; i++) {
            for (int j = 0; j < name.length; j++) if (bytes[i + j] != name[j]) continue search;
            return true;
        }
        return false;
    }

    private static void dump(String name, byte[] bytes) {
        try {
            Files.write(Paths.get(name + ".class"), bytes);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** All in instance methods of ChunkProviderServer: "this" tells the dimension. */
    private boolean hookServer(MethodNode method, MethodInsnNode call) {
        if ((method.access & Opcodes.ACC_STATIC) != 0) return false;
        boolean provider = call.owner.equals(PROVIDER);
        if (provider && (call.name.equals("func_73154_d") || call.name.equals("provideChunk"))) {
            this.replace(
                method,
                call,
                "provide",
                "(L" + PROVIDER + ";IIL" + SERVER + ";)Lnet/minecraft/world/chunk/Chunk;");
            return true;
        }
        if (provider && (call.name.equals("func_73153_a") || call.name.equals("populate"))) {
            this.replace(method, call, "populate", "(L" + PROVIDER + ";L" + PROVIDER + ";IIL" + SERVER + ";)V");
            return true;
        }
        if (call.getOpcode() == Opcodes.INVOKESTATIC && call.desc.equals(GENERATE_WORLD)
            && method.desc.equals("(L" + PROVIDER + ";II)V")) {
            // left as it is, between two calls: Galacticraft's mixin looks for it
            InsnList before = new InsnList();
            before.add(new VarInsnNode(Opcodes.ALOAD, 0));
            before.add(new VarInsnNode(Opcodes.ILOAD, 2));
            before.add(new VarInsnNode(Opcodes.ILOAD, 3));
            before.add(new MethodInsnNode(Opcodes.INVOKESTATIC, PROBE, "beginMods", "(L" + SERVER + ";II)V", false));
            method.instructions.insertBefore(call, before);
            method.instructions.insert(call, new MethodInsnNode(Opcodes.INVOKESTATIC, PROBE, "endMods", "()V", false));
            return true;
        }
        return false;
    }

    private void replace(MethodNode method, MethodInsnNode call, String target, String desc) {
        method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, PROBE, target, desc, false));
    }

    private boolean hookGenerator(MethodInsnNode call) {
        if (!call.owner.equals(GENERATOR) || !call.name.equals("generate")) return false;
        call.setOpcode(Opcodes.INVOKESTATIC);
        call.owner = PROBE;
        call.itf = false;
        call.name = "generator";
        call.desc = "(L" + GENERATOR + ";" + call.desc.substring(1);
        return true;
    }
}
