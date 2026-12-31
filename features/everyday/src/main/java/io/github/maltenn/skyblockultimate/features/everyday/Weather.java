package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.WeatherBook.Forecast;
import io.github.maltenn.skyblockultimate.features.everyday.WeatherBook.Observation;
import io.github.maltenn.skyblockultimate.features.everyday.WeatherPatterns.Reading;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "everyday.weather")
public final class Weather implements Feature {
    private static final String ID = "everyday.weather";
    private static final String PREFIX = ID + ".";
    public static final Setting<String> TYPES = Setting.text(PREFIX + "types", "thunderstorm,tropical_rain,blizzard");
    public static final Setting<Boolean> START_ALERT = Setting.toggle(PREFIX + "start_alert", false);
    public static final Setting<Long> START_MINUTES = Setting.wholeNumber(PREFIX + "start_minutes", 2, 0, 30);
    public static final Setting<Boolean> ALERT_LEARNED = Setting.toggle(PREFIX + "alert_learned", false).more();
    public static final Setting<Boolean> STARTED_ALERT = Setting.toggle(PREFIX + "started_alert", true);
    public static final Setting<Boolean> END_ALERT = Setting.toggle(PREFIX + "end_alert", false);
    public static final Setting<Long> END_MINUTES = Setting.wholeNumber(PREFIX + "end_minutes", 1, 0, 10);
    public static final Setting<Boolean> ENDED_ALERT = Setting.toggle(PREFIX + "ended_alert", false).more();
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<Boolean> CHAT = Setting.toggle(PREFIX + "chat", false).more();
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> WARP_HINT = Setting.toggle(PREFIX + "warp_hint", true).more();
    public static final Setting<Long> WARP_MINUTES = Setting.wholeNumber(PREFIX + "warp_minutes", 5, 0, 30).onlyIf(WARP_HINT);
    static final Setting<String> LEARNED = Setting.text(PREFIX + "learned", "");

    private record Card(String island, String current, boolean accent, List<String> upcoming, String away,
                        boolean hint, boolean happening) {}
    private static final ValueKey<Card> CARD = ValueKey.of("weather.card", Card.class);
    private record TypeValues(ValuePublisher<Boolean> active, ValuePublisher<Long> seconds) {}
    private final Map<String, TypeValues> types = new HashMap<>();
    private final Set<String> wanted = new HashSet<>();
    private static final AcrossWarps<Map<String, Long>> WARNED = new AcrossWarps<>(HashMap::new);
    private Map<String, Long> warned;
    private final Map<String, List<Forecast>> forecasts = new HashMap<>();
    private FeatureContext context;
    private InstantSource clock;
    private Settings settings;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private WeatherBook book;
    private String island = "";
    private List<String> lastTab;
    private List<TabWidget> lastWidgets;
    private final TextMemo<Boolean> tabLines = new TextMemo<>(WeatherPatterns::inline);
    private final TextMemo<Boolean> sidebarLines = new TextMemo<>(WeatherPatterns::candidate);
    private String shown = "";
    private Observation live, sidebar;
    private long missingSince, savedAt;
    private boolean ending, dirty, saving, greeted;
    private long greetUntil;
    private Subscription hint;
    private ValuePublisher<Boolean> known, active;
    private ValuePublisher<String> type, name, nextType, forecastSource;
    private ValuePublisher<Long> intensity, secondsLeft, nextSeconds, nextIntensity;
    private ValuePublisher<Card> card;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        warned = WARNED.of(values);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        book = WeatherBook.decode(settings.get(LEARNED));
        known = publish("known", Boolean.class);
        active = publish("active", Boolean.class);
        type = publish("type", String.class);
        name = publish("name", String.class);
        intensity = publish("intensity", Long.class);
        secondsLeft = publish("seconds_left", Long.class);
        nextType = publish("next_type", String.class);
        nextSeconds = publish("next_seconds", Long.class);
        nextIntensity = publish("next_intensity", Long.class);
        forecastSource = publish("forecast_source", String.class);
        card = context.own(values.publish(CARD));
        configureTypes(settings.get(TYPES));
        arrive(values.get(SkyblockValues.ISLAND).orElse(""));
        context.own(values.observe(SkyblockValues.ISLAND, id -> arrive(id.orElse(""))));
        context.own(values.observe(SkyblockValues.SERVER, server -> arrive(island)));
        context.own(settings.onChange(TYPES, this::configureTypes));
        context.own(settings.onChange(LEARNED, text -> {
            if (!saving) {
                book = WeatherBook.decode(text);
                warned.clear();
                dirty = false;
                // The session's tab snapshot can still belong to the previous island.
                if (live != null) book.observe(island, live.reading(), live.source(), live.at(), true);
                refresh(false);
            }
        }));
        context.own(settings.onChange(HUD, enabled -> refresh(false)));
        context.own(settings.onChange(START_MINUTES, minutes -> refresh(true)));
        context.own(settings.onChange(END_MINUTES, minutes -> refresh(true)));
        context.own(() -> { if (hint != null) hint.close(); });
        context.own(settings.onChange(WARP_HINT, this::enableHint));
        enableHint(settings.get(WARP_HINT));
        // Hypixel lists weather as one "Event: in 7m" line inside whichever widget holds it (Feesh WeatherTimer).
        var sky = context.service(SkyblockState.class);
        context.on(TabWidgetChanged.class, event -> tab(sky.tabList().widgets()));
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar().lines()));
        tab(sky.tabList().widgets());
        sidebar(sky.sidebar().lines());
        context.scheduler().every(20, this::tick);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Weather")
                .placement(Placement.below(Id.of("everyday.event_timers"), 4)).rows(2).show(Show.WHEN_ACTIVE)
                .happening(reader -> reader.get(CARD).map(Card::happening).orElse(false))
                .content(Weather::content).onClick(this::cycle)
                .preview(CARD, new Card("Spider's Den", "Thunderstorm II · 4m 12s left", true,
                        List.of("Rain in 44m"), "", false, true)).build()));
    }

    private <T> ValuePublisher<T> publish(String key, Class<T> kind) {
        return context.own(values.publish(ValueKey.of("weather." + key, kind)));
    }

    private void track(String id) {
        types.computeIfAbsent(id, key -> new TypeValues(publish(key + ".active", Boolean.class),
                publish(key + ".seconds", Long.class)));
    }

    private void configureTypes(String text) {
        wanted.clear();
        for (String token : text.toLowerCase(Locale.ROOT).split(",")) {
            String id = token.strip();
            if (id.matches("[a-z][a-z0-9_]{0,63}")) {
                wanted.add(id);
                track(id);
            }
        }
        refresh(false);
    }

    private void enableHint(boolean enabled) {
        if (hint != null) hint.close();
        if (enabled) {
            hint = context.service(TextInputs.class).add(context.featureId(), input ->
                    input.kind() == TextInputs.Kind.CHAT && !island.isEmpty()
                            ? WeatherHint.hint(input.text(), island, wanted, book, clock.millis(), settings.get(WARP_MINUTES))
                            : Optional.empty());
        }
    }

    private void arrive(String id) {
        island = Islands.id(id);
        shown = island; // our id, as the book keys it: the live mode (combat_1) never matched
        book.forgetCurrent(island);
        sidebar = null;
        live = null;
        lastTab = null;
        lastWidgets = null;
        greeted = false;
        greetUntil = 0;
        missingSince = clock.millis();
        refresh(false);
    }

    private void tab(List<TabWidget> widgets) {
        // TabList is immutable. All widget events from this packet share the same snapshot.
        if (widgets == lastWidgets) return;
        lastWidgets = widgets;
        tabLines.begin(WeatherPatterns.LINE.compiled(), WeatherPatterns.NONE.compiled());
        var lines = new ArrayList<String>();
        var widget = WeatherPatterns.WIDGET.compiled();
        for (var w : widgets) {
            if (!widget.matcher(w.name()).matches()) continue;
            lines.add(w.headerValue());
            lines.addAll(w.lines());
            break;
        }
        for (var w : widgets) {
            if (tabLines.get(w.header())) lines.add(w.header());
            for (String line : w.lines()) {
                if (tabLines.get(line)) lines.add(line);
            }
        }
        // One tab update posts an event per changed widget; read each distinct weather state once.
        if (lines.equals(lastTab)) return;
        lastTab = lines;
        var reading = lines.isEmpty() ? Optional.<Reading>empty() : WeatherPatterns.read(lines);
        if (reading.isPresent()) accept(new Observation(reading.get(), clock.millis(), "tab"));
        else fallback();
    }

    private void sidebar(List<String> lines) {
        long now = clock.millis();
        sidebarLines.begin(WeatherPatterns.LINE.compiled(), WeatherPatterns.NONE.compiled(),
                WeatherPatterns.CURRENT.compiled(), WeatherPatterns.ENDS.compiled(),
                WeatherPatterns.NEXT.compiled(), WeatherPatterns.CYCLE.compiled());
        List<String> candidates = null;
        for (String line : lines) {
            if (!sidebarLines.get(line)) continue;
            if (candidates == null) candidates = new ArrayList<>();
            candidates.add(line);
        }
        // Keep ordering, forecast limits and freshness in the existing whole-reading logic.
        sidebar = candidates == null ? null : WeatherPatterns.read(candidates)
                .map(r -> new Observation(r, now, "sidebar")).orElse(null);
        if (live == null || !live.source().equals("tab") || !live.fresh(now)) fallback();
    }

    private void fallback() {
        if (sidebar != null && sidebar.fresh(clock.millis()) && (live == null || sidebar.at() >= live.at())) {
            if (sidebar != live) accept(sidebar);
        } else if (live != null) {
            book.forgetCurrent(island);
            live = null;
            missingSince = clock.millis();
            refresh(false);
        }
    }

    private void accept(Observation observation) {
        if (island.isEmpty()) return;
        Observation before = live;
        live = observation;
        Reading reading = live.reading();
        boolean first = before == null;
        boolean changed = !first && !before.reading().type().equals(reading.type());
        if (first || changed) ending = false;
        book.observe(island, reading, live.source(), live.at(), first);
        dirty = true;
        track(reading.type());
        // Arriving in weather shows the card; a clear sky and rain in half an hour are no news.
        if (!greeted && !reading.type().equals("clear")) {
            greetUntil = live.at() + HudWidget.IDLE_SECONDS * 1000L;
        }
        greeted = true;
        refresh(false);
        if (changed) {
            event("ended", island, before.reading(), before.source(), 0, ENDED_ALERT);
            event("started", island, reading, live.source(), 0, STARTED_ALERT);
        }
        thresholds(clock.millis(), first);
    }

    private void tick() {
        long now = clock.millis();
        if (live != null && !live.fresh(now) && sidebar != null && sidebar.fresh(now)) fallback();
        // "Rain: No rain!" has no countdown, so the tab list never changes while it stays true.
        if (live != null && live.source().equals("tab") && live.reading().secondsLeft().isEmpty()
                && now - live.at() >= 30_000) {
            live = new Observation(live.reading(), now, "tab");
            book.observe(island, live.reading(), live.source(), now, false);
        }
        refresh(true);
        if (dirty && now - savedAt >= 60_000) {
            String encoded = book.encode();
            dirty = false;
            if (!encoded.equals(settings.get(LEARNED))) {
                savedAt = now;
                saving = true;
                try {
                    settings.set(LEARNED, encoded);
                } finally {
                    saving = false;
                }
            }
        }
    }

    private void thresholds(long now, boolean first) {
        // "in 2m" can mean almost three: the exact seconds then move the start back. Not a second start.
        warned.values().removeIf(start -> start + 90_000 <= now);
        for (String id : forecasts.keySet()) {
            for (Forecast f : forecasts.get(id)) {
                long seconds = f.seconds(now);
                if (seconds > settings.get(START_MINUTES) * 60) break;
                String key = id + "." + f.type();
                if (warned.putIfAbsent(key, f.startsAt()) != null || first && id.equals(island)) continue;
                signal("starting_soon", id, f.type(), f.name(), f.intensity(), f.source(), seconds,
                        settings.get(START_ALERT) && (!f.source().equals("learned") || settings.get(ALERT_LEARNED)));
            }
        }
        if (live == null || ending || !live.fresh(now)) return;
        long left = live.left(now).orElse(Long.MAX_VALUE);
        if (left <= settings.get(END_MINUTES) * 60) {
            ending = true;
            if (!first) event("ending_soon", island, live.reading(), live.source(), left, END_ALERT);
        }
    }

    private void event(String event, String id, Reading reading, String source, long seconds, Setting<Boolean> toggle) {
        signal(event, id, reading.type(), reading.name(), reading.intensity(), source, seconds, settings.get(toggle));
    }

    private void signal(String event, String id, String type, String name, Optional<Integer> level,
                        String source, long seconds, boolean enabled) {
        triggers.fire(Id.of("weather." + event), Map.of("type", type, "name", name, "island", id,
                "intensity", level.orElse(0).longValue(), "seconds", seconds, "source", source));
        if (!enabled || !wanted.contains(type)) return;
        String where = name + " on " + WeatherHint.name(id);
        String message = switch (event) {
            case "starting_soon" -> where + " in " + countdown(seconds);
            case "started" -> where + " started";
            case "ending_soon" -> where + " ends in " + countdown(seconds);
            default -> where + " ended";
        };
        if (event.equals("started") && settings.get(TITLE)) alerts.asked("minecraft:water_bucket", message, 3);
        // Only the start is news by itself. The others are turned on one by one.
        else if (event.equals("started")) alerts.line(message, 4);
        else alerts.asked(message, 4);
        if (event.startsWith("start") && settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        if (settings.get(CHAT)) alerts.chat(message);
    }

    private static String countdown(long seconds) {
        return SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }

    private static <T> void update(ValuePublisher<T> publisher, Optional<T> value) {
        value.ifPresentOrElse(publisher::set, publisher::clear);
    }

    private void refresh(boolean checkAlerts) {
        long now = clock.millis();
        var local = book.current(island, now);
        var reading = local.map(Observation::reading);
        known.set(local.isPresent());
        update(type, reading.map(Reading::type));
        update(name, reading.map(Reading::name));
        update(intensity, reading.flatMap(Reading::intensity).map(Integer::longValue));
        update(secondsLeft, local.flatMap(o -> o.left(now)));
        update(active, reading.map(r -> !r.type().equals("clear")));
        forecasts.clear();
        for (String id : book.islands()) {
            forecasts.put(id, book.forecasts(id, now));
        }
        var next = local.flatMap(o -> forecasts.get(island).stream().findFirst());
        update(nextType, next.map(Forecast::type));
        update(nextSeconds, next.map(f -> f.seconds(now)));
        update(nextIntensity, next.flatMap(Forecast::intensity).map(Integer::longValue));
        update(forecastSource, next.map(Forecast::source));

        Map<String, Long> soonest = new HashMap<>();
        for (String id : forecasts.keySet()) {
            book.current(id, now).ifPresent(o -> soonest.put(o.reading().type(), 0L));
            for (var forecast : forecasts.get(id)) {
                track(forecast.type());
                soonest.merge(forecast.type(), forecast.seconds(now), Math::min);
            }
        }
        types.forEach((id, publishers) -> {
            update(publishers.active(), reading.map(r -> id.equals(r.type())));
            update(publishers.seconds(), Optional.ofNullable(soonest.get(id)));
        });
        if (settings.get(HUD) && !island.isEmpty()) render(now, reading);
        else card.clear();
        if (checkAlerts) thresholds(now, false);
    }

    private void cycle() {
        var choices = new ArrayList<>(book.islands().stream().sorted().toList());
        if (!choices.contains(island)) choices.addFirst(island);
        shown = choices.get((choices.indexOf(shown) + 1) % choices.size());
        refresh(false);
    }

    private static String describe(String name, Optional<Integer> level) {
        return name + level.map(i -> " " + i).orElse("");
    }

    private static String describe(Forecast f, long now) {
        return describe(f.name(), f.intensity()) + (f.source().equals("learned") ? " in ~" : " in ")
                + countdown(f.seconds(now));
    }

    private void render(long now, Optional<Reading> local) {
        // Any weather where you are; elsewhere only the weather you want.
        boolean happening = now < greetUntil || local.filter(r -> !r.type().equals("clear")).isPresent()
                || forecasts.getOrDefault(island, List.of()).stream().anyMatch(f -> !f.type().equals("clear")
                        && f.seconds(now) <= settings.get(START_MINUTES) * 60);
        Forecast other = null;
        String elsewhere = "";
        for (String id : forecasts.keySet()) {
            for (var f : forecasts.get(id)) {
                if (!wanted.contains(f.type())) continue;
                if (f.seconds(now) <= settings.get(START_MINUTES) * 60) happening = true;
                if (!id.equals(shown) && (other == null || f.startsAt() < other.startsAt())) {
                    other = f;
                    elsewhere = WeatherHint.name(id) + " · " + describe(f, now);
                }
                break;
            }
        }
        var current = book.current(shown, now);
        String summary = current.map(o -> describe(o.reading().name(), o.reading().intensity())
                + o.left(now).map(left -> " · " + countdown(left) + " left").orElse("")).orElse("—");
        boolean accent = current.filter(o -> wanted.contains(o.reading().type())).isPresent();
        List<String> upcoming = new ArrayList<>();
        // Reserve a detail row for another island within Ui.MAX_ROWS.
        int limit = Ui.MAX_ROWS - (elsewhere.isEmpty() ? 1 : 2);
        for (var f : forecasts.getOrDefault(shown, List.of())) {
            upcoming.add(describe(f, now));
            if (f.source().equals("learned") || upcoming.size() == limit) break;
        }
        if (upcoming.isEmpty() && !elsewhere.isEmpty()) {
            upcoming.add(elsewhere);
            elsewhere = "";
        }
        boolean hint = !happening && shown.equals(island) && forecasts.containsKey(island)
                && current.isEmpty() && now - (live == null ? missingSince : live.at()) >= 30_000;
        if (current.isEmpty() && upcoming.isEmpty() && !hint) card.clear();
        else card.set(new Card(WeatherHint.name(shown), summary, accent, List.copyOf(upcoming), elsewhere, hint, happening));
    }

    private static Element content(ValueReader reader) {
        Card view = reader.get(CARD).orElse(null);
        if (view == null) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        rows.add(view.accent() ? Ui.keyRow(view.island(), view.current()) : Ui.row(view.island(), view.current()));
        boolean details = reader.get(HudWidget.EXPANDED).orElse(false);
        if (view.hint() && !details) rows.add(Ui.row("Turn on Weather in /tab", ""));
        for (String entry : view.upcoming()) {
            rows.add(Ui.row("Next", entry));
            if (!details) break;
        }
        if (details && !view.away().isEmpty()) rows.add(Ui.row("Elsewhere", view.away()));
        return Ui.card(Element.EMPTY, rows);
    }
}
