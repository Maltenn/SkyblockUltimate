package io.github.maltenn.skyblockultimate.features.combat;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

/** One visit. Only a chat start supplies a rarity and a reliable cooldown origin. */
final class TrevorHunt {
    record End(String rarity, String zone, String how, long pelts, long seconds) {}

    private Instant start, missing, pending;
    private String tabZone = "", sidebarZone = "";
    private boolean ended;
    String rarity = "", zone = "";
    Long seconds;
    TrevorRings rings = new TrevorRings();

    boolean hunting() { return start != null; }
    boolean baseline() { return hunting() && rarity.isEmpty(); }

    void begin(Instant now, String word, String location) {
        start = now;
        rarity = word.substring(0, 1) + word.substring(1).toLowerCase(Locale.ROOT);
        zone = location;
        tabZone = sidebarZone = "";
        missing = pending = null;
        seconds = null;
        ended = false;
        rings = new TrevorRings();
    }

    private void recover(Instant now) {
        if (!hunting() && !ended) {
            start = now;
            pending = null;
        }
    }

    void tab(Instant now, String time, String location) {
        tabZone = location;
        seconds = null;
        if (time != null) {
            recover(now);
            missing = null;
            if (hunting()) seconds = parse(time);
        } else {
            if (hunting() && missing == null) missing = now;
            if (!hunting() && sidebarZone.isEmpty()) ended = false;
        }
        reconcile(now);
    }

    void sidebar(Instant now, String location) {
        sidebarZone = location;
        if (!location.isEmpty()) recover(now);
        else if (tabZone.isEmpty()) ended = false;
        reconcile(now);
    }

    void reconcile(Instant now) {
        if (!hunting() || (!baseline() && !now.isAfter(start.plusSeconds(5)))) return;
        if (!tabZone.isEmpty()) zone = tabZone;
        else if (!sidebarZone.isEmpty()) zone = sidebarZone;
    }

    boolean gone(Instant now) {
        return missing != null && !now.isBefore(missing.plusSeconds(10));
    }

    End finish(Instant now, String how, long pelts, long cooldown) {
        if (!hunting()) return null;
        End end = new End(rarity, zone, how, pelts, Duration.between(start, now).toSeconds());
        if (!baseline() && now.isBefore(start.plusSeconds(cooldown))) pending = start;
        start = missing = null;
        seconds = null;
        zone = rarity = "";
        rings = new TrevorRings();
        // A lost widget can reappear during the same hunt. For explicit
        // endings wait for stale tab/sidebar lines to clear before recovery.
        ended = !how.equals("gone");
        return end;
    }

    long readyIn(Instant now, long cooldown) {
        return pending == null ? 0 : Math.max(0, cooldown - Duration.between(pending, now).toSeconds());
    }

    boolean ready(Instant now, long cooldown) {
        if (pending == null || readyIn(now, cooldown) > 0) return false;
        pending = null;
        return true;
    }

    private static Long parse(String text) {
        String rest = text.strip();
        int m = rest.indexOf('m');
        try {
            long minutes = m < 0 ? 0 : Integer.parseUnsignedInt(rest.substring(0, m));
            rest = rest.substring(m + 1).strip();
            if (minutes < 0) return null;
            if (rest.isEmpty() && m >= 0) return minutes * 60;
            if (!rest.endsWith("s")) return null;
            int seconds = Integer.parseUnsignedInt(rest.substring(0, rest.length() - 1));
            return seconds < 0 ? null : minutes * 60 + seconds;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
