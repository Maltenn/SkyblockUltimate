package io.github.maltenn.skyblockultimate.core;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;

/** The switch's own activation owns the reminder and optional resume timer. */
public final class PauseReminder {
    private static final ValueKey<Boolean> PAUSED = ValueKey.of("sbu.paused", Boolean.class);
    private static final ValueKey<Long> LEFT = ValueKey.of("sbu.pause_minutes_left", Long.class);

    private PauseReminder() {}

    public static FeatureDescriptor feature() {
        return new FeatureDescriptor(PauseGate.FEATURE, Scope.always(), RulesRating.SAFE, false,
                () -> context -> new Activation(context).start(), () -> List.of(PauseGate.MINUTES));
    }

    private static final class Activation {
        private final FeatureContext context;
        private final Settings settings;
        private final InstantSource clock;
        private final ValuePublisher<Long> left;
        private Subscription timer;
        private Instant end;
        private long displayed;

        Activation(FeatureContext context) {
            this.context = context;
            settings = context.service(Settings.class);
            clock = context.service(InstantSource.class);
            Values values = context.service(Values.class);
            context.own(values.publish(PAUSED)).set(true);
            left = context.own(values.publish(LEFT));
        }

        void start() {
            restart(settings.get(PauseGate.MINUTES));
            context.own(settings.onChange(PauseGate.MINUTES, this::restart));
            context.own(context.service(Hud.class).add(HudWidget.builder("sbu.pause")
                    .system().show(Show.ALWAYS).placement(Placement.screen(Anchor.TOP_LEFT, 4, 4))
                    .preview(LEFT, 9L)
                    .content(values -> Ui.chip(values.get(LEFT).map(m -> "Paused · " + m + "m")
                            .orElse("Paused"), Tone.WARNING))
                    .build()));
        }

        private void restart(long minutes) {
            if (minutes == 0) {
                if (timer != null) {
                    timer.close();
                    timer = null;
                    displayed = 0;
                    left.clear();
                }
                return;
            }
            end = clock.instant().plus(Duration.ofMinutes(minutes));
            display(minutes);
            if (timer == null) timer = context.scheduler().every(20, this::check);
        }

        private void check() {
            Duration remaining = Duration.between(clock.instant(), end);
            if (!remaining.isPositive()) {
                settings.set(PauseGate.SWITCH, false);
                return; // The switch listener has closed this activation.
            }
            display(remaining.minusNanos(1).toMinutes() + 1);
        }

        private void display(long minutes) {
            if (displayed != minutes) {
                displayed = minutes;
                left.set(minutes);
            }
        }
    }
}
