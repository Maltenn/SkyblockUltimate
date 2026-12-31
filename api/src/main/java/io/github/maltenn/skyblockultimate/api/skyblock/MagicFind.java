package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.OptionalDouble;

/**
 * The player's Magic Find as {@code magic_find.total}: what they typed in, or what Stats &amp; Equipment said the last
 * time it was open, or the Stats widget of the tab list. That is the general one. What counts against one kind of mob
 * (its Bestiary, a slayer level) is in no menu and comes on top. Saved per profile. Everyone who reads it joins
 * {@link #READING}.
 */
@Experimental
public final class MagicFind implements Feature {
    /** Below 0: the one that was read. */
    public static final Setting<Double> YOURS = Setting.number("everyday.drop_odds.magic_find", -1, -1, 1000);
    public static final ValueKey<Double> TOTAL = ValueKey.of("magic_find.total", Double.class);
    public static final SharedReading<MagicFind> READING = new SharedReading<>(MagicFind::new);

    private static final String NUMBER = "(?<value>[0-9]{1,3}(?:,[0-9]{3})+(?:\\.[0-9]+)?|[0-9]+(?:\\.[0-9]+)?)";
    /** Source: live 2026-12-14-menus, SkyHanni SkyblockStat.kt stats.menu.no-color.magic.find; VERIFIED */
    public static final TextPattern MENU = TextPattern.anchored("menu.diana.stat_magic_find", "Magic Find",
            "\\s*(?:\\x{e01a}\\s*)?Magic Find +" + NUMBER + "\\s*",
            "  Magic Find 68.9", " \uE01A Magic Find 68.9", "  Magic Find 1,204.5", "  Magic Find 300");
    /** Source: SkyHanni SkyblockStat.kt stats.tablist.no-color.magic.find; OBSERVED */
    public static final TextPattern TAB = TextPattern.anchored("tab.diana.stat_magic_find", "Magic Find:",
            "\\s*Magic Find: *(?:\\x{e01a})?" + NUMBER + "(?:\\s.*)?",
            " Magic Find: 68.9", " Magic Find: \uE01A68.9", "Magic Find: 1,204");

    /** Diana odds read it first, and saves from then are still there. */
    private static final Id TRACKER = Id.of("diana_rates");
    private static final String LABEL = "menu_magic_find";
    private static final int SLOT = 25;

    private Values values;
    private Settings settings;
    private Tracker tracker;
    private InstantSource clock;
    private ValuePublisher<Double> total;

    private MagicFind() {}

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
        clock = context.service(InstantSource.class);
        total = context.own(values.publish(TOTAL));
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::menu));
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equals("Stats")) event.widget().ifPresent(widget -> read(widget.lines(), TAB));
        });
        for (var key : List.of(SkyblockValues.PROFILE_ID, SkyblockValues.PROFILE, SkyblockValues.ALPHA)) {
            context.own(values.observe(key, ignored -> publish()));
        }
        context.own(settings.onChange(YOURS, ignored -> publish()));
        publish();
        var state = context.service(SkyblockState.class);
        state.menu().ifPresent(this::menu);
        state.tabList().widget("Stats").ifPresent(widget -> read(widget.lines(), TAB));
    }

    private void menu(Menu menu) {
        if (!menu.type().equals("equipment_and_stats")) return;
        menu.item(SLOT).filter(item -> item.name().equals("Miscellaneous Stats")).ifPresent(item -> read(item.lore(), MENU));
    }

    private void read(List<String> lines, TextPattern pattern) {
        // The Rift has a Magic Find of its own.
        if (values.get(SkyblockValues.ISLAND).map(Islands::id).filter("the_rift"::equals).isPresent()) return;
        for (String line : lines) {
            var found = value(pattern, line);
            if (found.isEmpty()) continue;
            String text = Double.toString(found.getAsDouble());
            if (tracker.label(LABEL).filter(text::equals).isEmpty()) {
                tracker.setLabel(LABEL, text);
                tracker.setLabel(LABEL + "_at", Long.toString(clock.millis()));
            }
        }
        publish();
    }

    private void publish() {
        double typed = settings.get(YOURS);
        var now = typed >= 0 ? OptionalDouble.of(typed) : saved();
        if (now.isPresent()) total.set(now.getAsDouble());
        else total.clear();
    }

    private OptionalDouble saved() {
        try {
            double found = Double.parseDouble(tracker.label(LABEL).orElse("-1"));
            return found >= 0 && Double.isFinite(found) ? OptionalDouble.of(found) : OptionalDouble.empty();
        } catch (NumberFormatException damaged) {
            return OptionalDouble.empty();
        }
    }

    private static OptionalDouble value(TextPattern pattern, String line) {
        var match = pattern.compiled().matcher(line);
        return match.matches() ? OptionalDouble.of(Double.parseDouble(match.group("value").replace(",", ""))) : OptionalDouble.empty();
    }
}
