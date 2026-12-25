package com.akashiic.vitagenesis.structure;

import java.util.Random;

/**
 * The trees, plants and piles that structures place at their jigsaws. Each one is drawn from its own random alone and
 * asks the world only about the block it writes, so that every chunk writes its part of the same one.
 */
final class Features {

    /** Blocks a feature reaches to the sides. */
    static final int REACH = 6;

    private static final ModernState PATH = ModernState.parse("dirt_path");
    private static final String[] PLAIN_FLOWERS = { "poppy", "dandelion", "oxeye_daisy", "azure_bluet", "cornflower" };

    private interface Drawn {

        ModernState draw(Random random);
    }

    private final StructureLevel level;
    private final int x;
    private final int y;
    private final int z;
    private final Random random;

    private Features(StructureLevel level, int x, int y, int z, long seed) {
        this.level = level;
        this.x = x;
        this.y = y;
        this.z = z;
        this.random = new Random(Mth.seed(x, y, z) ^ seed);
    }

    /** The kind of tree, or null. */
    private static String tree(String feature) {
        String name = feature.replaceFirst("(_checked|_on_snow|_bees_\\d+)$", "");
        switch (name) {
            case "oak":
            case "birch":
            case "super_birch":
            case "jungle_tree":
            case "spruce":
            case "pine":
            case "acacia":
            case "orange_poplar":
            case "red_poplar":
            case "yellow_poplar":
                return name;
            case "fancy_oak":
                return "oak";
            default:
                return null;
        }
    }

    static boolean known(String feature) {
        return tree(feature) != null || feature.startsWith("pile_")
            || feature.startsWith("patch_")
            || feature.equals("flower_plain");
    }

    static void place(StructureLevel level, String feature, int x, int y, int z, long seed) {
        Features f = new Features(level, x, y, z, seed);
        String tree = tree(feature);
        if (tree != null) f.grow(tree);
        else f.others(feature);
    }

    private void others(String feature) {
        switch (feature) {
            case "pile_hay":
                this.pile(r -> ModernState.parse("hay_block[axis=" + "xyz".charAt(r.nextInt(3)) + "]"));
                break;
            case "pile_ice":
                this.pile(r -> ModernState.parse(r.nextInt(6) == 0 ? "blue_ice" : "packed_ice"));
                break;
            case "pile_melon":
                this.pile(r -> ModernState.parse("melon"));
                break;
            case "pile_pumpkin":
                this.pile(r -> ModernState.parse(r.nextInt(20) == 0 ? "jack_o_lantern" : "pumpkin"));
                break;
            case "pile_snow":
                this.pile(r -> ModernState.parse("snow[layers=1]"));
                break;
            case "flower_plain":
                this.patch(
                    64,
                    1,
                    "grass_block",
                    r -> ModernState.parse(PLAIN_FLOWERS[r.nextInt(PLAIN_FLOWERS.length)]));
                break;
            case "patch_berry_bush":
                this.patch(96, 1, "grass_block", r -> ModernState.parse("sweet_berry_bush[age=3]"));
                break;
            case "patch_taiga_grass":
                this.patch(32, 1, "grass_block", r -> ModernState.parse(r.nextInt(5) == 0 ? "short_grass" : "fern"));
                break;
            case "patch_cactus":
                this.patch(10, 3, "sand", r -> ModernState.parse("cactus"));
                break;
            default:
                break;
        }
    }

    /** {@code BlockPileFeature}. */
    private void pile(Drawn block) {
        int xr = 2 + this.random.nextInt(2);
        int zr = 2 + this.random.nextInt(2);
        for (int dx = -xr; dx <= xr; dx++) for (int dz = -zr; dz <= zr; dz++) {
            boolean below = true;
            for (int dy = 0; dy < 2; dy++) {
                float near = this.random.nextFloat() * 10.0F - this.random.nextFloat() * 6.0F;
                boolean stray = this.random.nextFloat() < 0.031F;
                boolean onPath = this.random.nextBoolean();
                ModernState state = block.draw(this.random);
                int bx = this.x + dx;
                int by = this.y + dy;
                int bz = this.z + dz;
                below = below && (dx * dx + dz * dz <= near || stray) && this.free(bx, by, bz);
                if (!below || dy == 0 && !this.ground(bx, by, bz, onPath)) {
                    below = false;
                    continue;
                }
                this.level.set(bx, by, bz, state, null);
                below = !state.is("snow");
            }
        }
    }

    private boolean ground(int bx, int by, int bz, boolean onPath) {
        if (this.level.surface(bx, bz) != by) return false;
        return onPath || !this.level.isBlock(bx, by - 1, bz, PATH.id);
    }

    /** Plants scattered around, on the surface wherever nothing was built. */
    private void patch(int tries, int maxHeight, String soil, Drawn plant) {
        for (int i = 0; i < tries; i++) {
            int bx = this.x + this.random.nextInt(REACH + 1) - this.random.nextInt(REACH + 1);
            int bz = this.z + this.random.nextInt(REACH + 1) - this.random.nextInt(REACH + 1);
            int height = 1 + this.random.nextInt(this.random.nextInt(maxHeight) + 1);
            ModernState state = plant.draw(this.random);
            if (!this.level.containsColumn(bx, bz)) continue;
            int by = this.level.surface(bx, bz);
            if (!this.free(bx, by, bz) || !this.level.isBlock(bx, by - 1, bz, soil)
                || state.is("cactus") && !this.alone(bx, by, bz)) continue;
            for (int j = 0; j < height && this.free(bx, by + j, bz); j++) this.level.set(bx, by + j, bz, state, null);
        }
    }

    /** A cactus breaks beside a block; what is outside of the level is not known. */
    private boolean alone(int bx, int by, int bz) {
        return this.free(bx - 1, by, bz) && this.free(bx + 1, by, bz)
            && this.free(bx, by, bz - 1)
            && this.free(bx, by, bz + 1);
    }

    private boolean free(int bx, int by, int bz) {
        return this.level.isBlock(bx, by, bz, "air");
    }

    /** Trunk and foliage as in the {@code TrunkPlacer}s and {@code FoliagePlacer}s of the game. */
    private void grow(String kind) {
        Random r = this.random;
        switch (kind) {
            case "spruce": {
                int height = 5 + r.nextInt(3) + r.nextInt(2);
                int radius = 2 + r.nextInt(2);
                int offset = r.nextInt(3);
                this.spruce(height, radius, offset, Math.max(4, height - 1 - r.nextInt(2)));
                this.trunk("spruce", height);
                break;
            }
            case "pine": {
                int height = 6 + r.nextInt(5);
                int foliage = 3 + r.nextInt(2);
                int radius = 1 + r.nextInt(Math.max(height - foliage + 1, 1));
                int current = 0;
                for (int dy = 1; dy >= 1 - foliage; dy--) {
                    this.row("spruce", 0, height + dy, 0, current, false);
                    if (current >= 1 && dy == 2 - foliage) current--;
                    else if (current < Math.min(radius, REACH)) current++;
                }
                this.trunk("spruce", height);
                break;
            }
            case "acacia":
                this.acacia();
                break;
            case "birch":
                this.blob("birch", "birch", 5 + r.nextInt(3));
                break;
            case "super_birch":
                this.blob("birch", "birch", 5 + r.nextInt(3) + r.nextInt(7));
                break;
            case "jungle_tree":
                this.blob("jungle", "jungle", 4 + r.nextInt(9));
                break;
            case "orange_poplar":
            case "red_poplar":
            case "yellow_poplar":
                this.blob("poplar", kind, 6 + r.nextInt(3));
                break;
            default:
                this.blob("oak", "oak", 4 + r.nextInt(3));
                break;
        }
    }

    private void trunk(String wood, int height) {
        for (int dy = 0; dy < height; dy++) this.log(wood, 0, dy, 0);
    }

    private void log(String wood, int dx, int dy, int dz) {
        int bx = this.x + dx;
        int by = this.y + dy;
        int bz = this.z + dz;
        if (this.free(bx, by, bz) || this.leaf(bx, by, bz, wood))
            this.level.set(bx, by, bz, ModernState.parse(wood + "_log[axis=y]"), null);
    }

    private boolean leaf(int bx, int by, int bz, String wood) {
        if (!wood.equals("poplar")) return this.level.isBlock(bx, by, bz, wood + "_leaves");
        return this.level.isBlock(bx, by, bz, "orange_poplar_leaves")
            || this.level.isBlock(bx, by, bz, "red_poplar_leaves")
            || this.level.isBlock(bx, by, bz, "yellow_poplar_leaves");
    }

    private void blob(String wood, String leaves, int height) {
        for (int dy = 0; dy >= -3; dy--) this.row(leaves, 0, height + dy, 0, Math.max(1 - dy / 2, 0), true);
        this.trunk(wood, height);
    }

    private void spruce(int height, int leafRadius, int offset, int foliage) {
        int radius = this.random.nextInt(2);
        int max = 1;
        int min = 0;
        for (int dy = offset; dy >= -foliage; dy--) {
            if (height + dy > 0) this.row("spruce", 0, height + dy, 0, radius, false);
            if (radius >= max) {
                radius = min;
                min = 1;
                max = Math.min(max + 1, leafRadius);
            } else {
                radius++;
            }
        }
    }

    private void acacia() {
        Random r = this.random;
        int height = 5 + r.nextInt(3) + r.nextInt(3);
        Dir lean = Rotation.values()[r.nextInt(4)].rotate(Dir.NORTH);
        int leanHeight = height - r.nextInt(4) - 1;
        int steps = 3 - r.nextInt(3);
        int tx = 0;
        int tz = 0;
        for (int dy = 0; dy < height; dy++) {
            if (dy >= leanHeight && steps > 0) {
                tx += lean.dx;
                tz += lean.dz;
                steps--;
            }
            this.log("acacia", tx, dy, tz);
        }
        this.umbrella(tx, height, tz, 3);
        Dir branch = Rotation.values()[r.nextInt(4)].rotate(Dir.NORTH);
        if (branch == lean) return;
        tx = 0;
        tz = 0;
        int top = 0;
        int branchSteps = 1 + r.nextInt(3);
        for (int dy = leanHeight - r.nextInt(2) - 1; dy < height && branchSteps > 0; dy++, branchSteps--) {
            if (dy < 1) continue;
            tx += branch.dx;
            tz += branch.dz;
            this.log("acacia", tx, dy, tz);
            top = dy + 1;
        }
        if (top > 0) this.umbrella(tx, top, tz, 2);
    }

    /** {@code AcaciaFoliagePlacer}. */
    private void umbrella(int dx, int dy, int dz, int radius) {
        this.row("acacia", dx, dy - 1, dz, radius, false);
        for (int lx = -radius + 1; lx < radius; lx++) for (int lz = -radius + 1; lz < radius; lz++)
            if (Math.abs(lx) <= 1 && Math.abs(lz) <= 1 || lx == 0 || lz == 0)
                this.leaves("acacia", dx + lx, dy, dz + lz);
    }

    /** @param ragged whether some of the corners have leaves */
    private void row(String leaves, int dx, int dy, int dz, int radius, boolean ragged) {
        for (int lx = -radius; lx <= radius; lx++) for (int lz = -radius; lz <= radius; lz++) {
            boolean corner = radius > 0 && Math.abs(lx) == radius && Math.abs(lz) == radius;
            if (corner && !(ragged && this.random.nextBoolean())) continue;
            this.leaves(leaves, dx + lx, dy, dz + lz);
        }
    }

    private void leaves(String leaves, int dx, int dy, int dz) {
        int bx = this.x + dx;
        int by = this.y + dy;
        int bz = this.z + dz;
        if (this.free(bx, by, bz))
            this.level.set(bx, by, bz, ModernState.parse(leaves + "_leaves[persistent=false]"), null);
    }
}
