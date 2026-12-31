package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.time.PcClock;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Says once per start of the game that the PC clock is wrong, since every event timer counts from it. */
@RegisterFeature(id = "everyday.clock_check", where = RegisterFeature.Where.HYPIXEL)
public final class ClockCheck implements Feature {
    public static final Setting<Long> SECONDS = Setting.wholeNumber("everyday.clock_check.seconds", 5, 3, 60);
    private static final AcrossWarps<AtomicBoolean> TOLD = new AcrossWarps<>(AtomicBoolean::new);

    @Override public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        var settings = context.service(Settings.class);
        settings.get(SECONDS);
        var told = TOLD.of(values);
        Consumer<Optional<Long>> check = value -> value.ifPresent(off -> {
            if (Math.abs(off) < settings.get(SECONDS) || told.getAndSet(true)) return;
            context.service(Alerts.class).chat("Your PC clock is "
                    + ReminderWords.length(Duration.ofSeconds(Math.abs(off))) + (off > 0 ? " fast" : " slow")
                    + ", so event timers are wrong. Sync the time in your system settings.");
        });
        context.own(values.observe(PcClock.OFF_SECONDS, check));
        // Often known on the title screen already, and then it does not change any more.
        check.accept(values.get(PcClock.OFF_SECONDS));
    }
}
