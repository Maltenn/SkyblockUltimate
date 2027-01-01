package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;
import java.util.stream.Collectors;

/** Keeps the last Garden queue available while shopping in the Hub. */
@RegisterFeature(id = "garden.visitor_stock")
public final class VisitorStock implements Feature {
    private static final String ID = "garden.visitor_stock";
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<String> WHERE = Setting.choice(ID + ".where", "garden_hub",
            "garden", "garden_hub", "everywhere");
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 6, 1, 12);
    public static final Setting<Boolean> CRAFT = Setting.toggle(ID + ".craft", true);
    public static final Setting<Long> DEPTH = Setting.wholeNumber(ID + ".craft_depth", 6, 1, 10).onlyIf(CRAFT);
    public static final Setting<Boolean> COST = Setting.toggle(ID + ".cost", true);
    public static final Setting<Boolean> INVENTORY = Setting.toggle(ID + ".count_inventory", true).more();
    public static final Setting<Long> HOURS = Setting.wholeNumber(ID + ".stale_hours", 24, 1, 720);
    public static final Setting<String> SKIP = Setting.text(ID + ".skip", "");
    public static final Setting<Boolean> GUESS = Setting.toggle(ID + ".guess", true);
    public static final Setting<Boolean> MARKET = Setting.toggle(ID + ".bazaar", true);
    public static final Setting<Boolean> ALERT = Setting.toggle(ID + ".covered_alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);

    static final ValueKey<Long> MISSING = ValueKey.of(ID + "_missing", Long.class);
    static final ValueKey<Long> CRAFTABLE = ValueKey.of(ID + "_craftable", Long.class);
    static final ValueKey<Double> CRAFT_COST = ValueKey.of(ID + "_craft_cost", Double.class);
    static final ValueKey<String> RAW = ValueKey.of(ID + "_raw_text", String.class);
    static final ValueKey<Long> ITEMS = ValueKey.of(ID + "_items", Long.class);
    static final ValueKey<Double> TOTAL = ValueKey.of(ID + "_cost", Double.class);
    static final ValueKey<Long> COVERED = ValueKey.of("garden.visitors_covered", Long.class);
    static final ValueKey<Long> UNREAD = ValueKey.of(ID + "_unread", Long.class);
    static final ValueKey<String> TEXT = ValueKey.of(ID + "_text", String.class);
    static final ValueKey<String> NEXT = ValueKey.of(ID + "_next", String.class);
    static final ValueKey<Element> CARD = ValueKey.of(ID + "_card", Element.class);
    private static final SackStock UNKNOWN = new SackStock(List.of());

    // The list is for shopping in the Hub, so it must survive the way there.
    private static final class Trip {
        final VisitorStockBook book = new VisitorStockBook();
        PlayerProgress progress = PlayerProgress.NONE;
        private final TextMemo<String> names = new TextMemo<>(VisitorStockBook::byName);
        private InventorySnapshot seen;
        /** Null until somebody asks: without an offer nobody does. */
        private Map<String, Long> counts = Map.of();

        /** False when every slot holds as many of the same item as before, as after a harvest counted on a tool. */
        boolean take(InventorySnapshot next) {
            boolean changed = seen == null || !VisitorStockBook.sameCounts(seen, next);
            seen = next;
            if (changed) counts = null;
            return changed;
        }

        Map<String, Long> inventory() {
            if (counts == null) {
                names.begin();
                counts = VisitorStockBook.count(seen, names);
            }
            return counts;
        }
    }

    private static final Kept<Trip> KEPT = new Kept<>(Trip::new);
    private Trip trip;
    private SackStock sacks;
    private Optional<Menu> menu;
    private String current;
    private Element panel = Element.EMPTY;
    private Map<Element, PanelPart> parts = Map.of();
    private boolean bazaar;
    private MenuPanels panels;
    private Subscription registration;
    private Id owner;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Prices prices;
    private Recipes recipes;
    private boolean seenInventory, seenSacks;
    private boolean arriving;
    /** The recipes the list was last worked out with. */
    private long planned;
    /** The item names the list was last worked out with: they load late and without an event. */
    private long named;
    private Map<String, VisitorStockBook.Visitor> previous = Map.of();
    private ValuePublisher<Long> craftable;
    private ValuePublisher<Double> craftCost;
    private ValuePublisher<String> raw;
    private InstantSource clock;
    private ValuePublisher<Long> missing, items, covered, unread;
    private ValuePublisher<Double> total;
    private ValuePublisher<String> text, next;
    private ValuePublisher<Element> card;

    @Override
    public void activate(FeatureContext context) {
        ProgressReading.READING.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        recipes = context.service(Recipes.class);
        craftable = context.own(values.publish(CRAFTABLE));
        craftCost = context.own(values.publish(CRAFT_COST));
        raw = context.own(values.publish(RAW));
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        missing = context.own(values.publish(MISSING));
        items = context.own(values.publish(ITEMS));
        total = context.own(values.publish(TOTAL));
        covered = context.own(values.publish(COVERED));
        unread = context.own(values.publish(UNREAD));
        text = context.own(values.publish(TEXT));
        next = context.own(values.publish(NEXT));
        card = context.own(values.publish(CARD));
        panels = context.service(MenuPanels.class);
        owner = context.featureId();
        context.own(this::closePanel);
        start(KEPT.open(context));
        arriving = !trip.book.empty();
        sacks = values.get(SackStock.STOCK).orElse(UNKNOWN);
        trip.book.names(values.get(Visitors.NAMES));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Shopping list")
                .placement(Placement.below(Id.of("garden.visitor_log"), 4)).show(Show.WHEN_ACTIVE)
                .happening(reader -> reader.get(CARD).isPresent())
                .content(reader -> reader.get(CARD).orElse(Element.EMPTY))
                .preview(CARD, VisitorStockCard.preview()).build()));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isEmpty()) return;
            KEPT.forget(values);
            start(KEPT.of(values));
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            var now = KEPT.of(values);
            if (now != trip) start(now);
        }));
        context.own(values.observe(PlayerProgress.VALUE, reading -> {
            // A warp hides the profile briefly. Keep its last reading with its offers until identified.
            if (reading.isEmpty() || KEPT.of(values) != trip) return;
            trip.progress = reading.get();
            if (!trip.book.empty()) refresh(false, true);
        }));
        context.on(MenuChanged.class, event -> read(event.menu()));
        context.on(InventorySnapshot.class, event -> {
            boolean changed = trip.take(event);
            if (!seenInventory) settle();
            if (!trip.book.empty() && (changed || !seenInventory || outdated())) refresh(seenInventory);
            seenInventory = true;
        });
        context.on(PricesUpdated.class, ignored -> {
            trip.book.pricesChanged();
            refresh();
        });
        context.own(values.observe(Visitors.NAMES, names -> {
            trip.book.names(names);
            refresh();
        }));
        context.own(values.observe(SackStock.STOCK, stock -> {
            sacks = stock.orElse(UNKNOWN);
            if (stock.isPresent() && !seenSacks) settle();
            refresh(seenSacks);
            seenSacks = stock.isPresent();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            seenInventory = seenSacks = false;
            refresh();
        }));
        context.own(context.service(ChatPatterns.class).on(context.featureId(),
                VisitorWorldPatterns.VISITOR_PARTIAL, match -> {
                    trip.book.partial();
                    refresh();
                }));
        for (var key : List.of(PANEL, HUD, WHERE, ROWS, COST, CRAFT, DEPTH, INVENTORY, HOURS, SKIP, GUESS, MARKET, ALERT, SOUND,
                VisitorValue.PRICE_SOURCE)) context.own(settings.onChange(key, ignored -> refresh()));
        read(context.service(SkyblockState.class).menu());
    }

    /** After a warp the first inventory and the first sack reading are no news. */
    private void settle() {
        if (arriving) trip.book.baseline();
    }

    private void start(Trip next) {
        trip = next;
        values.get(PlayerProgress.VALUE).ifPresent(reading -> trip.progress = reading);
        arriving = false;
        seenInventory = seenSacks = false;
        sacks = UNKNOWN;
        menu = Optional.empty();
        current = null;
        refresh();
    }

    private String island() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
    }

    private void read(Optional<Menu> open) {
        boolean before = current != null || bazaar;
        menu = open;
        bazaar = open.map(Menu::type).filter("bazaar_category"::equals).isPresent();
        current = Islands.own(values, "garden") ? open.flatMap(m ->
                VisitorOffer.read(m, values.get(Visitors.NAMES).orElse(""))).map(trip.book::read).orElse(null) : null;
        // Any other menu changes nothing on the list.
        if (before || current != null || bazaar || outdated()) refresh();
    }

    /** Whether the same offers and stock would read differently now: older sacks, newly loaded recipes or item names. */
    private boolean outdated() {
        return !trip.book.empty() && (clock.millis() >= trip.book.freshUntil() || recipes.version() != planned
                || prices.catalogVersion() != named);
    }

    private void closePanel() {
        if (registration != null) registration.close();
        registration = null;
        panel = Element.EMPTY;
    }

    private boolean onBazaar(String name) {
        return prices.valuation() == Valuation.MARKET
                && prices.idForName(name).filter(id -> prices.bazaarBuy(id).isPresent()).isPresent();
    }

    private void showPanel(Element content, Map<Element, PanelPart> clicks) {
        if (panel.equals(content)) return;
        closePanel();
        panel = content;
        parts = clicks;
        if (!panel.equals(Element.EMPTY)) {
            registration = panels.add(owner, contents -> menu.equals(contents.menu()) ? panel : Element.EMPTY,
                    element -> Optional.ofNullable(parts.get(element)));
        }
    }

    private void refresh() { refresh(false); }

    private void refresh(boolean stockChanged) { refresh(stockChanged, false); }

    private void refresh(boolean stockChanged, boolean progressChanged) {
        if (trip.book.empty()) {
            previous = Map.of();
            closePanel();
            if (values.get(MISSING).isEmpty()) return;
            for (var publisher : List.of(missing, items, total, covered, unread, text, next, card,
                    craftable, craftCost, raw)) publisher.clear();
            triggers.fire(Id.of(ID + "_changed"), Map.of("missing", 0L, "items", 0L, "cost", -1d));
            return;
        }
        planned = recipes.version();
        named = prices.catalogVersion();
        var result = trip.book.calculate(settings.get(INVENTORY) ? trip.inventory() : Map.of(), sacks, prices,
                settings.get(VisitorValue.PRICE_SOURCE).equals("order"), clock.millis(),
                settings.get(HOURS), settings.get(SKIP), recipes,
                settings.get(CRAFT) ? settings.get(DEPTH).intValue() : 0, trip.progress);
        int limit = settings.get(ROWS).intValue();
        String island = island();
        boolean visible = switch (settings.get(WHERE)) {
            case "everywhere" -> true;
            case "garden" -> island.equals("garden");
            default -> island.equals("garden") || island.equals("hub");
        };
        var clicks = new IdentityHashMap<Element, PanelPart>();
        if (current != null && settings.get(PANEL) && island.equals("garden"))
            showPanel(VisitorStockCard.panel(result.visitors().get(current), limit, settings.get(COST),
                    this::onBazaar, clicks), clicks);
        else if (bazaar && visible && settings.get(MARKET))
            showPanel(VisitorStockCard.market(result, limit, settings.get(COST), this::onBazaar, clicks), clicks);
        else closePanel();
        if (visible && settings.get(HUD) && !result.shopping().isEmpty())
            card.set(VisitorStockCard.hud(result, limit, settings.get(COST), settings.get(GUESS)));
        else card.clear();
        publish(result);
        var before = previous;
        previous = result.visitors();
        if ((stockChanged || progressChanged) && island.equals("garden")) {
            previous.forEach((name, visitor) -> {
                var old = before.get(name);
                if (old != null && !old.craftable() && visitor.craftable()
                        && (stockChanged || old.rows().stream().anyMatch(row -> !row.requirement().isEmpty())))
                    triggers.fire(Id.of("garden.visitor_craftable"), Map.of("name", name));
            });
        }
        for (String name : result.alerts()) {
            triggers.fire(Id.of("garden.visitor_covered"), Map.of("name", name));
            if (settings.get(ALERT)) {
                alerts.line("You have everything for " + name, 2);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
            }
        }
        if (result.allCovered()) {
            triggers.fire(Id.of("garden.visitors_all_covered"), Map.of());
            if (settings.get(ALERT)) alerts.line("You have everything for your visitors", 2);
        }
    }

    private void publish(VisitorStockBook.Result result) {
        long kinds = result.shopping().size();
        long count = result.items();
        double cost = result.complete() ? result.cost() : -1;
        String list = result.shopping().stream().map(r -> r.name() + " x" + r.missing())
                .collect(Collectors.joining(", "));
        boolean changed = !values.get(TEXT).equals(Optional.of(list)) || values.get(TOTAL).orElse(-1d) != cost;
        if (settings.get(CRAFT) && recipes.size() > 0)
            craftable.set(result.visitors().values().stream().filter(VisitorStockBook.Visitor::craftable).count());
        else craftable.clear();
        double planned = result.craftCost();
        if (planned >= 0) craftCost.set(planned);
        else craftCost.clear();
        if (result.raw().isEmpty()) raw.clear();
        else raw.set(result.raw().entrySet().stream().map(e -> e.getKey() + " x" + e.getValue())
                .collect(Collectors.joining(", ")));
        missing.set(kinds);
        items.set(count);
        if (cost < 0) total.clear();
        else total.set(cost);
        covered.set(result.covered());
        unread.set((long) result.unread());
        text.set(list);
        if (kinds == 0) next.clear();
        else next.set(result.shopping().getFirst().name());
        if (changed) triggers.fire(Id.of(ID + "_changed"), Map.of("missing", kinds, "items", count, "cost", cost));
    }
}
