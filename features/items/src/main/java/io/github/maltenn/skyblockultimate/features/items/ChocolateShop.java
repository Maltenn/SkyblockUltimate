package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.ChocolateRates.*;
import static io.github.maltenn.skyblockultimate.features.items.ChocolateRead.Kind;

@RegisterFeature(id = "items.chocolate_shop")
public final class ChocolateShop implements Feature, ItemGuard.Guard, Tooltips.ShiftProvider {
    private static final String ID = "items.chocolate_shop";
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 6, 1, 15).onlyIf(PANEL);
    public static final Setting<Boolean> SLOT_TEXT = Setting.toggle(ID + ".slot_text", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(ID + ".tooltip", true);
    public static final Setting<Long> WARN_PERCENT = Setting.wholeNumber(ID + ".warn_percent", 50, 1, 100);
    public static final Setting<Boolean> GUARD = Setting.toggle(ID + ".guard", false);
    public static final Setting<Long> GUARD_PERCENT = Setting.wholeNumber(ID + ".guard_percent", 0, 0, 100);
    public static final Setting<Boolean> YEARLY = Setting.toggle(ID + ".yearly_line", false);
    public static final Setting<Long> ESTIMATE_MINUTES = Setting.wholeNumber(ID + ".estimate_minutes", 30, 0, 240);

    public static final ValueKey<Long> BALANCE = ValueKey.of("items.chocolate_balance", Long.class);
    public static final ValueKey<Double> PRODUCTION = ValueKey.of("items.chocolate_per_second", Double.class);
    public static final ValueKey<String> BEST = ValueKey.of("items.chocolate_best", String.class);
    public static final ValueKey<Double> RATE = ValueKey.of("items.chocolate_best_rate", Double.class);
    public static final ValueKey<Double> WORTH = ValueKey.of("items.chocolate_worth", Double.class);
    public static final ValueKey<Long> SPENT = ValueKey.of("items.chocolate_spent", Long.class);
    public static final ValueKey<Long> BLOCKED = ValueKey.of("items.chocolate_guard_blocked", Long.class);
    public static final ValueKey<String> OPEN = ValueKey.of("items.chocolate_shop_open", String.class);
    public static final ValueKey<Long> AFFORDABLE = ValueKey.of("items.chocolate_affordable", Long.class);
    public static final ValueKey<Long> TO_BUY = ValueKey.of("items.hoppity_to_buy", Long.class);

    private Id owner;
    private Tracker tracker;
    private Settings settings;
    private Prices prices;
    private BazaarTax tax;
    private Values values;
    private SkyblockState state;
    private InstantSource clock;
    private Triggers triggers;
    private SlotOverlays overlays;
    private ValuePublisher<Long> balance, spent, blocked, affordable, toBuy;
    private ValuePublisher<Double> production, rate, worth;
    private ValuePublisher<String> best, open;
    private String profile;
    private static final AcrossWarps<GuardCount> COUNTS = new AcrossWarps<>(GuardCount::new);
    private GuardCount session;
    private ChocolateWallet wallet;
    private List<Product> page = List.of();
    private Ranking ranking = new Ranking(List.of());
    private MenuContents last;
    private Menu factory;
    private Kind kind;
    private long available;
    private boolean fired;
    private Instant closed;
    private List<Product> purchases = List.of();
    private Map<Integer, Product> placed = Map.of();
    private Set<String> focus = Set.of();
    private Subscription slots, panels;
    private Map<Integer, SlotDecoration> marks = Map.of();
    private Element card = Element.EMPTY;
    private final Map<Element, PanelPart> parts = new IdentityHashMap<>();
    private Alerts alerts;
    private Optional<ChocolateWallet.Estimate> shown = Optional.empty();

    @Override
    public void activate(FeatureContext context) {
        owner = context.featureId();
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        tax = context.service(BazaarTax.class);
        state = context.service(SkyblockState.class);
        tracker = context.service(Trackers.class).tracker(owner);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        overlays = context.service(SlotOverlays.class);
        alerts = context.service(Alerts.class);
        values = context.service(Values.class);
        balance = context.own(values.publish(BALANCE));
        production = context.own(values.publish(PRODUCTION));
        best = context.own(values.publish(BEST));
        rate = context.own(values.publish(RATE));
        worth = context.own(values.publish(WORTH));
        spent = context.own(values.publish(SPENT));
        blocked = context.own(values.publish(BLOCKED));
        open = context.own(values.publish(OPEN));
        affordable = context.own(values.publish(AFFORDABLE));
        toBuy = context.own(values.publish(TO_BUY));
        session = COUNTS.of(values);
        blocked.set(session.count);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Chocolate value")
                .placement(Placement.below(Id.of("items.cookie_bits"), 4)).hiddenByDefault()
                .show(Show.WHEN_ACTIVE).happening(r -> r.get(WORTH).isPresent())
                .content(r -> r.get(WORTH).map(v -> ChocolateCards.hud(
                        r.get(BALANCE).map(n -> wallet == null ? "~" + Format.shortNumber(n)
                                : ChocolateCards.balance(estimate().orElseThrow())).orElse(""),
                        r.get(PRODUCTION), r.get(BEST).orElse(""), r.get(RATE).orElse(0.0), v)).orElse(Element.EMPTY))
                .preview(BALANCE, 55500000000L).preview(PRODUCTION, 31700.0).preview(BEST, "Supreme Chocolate Bar")
                .preview(RATE, 4200.0).preview(WORTH, 233000000.0).build()));
        context.own(context.service(ItemGuard.class).add(owner, this));
        context.own(context.service(Tooltips.class).addWithShift(owner, this));
        context.own(context.service(ChatPatterns.class).on(owner, ChocolatePatterns.BOUGHT,
                m -> bought(m.group("item"), m.group("amount"))));
        context.on(MenuChanged.class, e -> {
            if (e.opened() || e.menu().isEmpty()) close();
            e.menu().ifPresent(this::readFactory);
        });
        context.on(GameContextChanged.class, e -> close());
        context.on(PricesUpdated.class, e -> refresh(context));
        context.own(values.observe(BazaarTax.PERCENT, ignored -> refresh(context)));
        context.own(values.observe(AuctionFees.CLAIM_PERCENT, ignored -> refresh(context)));
        for (var setting : List.of(PANEL, ROWS, SLOT_TEXT, TOOLTIP, WARN_PERCENT, GUARD, GUARD_PERCENT,
                ESTIMATE_MINUTES, NpcShopProfit.PRICE_MODE)) {
            context.own(settings.onChange(setting, ignored -> refresh(context)));
        }
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        state.menu().ifPresent(this::readFactory);
        panels = context.service(MenuPanels.class).add(owner, this::panel, e -> Optional.ofNullable(parts.get(e)));
        settings.get(YEARLY);
        context.scheduler().every(100, this::yearly);
        context.own(() -> {
            close();
            panels.close();
        });
    }

    private void identify(String id) {
        if (Objects.equals(profile, id)) return;
        if (profile != null) {
            close();
            wallet = null;
            page = List.of();
            purchases = List.of();
            closed = null;
            spent.clear();
        }
        profile = id;
        if (id != null) {
            if (wallet == null) wallet = tracker.label("wallet").flatMap(ChocolateWallet::decode).orElse(null);
            else saveWallet();
            if (page.isEmpty()) page = tracker.label("page").map(ChocolateRates::decode).orElse(List.of());
            else tracker.setLabel("page", ChocolateRates.encode(page));
        }
        reprice();
    }

    private void saveWallet() {
        if (profile != null) tracker.setLabel("wallet", wallet.encode());
    }

    private void readFactory(Menu menu) {
        if (!menu.type().equals("chocolate_factory") || menu.equals(factory)) return;
        factory = menu;
        ChocolateRead.factory(menu).ifPresent(reading -> {
            wallet = new ChocolateWallet(reading, clock.instant(), 0);
            saveWallet();
            publish();
        });
    }

    private void bought(String name, String amount) {
        if (wallet == null || (kind != Kind.SHOP && kind != Kind.OPTIONS
                && (closed == null || clock.instant().isAfter(closed.plusSeconds(5))))) return;
        for (var p : purchases) {
            if (!p.name().equals(name) || !p.readable()) continue;
            try {
                wallet = wallet.buy(p.cost(), amount == null ? 1 : ChocolateRead.number(amount));
            } catch (NumberFormatException overflow) {
                return;
            }
            saveWallet();
            publish();
            return;
        }
    }

    private void close() {
        if (kind == Kind.SHOP || kind == Kind.OPTIONS) closed = clock.instant();
        last = null;
        factory = null;
        fired = false;
        clearMenu();
    }

    private void clearMenu() {
        kind = null;
        focus = Set.of();
        placed = Map.of();
        card = Element.EMPTY;
        updateMarks(Map.of());
        open.clear();
        affordable.clear();
        toBuy.clear();
    }

    private void refresh(FeatureContext context) {
        reprice();
        panels.close();
        panels = context.service(MenuPanels.class).add(owner, this::panel, e -> Optional.ofNullable(parts.get(e)));
    }

    /** Hoppity's own shop starts over every hunt. One line for who shopped there before, once a year. */
    private void yearly() {
        if (profile == null || state.menu().isPresent() || !settings.get(YEARLY)) return;
        var now = clock.instant();
        if (!SkyblockEvent.HOPPITYS_HUNT.current(now).isActive(now)) return;
        long year = SkyblockCalendar.at(now).year();
        long visited = year("hoppity_year");
        if (visited == 0 || visited >= year || year("hoppity_told") >= year) return;
        tracker.setLabel("hoppity_told", Long.toString(year));
        alerts.line("Hoppity's shop in the Hub has new rabbits", 4);
    }

    private long year(String label) {
        try {
            return Long.parseLong(tracker.label(label).orElse("0"));
        } catch (NumberFormatException damaged) {
            return 0;
        }
    }

    private ChocolateRates rates() {
        return new ChocolateRates(prices, new ShopPricer(prices, settings.get(NpcShopProfit.PRICE_MODE),
                tax.points(), AuctionFees.claimRate(values)));
    }

    private void reprice() {
        ranking = rates().rank(page);
        var next = new HashMap<Integer, SlotDecoration>();
        if (kind == Kind.SHOP && settings.get(SLOT_TEXT)) {
            var first = ranking.best().orElse(null);
            for (var row : ranking.rows()) {
                row.rate().ifPresent(v -> placed.forEach((slot, p) -> {
                    if (p == row.product()) next.put(slot, ChocolateCards.mark(v, row == first));
                }));
            }
        }
        updateMarks(next);
        publish();
    }

    private void updateMarks(Map<Integer, SlotDecoration> next) {
        if (marks.equals(next)) return;
        marks = next;
        if (slots != null) slots.close();
        slots = marks.isEmpty() ? null : overlays.addMenuSlots(owner, (item, menu) ->
                last != null && menu.equals(last.menu().orElseThrow())
                        ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty());
    }

    private Element panel(MenuContents contents) {
        var menu = contents.menu().orElse(null);
        if (last != null && (menu == null || !last.menu().orElseThrow().title().equals(menu.title()))) close();
        if (menu == null) return Element.EMPTY;
        if (contents.equals(last)) {
            if (kind != null && !shown.equals(estimate())) publish();
            return card;
        }
        readFactory(menu);
        if (ChocolateRead.kind(menu.title(), List.of()).isEmpty()
                && !ChocolatePatterns.OPTIONS.compiled().matcher(menu.title()).matches()) {
            last = contents;
            return Element.EMPTY;
        }
        var items = new TreeMap<>(TradeSlots.assign(menu, contents.items()).placed());
        // Navigation, milestone and plain NPC buttons can lack a SkyBlock id.
        for (var icon : menu.items()) {
            if (icon.skyblockId().isEmpty() && !icon.lore().isEmpty()) {
                items.put(icon.slot(), new SkyblockItem(ItemGuard.MENU_ICON_ID, Optional.empty(), icon.name(),
                        icon.lore(), icon.count(), Optional.empty(), "", false, Optional.empty(), 0, 0, false,
                        Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
            }
        }
        var all = List.copyOf(items.values());
        var next = ChocolateRead.kind(menu.title(), all).orElse(null);
        last = contents;
        if (next == null) {
            if (kind != null) clearMenu();
            return Element.EMPTY;
        }
        if (next == Kind.OPTIONS) {
            if (page.isEmpty()) return Element.EMPTY;
            var names = new HashSet<String>();
            for (var p : page) if (menu.item(p.name()).isPresent()) names.add(p.name());
            focus = names;
            kind = next;
            purchases = page;
            publish();
            return card;
        }
        var products = new TreeMap<Integer, Product>();
        long count = 0;
        boolean readableTrade = false;
        for (var slot : items.entrySet()) {
            var entry = ChocolateRead.entry(slot.getValue(), prices::idForName).orElse(null);
            if (entry == null) continue;
            if (entry.available()) count++;
            readableTrade |= entry.readable() && entry.available();
            if (entry.chocolate().isPresent() || !entry.readable())
                products.put(slot.getKey(), Product.from(entry, prices));
        }
        boolean hasChocolate = products.values().stream().anyMatch(Product::readable);
        if (!hasChocolate && !(next == Kind.HOPPITY && readableTrade)) {
            if (kind != null) clearMenu();
            return Element.EMPTY;
        }
        available = count;
        kind = next;
        placed = products;
        if (kind == Kind.HOPPITY && profile != null)
            tracker.setLabel("hoppity_year", Integer.toString(SkyblockCalendar.at(clock.instant()).year()));
        if (hasChocolate) {
            page = List.copyOf(products.values());
            if (profile != null) tracker.setLabel("page", ChocolateRates.encode(page));
        }
        if (kind == Kind.SHOP) {
            purchases = page;
            ChocolateRead.spent(all).ifPresent(spent::set);
        }
        reprice();
        return card;
    }

    private Optional<ChocolateWallet.Estimate> estimate() {
        return Optional.ofNullable(wallet).map(w -> w.estimate(clock.instant(), settings.get(ESTIMATE_MINUTES)));
    }

    private static <T> void put(ValuePublisher<T> output, Optional<T> value) {
        value.ifPresentOrElse(output::set, output::clear);
    }

    private void publish() {
        shown = estimate();
        put(balance, shown.map(ChocolateWallet.Estimate::balance));
        put(production, shown.flatMap(w -> w.rate().stream().boxed().findFirst()));
        var winner = ranking.best();
        put(best, winner.map(r -> r.product().name()));
        put(rate, winner.map(r -> r.rate().orElseThrow()));
        put(worth, ranking.worth(shown));
        if (kind == null) return;

        boolean hoppity = kind == Kind.HOPPITY;
        var current = hoppity && placed.values().stream().noneMatch(Product::readable)
                ? new Ranking(List.of()) : ranking;
        String shop = kind.name().toLowerCase(Locale.ROOT);
        open.set(shop);
        if (hoppity) toBuy.set(available);
        put(affordable, shown.map(current::affordable));
        parts.clear();
        var wallet = shown;
        card = settings.get(PANEL) ? ChocolateCards.panel(current, shown, settings.get(ROWS),
                prices.valuation() == Valuation.NPC, hoppity, available, focus, (row, line) -> parts.put(line,
                        PanelPart.card(shift -> ChocolateCards.breakdown(row, current, wallet)).at(slots(row.product()))))
                : Element.EMPTY;
        if (!fired && current.rows().stream().anyMatch(r -> r.rate().isPresent())) {
            fired = true;
            var fields = new HashMap<String, Object>();
            fields.put("shop", shop);
            fields.put("entries", (long) current.rows().size());
            shown.ifPresent(w -> fields.put("affordable", current.affordable(w)));
            current.best().ifPresent(b -> {
                fields.put("best", b.product().name());
                fields.put("rate", b.rate().orElseThrow());
            });
            triggers.fire(Id.of("items.chocolate_shop_read"), fields);
        }
    }

    /** Where it lies in the open shop; the amount menu has other slots. */
    private List<Integer> slots(Product product) {
        if (kind == Kind.OPTIONS) return List.of();
        return placed.entrySet().stream().filter(e -> e.getValue() == product).map(Map.Entry::getKey).toList();
    }

    private Optional<Row> find(SkyblockItem item) {
        if (last != null) {
            for (var icon : last.menu().orElseThrow().items()) {
                if (!icon.name().equals(item.name()) || !icon.lore().equals(item.lore())) continue;
                var product = placed.get(icon.slot());
                if (product != null) return ranking.rows().stream()
                        .filter(r -> r.product() == product && product.readable()).findFirst();
            }
        }
        return ChocolateRead.entry(item, prices::idForName).filter(e -> e.readable() && e.chocolate().isPresent())
                .map(e -> rates().quote(Product.from(e, prices)));
    }

    @Override
    public List<TooltipLine> lines(SkyblockItem item, boolean shift) {
        return tips() ? find(item).map(this::tooltip).orElse(List.of()) : List.of();
    }

    /** Trades without a SkyBlock id are known by their text alone. */
    @Override
    public List<TooltipLine> iconLines(List<String> lore, boolean shift) {
        if (!tips() || last == null || lore.isEmpty()) return List.of();
        return last.menu().orElseThrow().items().stream().filter(icon -> icon.lore().equals(lore))
                .map(icon -> placed.get(icon.slot())).filter(Objects::nonNull).findFirst()
                .flatMap(product -> ranking.rows().stream()
                        .filter(r -> r.product() == product && product.readable()).findFirst())
                .map(this::tooltip).orElse(List.of());
    }

    private boolean tips() {
        return settings.get(TOOLTIP) && (kind == Kind.SHOP || kind == Kind.HOPPITY);
    }

    private List<TooltipLine> tooltip(Row row) {
        return ChocolateCards.tooltip(row, ranking, estimate(), settings.get(WARN_PERCENT));
    }

    @Override
    public Optional<String> reason(SkyblockItem item, Action action) {
        if (action != Action.MENU || !settings.get(GUARD) && settings.get(GUARD_PERCENT) == 0) return Optional.empty();
        // A click can reach the guard before the first panel render.
        if (kind != Kind.SHOP && (last != null || state.menu()
                .filter(m -> ChocolatePatterns.TITLE.compiled().matcher(m.title()).matches()).isEmpty()))
            return Optional.empty();
        return find(item).flatMap(row -> {
            if (settings.get(GUARD) && row.net().orElse(0) < 0)
                return Optional.of("loses " + Format.coins(-row.net().orElseThrow()) + " coins");
            return ChocolateCards.share(row, estimate(), settings.get(GUARD_PERCENT)).map(s -> "uses " + s);
        });
    }

    @Override
    public Runnable blocked(List<SkyblockItem> items, Action action) {
        var item = items.getFirst();
        blocked.set(++session.count);
        triggers.fire(Id.of("items.chocolate_guard_stopped"), Map.of("item", item.name(),
                "reason", reason(item, action).orElse(""), "count", session.count));
        return () -> triggers.fire(Id.of("items.chocolate_guard_confirmed"), Map.of("item", item.name()));
    }
}
