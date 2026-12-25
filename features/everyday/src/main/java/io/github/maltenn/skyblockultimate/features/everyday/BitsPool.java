package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;

/** One profile. Buffer observations until the UUID selects the right tracker file. */
final class BitsPool {
    private static final long HOUR = 3_600_000L;
    long available = -1;
    long until = -1;
    String rank = "";
    long perCookie = FameRanks.perCookie("");
    boolean exact;
    boolean low;
    boolean empty;
    boolean drained;
    boolean waiting;
    /** Loaded from the last session: what it says was already told, so only a change may alert. */
    boolean restored;
    private long drainTold = -1;
    private long exactAt = -1;
    private long anchor = -1;
    private long earned;
    private int cookies;
    private long pendingEarned;
    private Tracker tracker;

    boolean attached() {
        return tracker != null;
    }

    void detach() {
        tracker = null;
        anchor = -1;
        exact = false;
    }

    void attach(Tracker handle) {
        tracker = handle;
        if (rank.isEmpty()) rank = tracker.label("fame_rank").orElse("");
        if (rank.equals(tracker.label("fame_rank").orElse(""))) {
            perCookie = tracker.label("per_cookie").flatMap(SavedNumbers::whole).orElse(perCookie);
        }
        if (until < 0) until = tracker.label("cookie_until").flatMap(SavedNumbers::whole).orElse(-1L);
        if (available < 0) {
            exactAt = tracker.label("exact_at").flatMap(SavedNumbers::whole).orElse(-1L);
            if (exactAt >= 0 || tracker.total("available") > 0 || tracker.label("pool_known").isPresent()) {
                available = (long) tracker.total("available");
                restored = true;
            }
        }
    }

    /** The drain warning comes at most once a day, also across islands and restarts. */
    boolean tellDrain(long now) {
        if (drainTold < 0 && tracker != null) {
            drainTold = tracker.label("drain_told").flatMap(SavedNumbers::whole).orElse(-1L);
        }
        if (drainTold >= 0 && now - drainTold < 86_400_000L) return false;
        drainTold = now;
        if (tracker != null) tracker.setLabel("drain_told", Long.toString(now));
        return true;
    }

    /**
     * Whether the end of the buff is near enough to say: a day before, and an hour before, each once per Cookie. The
     * time left is read again after a warp and can go up by an hour, so only a new Cookie starts this over.
     */
    boolean tellEnding(long now) {
        if (tracker == null || until < 0) return false;
        long left = until - now;
        String told = tracker.label("ending_told").orElse("");
        if (left > 30 * HOUR) {
            if (!told.isEmpty()) tracker.setLabel("ending_told", "");
            return false;
        }
        if (left <= 0 || left > 24 * HOUR || told.equals("hour") || told.equals("day") && left > HOUR) return false;
        tracker.setLabel("ending_told", left > HOUR ? "day" : "hour");
        return true;
    }

    void save() {
        if (tracker == null) return;
        if (available >= 0) tracker.replace("available", available);
        if (pendingEarned > 0) tracker.add("earned", pendingEarned);
        pendingEarned = 0;
        // replace(0) alone cannot distinguish a drained estimate from an unseen pool.
        if (exactAt >= 0) tracker.setLabel("exact_at", Long.toString(exactAt));
        else if (available == 0) tracker.setLabel("pool_known", "true");
        if (until >= 0) tracker.setLabel("cookie_until", Long.toString(until));
        if (!rank.isEmpty()) tracker.setLabel("fame_rank", rank);
        tracker.setLabel("per_cookie", Long.toString(perCookie));
    }

    void rank(String name) {
        if (rank.equalsIgnoreCase(name)) return;
        rank = name;
        perCookie = FameRanks.perCookie(name);
    }

    void read(long amount, long now) {
        if (anchor >= 0 && cookies == 1) {
            long measured = amount - anchor + earned;
            long expected = FameRanks.perCookie(rank);
            if (measured >= expected / 2 && measured <= expected * 3) perCookie = measured;
        }
        anchor = amount;
        cookies = 0;
        earned = 0;
        available = amount;
        exact = true;
        exactAt = now;
    }

    void gain(long amount, boolean cookie) {
        if (cookie) cookies++;
        else anchor = -1; // Compounded Bits would inflate a cookie measurement.
        available = Math.max(0, available) + amount;
        exact = false;
    }

    void earn(long amount) {
        pendingEarned += amount;
        earned += amount;
        if (available >= 0) available = Math.max(0, available - amount);
        exact = false;
    }
}
