package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Map;

/**
 * Whether you are fishing, as {@link FishingTracker#ACTIVE}: a cast, or a catch the panel counted, within
 * {@link FishingTracker#IDLE}. Runs for whoever needs it, so the other fishing cards and alerts do not
 * depend on the panel's switch. It also says that a loot share came in while {@link LootshareRange} is switched
 * off, because Diana profit and the drop alerts tell a shared drop from an own one by that.
 */
final class FishingActivity implements Feature {
    static final SharedReading<FishingActivity> READING = new SharedReading<>(FishingActivity::new);

    private InstantSource clock;
    private Instant last;
    private ValuePublisher<Boolean> active;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        active = context.own(values.publish(FishingTracker.ACTIVE));
        refresh();
        context.own(values.observe(SkyblockValues.BOBBER_TENTHS, tenths -> {
            if (tenths.isPresent() && !values.get(FishingTracker.ACTIVE).orElse(false)) touch();
        }));
        context.scheduler().every(100, this::refresh);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), LootsharePatterns.SHARE, ignored -> {
            if (values.get(LootshareRange.SHARED).isEmpty() && LootshareRange.allowed(values)) {
                context.service(Triggers.class).fire(LootshareRange.RECEIVED, Map.of("matched", false, "distance", -1.0));
            }
        }));
    }

    /** Something was cast or caught just now. */
    void touch() {
        last = clock.instant();
        active.set(true);
    }

    private void refresh() {
        active.set(last != null && Duration.between(last, clock.instant()).compareTo(FishingTracker.IDLE) < 0);
    }
}
