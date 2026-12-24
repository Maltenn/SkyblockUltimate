package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Jacob's contest (roadmap area 6, feature 3), from the tab list's {@code Jacob's Contest} widget:
 * the next contest's crops and when it starts. An alert a few minutes before a contest with one of
 * your crops ({@code garden.contest.crops}, empty for any). Fires {@code garden.contest_soon}
 * (fields {@code crops}, {@code minutes}). The widget's wording during a contest is not recorded
 * yet; only the "Starts In" form is (2026-12-14 live recording).
 */
@RegisterFeature(id = "garden.contest", islands = {"garden"})
public final class ContestWatch implements Feature {
    public static final ValueKey<String> CROPS = ValueKey.of("garden.contest_crops", String.class);
    public static final ValueKey<Long> STARTS_IN = ValueKey.of("garden.contest_starts_in", Long.class);
    /**
     * Whether a Jacob's contest is running now: the event timers' {@code event.jacobs_contest.active}
     * value, computed from the SkyBlock calendar (no game text).
     */
    public static final ValueKey<Boolean> RUNNING = ValueKey.of("event.jacobs_contest.active", Boolean.class);
    public static final Setting<String> WANTED = Setting.text("garden.contest.crops", "");
    public static final Setting<Long> WARN_MINUTES = Setting.wholeNumber("garden.contest.warn_minutes", 2, 0, 30);

    /** Contests start an hour apart and the tab list rounds to minutes: closer than this is the same one. */
    private static final long SAME_CONTEST = 10 * 60_000;
    /** Start of the contest last warned about, so coming back to the Garden does not repeat it. */
    private static final AcrossWarps<AtomicLong> WARNED = new AcrossWarps<>(() -> new AtomicLong(Long.MIN_VALUE / 2));

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        ValuePublisher<String> crops = context.own(values.publish(CROPS));
        ValuePublisher<Long> startsIn = context.own(values.publish(STARTS_IN));
        InstantSource clock = context.service(InstantSource.class);
        AtomicLong warned = WARNED.of(values);

        GardenTab.watch(context, "Jacob's Contest", widget -> {
            if (widget.isEmpty()) {
                return;
            }
            TabWidget w = widget.get();
            List<String> next = new ArrayList<>();
            OptionalLong seconds = OptionalLong.empty();
            for (String line : w.lines()) {
                var start = GardenPatterns.START.compiled().matcher(line);
                var crop = GardenPatterns.CROP.compiled().matcher(line);
                if (start.matches()) seconds = GardenTab.seconds(start.group("time"));
                else if (crop.matches()) next.add(name(crop.group("crop").strip()));
            }
            crops.set(String.join(", ", next));
            if (seconds.isEmpty()) {
                startsIn.clear();
                return;
            }
            long s = seconds.getAsLong();
            startsIn.set(s);
            long start = clock.millis() + s * 1000;
            long warnAt = settings.get(WARN_MINUTES) * 60;
            if (Math.abs(start - warned.get()) >= SAME_CONTEST && warnAt > 0 && s <= warnAt
                    && wanted(settings.get(WANTED), next)) {
                warned.set(start);
                String list = String.join(", ", next);
                alerts.notice("minecraft:wheat", "Jacob's contest in " + Math.max(1, s / 60) + "m"
                        + (list.isEmpty() ? "" : " · " + list), 3);
                alerts.sound(Alerts.Sound.BELL);
                triggers.fire(Id.of("garden.contest_soon"), Map.of("crops", list, "minutes", s / 60));
            }
        });
    }

    /** The widget says Melon Slice (Skyblocker JacobsContestWidget.java). Everything else here says Melon. */
    private static String name(String crop) {
        String known = ContestPace.crop(crop);
        return known.isEmpty() ? crop : known;
    }

    /** True when no crop is chosen, or one of the contest's crops is. */
    static boolean wanted(String setting, List<String> crops) {
        List<String> wanted = Arrays.stream(setting.split(",")).map(c -> c.strip().toLowerCase(Locale.ROOT))
                .map(c -> c.equals("melon slice") ? "melon" : c).filter(c -> !c.isEmpty()).toList();
        return wanted.isEmpty() || crops.stream().anyMatch(c -> wanted.contains(c.toLowerCase(Locale.ROOT)));
    }
}
