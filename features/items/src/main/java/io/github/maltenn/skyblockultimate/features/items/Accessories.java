package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.link.Links;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPages;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "items.accessories", enabledByDefault = true)
public final class Accessories implements Feature {
    public static final Setting<Boolean> PANEL = Setting.toggle("items.accessories.panel", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("items.accessories.tooltip", true);
    public static final Setting<Long> MARKS = Setting.wholeNumber("items.accessories.marks", 5, 0, 10);
    public static final Setting<Long> ROWS = Setting.wholeNumber("items.accessories.rows", 6, 3, 12).onlyIf(PANEL);
    public static final Setting<Long> BUDGET = Setting.wholeNumber("items.accessories.budget", 0, 0, 100_000_000_000L).main();
    public static final Setting<Boolean> RECOMB = Setting.toggle("items.accessories.include_recomb", true);
    public static final Setting<Long> ALERT = Setting.wholeNumber("items.accessories.alert_per_mp", 0, 0, Long.MAX_VALUE);
    /** The kinds the card lists: every step, only new accessories, or only better versions of owned ones. */
    public static final Setting<String> SHOW = Setting.choice("items.accessories.show", "all", "all", "new", "upgrades");
    public static final Setting<String> CLICK = Setting.choice("items.accessories.click", "market", "market", "wiki");
    private static final ValueKey<Long> MP = ValueKey.of("accessory.magical_power", Long.class);

    private ValuePublisher<Long> missing;
    private ValuePublisher<Long> upgradable;
    private ValuePublisher<Long> duplicates;
    private ValuePublisher<Long> freeSlots;
    private ValuePublisher<Long> pagesUnread;
    private ValuePublisher<String> best;
    private ValuePublisher<Long> bestMp;
    private ValuePublisher<Double> bestCost;
    private ValuePublisher<Double> bestCoinsPerMp;
    private ValuePublisher<Long> planMp;
    private ValuePublisher<Double> planCost;
    private ValuePublisher<Long> unenriched;
    private Links links;
    private RankedPages pages;
    private InventoryQuery inventory;
    private final Map<Element, Object> parts = new IdentityHashMap<>();
    private Element strip = Element.EMPTY;
    private int start;
    private Values values;
    private Settings settings;
    private Prices prices;
    private BazaarTax tax;
    private ItemUpgrades items;
    private InstantSource clock;
    private Tracker tracker;
    private Triggers triggers;
    private long seen = -1;
    private AccessoryAdvice advice;
    private MenuContents last;
    private int currentPage;
    private Element card = Element.EMPTY;
    private Map<Integer, SlotDecoration> marks = Map.of();
    private MenuPanels panels;
    private Id owner;
    private Subscription hover;
    private SkyblockItem lastTooltip;
    private List<TooltipLine> lines = List.of();
    private final Map<String, Long> alerts = new HashMap<>();
    private boolean baseline;

    @Override
    public void activate(FeatureContext ctx) {
        items = ItemValue.upgrades(ctx);
        if (items == null) return; // Replay environments may omit the platform catalogue.
        AccessoryStore.READING.join(ctx);
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        prices = ctx.service(Prices.class);
        tax = ctx.service(BazaarTax.class);
        clock = ctx.service(InstantSource.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        triggers = ctx.service(Triggers.class);
        missing = ctx.own(values.publish(ValueKey.of("accessory.missing", Long.class)));
        upgradable = ctx.own(values.publish(ValueKey.of("accessory.upgradable", Long.class)));
        duplicates = ctx.own(values.publish(ValueKey.of("accessory.duplicates", Long.class)));
        freeSlots = ctx.own(values.publish(ValueKey.of("accessory.free_slots", Long.class)));
        pagesUnread = ctx.own(values.publish(ValueKey.of("accessory.pages_unread", Long.class)));
        best = ctx.own(values.publish(ValueKey.of("accessory.best", String.class)));
        bestMp = ctx.own(values.publish(ValueKey.of("accessory.best_mp", Long.class)));
        bestCost = ctx.own(values.publish(ValueKey.of("accessory.best_cost", Double.class)));
        bestCoinsPerMp = ctx.own(values.publish(ValueKey.of("accessory.best_coins_per_mp", Double.class)));
        planMp = ctx.own(values.publish(ValueKey.of("accessory.plan_mp", Long.class)));
        planCost = ctx.own(values.publish(ValueKey.of("accessory.plan_cost", Double.class)));
        unenriched = ctx.own(values.publish(ValueKey.of("accessory.not_enriched", Long.class)));
        links = ctx.service(Links.class);
        owner = ctx.featureId();
        pages = ctx.service(RankedPages.class);
        inventory = ctx.service(InventoryQuery.class);
        ctx.own(ctx.service(ModCommands.class).add(owner, "ap", input -> {
            if (!input.isEmpty()) throw new IllegalArgumentException("Type /sbu ap");
            return open() ? "" : "Can't open it right now";
        }));
        panels = ctx.service(MenuPanels.class);
        ctx.own((Subscription) this::removeHover);
        sync(false);
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            last = null;
            sync(false);
        }));
        ctx.on(ProfileChanged.class, e -> sync(false));
        ctx.on(ServerChanged.class, e -> {
            last = null;
            removeHover();
            baseline = false;
        });
        ctx.on(PricesUpdated.class, e -> sync(e.source() != PricesUpdated.Source.NPC));
        ctx.own(values.observe(SkyblockValues.PURSE, p -> {
            if (settings.get(BUDGET) == 0) display();
        }));
        ctx.own(values.observe(MP, p -> refreshHover()));
        for (Setting<?> setting : List.of(PANEL, MARKS, ROWS, BUDGET)) {
            ctx.own(settings.onChange(setting, v -> display()));
        }
        ctx.own(settings.onChange(SHOW, v -> {
            start = 0;
            display();
            panels.refresh();
        }));
        ctx.own(settings.onChange(RECOMB, v -> sync(false)));
        ctx.own(values.observe(PlayerProgress.VALUE, v -> sync(false)));
        ctx.own(panels.add(ctx.featureId(), this::panel, this::part));
        ctx.own(values.observe(BazaarTax.PERCENT, v -> sync(false)));
        ctx.own(values.observe(AuctionFees.CLAIM_PERCENT, v -> sync(false)));
        ctx.own(ctx.service(SlotOverlays.class).addMenuSlots(ctx.featureId(), (slot, menu) ->
                current(menu) ? Optional.ofNullable(marks.get(slot.slot())) : Optional.empty()));
        var state = ctx.service(SkyblockState.class);
        ctx.own(ctx.service(Tooltips.class).add(ctx.featureId(), item ->
                !settings.get(TOOLTIP) || advice == null || state.menu().filter(Accessories::bag).isPresent()
                        ? List.of() : tooltip(item)));
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (!item.equals(lastTooltip)) {
            lines = AccessoryCards.tooltip(advice, item);
            lastTooltip = item;
        }
        return lines;
    }

    private void removeHover() {
        if (hover != null) hover.close();
        hover = null;
    }

    // The menu registry caches by hovered slot. Rebind when the underlying quotes change.
    private void refreshHover() {
        removeHover();
        if (last == null || !settings.get(PANEL)) return;
        var cards = new HashMap<Integer, Element>();
        var total = values.get(MP);
        for (var entry : advice.details.entrySet()) {
            if (entry.getKey().page() == currentPage) {
                cards.put(entry.getKey().slot(), AccessoryCards.hover(entry.getValue(), total));
            }
        }
        hover = panels.addHover(owner, (menu, slot, shift) ->
                current(menu) ? cards.getOrDefault(slot.slot(), Element.EMPTY) : Element.EMPTY);
    }

    private static boolean bag(Menu menu) { return menu.type().equals("accessory_bag"); }
    private boolean current(Menu menu) {
        return bag(menu) && last != null && last.menu().orElseThrow().equals(menu);
    }

    private Optional<PanelPart> part(Element element) {
        if (advice == null) return Optional.empty();
        if (element == strip && strip != Element.EMPTY) return Optional.of(PanelPart.local(() -> settings.set(SHOW,
                switch (settings.get(SHOW)) {
                    case "all" -> "new";
                    case "new" -> "upgrades";
                    default -> "all";
                })));
        return Optional.ofNullable(switch (parts.get(element)) {
            case AccessoryAdvice.Candidate c -> part(c);
            case AccessoryCards.Part.MORE -> PanelPart.local(() -> {
                start += settings.get(ROWS).intValue();
                display();
                panels.refresh();
            });
            case AccessoryCards.Part.PLAIN -> PanelPart.card(shift -> AccessoryCards.plain(advice)).at(
                    advice.plain.keySet().stream().filter(p -> p.page() == currentPage).map(p -> p.slot()).toList());
            case AccessoryCards.Part.PAGE -> PanelPart.local(this::open);
            case null, default -> null;
        });
    }

    /** One click searches the market once, or asks to open the wiki page. The item lights up in the bag. */
    private PanelPart part(AccessoryAdvice.Candidate c) {
        String name = advice.wanted(c);
        var choices = advice.details.getOrDefault(c.position(), List.of(c)).stream()
                .filter(o -> (o.kind() == AccessoryAdvice.Kind.RECOMB) == (c.kind() == AccessoryAdvice.Kind.RECOMB)).toList();
        var shown = choices.isEmpty() ? List.of(c) : choices;
        var card = Optional.<PanelPart.Card>of(shift -> AccessoryCards.hover(shown, values.get(MP)));
        List<Integer> slots = c.position().page() == currentPage ? List.of(c.position().slot()) : List.of();
        if (advice.npc || settings.get(CLICK).equals("wiki") || !name.matches("[\\w' -]{2,60}")) {
            return new PanelPart(Optional.empty(), Optional.empty(), Optional.of(() -> wiki(name)), card, slots);
        }
        String id = c.kind() == AccessoryAdvice.Kind.RECOMB ? AccessoryAdvice.RECOMBOBULATOR : c.target();
        boolean bazaar = prices.bazaarBuy(id).isPresent();
        return new PanelPart(Optional.empty(), Optional.of(new MenuButtons.MenuButton("accessory_search",
                bazaar ? "Bazaar" : "Search auctions", "minecraft:paper", (bazaar ? "bz " : "ahs ") + name,
                MenuButtons.State.NORMAL, false)), Optional.empty(), card, slots);
    }

    private void wiki(String name) {
        links.confirm(WikiUrls.build(settings.get(ItemWiki.DESTINATION), settings.get(ItemWiki.CUSTOM_PAGE),
                settings.get(ItemWiki.CUSTOM_SEARCH), new WikiTitles.WikiTarget(name, name)).page());
    }

    /** The page with everything about Accessory Power. */
    private boolean open() {
        return AccessoryStore.of(values).map(store -> pages.open(new AccessoryPage(store, values, settings, prices, items,
                inventory, this::wiki))).orElse(false);
    }

    private Element panel(MenuContents contents) {
        int page = AccessoryStore.of(values).map(store -> store.read(contents)).orElse(0);
        if (page == 0) {
            last = null;
            removeHover();
            return Element.EMPTY;
        }
        boolean turned = !contents.equals(last);
        last = contents;
        currentPage = page;
        if (!sync(false) && turned) display();
        return card;
    }

    /** Works the card out again when the bag, the market or the player's progress has changed. */
    private boolean sync(boolean market) {
        long version = AccessoryStore.of(values).map(AccessoryStore::version).orElse(-1L);
        if (version == seen) return false;
        seen = version;
        compute(market);
        return true;
    }

    private void compute(boolean market) {
        lastTooltip = null;
        var old = advice;
        var store = AccessoryStore.of(values).orElse(null);
        var steps = store == null ? null : store.steps();
        var book = store == null ? new AccessoryBook() : store.book();
        String profile = store == null ? null : store.profile();
        advice = steps == null ? null : new AccessoryAdvice(book, steps, prices, items, tax.points(), AuctionFees.claimRate(values));
        if (advice == null) {
            removeHover();
            for (var value : List.of(missing, upgradable, duplicates, freeSlots, pagesUnread, best, bestMp,
                    bestCost, bestCoinsPerMp, planMp, planCost, unenriched)) value.clear();
            baseline = false;
            return;
        }
        if (book.complete()) missing.set((long) advice.missing); else missing.clear();
        upgradable.set((long) advice.upgradable);
        if (advice.duplicates.isEmpty()) duplicates.clear(); else duplicates.set((long) advice.duplicates.size());
        if (advice.plain.isEmpty()) unenriched.clear(); else unenriched.set((long) advice.plain.size());
        if (book.slots.isPresent()) freeSlots.set((long) book.slots.get().free()); else freeSlots.clear();
        if (book.complete()) pagesUnread.clear(); else pagesUnread.set((long) book.count - book.pages.size());
        var top = advice.top().orElse(null);
        if (top == null) {
            best.clear();
            bestMp.clear();
        } else {
            best.set(top.label());
            bestMp.set((long) top.gain());
        }
        if (top == null || top.coins().isEmpty()) {
            bestCost.clear();
            bestCoinsPerMp.clear();
        } else {
            bestCost.set(top.coins().getAsDouble());
            bestCoinsPerMp.set(top.rate());
            long limit = settings.get(ALERT);
            if (market && baseline && limit > 0 && top.rate() <= limit
                    && old.top().map(AccessoryAdvice.Candidate::rate).orElse(0.0) > limit) {
                long now = clock.instant().getEpochSecond();
                String key = profile + "/" + top.kind() + "/" + top.target();
                String label = "alert." + top.kind() + "." + top.target();
                long previous = alerts.getOrDefault(key, -3600L);
                if (profile != null) {
                    try {
                        previous = Long.parseLong(tracker.label(label).orElse(Long.toString(previous)));
                    } catch (NumberFormatException ignored) { /* Keep the session cooldown. */ }
                }
                if (now - previous >= 3600) {
                    if (profile != null) tracker.setLabel(label, Long.toString(now));
                    alerts.put(key, now);
                    triggers.fire(Id.of("accessory.cheap_mp"), Map.of("name", top.label(), "mp", (long) top.gain(),
                            "coins_per_mp", top.rate()));
                }
            }
        }
        baseline = top != null && top.coins().isPresent();
        display();
    }

    private void display() {
        if (advice == null) return;
        var book = AccessoryStore.of(values).map(AccessoryStore::book).orElseGet(AccessoryBook::new);
        long budget = settings.get(BUDGET);
        var plan = advice.plan(budget == 0 ? values.get(SkyblockValues.PURSE).orElse(0L) : budget,
                book.slots.map(AccessoryBag.Slots::free).orElse(0));
        if (plan.isPresent()) {
            planMp.set((long) plan.get().mp());
            planCost.set(plan.get().coins());
        } else {
            planMp.clear();
            planCost.clear();
        }
        // With one kind only there is nothing to switch, and a choice made earlier would show an empty card.
        boolean mixed = advice.mixed();
        var filter = mixed ? AccessoryAdvice.Filter.valueOf(settings.get(SHOW).toUpperCase(Locale.ROOT))
                : AccessoryAdvice.Filter.ALL;
        if (start >= advice.ranked(filter).size()) start = 0;
        strip = mixed ? Ui.choices(List.of("All", "New", "Upgrades"), filter.ordinal()) : Element.EMPTY;
        parts.clear();
        card = settings.get(PANEL) ? AccessoryCards.panel(advice, book, plan, settings.get(ROWS).intValue(), budget == 0,
                new AccessoryCards.Listing(filter, start, strip, parts)) : Element.EMPTY;
        marks = AccessoryCards.marks(advice, currentPage, settings.get(MARKS).intValue(), filter);
        refreshHover();
    }
}
