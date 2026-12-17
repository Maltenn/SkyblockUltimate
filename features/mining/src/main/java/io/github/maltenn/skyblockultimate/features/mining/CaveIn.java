package io.github.maltenn.skyblockultimate.features.mining;

/** One entrance per server. Repeated entry signals preserve both the clock and its edges. */
final class CaveIn {
    record Tick(long left, long elapsed, boolean warn, boolean closed) {}

    private long start = -1;
    private boolean warned;
    private boolean closed;
    private long duration = 60;
    private long warning = 15;

    void configure(long seconds, long warn) {
        duration = seconds;
        warning = warn;
    }

    void entered(long nowMillis) {
        if (start < 0) start = nowMillis;
    }

    Tick tick(long nowMillis) {
        long elapsed = Math.max(0, nowMillis - start) / 1000;
        long left = closed ? 0 : Math.max(0, duration - elapsed);
        boolean warn = !warned && left > 0 && left <= warning;
        boolean close = !closed && left == 0;
        warned |= warn;
        closed |= close;
        return new Tick(left, elapsed, warn, close);
    }
}
