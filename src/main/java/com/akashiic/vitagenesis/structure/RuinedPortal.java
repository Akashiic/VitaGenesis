package com.akashiic.vitagenesis.structure;

import java.util.Random;

import com.akashiic.vitagenesis.overworld.biome.OverworldBiome;
import com.akashiic.vitagenesis.overworld.terrain.OverworldChunk;
import com.akashiic.vitagenesis.overworld.terrain.SurfaceTemperature;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** A ruined portal of the overworld ({@code RuinedPortalStructure} and {@code RuinedPortalPiece}). */
final class RuinedPortal extends TemplatePiece implements Decoration {

    private static final float GIANT = 0.05F;
    private static final int GIANTS = 3;
    private static final int PORTALS = 10;
    /** 15 above the floor of 26.4. */
    private static final int LOWEST = OverworldChunk.MIN_Y + 15;
    private static final int LOWEST_IN_MOUNTAIN = 70;
    private static final int CORNERS = 3;
    private static final float MAGMA = 0.07F;
    private static final int DRIPS = 8;
    private static final int MAX_STEP = 3;
    private static final float LEAVES = 0.5F;
    private static final float[] NETHERRACK = { 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.9F, 0.9F, 0.8F, 0.7F, 0.6F,
        0.4F, 0.2F };
    /** By name; the place of each among the structures of its step. */
    private static final String[] NAMES = { "", "_desert", "_jungle", "_mountain", "_nether", "_ocean", "_swamp" };
    private static final int FIRST_INDEX = 28;
    private static final ModernState NETHERRACK_BLOCK = ModernState.parse("netherrack");
    private static final ModernState MAGMA_BLOCK = ModernState.parse("magma_block");
    private static final ModernState JUNGLE_LEAVES = ModernState.parse("jungle_leaves[distance=7,persistent=true]");

    /** One of the ways in which a portal of the files of the game is there. */
    private static final class Setup {

        final String placement;
        final float airPocket;
        final float mossiness;
        final boolean overgrown;
        final boolean vines;
        final boolean canBeCold;

        Setup(JsonObject json) {
            this.placement = json.get("placement")
                .getAsString();
            this.airPocket = json.get("air_pocket_probability")
                .getAsFloat();
            this.mossiness = json.get("mossiness")
                .getAsFloat();
            this.overgrown = json.get("overgrown")
                .getAsBoolean();
            this.vines = json.get("vines")
                .getAsBoolean();
            this.canBeCold = json.get("can_be_cold")
                .getAsBoolean();
        }

        boolean is(String placement) {
            return this.placement.equals(placement);
        }

        boolean underWater() {
            return this.is("on_ocean_floor");
        }
    }

    private final int index;
    private final Setup setup;
    private final boolean cold;

    private RuinedPortal(GameData data, String name, int x, int y, int z, Template.Settings settings, int index,
        Setup setup, boolean cold) {
        super(data, name, x, y, z, settings);
        this.index = index;
        this.setup = setup;
        this.cold = cold;
    }

    /** @param structure the file in {@code worldgen/structure} */
    static RuinedPortal plan(GameData data, String structure, int chunkX, int chunkZ, OverworldGround ground,
        Random random) {
        Setup setup = setup(
            data.object("worldgen/structure/" + structure)
                .getAsJsonArray("setups"),
            random);
        boolean airPocket = setup.airPocket == 1.0F || setup.airPocket != 0.0F && random.nextFloat() < setup.airPocket;
        String name = random.nextFloat() < GIANT ? "ruined_portal/giant_portal_" + (1 + random.nextInt(GIANTS))
            : "ruined_portal/portal_" + (1 + random.nextInt(PORTALS));
        Rotation rotation = Rotation.random(random);
        Template.Settings settings = settings(rotation, random.nextFloat() < 0.5F ? Mirror.NONE : Mirror.FRONT_BACK);
        Template template = data.template(name);
        settings.pivotX = template.sizeX / 2;
        settings.pivotZ = template.sizeZ / 2;
        settings.ignoreAir = !airPocket;
        int x = chunkX << 4;
        int z = chunkZ << 4;
        int y = height(template.box(x, 0, z, settings), setup, ground, random);
        OverworldBiome biome = ground.biome(x, y, z);
        boolean cold = setup.canBeCold && SurfaceTemperature.isCold(biome, x, y, z);
        settings.processors = Processors.portal(cold, setup.underWater(), setup.mossiness);
        int index = FIRST_INDEX;
        while (!structure.endsWith("portal" + NAMES[index - FIRST_INDEX])) index++;
        return new RuinedPortal(data, name, x, y, z, settings, index, setup, cold);
    }

    private static Setup setup(JsonArray setups, Random random) {
        if (setups.size() == 1) return new Setup(
            setups.get(0)
                .getAsJsonObject());
        float total = 0.0F;
        for (JsonElement setup : setups) total += weight(setup);
        float drawn = random.nextFloat();
        for (JsonElement setup : setups) {
            drawn -= weight(setup) / total;
            if (drawn < 0.0F) return new Setup(setup.getAsJsonObject());
        }
        throw new IllegalStateException("No weights in " + setups);
    }

    private static float weight(JsonElement setup) {
        return setup.getAsJsonObject()
            .get("weight")
            .getAsFloat();
    }

    /** Down from where the placement wants it to where three corners stand on something. */
    private static int height(Box box, Setup setup, OverworldGround ground, Random random) {
        int x = middle(box.minX, box.maxX);
        int z = middle(box.minZ, box.maxZ);
        int surface = (setup.underWater() ? ground.floor(x, z) : ground.surface(x, z)) - 1;
        int highest = surface - box.spanY();
        int y;
        switch (setup.placement) {
            case "in_mountain":
                y = between(random, LOWEST_IN_MOUNTAIN, highest);
                break;
            case "underground":
                y = between(random, LOWEST, highest);
                break;
            case "partly_buried":
                y = highest + 2 + random.nextInt(7);
                break;
            default:
                y = surface;
        }
        byte[][] columns = new byte[4][OverworldChunk.TOP - OverworldChunk.MIN_Y];
        ground.column(box.minX, box.minZ, columns[0]);
        ground.column(box.maxX, box.minZ, columns[1]);
        ground.column(box.minX, box.maxZ, columns[2]);
        ground.column(box.maxX, box.maxZ, columns[3]);
        for (; y > LOWEST; y--) {
            int standing = 0;
            for (byte[] column : columns) {
                byte block = column[y - OverworldChunk.MIN_Y];
                if (setup.underWater() ? block == OverworldChunk.STONE : block != OverworldChunk.AIR) standing++;
            }
            if (standing >= CORNERS) break;
        }
        return y;
    }

    private static int between(Random random, int preferred, int max) {
        return preferred < max ? preferred + random.nextInt(max - preferred + 1) : max;
    }

    private static int middle(int min, int max) {
        return min + (max - min + 1) / 2;
    }

    @Override
    public boolean belongsTo(int chunkX, int chunkZ) {
        return middle(this.box.minX, this.box.maxX) >> 4 == chunkX
            && middle(this.box.minZ, this.box.maxZ) >> 4 == chunkZ;
    }

    @Override
    public int index() {
        return this.index;
    }

    @Override
    void marker(StructureLevel level, String marker, int mx, int my, int mz) {}

    @Override
    public Box build(DecorationLevel level, int chunkX, int chunkZ, Random random) {
        this.place(level, null, random);
        for (int i = 0; i < level.containers; i++) random.nextLong();
        this.spread(level, random);
        Box b = this.box;
        for (int x = b.minX + 1; x < b.maxX; x++) for (int z = b.minZ + 1; z < b.maxZ; z++)
            if (level.isBlock(x, b.minY, z, "netherrack")) this.drip(level, random, x, b.minY - 1, z);
        if (this.setup.vines || this.setup.overgrown) for (int z = b.minZ; z <= b.maxZ; z++)
            for (int y = b.minY; y <= b.maxY; y++) for (int x = b.minX; x <= b.maxX; x++) {
                if (this.setup.vines) vine(level, random, x, y, z);
                if (this.setup.overgrown) leaves(level, random, x, y, z);
            }
        return b;
    }

    private void spread(DecorationLevel level, Random random) {
        Box b = this.box;
        int middleX = middle(b.minX, b.maxX);
        int middleZ = middle(b.minZ, b.maxZ);
        boolean onGround = this.setup.underWater() || this.setup.is("on_land_surface");
        int width = (b.maxX - b.minX + 1 + b.maxZ - b.minZ + 1) / 2;
        int further = random.nextInt(Math.max(1, 8 - width / 2));
        int reach = NETHERRACK.length;
        for (int x = middleX - reach; x <= middleX + reach; x++)
            for (int z = middleZ - reach; z <= middleZ + reach; z++) {
                int distance = Math.abs(x - middleX) + Math.abs(z - middleZ) + further;
                if (distance >= reach || random.nextDouble() >= NETHERRACK[distance]) continue;
                int surface = (this.setup.underWater() ? level.floor(x, z) : level.surface(x, z)) - 1;
                int y = onGround ? surface : Math.min(b.minY, surface);
                if (Math.abs(y - b.minY) > MAX_STEP || !replaceable(level, x, y, z)) continue;
                this.netherrack(level, random, x, y, z);
                if (this.setup.overgrown) leaves(level, random, x, y, z);
                this.drip(level, random, x, y - 1, z);
            }
    }

    private void drip(DecorationLevel level, Random random, int x, int from, int z) {
        int y = from;
        this.netherrack(level, random, x, y, z);
        for (int i = 0; i < DRIPS && random.nextFloat() < 0.5F; i++) this.netherrack(level, random, x, --y, z);
    }

    private void netherrack(DecorationLevel level, Random random, int x, int y, int z) {
        if (replaceable(level, x, y, z))
            level.set(x, y, z, !this.cold && random.nextFloat() < MAGMA ? MAGMA_BLOCK : NETHERRACK_BLOCK, null);
    }

    private static boolean replaceable(DecorationLevel level, int x, int y, int z) {
        return level.contains(x, y, z) && !level.air(x, y, z)
            && !level.isBlock(x, y, z, "obsidian")
            && !level.isBlock(x, y, z, "lava")
            && !level.isProtected(x, y, z);
    }

    private static void vine(DecorationLevel level, Random random, int x, int y, int z) {
        if (level.air(x, y, z) || level.isBlock(x, y, z, "vine")) return;
        Dir side = Dir.HORIZONTAL[random.nextInt(4)];
        if (level.air(x + side.dx, y, z + side.dz) && level.isFull(x, y, z, side))
            level.set(x + side.dx, y, z + side.dz, ModernState.parse("vine[" + side.opposite().id + "=true]"), null);
    }

    private static void leaves(DecorationLevel level, Random random, int x, int y, int z) {
        if (random.nextFloat() < LEAVES && level.isBlock(x, y, z, "netherrack") && level.air(x, y + 1, z))
            level.set(x, y + 1, z, JUNGLE_LEAVES, null);
    }
}
