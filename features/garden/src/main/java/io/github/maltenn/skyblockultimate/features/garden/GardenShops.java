package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.ShopRead.*;

@RegisterFeature(id = "garden.shops")
public final class GardenShops implements Feature {
    private static final String PREFIX = "garden.shops.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 5, 1, 12).onlyIf(PANEL);
    public static final Setting<Boolean> OTHERS = Setting.toggle(PREFIX + "others", true).onlyIf(PANEL);
    public static final Setting<String> PRICE = Setting.choice(PREFIX + "price", "auto", "auto", "offer", ShopRates.NPC);
    public static final Setting<Long> STALE = Setting.wholeNumber(PREFIX + "stale_days", 14, 1, 90).onlyIf(PANEL);

    static final ValueKey<Double> WALLET = ValueKey.of("garden.shop_wallet_value", Double.class);
    static final ValueKey<String> OPEN = ValueKey.of("garden.shop_open", String.class);
    static final ValueKey<Long> AFFORDABLE = ValueKey.of("garden.shop_affordable", Long.class);
    static final ValueKey<Long> KERNELS = ValueKey.of("garden.kernels", Long.class);
    static ValueKey<Double> rate(Unit u) { return ValueKey.of(prefix(u) + "_rate", Double.class); }
    static ValueKey<String> best(Unit u) { return ValueKey.of(prefix(u) + "_best", String.class); }
    private static String prefix(Unit u) { return "garden.shop_" + (u == Unit.PESTS ? "pest" : u.key()); }

    private final Map<Unit, ValuePublisher<Double>> rates = new EnumMap<>(Unit.class);
    private final Map<Unit, ValuePublisher<String>> names = new EnumMap<>(Unit.class);
    private final Map<Unit, ValuePublisher<Long>> medals = new EnumMap<>(Unit.class);
    private ValuePublisher<Long> kernels;
    private ValuePublisher<Double> brass, medal, pest, total;
    private ValuePublisher<String> shop;
    private ValuePublisher<Long> affordable;
    private Subscription panelView;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private Prices prices;
    private BazaarTax tax;
    private InstantSource clock;
    private Triggers triggers;
    private ShopBook book = new ShopBook();
    private ShopWallet wallet = new ShopWallet();
    private ShopRates quotes;
    private Page open;
    private MenuContents last;
    private Element card = Element.EMPTY;
    private final Map<Element, PanelPart> parts = new IdentityHashMap<>();
    private List<String> sidebar = List.of();
    private boolean known, fired;
    private Optional<Long> bag = Optional.empty();

    @Override public void activate(FeatureContext ctx) {
        settings = ctx.service(Settings.class);
        values = ctx.service(Values.class);
        prices = ctx.service(Prices.class);
        tax = ctx.service(BazaarTax.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        clock = ctx.service(InstantSource.class);
        triggers = ctx.service(Triggers.class);
        for (Unit u : Unit.values()) {
            rates.put(u, ctx.own(values.publish(rate(u))));
            names.put(u, ctx.own(values.publish(best(u))));
            if (u.shop == Kind.ANITA) medals.put(u, ctx.own(values.publish(ValueKey.of("garden.medals_" + u.key(), Long.class))));
        }
        brass = ctx.own(values.publish(ValueKey.of("garden.shop_brass_value", Double.class)));
        medal = ctx.own(values.publish(ValueKey.of("garden.shop_medal_value", Double.class)));
        pest = ctx.own(values.publish(ValueKey.of("garden.shop_pest_value", Double.class)));
        kernels = ctx.own(values.publish(KERNELS));
        total = ctx.own(values.publish(WALLET));
        shop = ctx.own(values.publish(OPEN));
        affordable = ctx.own(values.publish(AFFORDABLE));
        ctx.own(ctx.service(Hud.class).add(HudWidget.builder("garden.shops").name("Garden shops")
                .hiddenByDefault().placement(Placement.below(Id.of("garden.hud"), 4))
                .show(Show.WHEN_ACTIVE).activity(WALLET).content(ShopCards::hud)
                .preview(rate(Unit.BRASS), 4200d).preview(best(Unit.BRASS), "Dedication I")
                .preview(rate(Unit.GOLD), 950000d).preview(best(Unit.GOLD), "Delicate V")
                .preview(rate(Unit.PESTS), 4100d).preview(best(Unit.PESTS), "Hedgehog")
                .preview(WALLET, 18400000d).build()));
        var panels = ctx.service(MenuPanels.class);
        panelView = panels.add(ctx.featureId(), this::panel, this::part);
        ctx.own(() -> panelView.close());
        for (Setting<?> s : List.of(PANEL, ROWS, OTHERS, PRICE, STALE)) {
            settings.get(s);
            ctx.own(settings.onChange(s, ignored -> {
                refresh();
                // Invalidate the panel registry's draw list immediately on settings changes.
                panelView.close();
                panelView = panels.add(ctx.featureId(), this::panel, this::part);
            }));
        }
        ctx.own(values.observe(BazaarTax.PERCENT, ignored -> refresh()));
        ctx.own(values.observe(AuctionFees.CLAIM_PERCENT, ignored -> refresh()));
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        ctx.own(values.observe(SkyblockValues.BRASS, ignored -> balances()));
        ctx.own(values.observe(VacuumTracker.PESTS, ignored -> balances()));
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> close()));
        ctx.on(PricesUpdated.class, ignored -> refresh());
        ctx.on(SidebarChanged.class, e -> sidebar(e.sidebar().lines()));
        ctx.on(MenuChanged.class, e -> {
            if (e.opened() || e.menu().isEmpty()) close();
            if (e.contentsArrived() && Set.of("garden", "hub").contains(island())) {
                boolean changed = false;
                for (var item : e.menu().orElseThrow().items()) changed |= wallet.medals(item.lore());
                if (changed) saveMedals();
            }
            if (e.contentsArrived() && !e.menu().orElseThrow().known() && island().equals("hub")) {
                for (var item : e.menu().orElseThrow().items()) {
                    ownKernels(item.lore()).ifPresent(this::kernels);
                }
            }
        });
        ctx.own(ctx.service(ChatPatterns.class).on(ctx.featureId(), ShopPatterns.KERNEL_GAIN,
                line -> wallet.get(Unit.KERNELS).ifPresent(n -> kernels(n + 1))));
        load();
        sidebar(ctx.service(SkyblockState.class).sidebar().lines());
    }

    private void sidebar(List<String> lines) {
        if (sidebar.equals(lines)) return;
        sidebar = lines;
        if (wallet.medals(sidebar)) saveMedals();
    }

    private void kernels(long owned) {
        if (!wallet.set(Unit.KERNELS, Optional.of(owned))) return;
        if (known) tracker.setLabel("kernels", Long.toString(owned));
        show();
    }

    private String island() { return values.get(SkyblockValues.ISLAND).map(Islands::id).orElse(""); }

    private void saveMedals() {
        if (known) tracker.setLabel("medals", wallet.encode());
        show();
    }

    private void load() {
        boolean identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        if (known || !identified) {
            close();
            book = new ShopBook();
            wallet = new ShopWallet();
        }
        known = identified;
        quotes = null;
        if (known) {
            var pending = book;
            book = new ShopBook();
            // Tracker labels have no enumeration in the api. Keep the ordered page keys separately.
            for (String key : tracker.label("pages").orElse("").lines().limit(12).toList()) {
                tracker.label(key).flatMap(ShopBook::decode).ifPresent(sheet -> book.add(key, sheet));
            }
            pending.all().forEach(book::add);
            wallet.restore(tracker.label("medals").orElse(""));
            tracker.setLabel("medals", wallet.encode());
            if (wallet.get(Unit.KERNELS).isEmpty()) wallet.set(Unit.KERNELS, tracker.label("kernels").flatMap(GardenShops::count));
            wallet.get(Unit.KERNELS).ifPresent(n -> tracker.setLabel("kernels", Long.toString(n)));
            if (!pending.all().isEmpty()) save();
        }
        readBalances();
        refresh();
    }

    private static Optional<Long> count(String label) {
        try {
            return Optional.of(Long.parseLong(label)).filter(n -> n >= 0);
        } catch (NumberFormatException damaged) {
            return Optional.empty();
        }
    }

    private void save() {
        if (!known) return;
        var pages = book.all();
        tracker.label("pages").orElse("").lines().filter(k -> !pages.containsKey(k))
                .filter(k -> k.startsWith("skymart.") || k.equals("anita") || k.equals("pesthunter") || k.equals("bakery"))
                .forEach(tracker::removeLabel);
        pages.forEach((key, sheet) -> tracker.setLabel(key, sheet.encode()));
        tracker.setLabel("pages", String.join("\n", pages.keySet()));
    }

    private boolean readBalances() {
        boolean changed = wallet.set(Unit.BRASS, values.get(SkyblockValues.BRASS));
        return wallet.set(Unit.PESTS, bag.or(() -> values.get(VacuumTracker.PESTS))) || changed;
    }

    private void balances() {
        if (readBalances()) show();
    }

    private void close() {
        fired = false;
        last = null;
        open = null;
        card = Element.EMPTY;
        parts.clear();
        shop.clear();
        affordable.clear();
        bag = Optional.empty();
        balances();
    }

    private Element panel(MenuContents contents) {
        if (contents.equals(last)) return card;
        var page = contents.menu().flatMap(m -> kind(m.title()))
                .filter(p -> p.kind() == Kind.ANITA || island().equals("garden"))
                .or(() -> contents.menu().filter(m -> !m.known() && island().equals("hub") && bakery(contents))
                        .map(m -> new Page(Kind.BAKERY, ""))).orElse(null);
        if (!Objects.equals(open, page)) close();
        last = contents;
        if (page == null) return Element.EMPTY;
        var entries = contents.items().stream().map(i -> read(i, prices::idForName)).flatMap(Optional::stream)
                .filter(t -> t.fits(page.kind())).map(t -> ShopBook.Entry.of(t, prices.priceKey(t.item()))).toList();
        if (entries.stream().noneMatch(ShopBook.Entry::readable)) {
            close();
            last = contents;
            return Element.EMPTY;
        }
        open = page;
        if (page.kind() == Kind.PESTHUNTER) {
            bag = bagCount(contents);
            readBalances();
        }
        book.put(page.kind(), page.page(), entries, clock.instant().getEpochSecond());
        save();
        refresh();
        return card;
    }

    private static Optional<Long> bagCount(MenuContents contents) {
        for (var item : contents.items()) {
            var count = VacuumRead.pests(item);
            if (count.isPresent()) return Optional.of(count.getAsLong());
            // Shop icons need not themselves be vacuums.
            for (String line : item.lore()) {
                var match = VacuumPatterns.BAG.compiled().matcher(line.strip());
                if (match.matches()) {
                    try {
                        return Optional.of(number(match.group("pests")));
                    } catch (NumberFormatException overflow) {
                        return Optional.empty();
                    }
                }
            }
        }
        return Optional.empty();
    }

    private Optional<PanelPart> part(Element element) { return Optional.ofNullable(parts.get(element)); }

    private void refresh() {
        var previous = quotes;
        quotes = ShopRates.price(book, prices, settings.get(PRICE), tax.points(), AuctionFees.claimRate(values));
        for (Unit u : Unit.values()) {
            var row = Optional.ofNullable(quotes.best().get(u));
            publish(rates.get(u), row.map(r -> r.rate().orElseThrow()));
            publish(names.get(u), row.map(r -> r.entry().name()));
        }
        show();
        if (previous == null) return;
        quotes.best().forEach((u, row) -> {
            var old = previous.best().get(u);
            if (old != null && !old.entry().key().equals(row.entry().key())) {
                triggers.fire(Id.of("garden.shop_best_changed"), Map.of("currency", u.key(),
                        "item", row.entry().name(), "rate", row.rate().orElseThrow(), "previous", old.entry().name()));
            }
        });
    }

    private static <T> void publish(ValuePublisher<T> out, Optional<T> value) {
        value.ifPresentOrElse(out::set, out::clear);
    }

    private void show() {
        if (quotes == null) return;
        publish(kernels, wallet.get(Unit.KERNELS));
        medals.forEach((u, out) -> publish(out, wallet.get(u)));
        publish(brass, quotes.worth(Unit.BRASS, wallet));
        publish(medal, quotes.total(wallet, Unit.GOLD, Unit.SILVER, Unit.BRONZE));
        publish(pest, quotes.worth(Unit.PESTS, wallet));
        publish(total, quotes.total(wallet, Unit.values()));
        if (open == null) return;
        Kind kind = open.kind();
        String id = kind.name().toLowerCase(Locale.ROOT);
        shop.set(id);
        long count = quotes.affordable(kind, wallet);
        affordable.set(count);
        parts.clear();
        card = settings.get(PANEL) ? new ShopCards(quotes, wallet, clock.instant().getEpochSecond(),
                settings.get(STALE)).panel(kind, settings.get(ROWS).intValue(), settings.get(OTHERS), parts) : Element.EMPTY;
        if (fired) return;
        var rows = quotes.rows().stream().filter(r -> r.unit().shop == kind).toList();
        for (Unit u : quotes.order(kind, wallet)) {
            var first = rows.stream().filter(r -> r.unit() == u && r.rate().isPresent()).findFirst();
            if (first.isEmpty()) continue;
            fired = true;
            var row = first.get();
            triggers.fire(Id.of("garden.shop_read"), Map.of("shop", id, "currency", u.key(),
                    "best", row.entry().name(), "rate", row.rate().orElseThrow(), "affordable", count,
                    "trades", (long) rows.size()));
            break;
        }
    }
}
