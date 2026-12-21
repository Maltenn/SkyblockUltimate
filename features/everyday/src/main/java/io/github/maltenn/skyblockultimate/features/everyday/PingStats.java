package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import java.util.ArrayDeque;
import java.util.Arrays;

final class PingStats {
    private record Pong(long at, long millis) {}
    private final ArrayDeque<Pong> pongs = new ArrayDeque<>();
    private Long ping, jitter;

    void accept(ConnectionSample s) {
        if (s.fresh()) pongs.clear();
        while (!pongs.isEmpty() && s.atMillis() - pongs.getFirst().at >= 15_000) pongs.removeFirst();
        for (long rtt : s.pings()) {
            if (pongs.size() == 60) pongs.removeFirst();
            pongs.add(new Pong(s.atMillis(), rtt));
        }
        jitter = null;
        if (pongs.isEmpty()) {
            // Hypixel lists 1 ms for everyone: a placeholder, not a measurement.
            ping = s.listedLatency() == null || s.listedLatency() <= 1 ? null : s.listedLatency().longValue();
            return;
        }
        long[] samples = new long[pongs.size()];
        long[] differences = new long[samples.length - 1];
        int i = 0;
        for (Pong p : pongs) {
            samples[i] = p.millis;
            if (i > 0) differences[i - 1] = Math.abs(samples[i] - samples[i - 1]);
            i++;
        }
        ping = median(samples);
        if (i > 1) jitter = median(differences);
    }

    private static long median(long[] values) {
        Arrays.sort(values);
        return (values[(values.length - 1) / 2] + values[values.length / 2] + 1) / 2;
    }

    Long ping() { return ping; }
    Long jitter() { return jitter; }
    String source() { return ping == null ? null : pongs.isEmpty() ? "listed" : "pong"; }
}
