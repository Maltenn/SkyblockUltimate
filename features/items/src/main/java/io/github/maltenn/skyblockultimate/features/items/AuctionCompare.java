package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.EssenceCosts;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.AuctionComparePatterns.*;
import static io.github.maltenn.skyblockultimate.features.items.FairPrice.Level.*;

@RegisterFeature(id = "items.ah_compare")
public final class AuctionCompare implements Feature {
    private static final String PREFIX = "items.ah_compare.";
    public static final Setting<Boolean> SLOTS = Setting.toggle(PREFIX + "slots", true);
    public static final Setting<Boolean> PERCENT_TEXT = Setting.toggle(PREFIX + "percent_text", true).more().onlyIf(SLOTS);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(PREFIX + "tooltip", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Long> CHEAP_PERCENT = Setting.wholeNumber(PREFIX + "cheap_percent", 15, 5, 90).main();
    public static final Setting<Long> OVER_PERCENT = Setting.wholeNumber(PREFIX + "over_percent", 25, 5, 500).main();
    public static final Setting<Boolean> CLASSIC = Setting.toggle(PREFIX + "classic", true).more();
    public static final Setting<Boolean> PETS = Setting.toggle(PREFIX + "pets", true).more();
    public static final Setting<Boolean> UPGRADES = Setting.toggle(PREFIX + "upgrades", true).more();
    public static final Setting<Boolean> OWN = Setting.toggle(PREFIX + "own", true).more();
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false).onlyIf(ALERT);
    public static final Setting<Long> MAX_AGE_HOURS = Setting.wholeNumber(PREFIX + "max_age_hours", 12, 1, 48);

    /** A price only this far above the market is no reason for a warning. */
    static final long SMALL = 100_000;

    private enum Screen { BROWSER, VIEW, CONFIRM, OWN, NONE }
    record Quote(AuctionListing listing, FairPrice.Verdict verdict, OptionalDouble estimate) {}
    private Values values;
    private Set<String> dimmed = Set.of();
    // Ignore changing countdown lore when deduplicating events.
    private record Deal(int slot, String id, String name, Optional<String> uuid, long price) {}
    private record Remembered(Quote quote, Instant at, Set<Screen> warned) {}

    private final List<ValuePublisher<?>> live = new ArrayList<>();
    private ValuePublisher<Long> cheap, over, bestPercent, viewPercent;
    private ValuePublisher<String> best, view;
    private Settings settings;
    private Prices prices;
    private ItemUpgrades upgrades;
    private InstantSource clock;
    private SkyblockState state;
    private Triggers triggers;
    private Alerts alerts;
    private SlotOverlays overlays;
    private Id owner;
    private Subscription slots, panels;
    private MenuContents last;
    private Element card;
    private Remembered remembered;
    private final Set<Deal> deals = new HashSet<>();
    private final Map<AuctionListing, Quote> cache = new HashMap<>();
    private final Map<SkyblockItem, Quote> tooltips = new HashMap<>();
    private Map<Integer, SlotDecoration> marks = Map.of();
    private long stale;
    /** What the button that buys says while the listing is overpriced. */
    private List<Tooltips.MenuLine> warning = List.of();
    private final Set<Integer> buttons = new HashSet<>();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        upgrades = ItemValue.upgrades(context);
        clock = context.service(InstantSource.class);
        state = context.service(SkyblockState.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        overlays = context.service(SlotOverlays.class);
        owner = context.featureId();
        cheap = publish(context, "cheap", Long.class);
        over = publish(context, "over", Long.class);
        best = publish(context, "best", String.class);
        bestPercent = publish(context, "best_percent", Long.class);
        view = publish(context, "view", String.class);
        viewPercent = publish(context, "view_percent", Long.class);

        context.on(MenuChanged.class, event -> {
            if (event.opened() || event.menu().isEmpty()) {
                clear();
                if (event.opened() && screen(event.menu().orElseThrow()) != Screen.CONFIRM) remembered = null;
                // A settings refresh can change provider order. Let Browser publish before our summary.
                if (event.opened() && screen(event.menu().orElseThrow()) == Screen.BROWSER) {
                    panels.close();
                    panels = context.service(MenuPanels.class).add(context.featureId(), this::panel);
                }
            }
        });
        context.on(GameContextChanged.class, ignored -> {
            clear();
            remembered = null;
        });
        context.on(PricesUpdated.class, ignored -> {
            if (last != null) refresh(context);
        });
        context.own(context.service(Tooltips.class).add(context.featureId(), this::tooltip));
        context.own(context.service(Tooltips.class).addMenu(context.featureId(), (menu, item) ->
                !warning.isEmpty() && buttons.contains(item.slot()) && last != null
                        && menu.equals(last.menu().orElse(null)) ? warning : List.of()));
        context.own(this::unsubscribe);
        for (Setting<?> setting : List.of(SLOTS, PERCENT_TEXT, CHEAP_PERCENT, OVER_PERCENT, CLASSIC,
                UPGRADES, ItemValue.STARS, OWN, PETS, MAX_AGE_HOURS, PANEL, ALERT)) {
            context.own(settings.onChange(setting, ignored -> refresh(context)));
        }
        refresh(context);
        context.own(values.observe(AuctionBrowser.DIM, ignored -> {
            readDimmed();
            if (slots != null) renewSlots();
        }));
        readDimmed();
    }

    private void readDimmed() {
        dimmed = values.get(AuctionBrowser.DIM).map(csv -> Set.of(csv.split(","))).orElse(Set.of());
    }

    private <T> ValuePublisher<T> publish(FeatureContext context, String key, Class<T> type) {
        var publisher = context.own(context.service(Values.class).publish(ValueKey.of("items.ah_compare_" + key, type)));
        live.add(publisher);
        return publisher;
    }

    private void unsubscribe() {
        if (slots != null) slots.close();
        if (panels != null) panels.close();
        slots = null;
    }

    private void refresh(FeatureContext context) {
        unsubscribe();
        cache.clear();
        card = null;
        if (last != null) panel(last);
        panels = context.service(MenuPanels.class).add(context.featureId(), this::panel);
        if (settings.get(SLOTS)) renewSlots();
    }

    private void renewSlots() {
        if (slots != null) slots.close();
        slots = overlays.addMenuSlots(owner, (item, menu) ->
                last != null && menu.equals(last.menu().orElseThrow())
                        && (dimmed.isEmpty() || !dimmed.contains(Integer.toString(item.slot())))
                        ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty());
    }

    private void clear() {
        if (last == null) return;
        last = null;
        card = null;
        if (slots != null && !marks.isEmpty()) renewSlots();
        marks = Map.of();
        warning = List.of();
        buttons.clear();
        live.forEach(ValuePublisher::clear);
        deals.clear();
        cache.clear();
        tooltips.clear();
    }

    private Screen screen(Menu menu) {
        return switch (menu.type()) {
            case "auctions_browser" -> Screen.BROWSER;
            case "auction_view" -> Screen.VIEW;
            case "manage_auctions" -> settings.get(OWN) ? Screen.OWN : Screen.NONE;
            case Menu.UNKNOWN -> {
                if (SEARCH_TITLE.compiled().matcher(menu.title()).matches()) yield Screen.BROWSER;
                if (CONFIRM_TITLE.compiled().matcher(menu.title()).matches()) yield Screen.CONFIRM;
                yield Screen.NONE;
            }
            default -> Screen.NONE;
        };
    }

    private boolean allowed(AuctionListing listing, Screen screen) {
        return (settings.get(PETS) || listing.item().pet().isEmpty())
                && (listing.kind() == AuctionListing.Kind.BIN || screen != Screen.OWN && settings.get(CLASSIC));
    }

    private Quote judge(AuctionListing listing, boolean own) {
        return judge(listing, own, settings, prices, upgrades, clock.instant());
    }

    static Quote judge(AuctionListing listing, boolean own, Settings settings, Prices prices,
                       ItemUpgrades upgrades, Instant now) {
        var item = listing.item();
        OptionalDouble estimate = OptionalDouble.empty();
        boolean unknown = item.stars() > 0 && !settings.get(UPGRADES);
        if (settings.get(UPGRADES) && FairPrice.upgraded(item)) {
            var costs = settings.get(ItemValue.STARS) ? upgrades : null;
            var stars = EssenceCosts.invested(item, costs, prices);
            unknown = !own && (stars.unknown() || item.stars() > 0
                    && (costs == null || EssenceCosts.levels(item, costs).size() < item.stars()));
            estimate = ItemValue.estimate(item, prices, ItemValue.counted(upgrades, costs != null));
        }
        var options = new FairPrice.Options(settings.get(CHEAP_PERCENT), settings.get(OVER_PERCENT),
                settings.get(UPGRADES), unknown, settings.get(MAX_AGE_HOURS), own);
        return new Quote(listing, FairPrice.judge(listing, prices, estimate, options, now), estimate);
    }

    private Element panel(MenuContents contents) {
        Menu menu = contents.menu().orElse(null);
        Screen screen = menu == null ? Screen.NONE : screen(menu);
        if (screen == Screen.NONE) {
            clear();
            return Element.EMPTY;
        }
        if (last != null && !last.menu().orElseThrow().title().equals(menu.title())) clear();
        Instant now = clock.instant();
        long age = FairPrice.staleHours(prices, now, settings.get(MAX_AGE_HOURS));
        // Only the age boundary and the confirmation window can change without new
        // contents, settings or prices. Keep the last time the BIN was actually seen.
        if (card != null && age == stale && contents.equals(last)) {
            if (screen == Screen.VIEW && remembered != null) {
                remembered = new Remembered(remembered.quote(), now, remembered.warned());
            }
            if (screen != Screen.CONFIRM || remembered == null || !now.isAfter(remembered.at().plusSeconds(60))) {
                return visible(screen);
            }
        }
        if (age != stale) cache.clear();
        stale = age;
        var previous = marks;
        card = compare(contents, menu, screen, now);
        // Slot rendering can precede the panel and cache an empty answer on the first frame.
        if (slots != null && !marks.equals(previous)) renewSlots();
        return visible(screen);
    }

    private Element visible(Screen screen) {
        return screen == Screen.BROWSER && values.get(AuctionBrowser.OPEN).orElse(false) ? Element.EMPTY : card;
    }

    private Element compare(MenuContents contents, Menu menu, Screen screen, Instant now) {
        var quotes = new ArrayList<Quote>();
        if (screen == Screen.CONFIRM) {
            confirm(menu, now).ifPresent(quotes::add);
        } else {
            TradeSlots.assign(menu, contents.items()).placed().forEach((slot, item) ->
                    AuctionListing.read(slot, item).filter(l -> allowed(l, screen))
                            .ifPresent(l -> quotes.add(cache.computeIfAbsent(l, key -> judge(key, screen == Screen.OWN)))));
            if (cache.size() != quotes.size()) {
                cache.keySet().retainAll(quotes.stream().map(Quote::listing).toList());
            }
        }
        last = contents;
        warning = List.of();
        buttons.clear();
        tooltips.clear();
        var verdicts = new HashMap<Integer, FairPrice.Verdict>();
        Quote deal = null;
        long low = 0, high = 0;
        for (Quote quote : quotes) {
            var listing = quote.listing();
            var v = quote.verdict();
            verdicts.put(listing.slot(), v);
            tooltips.put(listing.item(), quote);
            if (v.over()) high++;
            if (v.cheap()) {
                low++;
                if (deal == null || v.percent() < deal.verdict().percent()) deal = quote;
            }
        }
        marks = AuctionMarks.marks(verdicts, settings.get(PERCENT_TEXT));
        if (quotes.isEmpty()) {
            if (screen == Screen.VIEW && !contents.items().isEmpty()) remembered = null;
            live.forEach(ValuePublisher::clear);
            return Element.EMPTY;
        }
        cheap.set(low);
        over.set(high);
        if (deal == null) {
            best.clear();
            bestPercent.clear();
        } else {
            best.set(deal.listing().item().name());
            bestPercent.set(-deal.verdict().percent());
        }
        boolean detail = screen == Screen.VIEW || screen == Screen.CONFIRM;
        if (detail) {
            var quote = quotes.getFirst();
            view.set(quote.verdict().level().name().toLowerCase(Locale.ROOT));
            viewPercent.set(quote.verdict().percent());
            if (quote.listing().kind() == AuctionListing.Kind.BIN) purchase(menu, screen, quote, now);
            else remembered = null;
        }
        quotes.forEach(this::dealEvent);
        if (!settings.get(PANEL)) return Element.EMPTY;
        if (detail) return listingCard(quotes.getFirst(), screen);
        if (quotes.stream().allMatch(q -> q.verdict().level() == UNKNOWN)) return Element.EMPTY;
        return summary(low, high, deal);
    }

    private Optional<Quote> confirm(Menu menu, Instant now) {
        if (remembered == null || now.isAfter(remembered.at().plusSeconds(60))) {
            remembered = null;
            return Optional.empty();
        }
        var quote = remembered.quote();
        var listing = quote.listing();
        var item = listing.item();
        var shown = menu.items().stream().filter(i -> i.skyblockId().orElse("").equals(item.id())
                && i.name().equals(item.name())).findFirst();
        if (shown.isEmpty()) return Optional.empty();
        for (var button : menu.items()) {
            if (!ItemPatterns.CONFIRM.compiled().matcher(button.name()).matches()) continue;
            for (String line : button.lore()) {
                var match = COST.compiled().matcher(line.strip());
                if (match.matches() && AuctionListing.coins(match) != listing.price()) return Optional.empty();
            }
        }
        if (!allowed(listing, Screen.CONFIRM)) return Optional.empty();
        // Prices and settings may have changed between menus. Keep the original stack,
        // including upgrades and count, even if the confirmation only shows an icon.
        quote = cache.computeIfAbsent(listing, key -> judge(key, false));
        var placed = new AuctionListing(shown.get().slot(), item, listing.price(), listing.kind());
        return Optional.of(new Quote(placed, quote.verdict(), quote.estimate()));
    }

    private void purchase(Menu menu, Screen screen, Quote quote, Instant now) {
        var listing = quote.listing();
        var item = listing.item();
        var v = quote.verdict();
        if (screen == Screen.VIEW) {
            var previous = remembered == null ? null : remembered.quote().listing();
            boolean same = previous != null && previous.price() == listing.price()
                    && previous.item().id().equals(item.id()) && previous.item().name().equals(item.name())
                    && previous.item().uuid().equals(item.uuid());
            remembered = new Remembered(quote, now, same ? remembered.warned() : EnumSet.noneOf(Screen.class));
        }
        if (!v.over()) return;
        for (var button : menu.items()) {
            boolean buy = screen == Screen.CONFIRM ? ItemPatterns.CONFIRM.compiled().matcher(button.name()).matches()
                    : button.lore().stream().anyMatch(line -> VIEW_PRICE.compiled().matcher(line.strip()).matches());
            if (!buy) continue;
            marks.put(button.slot(), marks.get(listing.slot()));
            buttons.add(button.slot());
        }
        double lost = listing.price() - v.reference();
        boolean warn = settings.get(ALERT) && !v.uncertain() && lost >= SMALL;
        if (warn) {
            warning = List.of(new Tooltips.MenuLine(-1, new TooltipLine("You pay " + Format.coins(lost) + " more than the "
                    + basis(v) + " of " + Format.coins(v.reference()), TooltipLine.RED)));
        }
        if (v.uncertain() || !remembered.warned().add(screen)) return;
        if (warn && screen == Screen.CONFIRM && settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        triggers.fire(Id.of("items.ah_overpriced"), Map.of("item", item.name(), "item_id", item.id(),
                "price", listing.price(), "ceiling", v.reference(), "percent", v.percent(),
                "stage", screen == Screen.VIEW ? "view" : "confirm"));
    }

    private void dealEvent(Quote quote) {
        var listing = quote.listing();
        var item = listing.item();
        var v = quote.verdict();
        if (v.level() != STEAL || !deals.add(new Deal(listing.slot(), item.id(), item.name(),
                item.uuid(), listing.price()))) return;
        triggers.fire(Id.of("items.ah_deal"), Map.of("item", item.name(), "item_id", item.id(),
                "price", listing.price(), "typical", v.reference(), "percent", v.percent(),
                "basis", v.basis(), "kind", listing.kind().name().toLowerCase(Locale.ROOT)));
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (!settings.get(TOOLTIP)) return List.of();
        Menu menu = state.menu().orElse(null);
        if (menu == null) return List.of();
        Screen screen = screen(menu);
        if (screen == Screen.NONE) return List.of();
        Quote quote = last != null && menu.equals(last.menu().orElseThrow()) ? tooltips.get(item) : null;
        if (quote == null) {
            var listing = AuctionListing.read(-1, item).filter(l -> allowed(l, screen));
            if (listing.isEmpty()) return List.of();
            if (screen == Screen.CONFIRM) {
                quote = confirm(menu, clock.instant()).orElse(null);
                if (quote == null || !quote.listing().item().id().equals(item.id())
                        || !quote.listing().item().name().equals(item.name())
                        || quote.listing().price() != listing.get().price()) return List.of();
            } else quote = judge(listing.get(), screen == Screen.OWN);
        }
        var v = quote.verdict();
        String basis = basis(v);
        String text;
        if (v.cheap()) text = apart(v) + basis + " " + Format.coins(v.reference());
        else if (v.over()) {
            text = apart(v) + basis + " " + Format.coins(v.reference());
            if (screen == Screen.OWN) text += " (+" + Format.coins(quote.listing().price() - v.reference()) + ")";
        } else if (v.level() == FAIR) text = "Fair price: " + apart(v) + basis;
        else text = "Price not checked";
        if (!v.reason().isEmpty()) text += " · " + v.reason();
        return List.of(new TooltipLine(text, v.cheap() ? TooltipLine.GREEN : v.over() ? TooltipLine.RED : TooltipLine.GRAY));
    }

    private static String basis(FairPrice.Verdict v) {
        return switch (v.basis()) {
            case "lowest" -> "lowest BIN";
            case "npc" -> "NPC price";
            case "estimate" -> "estimated value";
            default -> "usual price";
        };
    }

    /** "20% below ", "5% above " or "same as ", to read on into what the price is compared with. */
    private static String apart(FairPrice.Verdict v) {
        return v.percent() == 0 ? "same as " : Math.abs(v.percent()) + (v.percent() < 0 ? "% below " : "% above ");
    }

    private static String signed(FairPrice.Verdict v) {
        return (v.percent() > 0 ? "+" : v.percent() < 0 ? "−" : "") + Math.abs(v.percent()) + "%";
    }

    private Element summary(long low, long high, Quote deal) {
        if (low == 0 && high == 0 && deal == null) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        if (deal != null) {
            var l = deal.listing();
            rows.add(Ui.itemRow(l.item().iconId(), l.item().name(), Format.coins(l.price()) + " · " + signed(deal.verdict())));
            if (deal.verdict().uncertain()) rows.add(Ui.hint(deal.verdict().reason()));
        }
        if (prices.lowestBinUpdated().isEmpty()) rows.add(Ui.hint("Age of prices unknown"));
        FairPrice.ageNote(prices, clock.instant()).ifPresent(note -> rows.add(Ui.hint(note)));
        return Ui.card(Ui.header(null, "Auctions", Ui.value(low + " cheap · " + high + " overpriced", Tone.NEUTRAL)), rows);
    }

    private Element listingCard(Quote quote, Screen screen) {
        var l = quote.listing();
        var v = quote.verdict();
        var market = FairPrice.Market.read(l.item(), prices, quote.estimate());
        boolean warning = screen == Screen.CONFIRM && v.over();
        Tone tone = warning ? Tone.DANGER : v.uncertain() ? Tone.INFO : switch (v.level()) {
            case CHEAP, STEAL -> Tone.SUCCESS;
            case FAIR -> Tone.NEUTRAL;
            case OVER -> Tone.WARNING;
            case FAR_OVER -> Tone.DANGER;
            case UNKNOWN -> Tone.INFO;
        };
        var rows = new ArrayList<Element>();
        if (warning) rows.add(Ui.chip("Check before you confirm", Tone.DANGER));
        rows.add(Ui.row("Price", Format.coins(l.price())));
        // Without a median the typical price is the lowest BIN, which has its own row.
        if (market.typical() > 0 && !market.basis().equals("lowest")) {
            rows.add(Ui.row(market.basis().equals("1d") ? "Usual (today)" : "Usual (3 days)", Format.coins(market.typical())));
        }
        if (market.lowest() > 0) rows.add(Ui.row("Lowest BIN", Format.coins(market.lowest())));
        double estimate = quote.estimate().orElse(0) * l.item().count();
        if (estimate > market.lowest()) rows.add(Ui.row("Est. value", Format.coins(estimate)));
        if (v.basis().equals("npc")) rows.add(Ui.row("NPC sell", Format.coins(v.reference())));
        if (!v.reason().isEmpty()) rows.add(Ui.hint(v.reason()));
        if (prices.lowestBinUpdated().isEmpty()) rows.add(Ui.hint("Age of prices unknown"));
        FairPrice.ageNote(prices, clock.instant()).ifPresent(note -> rows.add(Ui.hint(note)));
        String label = switch (v.level()) {
            case STEAL -> "Steal";
            case CHEAP -> "Cheap";
            case FAIR -> "Fair";
            case OVER -> "Overpriced";
            case FAR_OVER -> "Far overpriced";
            case UNKNOWN -> "";
        };
        if (v.level() != UNKNOWN) label += " " + signed(v);
        // The reason below says why there is no verdict.
        return Ui.card(v.level() == UNKNOWN ? Ui.header(l.item().iconId(), "Listing", Element.EMPTY)
                : Ui.header(l.item().iconId(), "Listing", Ui.chip(label, tone)), rows);
    }
}
