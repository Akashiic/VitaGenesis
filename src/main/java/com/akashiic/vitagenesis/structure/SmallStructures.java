package com.akashiic.vitagenesis.structure;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.Chunk;

import com.akashiic.vitagenesis.noise.LegacyRandom;

/** The structures that never leave their chunk: they are placed from the terrain of that chunk alone. */
final class SmallStructures {

    private static final int TREASURE_AT = 9;
    private static final int FOSSILS = 14;
    /** What is open below it is lava. */
    static final int LAVA_SEA = 32;
    private static final int FOSSIL_MIN_Y = LAVA_SEA;
    private static final int FOSSIL_MAX_Y = 125;

    private SmallStructures() {}

    /** One chest under the sand of a beach ({@code BuriedTreasurePieces}). */
    static Piece treasure(Chunk chunk) {
        for (int y = floor(chunk, TREASURE_AT, TREASURE_AT); y > 1; y--) {
            Piece chest = treasure(
                chunk.xPosition,
                chunk.zPosition,
                y,
                chunk.getBlock(TREASURE_AT, y - 1, TREASURE_AT));
            if (chest != null) return chest;
        }
        return null;
    }

    /** The same among the features of the chunk. */
    static Piece treasure(DecorationLevel level, int chunkX, int chunkZ) {
        int x = (chunkX << 4) + TREASURE_AT;
        int z = (chunkZ << 4) + TREASURE_AT;
        for (int y = level.floor(x, z); y > level.area.minY; y--) {
            Piece chest = treasure(chunkX, chunkZ, y, level.block(x, y - 1, z));
            if (chest != null) return chest;
        }
        return null;
    }

    private static Piece treasure(int chunkX, int chunkZ, int y, Block below) {
        if (below != Blocks.stone && below != Blocks.sandstone) return null;
        return new Treasure(
            (chunkX << 4) + TREASURE_AT,
            y,
            (chunkZ << 4) + TREASURE_AT,
            below == Blocks.stone ? "stone" : "sandstone");
    }

    /**
     * A fossil of a Nether whose terrain is that of 26.4 ({@code NetherFossilStructure}), before its biome is asked.
     */
    static TemplatePiece fossil(GameData data, long seed, int chunkX, int chunkZ, NetherTerrain terrain) {
        LegacyRandom random = new LegacyRandom(0L);
        random.setLargeFeatureSeed(seed, chunkX, chunkZ);
        int x = (chunkX << 4) + random.nextInt(16);
        int z = (chunkZ << 4) + random.nextInt(16);
        int y = FOSSIL_MIN_Y + random.nextInt(FOSSIL_MAX_Y - FOSSIL_MIN_Y + 1);
        boolean[] solid = new boolean[FOSSIL_MAX_Y + 3];
        terrain.column(x, z, solid);
        while (y > FOSSIL_MIN_Y) {
            y--;
            if (!solid[y + 1] && solid[y]) break;
        }
        if (y <= FOSSIL_MIN_Y) return null;
        Template.Settings settings = TemplatePiece.settings(Rotation.random(random), Mirror.NONE);
        settings.ignoreAir = true;
        return new Fossil(data, "nether_fossils/fossil_" + (1 + random.nextInt(FOSSILS)), x, y, z, settings, seed);
    }

    /**
     * The bones of a giant ({@code NetherFossilPieces}) in the terrain of 1.7.10, moved to the middle of the chunk as
     * far as it has to be to
     * stay
     * inside.
     *
     * @param anywhere false: only on soul sand
     */
    static Piece fossil(GameData data, Chunk chunk, boolean anywhere, long seed) {
        Random random = StructureGrid.random(seed, chunk.xPosition, chunk.zPosition);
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
        return new Fossil(data, name, x, y, z, settings, seed);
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

        private final long seed;

        Fossil(GameData data, String name, int x, int y, int z, Template.Settings settings, long seed) {
            super(data, name, x, y, z, settings);
            this.seed = seed;
        }

        /** The bones, and in half of them a dried ghast. */
        @Override
        void place(StructureLevel level, int[] reference, Random unused) {
            super.place(level, reference, unused);
            Box b = this.box;
            int spanX = b.maxX - b.minX + 1;
            int spanZ = b.maxZ - b.minZ + 1;
            Random random = new LegacyRandom(
                new LegacyRandom(this.seed).forkPositional()
                    .seedAt(b.minX + spanX / 2, b.minY + b.spanY() / 2, b.minZ + spanZ / 2));
            if (random.nextFloat() >= 0.5F) return;
            int gx = b.minX + random.nextInt(spanX);
            int gz = b.minZ + random.nextInt(spanZ);
            if (!level.contains(gx, b.minY, gz) || !level.isBlock(gx, b.minY, gz, "air")) return;
            ModernState ghast = ModernState.parse("dried_ghast")
                .with("facing", "north")
                .rotate(Rotation.random(random));
            level.set(gx, b.minY, gz, ghast, null);
        }

        @Override
        void marker(StructureLevel level, String marker, int x, int y, int z) {}
    }
}
