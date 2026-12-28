package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;
import java.util.stream.Collectors;

@RegisterFeature(id = "garden.visitor_log", islands = {"garden"}, ownOnly = true)
public final class VisitorLog implements Feature {
    private static final String PREFIX = "garden.visitor_log.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> HOVER = Setting.toggle(PREFIX + "hover", true);
    public static final Setting<Boolean> MARK = Setting.toggle(PREFIX + "mark_never", true);
    public static final Setting<Boolean> MARK_UNCHARMED = Setting.toggle(PREFIX + "mark_uncharmed", false);
    public static final Setting<String> SCOPE = Setting.choice(PREFIX + "scope", "session", "session", "total");
    static final ValueKey<VisitorLogCard> CARD = ValueKey.of(PREFIX + "card", VisitorLogCard.class);
    static final ValueKey<String> LAST = ValueKey.of("garden.visitor_last", String.class);
    private static final List<String> COUNTERS = List.of("accepted", "refused", "left", "profit", "unpriced", "brass");
    private static final List<String> TOTALS = List.of("accepted", "refused", "left", "profit");
    private static final Optional<SlotDecoration> TINT = Optional.of(SlotDecoration.highlight(0x4055ffff));
    private static final Optional<SlotDecoration> UNCHARMED = Optional.of(SlotDecoration.highlight(0x40ff55ff));

    /** Source: SkyHanni GardenCharmedVisitors.kt. */
    private static final int CHARM_SLOT = 48;

    private final Map<String, ValuePublisher<Long>> counters = new HashMap<>();
    private final Map<String, ValuePublisher<Long>> logbook = new HashMap<>();
    private ValuePublisher<String> last;
    private ValuePublisher<VisitorLogCard> card;
    private Tracker tracker;
    private Settings settings;
    private Prices prices;
    private Values values;
    private InstantSource clock;
    private Triggers triggers;
    private VisitorTally tally;
    private VisitorQueue queue;
    private LogbookBook book;
    private Menu current;
    private String profile;
    private record Hover(String name, VisitorTally.History history, long at) {}
    private final Map<Integer, Hover> histories = new HashMap<>();
    private final Map<Integer, Element> hovers = new HashMap<>();
    private final Set<Integer> never = new HashSet<>();
    private final Set<Integer> uncharmed = new HashSet<>();
    private LogbookBook.Totals totals;
    private Element panel;
    private Subscription marks = () -> {};
    private Subscription panelView = () -> {};
    private Subscription hoverView = () -> {};

    static ValueKey<Long> counter(String key) {
        return ValueKey.of("garden.visitors_" + key, Long.class);
    }

    private final Element startOver = Ui.chip("Reset session", Tone.NEUTRAL);
    private MenuPanels panels;

    @Override
    public void activate(FeatureContext context) {
        tracker = context.service(Trackers.class).tracker(Id.of("garden_visitors"));
        context.own(tracker.onReset(this::publish));
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        last = context.own(values.publish(LAST));
        card = context.own(values.publish(CARD));
        for (String key : COUNTERS) counters.put(key, context.own(values.publish(counter(key))));
        for (String key : TOTALS) counters.put(key + "_total", context.own(values.publish(counter(key + "_total"))));
        for (String key : List.of("visited", "accepted", "never")) {
            logbook.put(key, context.own(values.publish(ValueKey.of("garden.logbook_" + key, Long.class))));
        }
        reset();
        profile = values.get(SkyblockValues.PROFILE_ID).orElse("");
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isEmpty()) return;
            if (!profile.isEmpty() && !profile.equals(id.get())) {
                reset();
            } else {
                // The first id comes after the tab list, and a full queue does not change that again.
                tally = new VisitorTally(VisitorTally.store(tracker));
                publish();
            }
            profile = id.get();
        }));
        context.own(settings.onChange(SCOPE, ignored -> publish()));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), VisitorLogPatterns.ACCEPTED,
                match -> queue.accepted(match.group("name"), match.group("rarity")).ifPresent(this::finish)));
        GardenTab.watch(context, "Visitors", widget -> {
            if (widget.isEmpty()) return;
            settle();
            queue.widget(widget.map(w -> w.lines().stream().map(GardenTab::name)
                    .filter(name -> !name.isEmpty()).collect(Collectors.toSet())), clock.millis());
            refreshBook();
        });
        context.scheduler().every(10, this::settle);
        context.own((Subscription) () -> {
            marks.close();
            panelView.close();
            hoverView.close();
        });
        context.own(settings.onChange(PANEL, ignored -> renewPanels(context)));
        context.own(settings.onChange(HOVER, ignored -> renewPanels(context)));
        renewPanels(context);
        context.own(settings.onChange(MARK, ignored -> renewMarks(context)));
        context.own(settings.onChange(MARK_UNCHARMED, ignored -> renewMarks(context)));
        renewMarks(context);
        context.on(MenuChanged.class, event -> menu(event.menu()));
        menu(context.service(SkyblockState.class).menu());
        context.own(context.service(Hud.class).add(HudWidget.builder("garden.visitor_log")
                .name("Visitor log").hiddenByDefault().placement(Placement.below(Id.of("garden.hud"), 4))
                .show(Show.WHEN_ACTIVE).activity(counter("accepted"), counter("refused"))
                .content(reader -> reader.get(CARD).map(VisitorLogCard::hud).orElse(Element.EMPTY))
                .preview(CARD, new VisitorLogCard(12, 1382, 1200000, false, 350, 2, "Spaceman +1.2M")).build()));
    }

    private void reset() {
        queue = new VisitorQueue();
        book = new LogbookBook();
        tally = new VisitorTally(VisitorTally.store(tracker));
        current = null;
        totals = null;
        panel = null;
        never.clear();
        uncharmed.clear();
        histories.clear();
        hovers.clear();
        logbook.values().forEach(ValuePublisher::clear);
        publish();
    }

    // The registries cache even empty answers until the provider or contents change.
    private void renewPanels(FeatureContext context) {
        panelView.close();
        hoverView.close();
        panels = context.service(MenuPanels.class);
        if (settings.get(PANEL)) {
            panelView = panels.add(context.featureId(), contents -> current != null
                    && current.equals(contents.menu().orElse(null)) ? panel() : Element.EMPTY,
                    element -> element == startOver ? Optional.of(PanelPart.local(this::startOver)) : Optional.empty());
        }
        if (settings.get(HOVER)) {
            hoverView = panels.addHover(context.featureId(), (menu, item, shift) ->
                    menu.equals(current) ? hover(item.slot()) : Element.EMPTY);
        }
    }

    private Element panel() {
        if (panel == null) panel = VisitorLogCard.panel(totals, tracker.session("accepted") + tracker.session("refused") > 0
                ? List.of(startOver) : List.of());
        return panel;
    }

    /** What this session counted starts over. The profile's totals and history stay. */
    private void startOver() {
        tracker.resetSession();
        panel = null;
        publish();
        panels.refresh();
    }

    private Element hover(int slot) {
        var data = histories.get(slot);
        if (data == null) return Element.EMPTY;
        return hovers.computeIfAbsent(slot, ignored -> VisitorLogCard.hover(data.name(), data.history(),
                tally.charmed().contains(data.name()), data.at()));
    }

    private void renewMarks(FeatureContext context) {
        marks.close();
        boolean accepted = settings.get(MARK);
        boolean charm = settings.get(MARK_UNCHARMED);
        if (accepted || charm) {
            marks = context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (item, menu) -> {
                if (!menu.equals(current)) return Optional.empty();
                if (accepted && never.contains(item.slot())) return TINT;
                return charm && uncharmed.contains(item.slot()) ? UNCHARMED : Optional.empty();
            });
        }
    }

    private void menu(Optional<Menu> open) {
        current = null;
        never.clear();
        uncharmed.clear();
        histories.clear();
        hovers.clear();
        var page = open.flatMap(LogbookRead::read);
        var offer = open.filter(m -> page.isEmpty() && hasAccept(m))
                .flatMap(m -> VisitorOffer.read(m, String.join(", ", queue.waiting())))
                .filter(o -> !o.name().isEmpty());
        queue.menu(offer, open.orElse(null), clock.millis());
        offer.ifPresent(o -> charm(o.name(), open.orElseThrow()));
        // MenuOpened arrives before the slot snapshot. A title alone is not a page read.
        if (page.isEmpty() || open.orElseThrow().items().isEmpty()) return;
        current = open.orElseThrow();
        book.add(page.get());
        for (var entry : page.get().entries()) {
            if (entry.accepted() == 0) never.add(entry.slot());
            if (!tally.charmed().contains(entry.name())) uncharmed.add(entry.slot());
            tally.history(entry.name()).ifPresent(history -> histories.put(entry.slot(),
                    new Hover(entry.name(), history, clock.instant().getEpochSecond())));
        }
        refreshBook();
    }

    private static boolean hasAccept(Menu menu) {
        if (menu.items().isEmpty()) return false;
        var accept = VisitorOffer.ACCEPT.compiled().matcher("");
        for (var item : menu.items()) if (accept.reset(item.name()).matches()) return true;
        return false;
    }

    private void charm(String name, Menu menu) {
        boolean charmed = menu.items().stream().anyMatch(item ->
                VisitorLogPatterns.CHARMED.compiled().matcher(item.name().strip()).matches());
        // Its place is in the last row: an offer that is not filled up to there proves nothing.
        if (charmed || menu.items().stream().anyMatch(item -> item.slot() >= CHARM_SLOT)) tally.charmed(name, charmed);
    }

    private void refreshBook() {
        if (current == null) return;
        totals = book.totals(queue.waiting(), tally.charmed());
        panel = null;
        if (!book.complete()) {
            logbook.values().forEach(ValuePublisher::clear);
            return;
        }
        logbook.get("visited").set(totals.visited());
        logbook.get("accepted").set(totals.accepted());
        logbook.get("never").set((long) totals.never().size());
    }

    private void settle() {
        if (!queue.pending()) return;
        queue.settle(clock.millis()).forEach(this::finish);
    }

    private void finish(VisitorQueue.Result result) {
        boolean accepted = result.outcome() == VisitorQueue.Outcome.ACCEPTED;
        var offer = result.stay().offer();
        // The offer panel judges after fees; what an accepted offer brought is booked at its price.
        var fees = VisitorQuote.Fees.atPrice(values);
        var quote = offer.filter(o -> accepted).map(o -> VisitorQuote.price(o, prices,
                settings.get(VisitorValue.PRICE_SOURCE).equals("order"), VisitorQuote.best(prices, fees), fees));
        var event = tally.record(result, quote, clock.instant().getEpochSecond());
        publish();
        refreshBook();
        if (accepted) {
            triggers.fire(Id.of("garden.visitor_accepted"), Map.of("name", event.name(), "rarity", event.rarity(),
                    "profit", event.profit().orElse(0), "priced", event.profit().isPresent(),
                    "brass", offer.map(VisitorOffer::brass).orElse(0L)));
        } else {
            triggers.fire(Id.of("garden.visitor_gone"), Map.of("name", event.name(),
                    "outcome", event.outcome().name().toLowerCase(Locale.ROOT)));
        }
    }

    private long amount(String key, boolean total) {
        return Math.round(total ? tracker.total(key) : tracker.session(key));
    }

    private void publish() {
        for (String key : COUNTERS) counters.get(key).set(amount(key, false));
        for (String key : TOTALS) counters.get(key + "_total").set(amount(key, true));
        var recent = tally.last();
        recent.ifPresentOrElse(r -> last.set(r.name()), last::clear);
        boolean total = settings.get(SCOPE).equals("total");
        card.set(new VisitorLogCard(amount("accepted", false), amount("accepted", true), amount("profit", total),
                amount("unpriced", total) > 0, amount("brass", total), amount("refused", false),
                recent.map(VisitorLogCard::lastText).orElse("—")));
    }
}
