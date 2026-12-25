package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Session state only. All input times are milliseconds. */
final class AwayBook {
    static final String LIMBO = "limbo", KICKED = "kicked";
    private static final long CAP = 1_800_000;
    /** After a new connection "not on SkyBlock" only means that no location arrived yet. */
    private static final long SETTLE = 5_000;

    record Stay(String kind, long seconds, long count) {}
    record Change(String kind, Stay ended) {}

    private final ArrayDeque<Change> changes = new ArrayDeque<>();
    private final List<Stay> pending = new ArrayList<>();
    private Long limbo, stopped, kick, candidate, left, arrived;
    private long limbos, kicks;
    private boolean reminded;
    private Stay last;

    void stop(long now) {
        if (limbo != null && stopped == null) stopped = now;
        expireCandidate(now);
        if (candidate != null) {
            left = now;
            arrived = null;
        }
    }

    void location(long now, boolean inLimbo, boolean skyblock) {
        // A hello can start the feature before the first location. Give Limbo time to reappear.
        if (stopped != null) {
            if (now - stopped > 10_000 || skyblock) {
                endLimbo(stopped);
            } else if (inLimbo) {
                limbo += Math.max(0, now - stopped);
                stopped = null;
            }
        }
        if (inLimbo && limbo == null) {
            limbo = now;
            changes.add(new Change(LIMBO, null));
        } else if (!inLimbo && limbo != null && stopped == null) {
            endLimbo(now);
        }

        settle(now, skyblock);
        expireCandidate(now);
        if (candidate != null && !skyblock && (arrived == null || now - arrived >= SETTLE)) startKick(candidate);
        if (kick != null && (skyblock || now - kick >= CAP)) {
            finish(new Stay(KICKED, Math.min(CAP, Math.max(0, now - kick)) / 1000, ++kicks));
            kick = null;
        }
    }

    void message(long now, boolean skyblock) {
        expireCandidate(now);
        if (kick != null || candidate != null) return;
        if (skyblock) candidate = now;
        else startKick(now);
    }

    private void settle(long now, boolean skyblock) {
        if (left != null) {
            if (now - left > 10_000) forgetCandidate(); // the game was off, not kicked
            else arrived = now;
            left = null;
        }
        if (arrived != null && skyblock) forgetCandidate(); // the next try got in
    }

    private void expireCandidate(long now) {
        if (candidate != null && arrived == null && left == null && now - candidate >= 15_000) forgetCandidate();
    }

    private void forgetCandidate() { candidate = left = arrived = null; }

    private void startKick(long start) {
        forgetCandidate();
        kick = start;
        reminded = false;
        changes.add(new Change(KICKED, null));
    }

    boolean retry(long now) {
        if (kick == null || reminded || now - kick < 60_000 || now - kick >= CAP) return false;
        reminded = true;
        return true;
    }

    private void endLimbo(long end) {
        finish(new Stay(LIMBO, Math.max(0, end - limbo) / 1000, ++limbos));
        limbo = stopped = null;
    }

    private void finish(Stay stay) {
        last = stay;
        pending.add(stay);
        changes.add(new Change(stay.kind(), stay));
    }

    boolean running() { return limbo != null || kick != null || candidate != null; }

    Change poll() { return changes.poll(); }
    Stay last() { return last; }

    String kind() {
        if (kick != null) return KICKED;
        return limbo != null && stopped == null ? LIMBO : null;
    }

    long seconds(long now) {
        return Math.max(0, now - (kick != null ? kick : limbo)) / 1000;
    }

    List<Stay> take() {
        var result = List.copyOf(pending);
        pending.clear();
        return result;
    }

    static long longest(String label) {
        try {
            return Math.max(0, Long.parseLong(label));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    static String line(List<Stay> stays, long previousBest, long minimum) {
        long limboTime = 0, kickTime = 0, visits = 0, count = 0;
        boolean record = false;
        for (Stay stay : stays) {
            if (stay.kind().equals(KICKED)) {
                count = stay.count();
                if (stay.seconds() < CAP / 1000) kickTime += stay.seconds();
            } else {
                visits = stay.count();
                limboTime += stay.seconds();
                if (previousBest > 0 && stay.seconds() > previousBest) record = true;
            }
        }
        boolean kicked = count > 0;
        long seconds = kicked ? kickTime : limboTime;
        if (seconds < minimum) return "";
        String text = (kicked ? "Kicked out for " : "In Limbo ") + duration(seconds);
        if (!kicked && record) return text + " · longest yet";
        long times = kicked ? count : visits;
        return times > 1 ? text + " · " + times + " times this session" : text;
    }

    static String duration(long seconds) {
        long minutes = seconds / 60;
        if (minutes >= 60) return minutes / 60 + "h" + part(minutes % 60, "m");
        return minutes == 0 ? seconds + "s" : minutes + "m" + part(seconds % 60, "s");
    }

    private static String part(long amount, String unit) {
        return amount == 0 ? "" : " " + amount + unit;
    }
}
