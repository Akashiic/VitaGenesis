package com.akashiic.vitagenesis.overworld.terrain;

import java.util.Arrays;

import com.akashiic.vitagenesis.noise.BlendedNoise;
import com.akashiic.vitagenesis.noise.SampleGrid;
import com.akashiic.vitagenesis.overworld.blend.Blender;
import com.akashiic.vitagenesis.overworld.noise.OverworldNoises;
import com.akashiic.vitagenesis.overworld.noise.WorldShape;

/**
 * The {@code final_density} of {@code noise_settings/overworld}: the ground, and the caves that the noise makes in it.
 * It is taken at the corners of cells of 4 x 8 x 4 blocks and interpolated between them; only the noodle caves are put
 * together block by block. The order of the operations is that of the game, any other rounds differently. For one
 * thread.
 */
public final class OverworldDensity {

    static final int CELL_XZ = 4;
    static final int CELL_Y = 8;
    /** Nothing is above it, in old terrain and in new one. */
    private static final int OLD_TOP = 256;

    /** More than the base noise can ever add to the ground: its octaves add up to 1 and none goes beyond 2. */
    private static final float MOST_NOISE = 2.01F;

    private static final float[] SPAGHETTI_3D_THRESHOLDS = { -0.5F, 0.0F, 0.5F };
    private static final double[] SPAGHETTI_3D_SCALES = { 1.3333333333333333D, 1.0D, 0.6666666666666666D, 0.5D };
    private static final float[] SPAGHETTI_3D_FACTORS = { 0.75F, 1.0F, 1.5F, 2.0F };
    private static final float[] SPAGHETTI_2D_THRESHOLDS = { -0.75F, -0.5F, 0.5F, 0.75F };
    private static final double[] SPAGHETTI_2D_SCALES = { 2.0D, 1.3333333333333333D, 1.0D, 0.5D, 0.3333333333333333D };
    private static final float[] SPAGHETTI_2D_FACTORS = { 0.5F, 0.75F, 1.0F, 2.0F, 3.0F };

    private final OverworldNoises noises;
    private final ColumnCache columns;
    private final int minY;
    private final float closed;
    private final int height;
    private final int size;
    private final int cornersXZ;
    private final int cornersY;

    private final BlendedNoise.Buffers buffers = new BlendedNoise.Buffers();
    private final float[] base;
    private final float[] corners;
    private final Noodles noodles;
    // The corners of the columns that are being filled, at both ends of a cell in z
    private final float[] near;
    private final float[] far;

    /**
     * @param minY the floor, a multiple of 8. Below -64, where 26.4 has nothing, the ground goes on with its caves, and
     *             what closes them is at the floor.
     */
    public OverworldDensity(OverworldNoises noises, ColumnCache columns, int minY) {
        this(noises, columns, minY, 16);
    }

    /** @param size the length of the sides of the area that is filled at once, a multiple of 4 */
    OverworldDensity(OverworldNoises noises, ColumnCache columns, int minY, int size) {
        this.noises = noises;
        this.columns = columns;
        this.minY = minY;
        this.closed = closed(noises.shape);
        this.height = OverworldChunk.TOP - minY;
        this.size = size;
        this.cornersXZ = size / CELL_XZ + 1;
        this.cornersY = this.height / CELL_Y + 1;
        this.base = new float[this.cornersXZ * this.cornersXZ * this.cornersY];
        this.corners = new float[this.base.length];
        this.near = new float[this.cornersY];
        this.far = new float[this.cornersY];
        this.noodles = new Noodles();
    }

    /** How deep a height is, without the shape of the terrain: 0 at the level 128. */
    public static float depth(int y) {
        return gradient(y, -64, 320, 1.5F, -1.5F);
    }

    /** The density of the lowest ground. */
    static float closed(WorldShape shape) {
        return shape == WorldShape.AMPLIFIED ? 0.4F : 0.1171875F;
    }

    /** Solid towards the bottom of the world and air towards its top. */
    static float slide(int minY, float closed, int y, float density) {
        float top = blend(gradient(y, 240, 256, 1.0F, 0.0F), -0.078125F, density);
        return blend(gradient(y, minY, minY + 24, 0.0F, 1.0F), closed, top);
    }

    private static float gradient(int y, int fromY, int toY, float from, float to) {
        float factor = (to - from) / (toY - fromY);
        return from + (Math.max(fromY, Math.min(y, toY)) - fromY) * factor;
    }

    private static float blend(float alpha, float first, float second) {
        return alpha == 0.0F ? first : alpha == 1.0F ? second : first + alpha * (second - first);
    }

    private static float clamp(float v, float min, float max) {
        return v < min ? min : Math.min(v, max);
    }

    /**
     * Writes the density of the blocks of a chunk, ordered by x, then z, then y, and returns how many blocks of each
     * column from the bottom on are known, a multiple of 8. All above them is negative; the known part reaches at least
     * to {@code atLeastY}. A block is solid where its density is above 0. {@code out} has the blocks from the floor
     * to {@link OverworldChunk#TOP} of each column.
     *
     * @param blender what leads over to old terrain, the same that {@link ColumnCache#start} got
     */
    public int fill(int chunkX, int chunkZ, int atLeastY, Blender blender, float[] out) {
        return this.fillArea(chunkX << 4, chunkZ << 4, atLeastY, blender, out);
    }

    /** The same for the area of this size that has its corner at a block, both multiples of 4. */
    int fillArea(int minX, int minZ, int atLeastY, Blender blender, float[] out) {
        int cells = blender.isEmpty() ? this.cells(minX, minZ, atLeastY) : this.cell(OLD_TOP);
        this.fillCorners(minX, minZ, cells + 1, blender);
        this.noodles.start(minX, minZ);
        for (int cellX = 0; cellX < this.cornersXZ - 1; cellX++) {
            for (int x = 0; x < CELL_XZ; x++) {
                for (int cellZ = 0; cellZ < this.cornersXZ - 1; cellZ++) {
                    this.between(cellX, cellZ, x, cells + 1);
                    for (int z = 0; z < CELL_XZ; z++) {
                        int at = ((cellX * CELL_XZ + x) * this.size + cellZ * CELL_XZ + z) * this.height;
                        this.fillColumn(cellX, cellZ, x, z, cells, out, at);
                    }
                }
            }
        }
        return cells * CELL_Y;
    }

    /** How many cells from the bottom on can have ground or are not above {@code atLeastY}. */
    private int cells(int minX, int minZ, int atLeastY) {
        int cells = Math.max(1, Math.min(this.cell(atLeastY) + 1, this.cornersY - 1));
        for (int x = 0; x < this.cornersXZ; x++) {
            for (int z = 0; z < this.cornersXZ; z++) {
                ColumnCache.Column column = this.columns.at(minX + x * CELL_XZ, minZ + z * CELL_XZ);
                while (cells < this.cornersY - 1 && ground(column, this.minY + cells * CELL_Y) + MOST_NOISE >= 0.0F)
                    cells++;
            }
        }
        return cells;
    }

    private int cell(int y) {
        return (y - this.minY) / CELL_Y;
    }

    private static float ground(ColumnCache.Column column, int y) {
        float ground = (depth(y) + column.offset + column.peaks) * column.factor;
        return (ground > 0.0F ? ground : ground * 0.25F) * 4.0F;
    }

    private void fillCorners(int minX, int minZ, int sizeY, Blender blender) {
        SampleGrid grid = new SampleGrid(
            minX,
            this.minY,
            minZ,
            this.cornersXZ,
            sizeY,
            this.cornersXZ,
            CELL_XZ,
            CELL_Y,
            CELL_XZ);
        this.noises.base.fill(this.base, grid, this.buffers);
        for (int ix = 0; ix < this.cornersXZ; ix++) {
            for (int iz = 0; iz < this.cornersXZ; iz++) {
                int x = grid.blockX(ix);
                int z = grid.blockZ(iz);
                ColumnCache.Column column = this.columns.at(x, z);
                int from = grid.index(ix, 0, iz);
                int to = this.corner(ix, iz);
                for (int iy = 0; iy < sizeY; iy++) {
                    int y = grid.blockY(iy);
                    float sloped = ground(column, y) + this.base[from + iy];
                    // where the slides leave nothing of it, it does not need to be known
                    float density = y <= this.minY || y >= 256 ? 0.0F : this.carve(x, y, z, sloped);
                    this.corners[to + iy] = blender.density(x, y, z, slide(this.minY, this.closed, y, density)) * 0.64F;
                }
            }
        }
    }

    private int corner(int x, int z) {
        return (x * this.cornersXZ + z) * this.cornersY;
    }

    /** The ground with the caves: only entrances near the surface, and all of them below. */
    private float carve(int x, int y, int z, float sloped) {
        OverworldNoises n = this.noises;
        float roughness = (n.spaghettiRoughnessModulator.at(x, y, z, 1.0D, 1.0D) * -0.05F + -0.05F)
            * (Math.abs(n.spaghettiRoughness.at(x, y, z, 1.0D, 1.0D)) + -0.4F);
        float entrances = this.entrances(x, y, z, roughness);
        if (sloped < 1.5625F) return Math.min(sloped, entrances * 5.0F);
        float layer = n.caveLayer.at(x, y, z, 1.0D, 8.0D);
        float cheese = layer * layer * 4.0F
            + (clamp(n.caveCheese.at(x, y, z, 1.0D, 0.6666666666666666D) + 0.27F, -1.0F, 1.0F)
                + clamp(sloped * -0.64F + 1.5F, 0.0F, 0.5F));
        float caves = Math.min(Math.min(cheese, entrances), this.spaghetti2d(x, y, z) + roughness);
        float pillars = this.pillars(x, y, z);
        return pillars < 0.03F ? caves : Math.max(caves, pillars);
    }

    private float entrances(int x, int y, int z, float roughness) {
        OverworldNoises n = this.noises;
        float wide = n.caveEntrance.at(x, y, z, 0.75D, 0.5D) + 0.37F + gradient(y, -10, 30, 0.3F, 0.0F);
        int rarity = interval(n.spaghetti3dRarity.at(x, y, z, 2.0D, 1.0D), SPAGHETTI_3D_THRESHOLDS);
        double scale = SPAGHETTI_3D_SCALES[rarity];
        float factor = SPAGHETTI_3D_FACTORS[rarity];
        float first = Math.abs(n.spaghetti3dFirst.at(x, y, z, scale, scale) * factor);
        float second = Math.abs(n.spaghetti3dSecond.at(x, y, z, scale, scale) * factor);
        float thickness = n.spaghetti3dThickness.at(x, y, z, 1.0D, 1.0D) * -0.011500001F + -0.0765F;
        return Math.min(wide, roughness + clamp(Math.max(first, second) + thickness, -1.0F, 1.0F));
    }

    private float spaghetti2d(int x, int y, int z) {
        OverworldNoises n = this.noises;
        int rarity = interval(n.spaghetti2dModulator.at(x, y, z, 2.0D, 1.0D), SPAGHETTI_2D_THRESHOLDS);
        float noise = n.spaghetti2d.at(x, y, z, SPAGHETTI_2D_SCALES[rarity], SPAGHETTI_2D_SCALES[rarity])
            * SPAGHETTI_2D_FACTORS[rarity];
        float thickness = n.spaghetti2dThickness.at(x, y, z, 2.0D, 1.0D) * -0.34999996F + -0.95F;
        float elevation = n.spaghetti2dElevation.at(x, y, z, 1.0D, 0.0D) * 8.0F
            + gradient(this.officialY(y), -64, 320, 8.0F, -40.0F);
        float level = Math.abs(elevation) + thickness;
        return clamp(Math.max(Math.abs(noise) + thickness * 0.083F, level * level * level), -1.0F, 1.0F);
    }

    /** The height that is as far down in the world of 26.4 as this one is above a deeper floor. */
    private int officialY(int y) {
        return y >= 0 || this.minY == OverworldChunk.MIN_Y ? y : y * OverworldChunk.MIN_Y / this.minY;
    }

    private float pillars(int x, int y, int z) {
        OverworldNoises n = this.noises;
        float thickness = n.pillarThickness.at(x, y, z, 1.0D, 1.0D) * 0.55F + 0.55F;
        float shape = n.pillar.at(x, y, z, 25.0D, 0.3D) * 2.0F
            + (n.pillarRareness.at(x, y, z, 1.0D, 1.0D) * -1.0F + -1.0F);
        return shape * (thickness * thickness * thickness);
    }

    private static int interval(float value, float[] thresholds) {
        for (int i = 0; i < thresholds.length; i++) if (value < thresholds[i]) return i;
        return thresholds.length;
    }

    /** Interpolates the corners of a cell to {@code x} blocks from its side: {@link #near} and {@link #far}. */
    private void between(int cellX, int cellZ, int x, int sizeY) {
        between(this.corners, this.corner(cellX, cellZ), this.corner(cellX + 1, cellZ), x, this.near, sizeY);
        between(this.corners, this.corner(cellX, cellZ + 1), this.corner(cellX + 1, cellZ + 1), x, this.far, sizeY);
    }

    private static void between(float[] from, int first, int second, int step, float[] to, int sizeY) {
        float t = step / 4.0F;
        float s = 1.0F - t;
        for (int y = 0; y < sizeY; y++) to[y] = s * from[first + y] + t * from[second + y];
    }

    private void fillColumn(int cellX, int cellZ, int x, int z, int cells, float[] out, int at) {
        float t = z / 4.0F;
        float s = 1.0F - t;
        float low = s * this.near[0] + t * this.far[0];
        for (int cell = 0; cell < cells; cell++) {
            float high = s * this.near[cell + 1] + t * this.far[cell + 1];
            float step = (high - low) * 0.125F;
            for (int y = 0; y < CELL_Y; y++) {
                float density = clamp(low + step * y, -1.0F, 1.0F);
                out[at + y] = density / 2.0F - density * density * density / 24.0F;
            }
            this.noodles.carve(cellX, cell, cellZ, x, z, out, at);
            at += CELL_Y;
            low = high;
        }
    }

    /**
     * The {@code noodle} caves. Their noises are only taken where one of the corners of a cell can have them, which few
     * have.
     */
    private final class Noodles {

        private static final int WHERE = 0;
        private static final int THICKNESS = 1;
        private static final int RIDGE_A = 2;
        private static final int RIDGE_B = 3;
        /** How far above the floor they begin. */
        private static final int LOWEST = 4;
        private static final double RIDGE_SCALE = 2.6666666666666665D;

        private final float[][] known = new float[4][OverworldDensity.this.corners.length];
        /** Whether a cell can have them: 0 not known yet, 1 no, 2 yes. */
        private final byte[] cells = new byte[(OverworldDensity.this.cornersXZ - 1)
            * (OverworldDensity.this.cornersXZ - 1)
            * (OverworldDensity.this.cornersY - 1)];
        private int minX;
        private int minZ;

        void start(int minX, int minZ) {
            this.minX = minX;
            this.minZ = minZ;
            for (float[] noise : this.known) Arrays.fill(noise, Float.NaN);
            Arrays.fill(this.cells, (byte) 0);
        }

        /** Opens the caves in the 8 blocks of a cell at one column. */
        void carve(int cellX, int cellY, int cellZ, int x, int z, float[] density, int at) {
            if (!this.possible(cellX, cellY, cellZ)) return;
            float low = this.level(WHERE, cellX, cellY, cellZ, x, z);
            float step = (this.level(WHERE, cellX, cellY + 1, cellZ, x, z) - low) * 0.125F;
            // the noise is a line within the cell
            if (low < 0.0F && low + step * (CELL_Y - 1) < 0.0F) return;
            float thickness = this.level(THICKNESS, cellX, cellY, cellZ, x, z);
            float thicknessStep = (this.level(THICKNESS, cellX, cellY + 1, cellZ, x, z) - thickness) * 0.125F;
            float ridgeA = this.level(RIDGE_A, cellX, cellY, cellZ, x, z);
            float ridgeStepA = (this.level(RIDGE_A, cellX, cellY + 1, cellZ, x, z) - ridgeA) * 0.125F;
            float ridgeB = this.level(RIDGE_B, cellX, cellY, cellZ, x, z);
            float ridgeStepB = (this.level(RIDGE_B, cellX, cellY + 1, cellZ, x, z) - ridgeB) * 0.125F;
            for (int y = 0; y < CELL_Y; y++) {
                // nothing is opened in what is open already, but the fluids in it depend on the density
                if (low + step * y < 0.0F) continue;
                float ridge = Math.max(Math.abs(ridgeA + ridgeStepA * y), Math.abs(ridgeB + ridgeStepB * y));
                float noodle = thickness + thicknessStep * y + ridge * 1.5F;
                if (noodle < density[at + y]) density[at + y] = noodle;
            }
        }

        private boolean possible(int cellX, int cellY, int cellZ) {
            int cell = (cellX * (OverworldDensity.this.cornersXZ - 1) + cellZ) * (OverworldDensity.this.cornersY - 1)
                + cellY;
            if (this.cells[cell] == 0) {
                boolean found = false;
                for (int i = 0; i < 8 && !found; i++)
                    found = this.at(WHERE, cellX + (i & 1), cellY + (i >> 1 & 1), cellZ + (i >> 2)) >= 0.0F;
                this.cells[cell] = (byte) (found ? 2 : 1);
            }
            return this.cells[cell] == 2;
        }

        /** Between the corners of one height. */
        private float level(int noise, int cellX, int y, int cellZ, int x, int z) {
            float tx = x / 4.0F;
            float tz = z / 4.0F;
            float near = (1.0F - tx) * this.at(noise, cellX, y, cellZ) + tx * this.at(noise, cellX + 1, y, cellZ);
            float far = (1.0F - tx) * this.at(noise, cellX, y, cellZ + 1)
                + tx * this.at(noise, cellX + 1, y, cellZ + 1);
            return (1.0F - tz) * near + tz * far;
        }

        private float at(int noise, int cornerX, int cornerY, int cornerZ) {
            int index = OverworldDensity.this.corner(cornerX, cornerZ) + cornerY;
            float value = this.known[noise][index];
            if (value != value) {
                int y = OverworldDensity.this.minY + cornerY * CELL_Y;
                value = this.sample(noise, this.minX + cornerX * CELL_XZ, y, this.minZ + cornerZ * CELL_XZ);
                this.known[noise][index] = value;
            }
            return value;
        }

        private float sample(int noise, int x, int y, int z) {
            OverworldNoises n = OverworldDensity.this.noises;
            if (y < OverworldDensity.this.minY + LOWEST) return noise == WHERE ? -1.0F : 0.0F;
            switch (noise) {
                case WHERE:
                    return n.noodle.at(x, y, z, 1.0D, 1.0D);
                case THICKNESS:
                    return n.noodleThickness.at(x, y, z, 1.0D, 1.0D) * -0.025F + -0.075F;
                case RIDGE_A:
                    return n.noodleRidgeA.at(x, y, z, RIDGE_SCALE, RIDGE_SCALE);
                default:
                    return n.noodleRidgeB.at(x, y, z, RIDGE_SCALE, RIDGE_SCALE);
            }
        }
    }
}
