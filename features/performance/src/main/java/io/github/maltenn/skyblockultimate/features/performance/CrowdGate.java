package io.github.maltenn.skyblockultimate.features.performance;

import java.time.Instant;

/** Debounce the underlying decision independently of any FPS trial. */
final class CrowdGate {
    private String reason = "off";
    private Instant pending;

    boolean active() {
        return !reason.equals("off");
    }

    String update(Instant now, int near, boolean fishing, String mode, long crowd, long casting, long linger) {
        String next = switch (mode) {
            case "always" -> "always";
            case "fishing" -> fishing && near >= casting ? "fishing" : "off";
            default -> fishing ? (near >= casting ? "fishing" : "off") : (near >= crowd ? "crowded" : "off");
        };
        boolean requested = !next.equals("off");
        if (active() == requested) {
            pending = null;
            reason = next;
        } else {
            if (pending == null) {
                pending = now;
            }
            if (!now.isBefore(pending.plusSeconds(active() ? linger : 1))) {
                reason = next;
                pending = null;
            }
        }
        return reason;
    }
}
