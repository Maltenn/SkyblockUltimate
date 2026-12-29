package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@RegisterFeature(id = "everyday.effects")
public final class ActiveEffects implements Feature {
    public static final Setting<Boolean> TITLE = Setting.toggle("everyday.effects.title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("everyday.effects.sound", true);
    public static final Setting<Boolean> CHAT = Setting.toggle("everyday.effects.chat", false).more();
    public static final Setting<Boolean> GOD_WARN = Setting.toggle("everyday.effects.god_warn", true);
    public static final Setting<Boolean> WARN_MIXINS = Setting.toggle("everyday.effects.warn_mixins", true);
    public static final Setting<Boolean> WARN_OTHER = Setting.toggle("everyday.effects.warn_other", true);
    public static final Setting<Boolean> SHOW_MIXINS = Setting.toggle("everyday.effects.show_mixins", false).more();
    public static final Setting<Boolean> SHOW_OTHER = Setting.toggle("everyday.effects.show_other", true).more();
    public static final Setting<Long> WARN_SECONDS = Setting.wholeNumber("everyday.effects.warn_seconds", 60, 10, 1800).main();
    public static final Setting<Long> MAX_ROWS = Setting.wholeNumber("everyday.effects.max_rows", 3, 1, 8);
    public static final ValueKey<Long> COUNT = ValueKey.of("effects.count", Long.class);
    public static final ValueKey<Long> GOD_SECONDS = ValueKey.of("effects.god_seconds_left", Long.class);
    public static final ValueKey<String> NEXT_NAME = ValueKey.of("effects.next_name", String.class);
    public static final ValueKey<Long> NEXT_SECONDS = ValueKey.of("effects.next_seconds_left", Long.class);
    public static final ValueKey<String> STATE = ValueKey.of("effects.state", String.class);
    /** What runs out within {@link Now#SOON_SECONDS} and the player wants to hear of, the shortest first. */
    record Ending(List<EffectBook.Effect> effects) {}
    static final ValueKey<Ending> ENDING = ValueKey.of("effects.ending", Ending.class);
    private static final ValueKey<Card> CARD = ValueKey.of("effects.card", Card.class);
    public static final ValueKey<Long> SMOLDERING = ValueKey.of("effects.smoldering_seconds_left", Long.class);
    private ValuePublisher<Long> smoldering;
    private EffectBook book = new EffectBook();
    private InstantSource clock;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private Values values;
    private SkyblockState sky;
    private ValuePublisher<Long> count;
    private ValuePublisher<Long> god;
    private ValuePublisher<String> nextName;
    private ValuePublisher<Long> nextSeconds;
    private ValuePublisher<String> state;
    private ValuePublisher<Card> card;
    private ValuePublisher<Ending> ending;
    private List<String> footer = List.of();
    private int expected = -1;
    private boolean known;
    private boolean suppressed;
    private String profile;
    /** What this connection showed before the profile was known, to repeat on the saved timers. */
    private final List<Consumer<EffectBook>> early = new ArrayList<>();
    private String server;

    @Override
    public void activate(FeatureContext context) {
        sky = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        Id owner = context.featureId();
        tracker = context.service(Trackers.class).tracker(owner);
        count = context.own(values.publish(COUNT));
        smoldering = context.own(values.publish(SMOLDERING));
        god = context.own(values.publish(GOD_SECONDS));
        nextName = context.own(values.publish(NEXT_NAME));
        nextSeconds = context.own(values.publish(NEXT_SECONDS));
        state = context.own(values.publish(STATE));
        card = context.own(values.publish(CARD));
        ending = context.own(values.publish(ENDING));

        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) reset();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isEmpty()) reset();
            else identify(id.get());
        }));
        server = values.get(SkyblockValues.SERVER).orElse(null);
        context.own(values.observe(SkyblockValues.SERVER, id -> id.ifPresent(current -> {
            if (server != null && !server.equals(current)) {
                reset();
                profile = values.get(SkyblockValues.PROFILE_ID).orElse(null);
            }
            server = current;
        })));
        suppressed = quiet();
        context.own(values.observe(SkyblockValues.ISLAND, island -> {
            expected = -1;
            footer = sky.tabList().footer();
            if (suppressed && !quiet()) book.age(clock.millis());
            suppressed = quiet();
            refresh();
        }));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equals("Active Effects")) event.widget().ifPresent(this::widget);
            if (event.name().equals("Salts")) event.widget().ifPresent(this::salts);
            if (event.name().equals("Pests")) event.widget().ifPresent(this::pests);
        });
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::menu));
        sky.tabList().widget("Active Effects").ifPresent(this::widget);
        sky.tabList().widget("Salts").ifPresent(this::salts);
        sky.tabList().widget("Pests").ifPresent(this::pests);
        sky.menu().ifPresent(this::menu);
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, EffectPatterns.JYRRE, m -> drink(EffectBook.JYRRE, m.group("time"))));
        context.own(chat.on(owner, EffectPatterns.MOBY_DUCK_CONSUMED,
                m -> drink(EffectBook.MOBY_DUCK, m.group("time"))));
        context.own(chat.on(owner, EffectPatterns.MOBY_DUCK_EXPIRING, m -> {
            if (quiet()) return;
            long now = clock.millis();
            change(b -> b.sync(EffectBook.MOBY_DUCK, Long.parseLong(m.group("seconds")), now));
            known = true;
            refresh();
        }));
        context.own(chat.on(owner, EffectPatterns.MOBY_DUCK_EXPIRED, m -> {
            if (quiet()) return;
            change(b -> b.remove(EffectBook.MOBY_DUCK));
            refresh();
        }));
        context.own(chat.on(owner, EffectPatterns.SALT_EXPIRED, m -> saltExpired(m.group("name"))));
        context.own(chat.on(owner, EffectPatterns.GOD, m -> drink(EffectBook.GOD, m.group("time"))));
        context.own(chat.on(owner, EffectPatterns.GAINED, m -> drink(EffectPatterns.name(m.group("name")), m.group("time"))));
        context.own(chat.on(owner, EffectPatterns.MIXIN, m -> drink(EffectPatterns.name(m.group("name")), m.group("time"))));
        context.own(chat.on(owner, EffectPatterns.EXPIRED, m -> {
            if (quiet()) return;
            change(b -> b.remove(EffectPatterns.name(m.group("name"))));
            refresh();
        }));
        context.own(chat.on(owner, EffectPatterns.GUMMY, m -> {
            if (quiet()) return;
            long now = clock.millis();
            change(b -> b.add(EffectBook.SMOLDERING, 3600, now));
            known = true;
            refresh();
        }));
        context.own(chat.on(owner, EffectPatterns.CLEARED, m -> {
            if (quiet()) return;
            change(EffectBook::clear);
            known = true;
            expected = -1;
            refresh();
        }));
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.effects")
                .name("hud.everyday.effects").placement(Placement.below(Id.of("everyday.bits"), 4))
                .hiddenByDefault().content(ActiveEffects::content)
                .preview(CARD, new Card(172800, true, false, 60, List.of(
                        new EffectBook.Effect("Pest Repellent", 240, "other"),
                        new EffectBook.Effect("Hot Chocolate", 10800, "mixin")))).build()));
        context.scheduler().every(20, this::poll);
        poll();
    }

    private void reset() {
        profile = null;
        known = false;
        expected = -1;
        footer = sky.tabList().footer();
        book = new EffectBook();
        early.clear();
        refresh();
    }

    private void change(Consumer<EffectBook> step) {
        if (profile == null) early.add(step);
        step.accept(book);
    }

    private void identify(String id) {
        if (profile != null && !profile.equals(id)) reset();
        if (profile == null) {
            // The tab list and menus often come first. They must not replace the saved timers.
            String saved = tracker.label("timers").orElse(null);
            if (saved != null) {
                book.load(saved, clock.millis());
                early.forEach(step -> step.accept(book));
                known = true;
            }
            early.clear();
        }
        profile = id;
        refresh();
    }

    private boolean quiet() {
        return switch (Islands.id(values.get(SkyblockValues.ISLAND).orElse(""))) {
            case "the_rift", "dungeon" -> true;
            default -> false;
        };
    }

    private void drink(String name, String time) {
        if (quiet() || time == null) return;
        long seconds = EffectPatterns.seconds(time);
        long now = clock.millis();
        if (EffectBook.group(name).equals("mixin")) change(b -> b.add(name, seconds, now));
        else change(b -> b.set(name, seconds, "chat", now));
        known = true;
        refresh();
    }

    private void salts(TabWidget widget) {
        if (quiet()) return;
        var times = EffectPatterns.readTab(widget.lines()).times();
        long now = clock.millis();
        change(b -> b.salts(times, now));
        known |= !times.isEmpty();
        refresh();
    }

    private void pests(TabWidget widget) {
        // On another player's Garden the widget is about that Garden.
        if (quiet() || values.get(SkyblockValues.GUEST).orElse(false)) return;
        var reading = EffectPatterns.readRepellent(widget.lines());
        if (!reading.times().isEmpty()) observe(reading, "tab");
    }

    private void saltExpired(String name) {
        if (quiet()) return;
        String raw = EffectPatterns.name(name);
        String tracked = book.match(raw);
        boolean fallback = tracked == null || !book.warned(tracked);
        change(b -> {
            String match = b.match(raw);
            if (match != null) b.remove(match);
        });
        if (tracked == null) triggers.fire(Id.of("effects.ended"), Map.of("name", raw, "group", "other"));
        if (fallback && settings.get(WARN_OTHER)) {
            String message = (tracked == null ? raw : tracked) + " expired";
            if (settings.get(TITLE)) alerts.notice("minecraft:potion", message, 2);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.BELL);
            if (settings.get(CHAT)) alerts.chat(message);
        }
        refresh();
    }

    private void widget(TabWidget widget) {
        if (quiet()) return;
        var lines = new ArrayList<>(widget.lines());
        if (!widget.headerValue().isBlank()) lines.add(widget.headerValue());
        observe(EffectPatterns.readTab(lines), "tab");
    }

    private void menu(Menu menu) {
        if (quiet()) return;
        var reading = EffectPatterns.read(menu);
        if (reading != null) observe(reading, "menu");
    }

    private void observe(EffectPatterns.Reading reading, String source) {
        long now = clock.millis();
        change(b -> b.read(reading, source, now));
        known |= reading.full() || !reading.times().isEmpty() || reading.count() >= 0;
        refresh();
    }

    private void poll() {
        List<String> current = sky.tabList().footer();
        if (!quiet() && !footer.equals(current)) {
            footer = current;
            var reading = EffectPatterns.readFooter(current);
            expected = reading.count();
            observe(reading, "tab");
        } else refresh();
    }

    private void refresh() {
        if (!known || quiet()) {
            count.clear();
            smoldering.clear();
            god.clear();
            nextName.clear();
            nextSeconds.clear();
            state.set("idle");
            card.clear();
            ending.clear();
            return;
        }
        long now = clock.millis();
        book.warnSeconds = settings.get(WARN_SECONDS);
        // Before the profile is known the book lacks what was already announced.
        var changes = profile == null ? List.<EffectBook.Change>of() : book.tick(now);
        var active = book.active(now);
        boolean mixins = settings.get(SHOW_MIXINS);
        boolean other = settings.get(SHOW_OTHER);
        long limit = settings.get(MAX_ROWS);
        long left = 0, gummy = 0;
        EffectBook.Effect first = null;
        var rows = new ArrayList<EffectBook.Effect>();
        var last = active.stream().filter(e -> e.seconds() > 0 && e.seconds() <= Now.SOON_SECONDS && settings.get(warns(e))).toList();
        if (last.isEmpty()) ending.clear();
        else ending.set(new Ending(last));
        for (var effect : active) {
            if (EffectBook.SMOLDERING.equals(effect.name())) gummy = effect.seconds();
            if (effect.group().equals("god")) {
                if (left == 0) left = effect.seconds();
            } else {
                if (effect.group().equals("mixin") ? !mixins : !other) continue;
                if (rows.size() < limit) rows.add(effect);
            }
            if (first == null) first = effect;
        }
        long others = active.size() - (left > 0 ? 1 : 0);
        long soon = first == null ? 0 : Math.max(1, first.seconds());
        count.set(others);
        if (book.smolderingKnown) smoldering.set(gummy);
        else smoldering.clear();
        god.set(left);
        nextName.set(first == null ? "" : first.name());
        nextSeconds.set(soon);
        boolean off = left == 0 && settings.get(GOD_WARN);
        boolean incomplete = expected > others;
        String status = incomplete ? "incomplete" : soon > 0 && soon <= book.warnSeconds ? "expiring"
                : off ? "god_off" : "ok";
        state.set(status);
        if (status.equals("ok") && (soon == 0 || soon > 600) && (left == 0 || left > 86400)) card.clear();
        else card.set(new Card(left, off, incomplete, book.warnSeconds, List.copyOf(rows)));
        if (profile != null) tracker.setLabel("timers", book.save());
        changes.forEach(this::fire);
    }

    private void fire(EffectBook.Change change) {
        var e = change.effect();
        if (change.ended()) {
            triggers.fire(Id.of("effects.ended"), Map.of("name", e.name(), "group", e.group()));
            if (!e.group().equals("god")) return;
            triggers.fire(Id.of("effects.god_ended"), Map.of());
            if (change.warned()) return;
        } else {
            triggers.fire(Id.of("effects.expiring"), Map.of("name", e.name(), "group", e.group(),
                    "seconds_left", e.seconds()));
        }
        if (!settings.get(warns(e))) return;
        String time = shortTime(e.seconds());
        if (settings.get(TITLE)) alerts.notice("minecraft:potion", e.name() + (change.ended() ? " ended" : " · " + time + " left"), 2);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.BELL);
        if (settings.get(CHAT)) alerts.chat(e.name() + (change.ended() ? " ended" : " ends in " + time));
    }

    private static Setting<Boolean> warns(EffectBook.Effect effect) {
        return switch (effect.group()) {
            case "god" -> GOD_WARN;
            case "mixin" -> WARN_MIXINS;
            default -> WARN_OTHER;
        };
    }

    static String shortTime(long seconds) {
        return seconds >= 3600 ? SkyblockCalendar.rough(seconds) : SkyblockCalendar.countdown(seconds);
    }

    private record Card(long god, boolean off, boolean incomplete, long threshold, List<EffectBook.Effect> rows) {
        Element draw() {
            List<Element> elements = new ArrayList<>();
            if (off) elements.add(Ui.itemRow("potion", "God Potion", "Off", Tone.WARNING));
            else if (god > 0) elements.add(Ui.itemRow("potion", "God Potion", shortTime(god) + " left",
                    god < 86400 ? Tone.WARNING : Tone.NEUTRAL));
            for (var row : rows) elements.add(Ui.row(row.name(), row.seconds() == 0 ? "Ends soon" : shortTime(row.seconds()) + " left",
                    row.seconds() <= threshold ? Tone.WARNING : Tone.NEUTRAL));
            if (incomplete) elements.add(Ui.hint("Open /effects"));
            return elements.isEmpty() ? Element.EMPTY : Ui.card(Element.EMPTY, elements);
        }
    }

    static Element content(ValueReader values) {
        return values.get(CARD).map(Card::draw).orElse(Element.EMPTY);
    }
}
