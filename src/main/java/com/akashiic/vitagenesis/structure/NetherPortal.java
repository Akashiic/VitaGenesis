package com.akashiic.vitagenesis.structure;

import java.util.Map;
import java.util.Random;

import com.akashiic.vitagenesis.nether.noise.FeatureRandom;
import com.akashiic.vitagenesis.nether.noise.LegacyRandom;

/** A ruined portal of the Nether ({@code RuinedPortalStructure} and {@code RuinedPortalPiece} in the Nether). */
final class NetherPortal extends TemplatePiece {

    /** Blocks around the middle of the portal over which its netherrack spreads. */
    static final int SPREAD = 14;
    private static final float GIANT = 0.05F;
    private static final int GIANTS = 3;
    private static final int PORTALS = 10;
    private static final int LOWEST = 15;
    private static final int CORNERS = 3;
    private static final int HEIGHT = 128;
    private static final float MAGMA = 0.07F;
    private static final int DRIPS = 8;
    private static final float[] NETHERRACK = { 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.9F, 0.9F, 0.8F, 0.7F, 0.6F,
        0.4F, 0.2F };
    /** {@code surface_structures}, and the place of the portal among the structures of that step. */
    private static final int STEP = 4;
    private static final int INDEX = 32;
    private static final ModernState NETHERRACK_BLOCK = ModernState.parse("netherrack");
    private static final ModernState MAGMA_BLOCK = ModernState.parse("magma_block");

    private final long seed;
    private final NetherTerrain terrain;
    private Map<Long, RecordedLevel.Written> blocks;

    private NetherPortal(GameData data, String name, int x, int y, int z, Template.Settings settings, long seed,
        NetherTerrain terrain) {
        super(data, name, x, y, z, settings);
        this.seed = seed;
        this.terrain = terrain;
    }

    static NetherPortal plan(GameData data, long seed, int chunkX, int chunkZ, NetherTerrain terrain) {
        LegacyRandom random = new LegacyRandom(0L);
        random.setLargeFeatureSeed(seed, chunkX, chunkZ);
        String name = random.nextFloat() < GIANT ? "ruined_portal/giant_portal_" + (1 + random.nextInt(GIANTS))
            : "ruined_portal/portal_" + (1 + random.nextInt(PORTALS));
        Rotation rotation = Rotation.random(random);
        Template.Settings settings = settings(
            rotation,
            random.nextFloat() < 0.5F ? Mirror.NONE : Mirror.FRONT_BACK);
        Template template = data.template(name);
        settings.pivotX = template.sizeX / 2;
        settings.pivotZ = template.sizeZ / 2;
        settings.ignoreAir = true;
        settings.processors = Processors.netherPortal();
        int x = chunkX << 4;
        int z = chunkZ << 4;
        int y = random.nextFloat() < 0.5F ? 27 + random.nextInt(3) : 29 + random.nextInt(72);
        y = ground(template.box(x, 0, z, settings), y, terrain);
        return new NetherPortal(data, name, x, y, z, settings, seed, terrain);
    }

    /** Down to where three corners stand on the ground or in the lava sea. */
    private static int ground(Box box, int from, NetherTerrain terrain) {
        boolean[][] columns = new boolean[4][HEIGHT];
        terrain.column(box.minX, box.minZ, columns[0]);
        terrain.column(box.maxX, box.minZ, columns[1]);
        terrain.column(box.minX, box.maxZ, columns[2]);
        terrain.column(box.maxX, box.maxZ, columns[3]);
        int y = from;
        for (; y > LOWEST; y--) {
            int standing = 0;
            for (boolean[] column : columns) if (column[y] || y < SmallStructures.LAVA_SEA) standing++;
            if (standing >= CORNERS) break;
        }
        return y;
    }

    @Override
    int overhang() {
        return SPREAD;
    }

    @Override
    void marker(StructureLevel level, String marker, int mx, int my, int mz) {}

    @Override
    void place(StructureLevel level, int[] reference, Random random) {
        for (Map.Entry<Long, RecordedLevel.Written> e : this.blocks()
            .entrySet()) {
            long at = e.getKey();
            int bx = RecordedLevel.x(at);
            int by = RecordedLevel.y(at);
            int bz = RecordedLevel.z(at);
            RecordedLevel.Written w = e.getValue();
            if (level.contains(bx, by, bz) && !level.isProtected(bx, by, bz)) level.set(bx, by, bz, w.state, w.nbt);
        }
    }

    /** Everything it writes. The game builds it when it decorates the chunk of its middle. */
    Map<Long, RecordedLevel.Written> blocks() {
        if (this.blocks != null) return this.blocks;
        int middleX = middle(this.box.minX, this.box.maxX);
        int middleZ = middle(this.box.minZ, this.box.maxZ);
        FeatureRandom random = new FeatureRandom();
        random.setFeatureSeed(
            random.setDecorationSeed(this.seed, middleX & ~15, middleZ & ~15),
            INDEX,
            STEP);
        RecordedLevel level = new RecordedLevel(this.terrain);
        super.place(level, null, random);
        for (int i = 0; i < level.containers; i++) random.nextLong();
        this.spread(level, random, middleX, middleZ);
        for (int x = this.box.minX + 1; x < this.box.maxX; x++) for (int z = this.box.minZ + 1; z < this.box.maxZ; z++)
            if (level.isBlock(x, this.box.minY, z, "netherrack")) drip(level, random, x, this.box.minY - 1, z);
        this.blocks = level.written();
        return this.blocks;
    }

    private static int middle(int min, int max) {
        return min + (max - min + 1) / 2;
    }

    private void spread(RecordedLevel level, Random random, int middleX, int middleZ) {
        int width = (this.box.maxX - this.box.minX + 1 + this.box.maxZ - this.box.minZ + 1) / 2;
        int further = random.nextInt(Math.max(1, 8 - width / 2));
        int y = this.box.minY;
        for (int x = middleX - SPREAD; x <= middleX + SPREAD; x++)
            for (int z = middleZ - SPREAD; z <= middleZ + SPREAD; z++) {
                int distance = Math.abs(x - middleX) + Math.abs(z - middleZ) + further;
                if (distance >= SPREAD || random.nextDouble() >= NETHERRACK[distance]) continue;
                if (!replaceable(level, x, y, z)) continue;
                netherrack(level, random, x, y, z);
                drip(level, random, x, y - 1, z);
            }
    }

    private static void drip(RecordedLevel level, Random random, int x, int from, int z) {
        int y = from;
        netherrack(level, random, x, y, z);
        for (int i = 0; i < DRIPS && random.nextFloat() < 0.5F; i++) netherrack(level, random, x, --y, z);
    }

    private static void netherrack(RecordedLevel level, Random random, int x, int y, int z) {
        if (replaceable(level, x, y, z))
            level.set(x, y, z, random.nextFloat() < MAGMA ? MAGMA_BLOCK : NETHERRACK_BLOCK, null);
    }

    private static boolean replaceable(RecordedLevel level, int x, int y, int z) {
        return !level.isBlock(x, y, z, "air") && !level.isBlock(x, y, z, "obsidian") && !level.isProtected(x, y, z);
    }
}
