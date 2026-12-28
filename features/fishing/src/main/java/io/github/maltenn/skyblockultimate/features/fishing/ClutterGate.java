package io.github.maltenn.skyblockultimate.features.fishing;

import java.time.Instant;

/** When things are hidden. A cast counts at once, a crowd after a second, so that somebody walking by starts nothing. */
final class ClutterGate {
    private String reason = "off";
    private Instant pending;

    boolean active() {
        return !reason.equals("off");
    }

    /** Whether the answer changes with time alone, without another bobber or cast. */
    boolean waiting() {
        return pending != null;
    }

    /**
     * @param near bobbers of other players around you
     * @param crowd how many of them start it while you do not fish, in the mode "crowd"
     * @param casting how many have to be there while you fish, 0 for none
     */
    String update(Instant now, int near, boolean fishing, String mode, long crowd, long casting, long linger) {
        String next = mode.equals("always") ? "always"
                : fishing ? (near >= casting ? "fishing" : "off")
                : mode.equals("crowd") && near >= crowd ? "crowded" : "off";
        boolean requested = !next.equals("off");
        if (active() == requested) {
            pending = null;
            reason = next;
        } else {
            if (pending == null) {
                pending = now;
            }
            long wait = active() ? linger : next.equals("crowded") ? 1 : 0;
            if (!now.isBefore(pending.plusSeconds(wait))) {
                reason = next;
                pending = null;
            }
        }
        return reason;
    }
}
