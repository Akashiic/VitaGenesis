package com.akashiic.vitagenesis.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Turn around the Y axis, in the order of the game (its random draws depend on it). */
enum Rotation {

    NONE,
    CLOCKWISE_90,
    CLOCKWISE_180,
    COUNTERCLOCKWISE_90;

    Dir rotate(Dir dir) {
        Dir d = dir;
        for (int i = 0; i < this.ordinal(); i++) d = d.clockwise();
        return d;
    }

    Rotation then(Rotation next) {
        return values()[this.ordinal() + next.ordinal() & 3];
    }

    /** Rotated x of a position around the pivot. */
    int x(int x, int z, int pivotX, int pivotZ) {
        switch (this) {
            case COUNTERCLOCKWISE_90:
                return pivotX - pivotZ + z;
            case CLOCKWISE_90:
                return pivotX + pivotZ - z;
            case CLOCKWISE_180:
                return pivotX + pivotX - x;
            default:
                return x;
        }
    }

    /** Rotated z of a position around the pivot. */
    int z(int x, int z, int pivotX, int pivotZ) {
        switch (this) {
            case COUNTERCLOCKWISE_90:
                return pivotX + pivotZ - x;
            case CLOCKWISE_90:
                return pivotZ - pivotX + x;
            case CLOCKWISE_180:
                return pivotZ + pivotZ - z;
            default:
                return z;
        }
    }

    static Rotation random(Random random) {
        return values()[random.nextInt(4)];
    }

    static List<Rotation> shuffled(Random random) {
        List<Rotation> list = new ArrayList<>(java.util.Arrays.asList(values()));
        shuffle(list, random);
        return list;
    }

    /** The shuffle of the game ({@code Util.shuffle}). */
    static <T> void shuffle(List<T> list, Random random) {
        for (int i = list.size(); i > 1; i--) {
            int j = random.nextInt(i);
            list.set(i - 1, list.set(j, list.get(i - 1)));
        }
    }
}
