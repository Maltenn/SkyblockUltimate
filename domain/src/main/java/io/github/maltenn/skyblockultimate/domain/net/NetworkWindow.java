package io.github.maltenn.skyblockultimate.domain.net;

import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.ArrayList;
import java.util.List;

/** Client-thread accumulator. Keep the two preceding arrivals across window boundaries. */
public final class NetworkWindow {
    private final List<Long> pings = new ArrayList<>(40);
    private long start, client, heartbeat, gap, clientGap;
    private boolean started, hasClient, seen;
    private int id, first, count;
    private Long time, arrival;

    private void start(long nanos) {
        if (!started) {
            start = nanos;
            started = true;
        }
    }

    public void serverTick(int value, long nanos) {
        start(nanos);
        if (seen && value == id) return;
        if (seen) gap = Math.max(gap, nanos - heartbeat);
        if (count++ == 0) first = value;
        seen = true;
        heartbeat = nanos;
        id = value;
    }

    public void clientTick(long nanos) {
        start(nanos);
        if (hasClient) clientGap = Math.max(clientGap, nanos - client);
        client = nanos;
        hasClient = true;
    }

    public void gameTime(long value, long nanos) {
        start(nanos);
        time = value;
        arrival = nanos / 1_000_000;
    }

    public void pong(long rtt, long nanos) {
        start(nanos);
        if (pings.size() < 40) pings.add(rtt);
    }

    public Facts.Network close(long nanos, Integer listedLatency, boolean tickHook) {
        return close(nanos, listedLatency, tickHook, null);
    }

    public Facts.Network close(long nanos, Integer listedLatency, boolean tickHook, Long defaultClockTicks) {
        start(nanos);
        var fact = new Facts.Network(nanos / 1_000_000, (nanos - start) / 1_000_000,
                tickHook ? count : null, tickHook ? gap / 1_000_000 : null,
                tickHook && seen ? (nanos - heartbeat) / 1_000_000 : null,
                tickHook && count > 0 ? first : null, tickHook && count > 0 ? id : null,
                time, arrival, pings, listedLatency, clientGap / 1_000_000, defaultClockTicks);
        clear();
        start = nanos;
        return fact;
    }

    private void clear() {
        count = 0;
        gap = clientGap = 0;
        arrival = time = null;
        pings.clear();
    }

    public void reset() {
        clear();
        started = seen = hasClient = false;
    }
}
