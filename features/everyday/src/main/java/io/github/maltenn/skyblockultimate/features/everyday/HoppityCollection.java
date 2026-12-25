package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.HoppityCollectionPatterns.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.RabbitFind.Outcome;
import io.github.maltenn.skyblockultimate.features.everyday.RabbitFind.Source;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RegisterFeature(id = "everyday.hoppity_collection")
public final class HoppityCollection implements Feature {
    private static final String ID = "everyday.hoppity_collection";
    public static final Setting<Boolean> CARD = Setting.toggle(ID + ".card", true);
    public static final Setting<String> HIDE = Setting.text(ID + ".hide_islands", "dungeon,kuudra");
    public static final Setting<Boolean> ISLANDS = Setting.toggle(ID + ".island_panel", true);
    public static final Setting<Boolean> LINE = Setting.toggle(ID + ".new_line", false);
    public static final Setting<Long> CAP = Setting.wholeNumber(ID + ".cap", 10, 1, 50);
    public static final Setting<Long> HISTORY = Setting.wholeNumber(ID + ".history_hunts", 5, 1, 20);

    public static final ValueKey<Long> RABBITS_FOUND =
            ValueKey.of("everyday.rabbits_found", Long.class);
    public static final ValueKey<Long> RABBITS_TOTAL =
            ValueKey.of("everyday.rabbits_total", Long.class);
    public static final ValueKey<Double> RABBITS_FOUND_PERCENT =
            ValueKey.of("everyday.rabbits_found_percent", Double.class);
    public static final ValueKey<Long> RABBIT_BOOST_PER_SECOND =
            ValueKey.of("everyday.rabbit_boost_per_second", Long.class);
    public static final ValueKey<Double> RABBIT_BOOST_MULTIPLIER =
            ValueKey.of("everyday.rabbit_boost_multiplier", Double.class);
    public static final ValueKey<Long> HUNT_RABBITS_NEW =
            ValueKey.of("everyday.hunt_rabbits_new", Long.class);
    public static final ValueKey<Long> HUNT_RABBITS_DUPLICATE =
            ValueKey.of("everyday.hunt_rabbits_duplicate", Long.class);
    public static final ValueKey<Long> HUNT_DUPLICATE_CHOCOLATE =
            ValueKey.of("everyday.hunt_duplicate_chocolate", Long.class);
    public static final ValueKey<Long> RABBITS_CAPPED =
            ValueKey.of("everyday.rabbits_capped", Long.class);
    public static final ValueKey<String> RABBIT_LAST =
            ValueKey.of("everyday.rabbit_last", String.class);
    public static final ValueKey<Long> HUNT_YEAR =
            ValueKey.of("everyday.hunt_year", Long.class);

    private final Map<ValueKey<?>, ValuePublisher<?>> outputs = new java.util.HashMap<>();
    private final List<Runnable> pending = new ArrayList<>();
    private Values values;
    private Tracker tracker;
    private Settings settings;
    private InstantSource clock;
    private Triggers triggers;
    private Alerts alerts;
    private RabbitSequencer sequence;
    private RabbitBook book;
    private HuntStats stats;
    private boolean identified, dirty, timeout;
    private int currentYear;
    private final RabbitPlaces places = new RabbitPlaces();
    private MenuPanels panels;
    /** The open page of the collection, null in every other menu. */
    private Menu page;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        tracker = context.service(Trackers.class).tracker(Id.of("everyday_hoppity"));
        for (var key : List.of(RABBITS_FOUND, RABBITS_TOTAL, RABBITS_FOUND_PERCENT, RABBIT_BOOST_PER_SECOND,
                RABBIT_BOOST_MULTIPLIER, HUNT_RABBITS_NEW, HUNT_RABBITS_DUPLICATE, HUNT_DUPLICATE_CHOCOLATE,
                RABBITS_CAPPED, RABBIT_LAST, HUNT_YEAR, HoppityCollectionCard.VIEW)) {
            outputs.put(key, context.own(values.publish(key)));
        }
        page = null;
        panels = context.service(MenuPanels.class);
        context.own(panels.add(context.featureId(), contents -> page != null && settings.get(ISLANDS)
                && page.equals(contents.menu().orElse(null)) ? places.panel() : Element.EMPTY, places::part));
        load(values.get(SkyblockValues.PROFILE_ID).isPresent());
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isEmpty()) save();
            load(id.isPresent());
        }));
        context.own(this::save);
        context.scheduler().every(1200, this::save);
        context.scheduler().every(20, () -> {
            if (huntYear() != currentYear) refresh();
        });
        context.own(settings.onChange(CARD, ignored -> refresh()));
        context.own(settings.onChange(HIDE, ignored -> refresh()));
        context.own(settings.onChange(CAP, ignored -> refresh()));
        context.own(settings.onChange(HISTORY, ignored -> changed()));
        // An unrestricted feature can remain active across a direct Location change.
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            sequence = new RabbitSequencer(clock, this::found);
            refresh();
        }));
        context.on(MenuChanged.class, event -> {
            sequence.factory(event.menu().filter(RabbitMenuRead::factory).isPresent());
            page = null;
            boolean pages = event.menu().filter(RabbitMenuRead::collection).isPresent();
            if (!event.contentsArrived() && (!pages || event.menu().orElseThrow().items().isEmpty())) return;
            var read = RabbitMenuRead.read(event.menu().orElseThrow());
            if (read == null) return;
            long at = clock.millis();
            update(() -> book.read(read, at));
            if (!pages) return;
            page = event.menu().orElseThrow();
            places.build(book, clock.instant());
            panels.refresh();
        });
        listen(context);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Rabbits")
                .placement(Placement.below(Id.of("everyday.spooky"), 4)).rows(2).show(Show.WHEN_ACTIVE)
                .activity(HoppityCollectionCard.VIEW).happening(v -> v.get(HoppityCollectionCard.VIEW).isPresent())
                .content(HoppityCollectionCard::content)
                .preview(HoppityCollectionCard.VIEW, HoppityCollectionCard.preview()).build()));
    }

    private void listen(FeatureContext context) {
        var chat = context.service(ChatPatterns.class);
        Id owner = context.featureId();
        context.own(chat.on(owner, EGG, m -> egg(Source.meal(m.group("meal")))));
        context.own(chat.on(owner, HITMAN, m -> egg(Source.HITMAN)));
        context.own(chat.on(owner, BOUGHT, m -> sequence.bought(m.group("name"))));
        context.own(chat.on(owner, VISITOR, m -> sequence.visitor(island())));
        context.own(chat.on(owner, RABBIT, m -> {
            sequence.rabbit(m.group("name"), Rarity.parse(m.group("rarity")).orElseThrow());
            if (!timeout) checkLater(context);
        }));
        context.own(chat.on(owner, NEW, m -> sequence.close(Outcome.NEW,
                m.group("chocolate") == null ? 0 : m.number("chocolate"),
                m.group("multiplier") == null ? 0 : Double.parseDouble(m.group("multiplier")), null)));
        context.own(chat.on(owner, DUPLICATE, m -> sequence.close(Outcome.DUPLICATE, m.number("amount"), 0, null)));
        context.own(chat.on(owner, CRUSHED, m -> sequence.close(Outcome.CRUSHED, m.number("amount"), 0, m.group("name"))));
    }

    private void checkLater(FeatureContext context) {
        timeout = true;
        context.scheduler().after(20, () -> {
            timeout = false;
            if (sequence.expire()) checkLater(context);
        });
    }

    private void egg(Source source) {
        sequence.context(source);
        var at = clock.instant();
        update(() -> stats.year(at).eggs.merge(source, 1L, Long::sum));
    }

    private void load(boolean known) {
        if (!known || identified || sequence == null) {
            pending.clear();
            sequence = new RabbitSequencer(clock, this::found);
        }
        identified = known;
        book = known ? RabbitBook.decode(tracker.label("rabbits").orElse("")) : new RabbitBook();
        stats = known ? HuntStats.decode(tracker.label("hunts").orElse("")) : new HuntStats();
        dirty = !pending.isEmpty() || stats.years.size() > settings.get(HISTORY);
        pending.forEach(Runnable::run);
        pending.clear();
        stats.prune(settings.get(HISTORY));
        refresh();
    }

    private void save() {
        if (!dirty || !identified) return;
        tracker.setLabel("rabbits", book.encode());
        tracker.setLabel("hunts", stats.encode());
        dirty = false;
    }

    // Replay early reads into the identified book without repeating their live notifications.
    private void update(Runnable mutation) {
        if (!identified) pending.add(mutation);
        mutation.run();
        changed();
    }

    private void changed() {
        dirty = true;
        stats.prune(settings.get(HISTORY));
        refresh();
    }

    private void found(RabbitFind find) {
        boolean wasComplete = book.completed;
        update(() -> {
            book.apply(find);
            stats.year(find.at()).add(find);
        });
        Long count = book.rabbits.get(find.name()).duplicates();
        long number = count == null ? 0 : count;
        String rarity = find.rarity().name();
        triggers.fire(Id.of("everyday.rabbit_found"), Map.of("name", find.name(), "rarity", rarity,
                "source", find.source().name().toLowerCase(Locale.ROOT),
                "outcome", find.outcome().name().toLowerCase(Locale.ROOT), "chocolate", find.chocolate(),
                "multiplier", find.multiplier(), "duplicate_number", number, "capped", number >= settings.get(CAP)));
        if (find.outcome() == Outcome.NEW) {
            triggers.fire(Id.of("everyday.rabbit_new"), Map.of("name", find.name(), "rarity", rarity));
            if (settings.get(LINE)) alerts.line("New rabbit: " + find.name() + " (" + RabbitFind.title(find.rarity()) + ")", 2);
        }
        if (!wasComplete && book.completed) triggers.fire(Id.of("everyday.rabbit_collection_complete"), Map.of());
    }

    private String island() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
    }

    private boolean visible() {
        if (!settings.get(CARD)) return false;
        for (String mode : settings.get(HIDE).split(",")) {
            if (Islands.id(mode).equals(island())) return false;
        }
        return true;
    }

    private int huntYear() {
        var now = clock.instant();
        return HuntStats.active(now) ? SkyblockCalendar.at(now).year() : 0;
    }

    private void refresh() {
        currentYear = huntYear();
        var year = stats.years.get(currentYear);
        var summary = book.summary;
        long cap = settings.get(CAP);
        set(HUNT_YEAR, currentYear == 0 ? null : (long) currentYear);
        set(RABBITS_FOUND, summary == null ? null : book.found());
        set(RABBITS_TOTAL, summary == null ? null : summary.total());
        set(RABBITS_FOUND_PERCENT, summary == null ? null : book.percent());
        set(RABBIT_BOOST_PER_SECOND, summary == null ? null : summary.rate());
        set(RABBIT_BOOST_MULTIPLIER, summary == null ? null : summary.multiplier());
        set(RABBITS_CAPPED, book.counted() == 0 ? null : book.capped(cap));
        set(RABBIT_LAST, book.last);
        positive(HUNT_RABBITS_NEW, year == null ? 0 : year.count(Outcome.NEW));
        positive(HUNT_RABBITS_DUPLICATE, year == null ? 0 : year.count(Outcome.DUPLICATE));
        positive(HUNT_DUPLICATE_CHOCOLATE, year == null ? 0 : year.duplicateChocolate);
        set(HoppityCollectionCard.VIEW, year != null && year.latest != null && visible()
                ? HoppityCollectionCard.build(book, stats, year, cap) : null);
    }

    private void positive(ValueKey<Long> key, long number) {
        set(key, number > 0 ? number : null);
    }

    @SuppressWarnings("unchecked") // Each publisher is indexed by the typed key used to create it.
    private <T> void set(ValueKey<T> key, T value) {
        var output = (ValuePublisher<T>) outputs.get(key);
        if (value == null) output.clear();
        else output.set(value);
    }
}
