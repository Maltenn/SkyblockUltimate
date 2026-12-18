package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.List;
import java.util.Objects;

/** Changes start the clock. A matching sidebar confirms the pair without resetting that clock. */
final class ServerVisit {
    private String island, id;
    private boolean confirmed, settled;
    private long changed;

    boolean change(long now, String mode, String server) {
        if (Objects.equals(mode, island) && Objects.equals(server, id)) return false;
        island = mode;
        id = server;
        changed = now;
        confirmed = settled = false;
        return true;
    }

    void sidebar(long now, List<String> lines) {
        if (confirmed || id == null || island == null || ServerPlaces.skip(island)) return;
        for (String line : lines) {
            if (line.endsWith(" " + id)) {
                confirmed = true;
                return;
            }
        }
    }

    ServerBook.Key settle(long now) {
        if (!confirmed || settled || now - changed < 2000) return null;
        settled = true;
        return new ServerBook.Key(island, id);
    }

    long start(long now) {
        return Math.min(now, changed);
    }

    boolean accepts(long now) {
        return now - changed >= 1000;
    }

    static boolean continues(long now, ServerBook.Entry previous, long minimumSeconds) {
        return previous != null && previous.away(now) < minimumSeconds * 1000;
    }
}
