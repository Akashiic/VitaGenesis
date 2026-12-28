package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.akashiic.vitagenesis.noise.LegacyRandom;

/** One structure file of the game. */
final class Template {

    /** A jigsaw block; positions are relative to the piece until {@link #moved}. */
    static final class Jigsaw {

        final int x;
        final int y;
        final int z;
        final Dir front;
        final Dir top;
        /** null: every jigsaw may attach. */
        final String name;
        final String target;
        final String pool;
        final boolean rollable;
        final int placementPriority;
        final int selectionPriority;

        Jigsaw(int x, int y, int z, Dir front, Dir top, String name, String target, String pool, boolean rollable,
            int placementPriority, int selectionPriority) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.front = front;
            this.top = top;
            this.name = name;
            this.target = target;
            this.pool = pool;
            this.rollable = rollable;
            this.placementPriority = placementPriority;
            this.selectionPriority = selectionPriority;
        }

        Jigsaw at(int px, int py, int pz, Rotation rotation) {
            return new Jigsaw(
                px + rotation.x(this.x, this.z, 0, 0),
                py + this.y,
                pz + rotation.z(this.x, this.z, 0, 0),
                rotation.rotate(this.front),
                rotation.rotate(this.top),
                this.name,
                this.target,
                this.pool,
                this.rollable,
                this.placementPriority,
                this.selectionPriority);
        }

        boolean canAttach(Jigsaw to) {
            return this.front == to.front.opposite() && (this.rollable || this.top == to.top)
                && (to.name == null || this.target.equals(to.name));
        }
    }

    /** A structure block in data mode: the code of the structure decides what goes there. */
    static final class Marker {

        final int x;
        final int y;
        final int z;
        final String data;

        Marker(int x, int y, int z, String data) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.data = data;
        }
    }

    private static final class Entity {

        final double x;
        final double y;
        final double z;
        final Map<String, Object> nbt;

        Entity(double x, double y, double z, Map<String, Object> nbt) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.nbt = nbt;
        }
    }

    /** How a piece is written. */
    static final class Settings {

        Rotation rotation = Rotation.NONE;
        Mirror mirror = Mirror.NONE;
        int pivotX;
        int pivotZ;
        Processors processors = Processors.NONE;
        /** Air of the file leaves the block of the world, as in the oldest structures. */
        boolean ignoreAir;
        /** What the jigsaws turn into is neither turned nor processed ({@code TemplateStructurePiece}). */
        boolean plainJigsaws;
        /** Every column follows the surface of the world. */
        boolean terrainMatching;
        int[] reference = { 0, 0, 0 };
    }

    final int sizeX;
    final int sizeY;
    final int sizeZ;
    private final ModernState[] palette;
    /** The palettes that a file may have, one of which is drawn by the place; the first is that above. */
    private final ModernState[][] palettes;
    /** x, y, z and palette index of each block. */
    private final int[] blocks;
    /** The indices of the blocks by y, x and z, once somebody asked for it. */
    private Integer[] order;
    /** Data of the block entities, by index of the block. */
    private final Map<Integer, Map<String, Object>> data = new HashMap<>();
    /** What the jigsaws turn into, by index of the block. */
    private final Map<Integer, ModernState> finalStates = new HashMap<>();
    final List<Jigsaw> jigsaws = new ArrayList<>();
    final List<Marker> markers = new ArrayList<>();
    private final List<Entity> entities = new ArrayList<>();
    private final Map<Rotation, Map<ModernState, ModernState>> turned = new EnumMap<>(Rotation.class);

    /** The empty one. */
    Template() {
        this.sizeX = 0;
        this.sizeY = 0;
        this.sizeZ = 0;
        this.palette = new ModernState[0];
        this.palettes = new ModernState[][] { this.palette };
        this.blocks = new int[0];
    }

    Template(Map<String, Object> nbt) {
        int[] size = position(Nbt.list(nbt, "size"));
        this.sizeX = size[0];
        this.sizeY = size[1];
        this.sizeZ = size[2];
        List<Object> several = Nbt.list(nbt, "palettes");
        this.palettes = new ModernState[Math.max(1, several.size())][];
        for (int i = 0; i < this.palettes.length; i++)
            this.palettes[i] = palette(several.isEmpty() ? Nbt.list(nbt, "palette") : list(several.get(i)));
        this.palette = this.palettes[0];
        List<Object> list = Nbt.list(nbt, "blocks");
        this.blocks = new int[list.size() * 4];
        for (int i = 0; i < list.size(); i++) {
            Map<String, Object> tag = tag(list.get(i));
            int[] pos = position(Nbt.list(tag, "pos"));
            int state = Nbt.integer(tag, "state", 0);
            this.blocks[i * 4] = pos[0];
            this.blocks[i * 4 + 1] = pos[1];
            this.blocks[i * 4 + 2] = pos[2];
            this.blocks[i * 4 + 3] = state;
            Map<String, Object> entity = Nbt.map(tag, "nbt");
            if (this.palette[state].is("jigsaw")) {
                this.jigsaw(i, pos, this.palette[state], entity);
            } else if (this.palette[state].is("structure_block")) {
                if ("DATA".equals(Nbt.string(entity, "mode", "")))
                    this.markers.add(new Marker(pos[0], pos[1], pos[2], Nbt.string(entity, "metadata", "")));
            } else if (entity != null) {
                this.data.put(i, entity);
            }
        }
        for (Object o : Nbt.list(nbt, "entities")) {
            Map<String, Object> tag = tag(o);
            List<Object> pos = Nbt.list(tag, "pos");
            this.entities.add(new Entity(real(pos, 0), real(pos, 1), real(pos, 2), Nbt.map(tag, "nbt")));
        }
    }

    private void jigsaw(int index, int[] pos, ModernState state, Map<String, Object> nbt) {
        String orientation = state.get("orientation", "north_up");
        int split = orientation.indexOf('_');
        Dir front = Dir.of(orientation.substring(0, split));
        String joint = Nbt.string(nbt, "joint", front.horizontal() ? "aligned" : "rollable");
        this.jigsaws.add(
            new Jigsaw(
                pos[0],
                pos[1],
                pos[2],
                front,
                Dir.of(orientation.substring(split + 1)),
                Nbt.string(nbt, "name", "minecraft:empty"),
                Nbt.string(nbt, "target", "minecraft:empty"),
                Nbt.string(nbt, "pool", "minecraft:empty"),
                joint.equals("rollable"),
                Nbt.integer(nbt, "placement_priority", 0),
                Nbt.integer(nbt, "selection_priority", 0)));
        this.finalStates.put(index, ModernState.parse(Nbt.string(nbt, "final_state", "minecraft:air")));
    }

    private static ModernState[] palette(List<Object> states) {
        ModernState[] palette = new ModernState[states.size()];
        for (int i = 0; i < palette.length; i++) palette[i] = ModernState.parse(tag(states.get(i)));
        return palette;
    }

    /** {@code getRandomPalette}. */
    private ModernState[] palette(int px, int py, int pz) {
        return this.palettes.length == 1 ? this.palette
            : this.palettes[new Random(Mth.seed(px, py, pz)).nextInt(this.palettes.length)];
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object o) {
        return (List<Object>) o;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> tag(Object o) {
        return (Map<String, Object>) o;
    }

    private static int[] position(List<Object> list) {
        return new int[] { ((Number) list.get(0)).intValue(), ((Number) list.get(1)).intValue(),
            ((Number) list.get(2)).intValue() };
    }

    private static double real(List<Object> list, int i) {
        return ((Number) list.get(i)).doubleValue();
    }

    /** The box of the piece when its origin is written to a position. */
    Box box(int x, int y, int z, Settings s) {
        int mx = s.mirror == Mirror.FRONT_BACK ? 1 - this.sizeX : this.sizeX - 1;
        int mz = s.mirror == Mirror.LEFT_RIGHT ? 1 - this.sizeZ : this.sizeZ - 1;
        return Box.corners(
            x + s.rotation.x(0, 0, s.pivotX, s.pivotZ),
            y,
            z + s.rotation.z(0, 0, s.pivotX, s.pivotZ),
            x + s.rotation.x(mx, mz, s.pivotX, s.pivotZ),
            y + this.sizeY - 1,
            z + s.rotation.z(mx, mz, s.pivotX, s.pivotZ));
    }

    Box box(int x, int y, int z, Rotation rotation) {
        Settings s = new Settings();
        s.rotation = rotation;
        return this.box(x, y, z, s);
    }

    /** Position of a marker once the piece is written. */
    static int[] transform(int px, int py, int pz, int x, int y, int z, Settings s) {
        int mx = s.mirror == Mirror.FRONT_BACK ? -x : x;
        int mz = s.mirror == Mirror.LEFT_RIGHT ? -z : z;
        return new int[] { px + s.rotation.x(mx, mz, s.pivotX, s.pivotZ), py + y,
            pz + s.rotation.z(mx, mz, s.pivotX, s.pivotZ) };
    }

    /** The block of a position in the world once the piece is written, or null if the file has none there. */
    ModernState state(int px, int py, int pz, int x, int y, int z, Settings s) {
        ModernState[] palette = this.palette(px, py, pz);
        for (int i = 0; i < this.blocks.length / 4; i++) {
            if (py + this.blocks[i * 4 + 1] != y) continue;
            int[] at = transform(px, py, pz, this.blocks[i * 4], this.blocks[i * 4 + 1], this.blocks[i * 4 + 2], s);
            if (at[0] == x && at[2] == z) return this.turn(palette[this.blocks[i * 4 + 3]], s);
        }
        return null;
    }

    /** Writes the blocks and entities inside the level. */
    void place(StructureLevel level, int px, int py, int pz, Settings s) {
        this.placeBlocks(level, px, py, pz, s);
        for (Entity e : this.entities) {
            double mx = s.mirror == Mirror.FRONT_BACK ? 1.0D - e.x : e.x;
            double mz = s.mirror == Mirror.LEFT_RIGHT ? 1.0D - e.z : e.z;
            double x = px + entityX(s, mx, mz);
            double z = pz + entityZ(s, mx, mz);
            double y = py + e.y;
            if (level.contains((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)))
                level.entity(x, y, z, s.rotation, s.mirror, e.nbt);
        }
    }

    interface Placer {

        void place(int x, int y, int z, ModernState state);
    }

    /** Every block of the file with its place around the origin, in the order in which the game goes through them. */
    void forEach(Rotation rotation, Placer placer) {
        if (this.order == null) {
            Integer[] sorted = new Integer[this.blocks.length / 4];
            for (int i = 0; i < sorted.length; i++) sorted[i] = i;
            Arrays.sort(
                sorted,
                Comparator.comparingInt((Integer i) -> this.blocks[i * 4 + 1])
                    .thenComparingInt(i -> this.blocks[i * 4])
                    .thenComparingInt(i -> this.blocks[i * 4 + 2]));
            this.order = sorted;
        }
        Settings s = new Settings();
        s.rotation = rotation;
        for (int i : this.order) {
            int x = this.blocks[i * 4];
            int z = this.blocks[i * 4 + 2];
            placer.place(
                rotation.x(x, z, 0, 0),
                this.blocks[i * 4 + 1],
                rotation.z(x, z, 0, 0),
                this.turn(this.palette[this.blocks[i * 4 + 3]], s));
        }
    }

    void placeBlocks(StructureLevel level, int px, int py, int pz, Settings s) {
        Map<Integer, Processors.Block> capped = s.processors.capped() ? this.capped(level, px, py, pz, s) : null;
        ModernState[] palette = this.palette(px, py, pz);
        // blocks with data go last, as the game does
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < this.blocks.length / 4; i++) {
                Map<String, Object> nbt = this.data.get(i);
                if ((nbt != null) != (pass == 1)) continue;
                int bx = this.blocks[i * 4];
                int by = this.blocks[i * 4 + 1];
                int bz = this.blocks[i * 4 + 2];
                int mx = s.mirror == Mirror.FRONT_BACK ? -bx : bx;
                int mz = s.mirror == Mirror.LEFT_RIGHT ? -bz : bz;
                int x = px + s.rotation.x(mx, mz, s.pivotX, s.pivotZ);
                int z = pz + s.rotation.z(mx, mz, s.pivotX, s.pivotZ);
                int y = py + by;
                if (s.terrainMatching ? !level.containsColumn(x, z) : !level.contains(x, y, z)) continue;
                ModernState state = palette[this.blocks[i * 4 + 3]];
                if (state.is("structure_block")) continue;
                ModernState last = this.finalStates.get(i);
                if (s.ignoreAir && (last == null || s.plainJigsaws ? state : last).is("air")) {
                    level.leave(x, s.terrainMatching ? level.surface(x, z) - 1 + by : y, z);
                    continue;
                }
                if (last != null && s.plainJigsaws) {
                    level.set(x, y, z, last, null);
                    continue;
                }
                if (last != null) state = last;
                if (state.is("structure_void")) continue; // the block of the world stays
                Processors.Block block;
                if (capped != null) {
                    block = capped.get(i);
                    if (block == null) continue;
                } else {
                    block = new Processors.Block(x, y, z, state, s.reference);
                    if (!s.processors.process(level, block)) continue;
                }
                if (s.terrainMatching) y = level.surface(x, z) - 1 + by;
                if (level.contains(x, y, z)) level.set(
                    x,
                    y,
                    z,
                    this.turn(block.state, s),
                    block.loot == null ? nbt : Collections.singletonMap("LootTable", block.loot));
            }
        }
    }

    /** All blocks of a piece as its processors leave them, by index; those that rot away are missing. */
    private Map<Integer, Processors.Block> capped(StructureLevel level, int px, int py, int pz, Settings s) {
        Map<Integer, Processors.Block> result = new LinkedHashMap<>();
        ModernState[] palette = this.palette(px, py, pz);
        for (int i : this.gameOrder(palette)) {
            int[] at = transform(px, py, pz, this.blocks[i * 4], this.blocks[i * 4 + 1], this.blocks[i * 4 + 2], s);
            ModernState state = this.finalStates.getOrDefault(i, palette[this.blocks[i * 4 + 3]]);
            if (state.is("structure_block") || state.is("structure_void") || s.ignoreAir && state.is("air")) continue;
            Processors.Block block = new Processors.Block(at[0], at[1], at[2], state, s.reference);
            if (s.processors.process(level, block)) result.put(i, block);
        }
        long seed = new LegacyRandom(level.seed()).forkPositional()
            .seedAt(px, py, pz);
        s.processors.cap(new ArrayList<>(result.values()), seed);
        return result;
    }

    /** Whole blocks first, then the others, then those with data; each by y, x and z ({@code buildInfoList}). */
    private Integer[] gameOrder(ModernState[] palette) {
        Integer[] order = new Integer[this.blocks.length / 4];
        for (int i = 0; i < order.length; i++) order[i] = i;
        Arrays.sort(
            order,
            Comparator
                .comparingInt(
                    (Integer i) -> this.data.containsKey(i) || this.finalStates.containsKey(i) ? 2
                        : palette[this.blocks[i * 4 + 3]].isWhole() ? 0 : 1)
                .thenComparingInt(i -> this.blocks[i * 4 + 1])
                .thenComparingInt(i -> this.blocks[i * 4])
                .thenComparingInt(i -> this.blocks[i * 4 + 2]));
        return order;
    }

    private static double entityX(Settings s, double x, double z) {
        switch (s.rotation) {
            case COUNTERCLOCKWISE_90:
                return s.pivotX - s.pivotZ + z;
            case CLOCKWISE_90:
                return s.pivotX + s.pivotZ + 1 - z;
            case CLOCKWISE_180:
                return s.pivotX + s.pivotX + 1 - x;
            default:
                return x;
        }
    }

    private static double entityZ(Settings s, double x, double z) {
        switch (s.rotation) {
            case COUNTERCLOCKWISE_90:
                return s.pivotX + s.pivotZ + 1 - x;
            case CLOCKWISE_90:
                return s.pivotZ - s.pivotX + x;
            case CLOCKWISE_180:
                return s.pivotZ + s.pivotZ + 1 - z;
            default:
                return z;
        }
    }

    private ModernState turn(ModernState state, Settings s) {
        if (s.mirror != Mirror.NONE) return state.mirror(s.mirror)
            .rotate(s.rotation);
        if (s.rotation == Rotation.NONE) return state;
        return this.turned.computeIfAbsent(s.rotation, r -> new HashMap<>())
            .computeIfAbsent(state, k -> k.rotate(s.rotation));
    }
}
