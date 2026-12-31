package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "fishing.volcano", islands = {"crimson_isle"})
public final class Volcano implements Feature {
    private static final String PREFIX = "fishing.volcano.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<String> SHOW = Setting.choice(PREFIX + "show", "auto", "auto", "always").onlyIf(HUD);
    public static final Setting<Boolean> CHANGE_ALERT = Setting.toggle(PREFIX + "change_alert", false);
    public static final Setting<Boolean> GUSHER = Setting.toggle(PREFIX + "gusher", true);
    public static final Setting<Boolean> GUSHER_ALERT = Setting.toggle(PREFIX + "gusher_alert", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);

    public static final ValueKey<String> STATUS = ValueKey.of("fishing.volcano_status", String.class);
    public static final ValueKey<Long> SECONDS = ValueKey.of("fishing.volcano_seconds", Long.class);
    public static final ValueKey<Boolean> KNOWN = ValueKey.of("fishing.volcano_since_known", Boolean.class);
    public static final ValueKey<String> PREVIOUS = ValueKey.of("fishing.volcano_previous", String.class);
    public static final ValueKey<Boolean> ERUPTING = ValueKey.of("fishing.volcano_erupting", Boolean.class);
    public static final ValueKey<String> WINDOW = ValueKey.of("fishing.gusher_window", String.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("fishing.gusher_seconds", Long.class);
    static final ValueKey<VolcanoCard> CARD = ValueKey.of("fishing.volcano_card", VolcanoCard.class);

    private final VolcanoBook book = new VolcanoBook();
    private List<String> hints = List.of();
    private boolean opened;
    private Scheduler scheduler;
    private Subscription timer;
    private Settings settings;
    private InstantSource clock;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<String> status, previous, window;
    private ValuePublisher<Boolean> known, erupting;
    private ValuePublisher<Long> seconds, left;
    private ValuePublisher<VolcanoCard> card;

    @Override
    public void activate(FeatureContext context) {
        FishingActivity.READING.join(context);
        scheduler = context.scheduler();
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        status = context.own(values.publish(STATUS));
        previous = context.own(values.publish(PREVIOUS));
        known = context.own(values.publish(KNOWN));
        erupting = context.own(values.publish(ERUPTING));
        seconds = context.own(values.publish(SECONDS));
        window = context.own(values.publish(WINDOW));
        left = context.own(values.publish(LEFT));
        card = context.own(values.publish(CARD));
        context.own((Subscription) this::reset);
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.BOBBER_LIQUID, ignored -> refresh()));
        context.own(values.observe(FishingTracker.ACTIVE, ignored -> refresh()));
        context.own(settings.onChange(HUD, ignored -> refresh()));
        context.own(settings.onChange(SHOW, ignored -> refresh()));
        context.own(settings.onChange(GUSHER, ignored -> refresh()));
        context.own(context.service(Hud.class).add(HudWidget.builder("fishing.volcano").hiddenByDefault()
                .name("Volcano").placement(Placement.below(Id.of("fishing.golden_fish"), 4))
                .show(Show.WHEN_ACTIVE).activity(CARD).happening(v -> v.get(CARD).isPresent())
                .content(v -> v.get(CARD).map(c -> c.render(v.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(CARD, new VolcanoCard("ACTIVE", false, "4m 12s", VolcanoBook.Phase.WAITING,
                        "about 3m", "", List.of())).build()));
        var state = context.service(SkyblockState.class);
        // Live (recording 2026-12-14, Crimson Isle) "Volcano: INACTIVE" is an indented line of the
        // Area widget, not a widget of its own, so any widget change may carry it.
        context.on(TabWidgetChanged.class, event -> read(state.tabList()));
        read(state.tabList());
    }

    private void read(TabList tab) {
        var own = tab.widget("Volcano");
        if (own.isPresent() && VolcanoPatterns.HEADER.compiled().matcher(own.get().header()).matches()) {
            read(own.get().header(), own.get().lines());
            return;
        }
        for (TabWidget widget : tab.widgets()) {
            for (String line : widget.lines()) {
                if (VolcanoPatterns.HEADER.compiled().matcher(line.strip()).matches()) {
                    read(line.strip(), List.of());
                    return;
                }
            }
        }
        read("", List.of());
    }

    private void reset() {
        book.reset();
        hints = List.of();
        opened = false;
        refresh();
    }

    private void read(String header, List<String> lines) {
        long now = clock.millis();
        var match = VolcanoPatterns.HEADER.compiled().matcher(header);
        if (!match.matches()) {
            book.gone(now);
            refresh();
            return;
        }
        hints = lines.stream().limit(3).toList();
        String text = match.group("status").strip();
        boolean active = VolcanoPatterns.ERUPTING.compiled().matcher(text).matches();
        var old = book.read(text, active, now);
        boolean began = old != null && active && !old.erupting();
        if (began) opened = false;
        refresh();
        if (old == null) return;
        triggers.fire(Id.of("fishing.volcano_changed"), Map.of("from", old.status(), "to", text,
                "seconds", old.age() / 1000, "known", old.sinceKnown()));
        if (began) triggers.fire(Id.of("fishing.volcano_eruption"), Map.of("status", text));
        if (settings.get(CHANGE_ALERT)) alert("Volcano · " + VolcanoCard.words(old.status()) + " → " + VolcanoCard.words(text));
    }

    private void alert(String text) {
        alerts.asked(text, 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private void refresh() {
        long now = clock.millis();
        var current = book.current(now);
        var estimate = book.window(now);
        boolean running = current != null || estimate.phase() != VolcanoBook.Phase.NONE;
        if (running && timer == null) timer = scheduler.every(20, this::refresh);
        if (!running && timer != null) {
            timer.close();
            timer = null;
        }
        boolean opening = estimate.phase() == VolcanoBook.Phase.OPEN && !opened;
        if (opening) opened = true;
        if (estimate.phase() == VolcanoBook.Phase.WAITING) opened = false;
        if (!settings.get(GUSHER) || current == null) estimate = VolcanoBook.Window.NONE;
        boolean visibleWindow = estimate.phase() != VolcanoBook.Phase.NONE;
        if (!visibleWindow) {
            window.clear();
            left.clear();
        }
        if (current == null) {
            status.clear();
            previous.clear();
            known.clear();
            erupting.clear();
            seconds.clear();
            card.clear();
            return;
        }
        status.set(current.status());
        seconds.set(current.age() / 1000);
        known.set(current.sinceKnown());
        erupting.set(current.erupting());
        var before = book.previous(now);
        if (before == null) previous.clear();
        else previous.set(before.status());
        if (visibleWindow) {
            long remaining = Math.ceilDiv(estimate.left(), 1000L);
            window.set(estimate.phase() == VolcanoBook.Phase.OPEN ? "open" : "waiting");
            left.set(remaining);
            if (opening) {
                triggers.fire(Id.of("fishing.gusher_window_open"), Map.of("seconds", remaining));
                if (settings.get(GUSHER_ALERT)) alert("Gusher window open · " + VolcanoCard.estimate(estimate.left()));
            }
        }
        boolean lava = values.get(FishingTracker.ACTIVE).orElse(false)
                && values.get(SkyblockValues.BOBBER_LIQUID).filter("lava"::equals).isPresent();
        boolean show = settings.get(SHOW).equals("always") || lava || current.erupting()
                || visibleWindow || current.sinceKnown() && current.age() < 60_000;
        if (settings.get(HUD) && show) card.set(VolcanoCard.of(current, before, estimate, hints));
        else card.clear();
    }
}
