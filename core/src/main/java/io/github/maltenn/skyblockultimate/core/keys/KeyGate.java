package io.github.maltenn.skyblockultimate.core.keys;

import java.util.function.LongSupplier;

/** Shared by all keys. The caller offers at most one candidate per tick. */
public final class KeyGate {
    private final LongSupplier gap;
    private boolean sent;
    private long last;

    public KeyGate(LongSupplier gap) {
        this.gap = gap;
    }

    public boolean allow(long nowMillis) {
        if (sent && nowMillis >= last && nowMillis - last < gap.getAsLong()) {
            return false;
        }
        sent = true;
        last = nowMillis;
        return true;
    }
}
