package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.Map;

/**
 * How many of today's four bonus commissions are done, per profile, until midnight Hypixel time. Counts the
 * chat line of each finished commission, which needs no tab widget. Whether Hypixel counts at the hand-in
 * instead is not known; it matters only around midnight.
 */
@RegisterFeature(id = "mining.daily_commissions")
public final class DailyCommissions implements Feature {
    private static final String ID = "mining.daily_commissions";
    public static final ValueKey<Long> COUNT = ValueKey.of(ID, Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of(ID + "_left", Long.class);
    public static final ValueKey<Long> RESET = ValueKey.of(ID + "_reset", Long.class);
    /** Counting began during the day: there may have been more. */
    public static final ValueKey<Boolean> PARTIAL = ValueKey.of(ID + "_partial", Boolean.class);

    private InstantSource clock;
    private Values values;
    private Tracker tracker;
    private BonusDay day;
    private ValuePublisher<Long> count, left, reset;
    private ValuePublisher<Boolean> partial;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        var triggers = context.service(Triggers.class);
        count = context.own(values.publish(COUNT));
        left = context.own(values.publish(LEFT));
        reset = context.own(values.publish(RESET));
        partial = context.own(values.publish(PARTIAL));
        load();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), CallPatterns.COMPLETE, ignored -> {
            roll();
            day = day.plusOne();
            tracker.setLabel("day", day.save());
            publish();
            if (day.count() == BonusDay.BONUS) triggers.fire(Id.of("mining.daily_commissions_full"), Map.of());
        }));
        context.scheduler().every(20, () -> {
            roll();
            publish();
        });
    }

    private void load() {
        var saved = tracker.label("day").flatMap(BonusDay::restore);
        day = saved.orElseGet(() -> new BonusDay(FetchurDay.etDate(clock.instant()), 0, true));
        // From here on this profile is counted, so tomorrow is a whole day.
        if (saved.isEmpty() && values.get(SkyblockValues.PROFILE_ID).isPresent()) tracker.setLabel("day", day.save());
        roll();
        publish();
    }

    private void roll() {
        var today = FetchurDay.etDate(clock.instant());
        if (!today.equals(day.date())) day = new BonusDay(today, 0, false);
    }

    private void publish() {
        count.set((long) day.counted());
        left.set((long) day.left());
        partial.set(day.partial());
        // Whole minutes, so nothing that shows it is rebuilt every second.
        reset.set((FetchurDay.secondsToReset(clock.instant()) + 59) / 60 * 60);
    }
}
