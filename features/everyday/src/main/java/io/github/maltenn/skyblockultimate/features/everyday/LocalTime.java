package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** The player's own clock, also in the lobby and outside Hypixel. */
@RegisterFeature(id = "everyday.local_time", where = RegisterFeature.Where.ALWAYS)
public final class LocalTime implements Feature {
    public static final ValueKey<String> LOCAL = ValueKey.of("clock.local", String.class);
    public static final ValueKey<Long> LOCAL_HOUR = ValueKey.of("clock.local_hour", Long.class);
    public static final Setting<String> FORMAT = Setting.choice("everyday.local_time.format", "24h", "24h", "12h");
    public static final Setting<Boolean> SECONDS = Setting.toggle("everyday.local_time.seconds", false);
    /** The two choices from when this clock was part of the event timers. */
    static final Setting<String> OLD_FORMAT = Setting.choice("everyday.event_timers.local_format", "24h", "24h", "12h");
    static final Setting<Boolean> OLD_SECONDS = Setting.toggle("everyday.event_timers.local_seconds", false);
    private static final DateTimeFormatter H24 = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter H24_SECONDS = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ENGLISH);
    private static final DateTimeFormatter H12 = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter H12_SECONDS = DateTimeFormatter.ofPattern("h:mm:ss a", Locale.ENGLISH);

    @Override
    public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        var settings = context.service(Settings.class);
        carry(settings, OLD_FORMAT, FORMAT);
        carry(settings, OLD_SECONDS, SECONDS);
        var clock = context.service(InstantSource.class);
        var local = context.own(values.publish(LOCAL));
        var hour = context.own(values.publish(LOCAL_HOUR));
        Runnable update = () -> {
            Instant now = clock.instant();
            ZoneId zone = ZoneId.systemDefault();
            hour.set((long) now.atZone(zone).getHour());
            local.set(text(now, zone, settings.get(FORMAT), settings.get(SECONDS)));
        };
        update.run();
        context.scheduler().every(20, update);
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.local_time")
                .name("Local time").hiddenByDefault().show(Show.ALWAYS).rows(1)
                .placement(Placement.below(Id.of("everyday.event_timers"), 4))
                .content(reader -> reader.get(LOCAL).map(time -> Ui.card(Ui.itemRow("clock", "Time", time)))
                        .orElse(Element.EMPTY))
                .preview(LOCAL, "22:41").build()));
    }

    /** Moves a choice made under the old name, once. */
    private static <T> void carry(Settings settings, Setting<T> old, Setting<T> next) {
        T chosen = settings.get(old);
        if (chosen.equals(old.defaultValue())) return;
        if (settings.get(next).equals(next.defaultValue())) settings.set(next, chosen);
        settings.reset(old);
    }

    static String text(Instant instant, ZoneId zone, String format, boolean seconds) {
        DateTimeFormatter formatter = "12h".equals(format)
                ? (seconds ? H12_SECONDS : H12) : (seconds ? H24_SECONDS : H24);
        return formatter.format(instant.atZone(zone));
    }
}
