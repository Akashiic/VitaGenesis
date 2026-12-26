package com.akashiic.vitagenesis;

/** Time spent in each stage of the cave generator since the server started (main thread only). */
public final class GenStats {

    public static final String[] STAGES = { "terrain", "decoration", "fluids", "oceans", "nether terrain",
        "nether decoration" };

    public static final int TERRAIN = 0;
    public static final int DECORATION = 1;
    public static final int FLUIDS = 2;
    /** Chunks with a sea, river or swamp or not. */
    public static final int OCEANS = 3;
    public static final int NETHER = 4;
    /** With its light. */
    public static final int NETHER_DECORATION = 5;

    private static final long[] NANOS = new long[STAGES.length];
    private static final long[] CALLS = new long[STAGES.length];

    private GenStats() {}

    public static void add(int stage, long nanos) {
        NANOS[stage] += nanos;
        CALLS[stage]++;
    }

    /** One line per stage: calls and mean milliseconds per call. */
    public static String report() {
        StringBuilder s = new StringBuilder("cost per chunk:");
        for (int i = 0; i < STAGES.length; i++) {
            s.append(
                String
                    .format(" %s %.2f ms (%d)", STAGES[i], CALLS[i] == 0 ? 0.0D : NANOS[i] / 1e6 / CALLS[i], CALLS[i]));
        }
        for (String line : com.akashiic.vitagenesis.feature.ExternalFeatures.report()) s.append("; ")
            .append(line);
        return s.toString();
    }
}
