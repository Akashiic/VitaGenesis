package com.akashiic.vitagenesis.structure;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.Chunk;

/** The structures that never leave their chunk: they are placed from the terrain of that chunk alone. */
final class SmallStructures {

    private static final int TREASURE_AT = 9;
    private static final int FOSSILS = 14;
    private static final int FOSSIL_MIN_Y = 32;
    private static final int FOSSIL_MAX_Y = 125;
    private static final String[] SIDES = { "north", "east", "south", "west" };

    private SmallStructures() {}

    /** One chest under the sand of a beach ({@code BuriedTreasurePieces}). */
    static Piece treasure(Chunk chunk) {
        int y = floor(chunk, TREASURE_AT, TREASURE_AT);
        for (; y > 1; y--) {
            Block below = chunk.getBlock(TREASURE_AT, y - 1, TREASURE_AT);
            if (below == Blocks.stone || below == Blocks.sandstone) return new Treasure(
                (chunk.xPosition << 4) + TREASURE_AT,
                y,
                (chunk.zPosition << 4) + TREASURE_AT,
                below == Blocks.stone ? "stone" : "sandstone");
        }
        return null;
    }

    /**
     * The bones of a giant ({@code NetherFossilPieces}), moved to the middle of the chunk as far as it has to be to
     * stay
     * inside.
     *
     * @param anywhere false: only on soul sand
     */
    static Piece fossil(GameData data, Chunk chunk, boolean anywhere, Random random) {
        int lx = random.nextInt(16);
        int lz = random.nextInt(16);
        int y = FOSSIL_MIN_Y + random.nextInt(FOSSIL_MAX_Y - FOSSIL_MIN_Y + 1);
        while (y > FOSSIL_MIN_Y && !(chunk.getBlock(lx, y + 1, lz)
            .getMaterial() == Material.air && solid(chunk.getBlock(lx, y, lz)))) y--;
        if (y <= FOSSIL_MIN_Y || !anywhere && chunk.getBlock(lx, y, lz) != Blocks.soul_sand) return null;
        Template.Settings settings = TemplatePiece.settings(Rotation.random(random), Mirror.NONE);
        settings.ignoreAir = true;
        String name = "nether_fossils/fossil_" + (1 + random.nextInt(FOSSILS));
        int x = (chunk.xPosition << 4) + lx;
        int z = (chunk.zPosition << 4) + lz;
        Box box = data.template(name)
            .box(x, y, z, settings);
        Box room = Box.chunk(chunk.xPosition, chunk.zPosition, 0, 0);
        x += Math.max(0, room.minX - box.minX) - Math.max(0, box.maxX - room.maxX);
        z += Math.max(0, room.minZ - box.minZ) - Math.max(0, box.maxZ - room.maxZ);
        return new Fossil(data, name, x, y, z, settings);
    }

    private static boolean solid(Block block) {
        return block.getMaterial()
            .blocksMovement();
    }

    /** Y of the first position above the ground, fluids not counted. */
    static int floor(Chunk chunk, int lx, int lz) {
        int y = ChunkLevel.ground(chunk, lx, lz);
        while (y > 0 && (!solid(chunk.getBlock(lx, y - 1, lz)) || chunk.getBlock(lx, y - 1, lz)
            .getMaterial() == Material.ice)) y--;
        return y;
    }

    private static final class Treasure extends Piece {

        private final int x;
        private final int y;
        private final int z;
        private final ModernState stone;

        Treasure(int x, int y, int z, String stone) {
            super(new Box(x, y, z, x, y, z));
            this.x = x;
            this.y = y;
            this.z = z;
            this.stone = ModernState.parse(stone);
        }

        @Override
        void place(StructureLevel level, int[] reference, Random random) {
            ModernState sand = ModernState.parse("sand");
            for (Dir d : Dir.values()) {
                int px = this.x + d.dx;
                int py = this.y + d.dy;
                int pz = this.z + d.dz;
                if (!open(level, px, py, pz)) continue;
                level.set(px, py, pz, d != Dir.UP && open(level, px, py - 1, pz) ? this.stone : sand, null);
            }
            level.set(
                this.x,
                this.y,
                this.z,
                ModernState.parse("chest"),
                TemplatePiece.loot("minecraft:chests/buried_treasure"));
        }

        private static boolean open(StructureLevel level, int x, int y, int z) {
            return level.isBlock(x, y, z, "air") || level.isBlock(x, y, z, "water") || level.isBlock(x, y, z, "lava");
        }
    }

    private static final class Fossil extends TemplatePiece {

        Fossil(GameData data, String name, int x, int y, int z, Template.Settings settings) {
            super(data, name, x, y, z, settings);
        }

        @Override
        void place(StructureLevel level, int[] reference, Random random) {
            super.place(level, reference, random);
            if (random.nextFloat() >= 0.5F) return;
            int gx = this.box.minX + random.nextInt(this.box.maxX - this.box.minX + 1);
            int gz = this.box.minZ + random.nextInt(this.box.maxZ - this.box.minZ + 1);
            if (level.isBlock(gx, this.box.minY, gz, "air")) level.set(
                gx,
                this.box.minY,
                gz,
                ModernState.parse("dried_ghast")
                    .with("facing", SIDES[random.nextInt(SIDES.length)]),
                null);
        }

        @Override
        void marker(StructureLevel level, String marker, int x, int y, int z) {}
    }
}
