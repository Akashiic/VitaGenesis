package com.akashiic.vitagenesis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GenStatsTest {

    @Test
    void everyTimeFitsItsBucket() {
        int last = 0;
        for (long nanos = 1L; nanos < 60_000_000_000L; nanos += 1L + nanos / 50L) {
            int bucket = GenStats.bucket(nanos);
            assertTrue(bucket == last || bucket == last + 1, "bucket skipped at " + nanos);
            assertTrue(nanos < GenStats.ceiling(bucket), "above its bucket: " + nanos);
            if (bucket > 0) assertTrue(GenStats.ceiling(bucket) <= nanos * 1.125D + 1D, "too wide at " + nanos);
            last = bucket;
        }
        assertEquals(GenStats.bucket(Long.MAX_VALUE), GenStats.bucket(1L << 40));
    }

    @Test
    void percentilesOfAKnownSpread() {
        int stage = GenStats.OCEANS; // not used by any other unit test
        assertEquals(0.0D, GenStats.percentile(stage, 0.99D));
        for (int i = 1; i <= 1000; i++) GenStats.add(stage, i * 10_000L); // 0.01 to 10 ms
        assertEquals(5.0D, GenStats.percentile(stage, 0.50D), 5.0D / 8D);
        assertEquals(9.9D, GenStats.percentile(stage, 0.99D), 0.1D);
        assertEquals(10.0D, GenStats.percentile(stage, 1.0D));
    }
}
