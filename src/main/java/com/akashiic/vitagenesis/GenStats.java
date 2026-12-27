package com.akashiic.vitagenesis;

/** Time spent in each stage of the generator since the server started (main thread only). */
public final class GenStats {

    public static final String[] STAGES = { "terrain", "decoration", "fluids", "oceans", "nether terrain",
        "nether decoration", "overworld terrain", "overworld decoration", "end terrain",
        "end decoration" };

    public static final int TERRAIN = 0;
    public static final int DECORATION = 1;
    public static final int FLUIDS = 2;
    /** Chunks with a sea, river or swamp or not. */
    public static final int OCEANS = 3;
    public static final int NETHER = 4;
    /** With its light. */
    public static final int NETHER_DECORATION = 5;
    /** From the floor to the sky. */
    public static final int OVERWORLD = 6;
    /** Trees and plants, with their light. */
    public static final int OVERWORLD_DECORATION = 7;
    public static final int END = 8;
    public static final int END_DECORATION = 9;

    /** Buckets per doubling of the time: a percentile is at most 1/8 above the real one. */
    private static final int STEPS = 8;
    /** Times under 2^10 ns share the first bucket, the longest ones (over a minute) the last. */
    private static final int FIRST = 10;
    private static final int BUCKETS = 1 + 26 * STEPS;

    private static final long[] NANOS = new long[STAGES.length];
    private static final long[] CALLS = new long[STAGES.length];
    private static final long[] MAX = new long[STAGES.length];
    private static final int[][] TIMES = new int[STAGES.length][BUCKETS];

    private GenStats() {}

    public static void add(int stage, long nanos) {
        NANOS[stage] += nanos;
        CALLS[stage]++;
        MAX[stage] = Math.max(MAX[stage], nanos);
        TIMES[stage][bucket(nanos)]++;
    }

    static int bucket(long nanos) {
        if (nanos < 1L << FIRST) return 0;
        int exponent = 63 - Long.numberOfLeadingZeros(nanos);
        int step = (int) (nanos >>> exponent - 3) & STEPS - 1;
        return Math.min(BUCKETS - 1, 1 + (exponent - FIRST) * STEPS + step);
    }

    /** The time below which every call of this bucket is. */
    static long ceiling(int bucket) {
        if (bucket == 0) return 1L << FIRST;
        int exponent = FIRST + (bucket - 1) / STEPS;
        return (long) (STEPS + (bucket - 1) % STEPS + 1) << exponent - 3;
    }

    /**
     * Milliseconds within which this part (0..1) of the calls ended; rounded up to a bucket, never above the longest.
     */
    public static double percentile(int stage, double part) {
        long left = (long) Math.ceil(part * CALLS[stage]);
        if (left == 0L) return 0.0D;
        int bucket = 0;
        while (bucket < BUCKETS - 1 && (left -= TIMES[stage][bucket]) > 0L) bucket++;
        return (bucket == BUCKETS - 1 ? MAX[stage] : Math.min(MAX[stage], ceiling(bucket))) / 1e6;
    }

    /** One line: for each stage the mean, the median, the 95th and 99th percentiles and the longest, and the calls. */
    public static String report() {
        StringBuilder s = new StringBuilder("cost per chunk:");
        for (int i = 0; i < STAGES.length; i++) {
            s.append(
                String.format(
                    " %s %.2f ms (p50 %.2f p95 %.2f p99 %.2f max %.2f, %d)",
                    STAGES[i],
                    CALLS[i] == 0 ? 0.0D : NANOS[i] / 1e6 / CALLS[i],
                    percentile(i, 0.50D),
                    percentile(i, 0.95D),
                    percentile(i, 0.99D),
                    MAX[i] / 1e6,
                    CALLS[i]));
        }
        for (String line : com.akashiic.vitagenesis.feature.ExternalFeatures.report()) s.append("; ")
            .append(line);
        return s.toString();
    }
}
