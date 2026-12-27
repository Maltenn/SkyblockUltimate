package io.github.maltenn.skyblockultimate.api.track;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;

/**
 * Named counters for one tracker (coins, skill XP, drops), kept per SkyBlock profile.
 *
 * <p>Each counter has a session amount (since the game started, the profile changed or the
 * player reset it) and a total that is saved. Rates use active time only: time between two
 * additions counts while the gap is shorter than {@link Trackers#IDLE_AFTER}, so a break does not
 * drag the rate down. Used on the client thread.
 */
@Experimental
public interface Tracker {
    /** Persistent per-profile text, independent of session counters and activity time. */
    Optional<String> label(String key);

    void setLabel(String key, String value);

    /** Deletes a saved label on this profile, if present. */
    void removeLabel(String key);

    /** Adds to a counter's session and total amount and marks the tracker active now. */
    void add(String counter, double amount);

    /**
     * Adds what the player earned, spent or did: like {@link #add}, but nothing is counted while the player has paused
     * the trackers ({@link Trackers#paused}). A tracker that uses this also stops its clock then. Counters that hold
     * state, such as kills since the last rare drop, use {@link #add} and go on.
     *
     * @return false while paused
     */
    @Experimental
    default boolean count(String counter, double amount) {
        add(counter, amount);
        return true;
    }

    /** Replaces one total and clears its session delta and periods, without marking the tracker active. */
    void replace(String counter, double total);

    /** Amount this session. */
    double session(String counter);

    /** Snapshot of the counters used this session, for ranked breakdowns. */
    Set<String> sessionCounters();

    /** Amount ever recorded on this profile. */
    double total(String counter);

    /** Session amount per hour of active time; 0 until 20 seconds of activity have passed. */
    double perHour(String counter);

    /** Active time this session. */
    Duration activeTime();

    /**
     * Amount in one period. Days, weeks, months and mayors are saved with the totals, survive a restart and a session
     * reset, and count from the version that brought them.
     */
    @Experimental
    default double amount(TrackPeriod period, String counter) {
        return switch (period) {
            case SESSION -> session(counter);
            case TOTAL -> total(counter);
            default -> 0;
        };
    }

    /** Active time in one period; zero for {@link TrackPeriod#TOTAL}, which was never timed. */
    @Experimental
    default Duration activeTime(TrackPeriod period) {
        return period == TrackPeriod.SESSION ? activeTime() : Duration.ZERO;
    }

    /**
     * Writes the profile's counters and labels to the disk before it returns, the backup of the file included. For
     * text the player asked to forget: a removed label otherwise stays in the backup until the save after the next.
     */
    @Experimental
    default void erase() {
    }

    /** Clears the session amounts and active time. Totals stay. */
    void resetSession();

    /**
     * Runs after every {@link #resetSession}, also when the player types {@code /sbu tracker reset}. Whoever shows
     * session amounts shows them again here, and drops its own copy of them. Hand the result to {@code context.own(...)}.
     */
    Subscription onReset(Runnable listener);
}
