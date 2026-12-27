package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Keeps two features from telling the player the same thing (docs/settings-search.md, "One voice"). The
 * feature that tells it best calls {@link #tell} when it really showed it: its switch was on, and it had
 * something to say. The other asks {@link #told} or {@link #unlessTold} before its own alert and stays quiet. Its triggers and values
 * go on as before, so the player's own rules still work.
 *
 * <p>The order in which two features see one chat line is not fixed. The one that steps back therefore asks
 * one tick later, as {@link #unlessTold} does, unless the first speaks from a trigger the second fires.
 */
@Experimental
public final class OneVoice {
    /** A pet reached its last level. */
    public static final String PET_MAXED = "pet maxed";
    /** A dungeon puzzle was lost. */
    public static final String PUZZLE_FAILED = "puzzle failed";
    /** The End Stone Protector is about to rise. */
    public static final String PROTECTOR_SOON = "protector soon";
    /** A Jacob's contest is about to start. */
    public static final String CONTEST_SOON = "contest soon";
    /** The player asked the Garden not to tell of the contest that is about to start. */
    public static final String CONTEST_UNWANTED = "contest unwanted";
    /** The New Year cake waits at the Baker, or will in a moment. */
    public static final String NEW_YEAR_CAKE = "new year cake";
    /** The rank a Dojo faction quest asks for was reached. */
    public static final String DOJO_QUEST = "dojo quest";

    /** Ticks a promise has to come true. */
    private static final int WAIT = 10;
    private static final Duration FORGET = Duration.ofMinutes(10);
    private static final AcrossWarps<Map<String, Instant>> TOLD = new AcrossWarps<>(HashMap::new);

    private final Map<String, Instant> told;
    private final InstantSource clock;

    private OneVoice(Map<String, Instant> told, InstantSource clock) {
        this.told = told;
        this.clock = clock;
    }

    /** Call on activation. */
    public static OneVoice of(FeatureContext context) {
        return new OneVoice(TOLD.of(context.service(Values.class)),
                context.service(InstantSource.class));
    }

    /** News of a rare drop, by the item's name. */
    public static String drop(String item) {
        return "drop " + item.strip().toLowerCase(Locale.ROOT);
    }

    /** An amount of an item in the sacks that the player asked for, by the item's name. */
    public static String sackGoal(String item) {
        return "sack goal " + item.strip().toLowerCase(Locale.ROOT);
    }

    /** All of an item that the player wanted to craft is there, by the item's name. */
    public static String crafted(String item) {
        return "crafted " + item.strip().toLowerCase(Locale.ROOT);
    }

    /** A caught shard that reached the player's goal, by its price key. */
    public static String shardGoal(String key) {
        return "shard goal " + key;
    }

    /**
     * This feature is about to show it, in a card that the player may have hidden. Call {@link #tell} once it is
     * on screen; otherwise the other features speak after half a second.
     */
    public void promise(String news) {
        tell("promise " + news);
    }

    /** Whether a feature said a moment ago that it is about to show this. */
    public boolean promised(String news) {
        return told("promise " + news);
    }

    /**
     * Shows an alert of the feature whose trigger the other one listens to: at once, or only if the promise made
     * meanwhile does not come true.
     */
    public void unlessPromised(Scheduler scheduler, String news, Runnable alert) {
        if (!promised(news)) {
            alert.run();
            return;
        }
        scheduler.after(WAIT, () -> {
            if (!told(news)) alert.run();
        });
    }

    /** Shows an alert one tick later, unless another feature has told the news by then or keeps its promise. */
    public void unlessTold(Scheduler scheduler, String news, Runnable alert) {
        unlessTold(scheduler, news, 1, alert);
    }

    /** The same after {@code ticks}, for news the other feature reads from somewhere else, such as the inventory. */
    public void unlessTold(Scheduler scheduler, String news, int ticks, Runnable alert) {
        scheduler.after(ticks, () -> {
            if (told(news)) return;
            if (!promised(news)) {
                alert.run();
                return;
            }
            scheduler.after(WAIT, () -> {
                if (!told(news)) alert.run();
            });
        });
    }

    /** The player has just been told this. */
    public void tell(String news) {
        Instant now = clock.instant();
        told.values().removeIf(at -> at.isBefore(now.minus(FORGET)));
        told.put(news, now);
    }

    /** Whether the player was told this within the last {@code within}, ten minutes at most. */
    public boolean told(String news, Duration within) {
        Instant at = told.get(news);
        return at != null && !at.isBefore(clock.instant().minus(within));
    }

    /** Whether the player was told this in the last three seconds: about the same moment. */
    public boolean told(String news) {
        return told(news, Duration.ofSeconds(3));
    }
}
