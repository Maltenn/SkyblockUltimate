package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.Optional;

/**
 * What the player is doing right now: what they picked, else what their own actions say. Never the island alone. A guide
 * for something begins with the first real action or the player's pick, not with arriving (Marc, 2026-12-30). Marks and
 * ground lines of features that belong to something else rest meanwhile; that is one table in core
 * ({@code ActivityTable}), so features need no check of their own for it. Client thread only.
 */
@Experimental
public interface Doing {
    /** The {@link Activity#id()}, absent while nothing is known. */
    ValueKey<String> NOW = ValueKey.of("player.doing", String.class);
    /** Whether the player picked it. */
    ValueKey<Boolean> PICKED = ValueKey.of("player.doing_picked", Boolean.class);

    /** One such action alone settles it: a honeyhive looted, the Commissions menu opened. */
    double SURE = 2;
    /** Enough while nothing else is going on. */
    double LIKELY = 1;

    Optional<Activity> now();

    /** What the player picked, until they pick again, go over to something else for good, or stop for long. */
    Optional<Activity> picked();

    default boolean is(Activity activity) {
        return now().filter(activity::equals).isPresent();
    }

    /**
     * The player did something that belongs to this activity. Only for what they did themselves.
     *
     * @param proof how much it says, up to {@link #SURE}. What was said before halves every 45 seconds
     */
    void did(Activity activity, double proof);

    /** The player picks one, or empty to leave it to what they do. */
    void pick(Optional<Activity> activity);

    /**
     * Whether a guide for this may show by itself: the player is at it, or wants no part in all this. For the parts of a
     * feature that lead somewhere, where the rest of it always shows.
     */
    boolean begun(Activity activity);

    /** Called after {@link #now} or {@link #picked} changed. */
    Subscription onChange(Runnable listener);

    /** Switches it on until the handle is closed. Off, nothing is known and nothing rests. */
    Handle follow();

    @Experimental
    interface Handle extends Subscription {
        /**
         * @param detect false: only what the player picks counts
         * @param rest false: marks and lines of other activities stay
         */
        void set(boolean detect, boolean rest);

        /** The player is on this island now, our id ({@link Islands#id}). Another one than before begins most things anew. */
        void arrived(String island);
    }
}
