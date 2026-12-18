package io.github.maltenn.skyblockultimate.core.party;

import java.time.InstantSource;
import java.util.ArrayDeque;

/** One client-thread queue for all party consumers on a connection. */
public final class PartyRequestGate {
    private final InstantSource clock;
    private final ArrayDeque<Long> sends = new ArrayDeque<>();
    private boolean enabled = true;
    private boolean pending;
    private boolean retry;

    public PartyRequestGate(InstantSource clock) {
        this.clock = clock;
    }

    public boolean available() {
        return enabled;
    }

    public boolean request() {
        pending = enabled;
        return pending;
    }

    public boolean due() {
        if (!pending) return false;
        long now = clock.millis();
        while (!sends.isEmpty() && now - sends.getFirst() >= 60_000) sends.removeFirst();
        if (sends.size() >= 6 || (!sends.isEmpty() && now - sends.getLast() < 5_000)) return false;
        pending = false;
        return true;
    }

    public void sent() {
        sends.addLast(clock.millis());
    }

    public void answered() {
        retry = false;
    }

    public void error(String reason) {
        switch (reason) {
            case "RATE_LIMITED" -> {
                pending = enabled && !retry;
                retry = pending;
            }
            case "DISABLED", "INVALID_PACKET_VERSION", "NO_LONGER_SUPPORTED" -> enabled = pending = false;
            default -> answered();
        }
    }

    public void reset() {
        sends.clear();
        enabled = true;
        pending = retry = false;
    }
}
