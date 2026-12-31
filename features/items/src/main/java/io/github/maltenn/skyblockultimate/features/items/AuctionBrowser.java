package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.BrowseMemory.*;

@RegisterFeature(id = "items.ah_browser")
public final class AuctionBrowser implements Feature {
    private static final String PREFIX = "items.ah_browser.";
    static final ValueKey<Boolean> OPEN = ValueKey.of("items.ah_browser_open", Boolean.class);
    static final ValueKey<String> DIM = ValueKey.of("items.ah_browser_dim", String.class);
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 5, 1, 10).onlyIf(PANEL);
    public static final Setting<String> RANK = Setting.choice(PREFIX + "rank", "deal", "deal", "price", "ending", "gap");
    public static final Setting<Long> MEMORY_PAGES = Setting.wholeNumber(PREFIX + "memory_pages", 10, 1, 30);
    public static final Setting<Boolean> LABELS = Setting.toggle(PREFIX + "labels", true).more();
    public static final Setting<Boolean> SUGGEST = Setting.toggle(PREFIX + "suggest", true).more();
    public static final Setting<String> HOVER = Setting.choice(PREFIX + "hover", "shift", "off", "shift", "always");
    public static final Setting<Long> MIN_DEAL_PERCENT = Setting.wholeNumber(PREFIX + "min_deal_percent", 0, 0, 90).main();
    public static final Setting<Long> MAX_PRICE = Setting.wholeNumber(PREFIX + "max_price", 0, 0, 50_000_000_000L).main();
    public static final Setting<Boolean> HIDE_UNCERTAIN = Setting.toggle(PREFIX + "hide_uncertain", false);
    public static final Setting<String> IGNORE_SELLERS = Setting.text(PREFIX + "ignore_sellers", "");
    public static final Setting<Long> ENDS_WITHIN_MINUTES = Setting.wholeNumber(PREFIX + "ends_within_minutes", 0, 0, 1440);

    private final List<ValuePublisher<?>> live = new ArrayList<>();
    private ValuePublisher<Boolean> open;
    private ValuePublisher<String> dim, sort, best;
    private ValuePublisher<Long> page, pages, seen, dimmed, percent;
    private Settings settings;
    private Prices prices;
    private ItemUpgrades upgrades;
    private InstantSource clock;
    private Triggers triggers;
    private BrowseMemory memory;
    private MenuContents last;
    private BrowseState state;
    private List<Entry> current = List.of();
    // Reused entries have stable identity. Avoid hashing the full item lore on each refresh.
    private final Map<Entry, Rated> ratings = new IdentityHashMap<>();
    private final Map<Integer, Element> details = new HashMap<>();
    private final Map<Integer, String> countdowns = new HashMap<>();
    private Map<Integer, SlotDecoration> marks = Map.of();
    private Subscription slots, panel, hover, expiry;
    private Instant closed;
    private boolean baseline;
    private long age;
    private FeatureContext context;

    @Override
    public void activate(FeatureContext ctx) {
        activate(ctx, ctx.service(Prices.class));
    }

    void activate(FeatureContext ctx, Prices source) {
        context = ctx;
        settings = ctx.service(Settings.class);
        prices = source;
        upgrades = ItemValue.upgrades(ctx);
        clock = ctx.service(InstantSource.class);
        triggers = ctx.service(Triggers.class);
        memory = new BrowseMemory(clock);
        open = publish(OPEN);
        dim = publish(DIM);
        sort = publish(key("sort", String.class));
        best = publish(key("best", String.class));
        page = publish(key("page", Long.class));
        pages = publish(key("pages", Long.class));
        seen = publish(key("seen", Long.class));
        dimmed = publish(key("dimmed", Long.class));
        percent = publish(key("best_percent", Long.class));
        ctx.on(GameContextChanged.class, ignored -> {
            close();
            forget();
            baseline = true;
        });
        ctx.on(MenuChanged.class, event -> {
            if (event.opened() || event.menu().isEmpty()) close();
        });
        ctx.on(PricesUpdated.class, ignored -> refresh());
        for (var setting : List.of(PANEL, ROWS, RANK, MEMORY_PAGES, LABELS, SUGGEST, HOVER,
                MIN_DEAL_PERCENT, MAX_PRICE, HIDE_UNCERTAIN, IGNORE_SELLERS, ENDS_WITHIN_MINUTES,
                AuctionCompare.CHEAP_PERCENT, AuctionCompare.OVER_PERCENT, AuctionCompare.MAX_AGE_HOURS,
                AuctionCompare.UPGRADES, ItemValue.STARS)) {
            ctx.own(settings.onChange(setting, ignored -> refresh()));
        }
        ctx.own(() -> {
            slots.close();
            panel.close();
            if (hover != null) hover.close();
        });
        registerSlots();
        refresh();
    }

    private static <T> ValueKey<T> key(String suffix, Class<T> type) {
        return ValueKey.of("items.ah_browser_" + suffix, type);
    }

    private <T> ValuePublisher<T> publish(ValueKey<T> key) {
        var publisher = context.own(context.service(Values.class).publish(key));
        live.add(publisher);
        return publisher;
    }

    private void registerSlots() {
        if (slots != null) slots.close();
        slots = context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (item, menu) ->
                active(menu) ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty());
    }

    private boolean active(Menu menu) {
        return last != null && menu.equals(last.menu().orElseThrow());
    }

    private void refresh() {
        ratings.clear();
        details.clear();
        if (last != null) render(last);
        if (last != null || panel == null) {
            if (panel != null) panel.close();
            panel = context.service(MenuPanels.class).add(context.featureId(), this::render);
        }
        bindHover();
    }

    private void bindHover() {
        if (hover != null) hover.close();
        hover = null;
        String mode = settings.get(HOVER);
        if (last == null || mode.equals("off")) return;
        hover = context.service(MenuPanels.class).addHover(context.featureId(), (menu, item, shift) ->
                active(menu) && (mode.equals("always") || mode.equals("shift") && shift)
                        ? details.getOrDefault(item.slot(), Element.EMPTY) : Element.EMPTY);
    }

    private void forget() {
        memory.clear();
        ratings.clear();
        closed = null;
    }

    private void close() {
        if (last == null) return;
        last = null;
        bindHover();
        current = List.of();
        details.clear();
        countdowns.clear();
        live.forEach(ValuePublisher::clear);
        marks = Map.of();
        registerSlots();
        closed = clock.instant();
        expiry = context.scheduler().after(2400, this::forget);
    }

    private void read(MenuContents contents, Menu menu, long now) {
        if (expiry != null) expiry.close();
        if (closed != null && !clock.instant().isBefore(closed.plusSeconds(120))) forget();
        closed = null;
        var next = BrowseState.read(menu);
        Map<Integer, Entry> previous = new HashMap<>();
        if (next.equals(state)) for (var e : current) previous.put(e.listing().slot(), e);
        var entries = new ArrayList<Entry>();
        TradeSlots.assign(menu, contents.items()).placed().forEach((slot, item) -> {
            var old = previous.get(slot);
            if (old != null && old.listing().item().equals(item)) entries.add(old);
            else AuctionListing.read(slot, item).ifPresent(l -> entries.add(Entry.read(l, next.page(), now)));
        });
        current = entries;
        state = next;
        if (!current.isEmpty() || !state.controls().isEmpty()) {
            memory.remember(state, current, settings.get(MEMORY_PAGES));
        }
        last = contents;
        bindHover();
        details.clear();
        countdowns.clear();
    }

    private Rated rate(Entry entry) {
        return ratings.computeIfAbsent(entry, ignored -> {
            var listing = entry.listing();
            var quote = AuctionCompare.judge(listing, false, settings, prices, upgrades, clock.instant());
            var market = FairPrice.Market.read(listing.item(), prices, quote.estimate());
            return new Rated(entry, quote.verdict(), market.typical() > 0 ? market.typical() : market.npc());
        });
    }

    private Element render(MenuContents contents) {
        Menu menu = contents.menu().orElse(null);
        if (menu == null || !(menu.type().equals("auctions_browser") || menu.type().equals(Menu.UNKNOWN)
                && AuctionComparePatterns.SEARCH_TITLE.compiled().matcher(menu.title()).matches())) {
            close();
            return Element.EMPTY;
        }
        long now = clock.instant().getEpochSecond();
        long stale = FairPrice.staleHours(prices, clock.instant(), settings.get(AuctionCompare.MAX_AGE_HOURS));
        if (stale != age) {
            ratings.clear();
            details.clear();
            age = stale;
        }
        if (!contents.equals(last)) read(contents, menu, now);
        memory.trim(settings.get(MEMORY_PAGES));
        var filter = new BrowseFilter(settings.get(MIN_DEAL_PERCENT), settings.get(MAX_PRICE),
                settings.get(HIDE_UNCERTAIN), BrowseFilter.sellers(settings.get(IGNORE_SELLERS)),
                settings.get(ENDS_WITHIN_MINUTES));
        String rank = settings.get(RANK);
        var next = state.labels(settings.get(LABELS), settings.get(SUGGEST)
                && (rank.equals("price") || rank.equals("deal")));
        var hidden = new StringJoiner(",");
        long count = 0;
        for (var e : current) {
            int slot = e.listing().slot();
            if (e.end() <= now) {
                details.remove(slot);
                continue;
            }
            var v = rate(e).verdict();
            if (baseline) memory.first(e);
            if (filter.check(e, v, now) != BrowseFilter.Reason.KEEP) {
                hidden.add(Integer.toString(slot));
                count++;
                next.put(slot, SlotDecoration.highlight(0xA0000000));
            } else if (!baseline && filter.discount() > 0 && v.level() != FairPrice.Level.UNKNOWN
                    && memory.first(e)) {
                match(e, v);
            }
            if (age == 0 && !settings.get(HOVER).equals("off")) {
                String time = e.end() == Long.MAX_VALUE ? "" : remaining(e.end() - now);
                if (!time.equals(countdowns.put(slot, time)) || !details.containsKey(slot)) {
                    details.put(slot, detail(e, time));
                }
            }
        }
        if (!current.isEmpty()) baseline = false;
        if (count == 0) dim.clear();
        else dim.set(hidden.toString());
        if (!marks.equals(next)) {
            marks = next;
            registerSlots();
        }
        page.set((long) state.page());
        pages.set((long) state.pages());
        sort.set(state.key().sort().toLowerCase(Locale.ROOT).replace(' ', '_'));
        dimmed.set(count);
        var listings = current.isEmpty() && state.controls().isEmpty() ? List.<Entry>of() : memory.listings();
        seen.set((long) listings.size());
        var ranked = new ArrayList<Rated>();
        boolean known = false;
        var retained = Collections.newSetFromMap(new IdentityHashMap<Entry, Boolean>());
        for (var entry : listings) {
            retained.add(entry);
            var rated = rate(entry);
            if (rated.verdict().level() == FairPrice.Level.UNKNOWN) continue;
            known = true;
            if (filter.check(entry, rated.verdict(), now) == BrowseFilter.Reason.KEEP) ranked.add(rated);
        }
        ratings.keySet().retainAll(retained);
        ranked.sort(Rated.order(rank));
        if (ranked.isEmpty()) {
            best.clear();
            percent.clear();
        } else {
            best.set(ranked.getFirst().entry().listing().item().name());
            percent.set(-ranked.getFirst().verdict().percent());
        }
        boolean show = settings.get(PANEL) && known;
        open.set(show);
        return show ? card(ranked, listings.size(), count, now) : Element.EMPTY;
    }

    private void match(Entry entry, FairPrice.Verdict v) {
        var l = entry.listing();
        triggers.fire(Id.of("items.ah_browser_match"), Map.of("item", l.item().name(), "item_id", l.item().id(),
                "price", l.price(), "typical", v.reference(), "percent", v.percent(), "page", (long) entry.page(),
                "seller", entry.seller(), "kind", l.kind().name().toLowerCase(Locale.ROOT)));
    }

    private Element card(List<Rated> ranked, int total, long hidden, long now) {
        var rows = new ArrayList<Element>();
        var key = state.key();
        if (!key.category().isEmpty()) rows.add(Ui.chip(key.category(), Tone.INFO));
        if (!key.sort().equals("Highest Price")) rows.add(Ui.chip(key.sort(), Tone.NEUTRAL));
        if (!key.tier().equals("No filter")) rows.add(Ui.chip(key.tier().equals("?") ? "Tier filter on" : key.tier(), Tone.NEUTRAL));
        if (!key.bin().equals("Show All")) rows.add(Ui.chip(key.bin(), Tone.NEUTRAL));
        if (!key.search().isEmpty()) rows.add(Ui.chip(key.search(), Tone.INFO));
        for (var rated : ranked.subList(0, Math.min(ranked.size(), settings.get(ROWS).intValue()))) {
            var entry = rated.entry();
            var item = entry.listing().item();
            long delta = rated.verdict().percent();
            // Two lines: beside a menu there is no room for a name and four numbers in one.
            rows.add(Ui.itemRow(item.iconId(), item.name(), Format.coins(rated.price())));
            var where = new ArrayList<String>();
            if (entry.end() != Long.MAX_VALUE) where.add(remaining(entry.end() - now));
            if (entry.page() != state.page()) where.add("page " + entry.page());
            rows.add(Ui.row(String.join(" · ", where), (rated.verdict().uncertain() ? "about " : "")
                    + (delta > 0 ? "+" : delta < 0 ? "−" : "") + Math.abs(delta) + "%"));
        }
        rows.add(Ui.hint(total + " seen · " + memory.pages() + (memory.pages() == 1 ? " page" : " pages")));
        if (hidden > 0) rows.add(Ui.hint(hidden + " dimmed"));
        return Ui.card(Ui.header(null, "Auction deals", Ui.chip(state.page() + "/" + state.pages(), Tone.INFO)), rows);
    }

    private static String remaining(long seconds) {
        return SkyblockCalendar.rough(seconds);
    }

    private Element detail(Entry entry, String time) {
        var listing = entry.listing();
        var item = listing.item();
        int n = item.count();
        var worth = settings.get(AuctionCompare.UPGRADES)
                ? ItemValue.estimate(item, prices, settings.get(ItemValue.STARS) ? upgrades : null) : OptionalDouble.empty();
        String key = ListingPrice.market(item, prices, worth);
        var market = FairPrice.Market.read(item, prices, worth);
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Price", Format.coins(listing.price())));
        double three = market.basis().equals("3d") ? market.typical() : 0;
        double day = prices.averageBin(key, 1).orElse(0) * n;
        if (three > 0) rows.add(Ui.row("Usual (3 days)", Format.coins(three)));
        if (day > 0) {
            long trend = three > 0 ? Math.round((day / three - 1) * 100) : 0;
            rows.add(Ui.row("Usual (today)", Format.coins(day)
                    + (three > 0 ? " · " + (trend > 0 ? "+" : trend < 0 ? "−" : "") + Math.abs(trend) + "%" : "")));
        }
        if (market.lowest() > 0) rows.add(Ui.row("Lowest BIN", Format.coins(market.lowest())));
        ListingPrice.words(key).ifPresent(words -> rows.add(Ui.hint("Cheapest one " + words)));
        prices.cleanBin(prices.exactKey(item)).filter(bin -> bin.coins() > 0 && bin.listings() > 0).ifPresent(bin ->
                rows.add(Ui.row("Without upgrades", Format.coins(bin.coins() * n) + " · "
                        + bin.listings() + (bin.listings() == 1 ? " listing" : " listings"))));
        double npc = prices.valuation() == Valuation.NPC ? prices.worth(item).orElse(0) * n : market.npc();
        if (npc > 0) rows.add(Ui.row("NPC sell", Format.coins(npc)));
        if (prices.valuation() != Valuation.NPC) {
            double estimate = worth.orElse(0) * n;
            if (estimate > 0) rows.add(Ui.row("Est. value", Format.coins(estimate)));
        }
        if (!entry.seller().isEmpty()) rows.add(Ui.row("Seller", entry.seller()));
        if (!time.isEmpty()) rows.add(Ui.row("Ends in", time));
        if (!entry.buyIn().isEmpty()) rows.add(Ui.row("Can buy in", entry.buyIn()));
        if (!entry.bids().isEmpty()) rows.add(Ui.row("Bids", entry.bids()));
        return Ui.card(Ui.header(item.iconId(), item.name(), Ui.chip(listing.kind().name(), Tone.INFO)), rows);
    }
}
