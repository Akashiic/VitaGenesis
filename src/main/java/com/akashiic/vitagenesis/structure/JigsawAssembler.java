package com.akashiic.vitagenesis.structure;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import com.google.gson.JsonObject;

/**
 * Builds a structure out of pieces that join at their jigsaws, draw for draw as the game does
 * ({@code JigsawPlacement}):
 * the same random gives the same structure.
 */
final class JigsawAssembler {

    /** Ground of the world where a structure starts. */
    interface Ground {

        /** Y of the first free block above the terrain, fluids included. */
        int firstFree(int x, int z);
    }

    /** Whether a structure may be somewhere, which depends on the biome. */
    interface Place {

        Place ANY = (x, y, z) -> true;

        boolean allows(int x, int y, int z);
    }

    /** Vertical room for the pieces. */
    static final class Limits {

        final int minY;
        final int maxY;
        /** Whether the first piece may not leave the room either. */
        final boolean strict;

        Limits(int minY, int maxY, boolean strict) {
            this.minY = minY;
            this.maxY = maxY;
            this.strict = strict;
        }
    }

    /** Space that is still free: a box without the boxes of the pieces in it. */
    private static final class Free {

        final Box limit;
        final List<Box> taken = new ArrayList<>();

        Free(Box limit) {
            this.limit = limit;
        }

        boolean fits(Box box) {
            if (!this.limit.contains(box)) return false;
            for (Box b : this.taken) if (b.intersects(box)) return false;
            return true;
        }
    }

    private static final class State {

        final PoolPiece piece;
        final Free free;
        final int depth;

        State(PoolPiece piece, Free free, int depth) {
            this.piece = piece;
            this.free = free;
            this.depth = depth;
        }
    }

    private static final int EXPANSION_MAX_HEIGHT = 16;
    private static final int GROUND_LEVEL_DELTA = 1;

    private final GameData data;
    private final int maxDepth;
    private final boolean expansionHack;
    private final PoolAliases aliases;
    private final Ground ground;
    private final Random random;
    private final List<PoolPiece> pieces = new ArrayList<>();
    /** Pieces whose jigsaws are still open: a higher placement priority first, then in order. */
    private final TreeMap<Integer, ArrayDeque<State>> open = new TreeMap<>(Collections.reverseOrder());

    private JigsawAssembler(GameData data, int maxDepth, boolean expansionHack, PoolAliases aliases, Ground ground,
        Random random) {
        this.data = data;
        this.maxDepth = maxDepth;
        this.expansionHack = expansionHack;
        this.aliases = aliases;
        this.ground = ground;
        this.random = random;
    }

    /**
     * @param json   the structure ({@code worldgen/structure})
     * @param x      position the structure starts at: the corner of a chunk
     * @param y      drawn start height
     * @param limits room of the pieces
     * @param ground the terrain; only asked by structures that stand on it
     * @return the pieces, or null if the structure does not fit
     */
    static List<PoolPiece> assemble(GameData data, JsonObject json, int x, int y, int z, long seed, Random random,
        Limits limits, Ground ground) {
        return assemble(data, json, x, y, z, seed, random, limits, ground, Place.ANY);
    }

    /** @param place asked for the middle of the first piece */
    static List<PoolPiece> assemble(GameData data, JsonObject json, int x, int y, int z, long seed, Random random,
        Limits limits, Ground ground, Place place) {
        PoolAliases aliases = PoolAliases.create(json.getAsJsonArray("pool_aliases"), x, y, z, seed);
        int size = json.get("size")
            .getAsInt();
        JigsawAssembler a = new JigsawAssembler(
            data,
            size,
            json.get("use_expansion_hack")
                .getAsBoolean(),
            aliases,
            ground,
            random);
        Rotation rotation = Rotation.random(random);
        Pool pool = data.pool(
            aliases.lookup(
                json.get("start_pool")
                    .getAsString()));
        Element element = pool.random(random);
        if (element == Element.EMPTY) return null;
        int ax = x;
        int ay = y;
        int az = z;
        if (json.has("start_jigsaw_name")) {
            Template.Jigsaw anchor = anchor(
                element.shuffledJigsaws(x, y, z, rotation, random),
                json.get("start_jigsaw_name")
                    .getAsString());
            if (anchor == null) return null;
            ax = anchor.x;
            ay = anchor.y;
            az = anchor.z;
        }
        int px = x - (ax - x);
        int py = y - (ay - y);
        int pz = z - (az - z);
        PoolPiece centre = new PoolPiece(
            element,
            px,
            py,
            pz,
            GROUND_LEVEL_DELTA,
            rotation,
            element.box(px, py, pz, rotation));
        Box box = centre.box;
        int cx = (box.maxX + box.minX) / 2;
        int cz = (box.maxZ + box.minZ) / 2;
        int bottom = json.has("project_start_to_heightmap") ? y + ground.firstFree(cx, cz) : py;
        centre.move(0, bottom - (box.minY + GROUND_LEVEL_DELTA), 0);
        if (limits.strict && (centre.box.minY < limits.minY || centre.box.maxY > limits.maxY)) return null;
        int cy = bottom + ay - y;
        if (!place.allows(cx, cy, cz)) return null;
        a.pieces.add(centre);
        if (size > 0) {
            int reach = json.get("max_distance_from_center")
                .isJsonPrimitive()
                    ? json.get("max_distance_from_center")
                        .getAsInt()
                    : json.getAsJsonObject("max_distance_from_center")
                        .get("horizontal")
                        .getAsInt();
            Free free = new Free(
                new Box(
                    cx - reach,
                    Math.max(cy - reach, limits.minY),
                    cz - reach,
                    cx + reach,
                    Math.min(cy + reach, limits.maxY),
                    cz + reach));
            free.taken.add(centre.box);
            a.addChildren(centre, free, 0);
            while (!a.open.isEmpty()) {
                Map.Entry<Integer, ArrayDeque<State>> first = a.open.firstEntry();
                State state = first.getValue()
                    .poll();
                if (first.getValue()
                    .isEmpty()) a.open.remove(first.getKey());
                a.addChildren(state.piece, state.free, state.depth);
            }
        }
        return a.pieces;
    }

    private static Template.Jigsaw anchor(List<Template.Jigsaw> jigsaws, String name) {
        for (Template.Jigsaw j : jigsaws) if (name.equals(j.name)) return j;
        return null;
    }

    private void addChildren(PoolPiece source, Free context, int depth) {
        Free inside = null;
        for (Template.Jigsaw from : source.element
            .shuffledJigsaws(source.x, source.y, source.z, source.rotation, this.random)) {
            Pool pool = this.data.pool(this.aliases.lookup(from.pool));
            if (pool == null || pool.empty() && !pool.name.equals(Pool.EMPTY)) continue;
            Pool fallback = pool.fallback();
            if (fallback == null || fallback.empty() && !fallback.name.equals(Pool.EMPTY)) continue;
            Free free = context;
            if (source.box.contains(from.x + from.front.dx, from.y + from.front.dy, from.z + from.front.dz)) {
                if (inside == null) inside = new Free(source.box);
                free = inside;
            }
            List<Element> candidates = new ArrayList<>();
            if (depth != this.maxDepth) candidates.addAll(pool.shuffled(this.random));
            candidates.addAll(fallback.shuffled(this.random));
            this.attach(source, from, candidates, free, depth);
        }
    }

    /** Places the first candidate that fits the jigsaw. */
    private void attach(PoolPiece source, Template.Jigsaw from, List<Element> candidates, Free free, int depth) {
        int sourceY = source.box.minY;
        int fromLocalY = from.y - sourceY;
        int tx = from.x + from.front.dx;
        int ty = from.y + from.front.dy;
        int tz = from.z + from.front.dz;
        int surface = Integer.MIN_VALUE;
        for (Element element : candidates) {
            if (element == Element.EMPTY) return;
            for (Rotation rotation : Rotation.shuffled(this.random)) {
                List<Template.Jigsaw> jigsaws = element.shuffledJigsaws(0, 0, 0, rotation, this.random);
                int expandTo = this.expansion(element, rotation, jigsaws);
                for (Template.Jigsaw to : jigsaws) {
                    if (!from.canAttach(to)) continue;
                    int px = tx - to.x;
                    int py = ty - to.y;
                    int pz = tz - to.z;
                    Box raw = element.box(px, py, pz, rotation);
                    int deltaY = fromLocalY - to.y + from.front.dy;
                    int boxY;
                    if (source.element.rigid && element.rigid) {
                        boxY = sourceY + deltaY;
                    } else {
                        if (surface == Integer.MIN_VALUE) surface = this.ground.firstFree(from.x, from.z);
                        boxY = surface - to.y;
                    }
                    int up = boxY - raw.minY;
                    Box box = raw.moved(0, up, 0);
                    if (expandTo > 0) box = box.reaching(box.minY + Math.max(expandTo + 1, box.maxY - box.minY));
                    if (!free.fits(box)) continue;
                    free.taken.add(box);
                    int groundDelta = element.rigid ? source.groundLevelDelta - deltaY : GROUND_LEVEL_DELTA;
                    PoolPiece piece = new PoolPiece(element, px, py + up, pz, groundDelta, rotation, box);
                    int junctionY;
                    if (source.element.rigid) {
                        junctionY = sourceY + fromLocalY;
                    } else if (element.rigid) {
                        junctionY = boxY + to.y;
                    } else {
                        junctionY = surface + deltaY / 2;
                    }
                    source.junctions
                        .add(new PoolPiece.Junction(tx, junctionY - fromLocalY + source.groundLevelDelta, tz, deltaY));
                    piece.junctions
                        .add(new PoolPiece.Junction(from.x, junctionY - to.y + groundDelta, from.z, -deltaY));
                    this.pieces.add(piece);
                    if (depth + 1 <= this.maxDepth)
                        this.open.computeIfAbsent(from.placementPriority, k -> new ArrayDeque<>())
                            .add(new State(piece, free, depth + 1));
                    return;
                }
            }
        }
    }

    /** Extra height a low piece needs for the pieces that will stand in it. */
    private int expansion(Element element, Rotation rotation, List<Template.Jigsaw> jigsaws) {
        if (!this.expansionHack) return 0;
        Box box = element.box(0, 0, 0, rotation);
        if (box.spanY() > EXPANSION_MAX_HEIGHT) return 0;
        int most = 0;
        for (Template.Jigsaw j : jigsaws) {
            if (!box.contains(j.x + j.front.dx, j.y + j.front.dy, j.z + j.front.dz)) continue;
            Pool child = this.data.pool(this.aliases.lookup(j.pool));
            if (child == null) continue;
            Pool fallback = child.fallback();
            most = Math.max(most, Math.max(child.maxSize(), fallback == null ? 0 : fallback.maxSize()));
        }
        return most;
    }
}
