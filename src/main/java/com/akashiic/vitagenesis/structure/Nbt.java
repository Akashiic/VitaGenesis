package com.akashiic.vitagenesis.structure;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * Reads the structure files of the game into plain maps, lists, numbers and strings. The NBT classes of 1.7.10 cannot
 * read the elements of a list of integers, which every block position is.
 */
final class Nbt {

    private Nbt() {}

    static Map<String, Object> read(byte[] gzipped) throws IOException {
        try (DataInputStream in = new DataInputStream(
            new java.io.BufferedInputStream(new GZIPInputStream(new ByteArrayInputStream(gzipped))))) {
            if (in.readByte() != 10) throw new IOException("Not an NBT compound");
            in.readUTF();
            return compound(in);
        }
    }

    private static Map<String, Object> compound(DataInputStream in) throws IOException {
        Map<String, Object> map = new LinkedHashMap<>();
        for (byte type = in.readByte(); type != 0; type = in.readByte()) {
            String name = in.readUTF();
            map.put(name, value(in, type));
        }
        return map;
    }

    private static Object value(DataInputStream in, byte type) throws IOException {
        switch (type) {
            case 1:
                return in.readByte();
            case 2:
                return in.readShort();
            case 3:
                return in.readInt();
            case 4:
                return in.readLong();
            case 5:
                return in.readFloat();
            case 6:
                return in.readDouble();
            case 7: {
                byte[] bytes = new byte[in.readInt()];
                in.readFully(bytes);
                return bytes;
            }
            case 8:
                return in.readUTF();
            case 9: {
                byte element = in.readByte();
                int size = in.readInt();
                List<Object> list = new ArrayList<>(Math.max(size, 0));
                for (int i = 0; i < size; i++) list.add(value(in, element));
                return list;
            }
            case 10:
                return compound(in);
            case 11: {
                int[] ints = new int[in.readInt()];
                for (int i = 0; i < ints.length; i++) ints[i] = in.readInt();
                return ints;
            }
            case 12: {
                long[] longs = new long[in.readInt()];
                for (int i = 0; i < longs.length; i++) longs[i] = in.readLong();
                return longs;
            }
            default:
                throw new IOException("Unknown NBT tag " + type);
        }
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> map(Map<String, Object> tag, String key) {
        Object v = tag == null ? null : tag.get(key);
        return v instanceof Map ? (Map<String, Object>) v : null;
    }

    @SuppressWarnings("unchecked")
    static List<Object> list(Map<String, Object> tag, String key) {
        Object v = tag == null ? null : tag.get(key);
        return v instanceof List ? (List<Object>) v : Collections.emptyList();
    }

    static String string(Map<String, Object> tag, String key, String fallback) {
        Object v = tag == null ? null : tag.get(key);
        return v instanceof String ? (String) v : fallback;
    }

    static int integer(Map<String, Object> tag, String key, int fallback) {
        Object v = tag == null ? null : tag.get(key);
        return v instanceof Number ? ((Number) v).intValue() : fallback;
    }
}
