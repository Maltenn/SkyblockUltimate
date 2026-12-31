package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.Locale;
import java.util.IdentityHashMap;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "foraging.attributes")
public final class Attributes implements Feature {
    private static final String PREFIX = "foraging.attributes.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> CLOAK = Setting.toggle(PREFIX + "cloak", true).onlyIf(PANEL);
    public static final Setting<Boolean> HOVER = Setting.toggle(PREFIX + "hover", true);
    public static final Setting<Boolean> REQUIRE_SHIFT = Setting.toggle(PREFIX + "require_shift", false).more().onlyIf(HOVER);
    public static final Setting<Boolean> SLOT_TEXT = Setting.toggle(PREFIX + "slot_text", true);
    /** Who drops the shard, on the cards here and in the Hunting Box. */
    public static final Setting<Boolean> SOURCES = Setting.toggle(PREFIX + "sources", true);
    public static final Setting<Boolean> BAZAAR_PANEL = Setting.toggle(PREFIX + "bazaar_panel", true);
    public static final Setting<Boolean> USE_BOX = Setting.toggle(PREFIX + "use_box", true).more();
    public static final Setting<Boolean> USE_ORDERS = Setting.toggle(PREFIX + "use_orders", true).more();
    public static final Setting<String> FOCUS = Setting.choice(PREFIX + "focus", "all", "all", "global", "combat", "hunting",
            "fishing", "foraging", "farming", "mining", "taming", "enchanting", "alchemy");
    public static final Setting<Boolean> HIDE_MAXED = Setting.toggle(PREFIX + "hide_maxed", true).more();
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 5, 1, 12);
    public static final Setting<Long> STALE_HOURS = Setting.wholeNumber(PREFIX + "stale_hours", 24, 1, 720);
    public static final Setting<String> SORT = Setting.choice(PREFIX + "sort", "next", "next", "max", "level", "name", "cloak");
    public static final Setting<String> PRICE_SOURCE = Setting.choice(PREFIX + "price_source", "insta_buy",
            "insta_buy", "buy_order", "none");

    static final ValueKey<Long> CLOAK_TARGET = ValueKey.of("foraging.cloak_target", Long.class);
    static final ValueKey<Long> CLOAK_BUY = ValueKey.of("foraging.cloak_buy", Long.class);
    static final ValueKey<Long> CLOAK_COINS = ValueKey.of("foraging.cloak_coins", Long.class);
    static final ValueKey<Long> CLOAK_SWEEP = ValueKey.of("foraging.cloak_sweep", Long.class);
    static final ValueKey<Long> FOUND = ValueKey.of("foraging.attr_found", Long.class);
    static final ValueKey<Long> MAXED = ValueKey.of("foraging.attr_maxed", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("foraging.attr_total", Long.class);
    static final ValueKey<Long> LEVELS = ValueKey.of("foraging.attr_levels", Long.class);
    static final ValueKey<Long> LEVELS_MAX = ValueKey.of("foraging.attr_levels_max", Long.class);
    static final ValueKey<Long> READY = ValueKey.of("foraging.attr_ready", Long.class);
    static final ValueKey<Long> SHARDS_TO_MAX = ValueKey.of("foraging.attr_shards_to_max", Long.class);
    static final ValueKey<Long> COST_TO_MAX = ValueKey.of("foraging.attr_cost_to_max", Long.class);
    static final ValueKey<Long> UNPRICED = ValueKey.of("foraging.attr_unpriced", Long.class);
    static final ValueKey<Long> CHEAPEST_COST = ValueKey.of("foraging.attr_cheapest_cost", Long.class);
    static final ValueKey<Long> PAGES_UNREAD = ValueKey.of("foraging.attr_pages_unread", Long.class);
    static final ValueKey<Long> READ_AGE_MINUTES = ValueKey.of("foraging.attr_read_age_minutes", Long.class);
    static final ValueKey<Boolean> OPEN = ValueKey.of("foraging.attr_open", Boolean.class);
    static final ValueKey<Boolean> STALE = ValueKey.of("foraging.attr_stale", Boolean.class);
    static final ValueKey<String> CHEAPEST = ValueKey.of("foraging.attr_cheapest", String.class);

    static final ValueKey<Long> HUNTING = ValueKey.of("skill.hunting.level", Long.class);

    private final Map<ValueKey<Long>, ValuePublisher<Long>> numbers = new HashMap<>();
    private ValuePublisher<Boolean> open, stale;
    private ValuePublisher<String> cheapest;
    static final ValueKey<AttributeLevels> TABLE = ValueKey.of("foraging.attr_table", AttributeLevels.class);
    private ValuePublisher<AttributeLevels> table;
    private AttributeLevels lastTable;
    private final Map<Element, PanelPart> parts = new IdentityHashMap<>();
    private final List<Subscription> views = new ArrayList<>();
    private final AttributeRead reader = new AttributeRead(TextPattern::compiled);
    private final TitleMatch<Boolean> bazaar = TitleMatch.of(AttributePatterns.BAZAAR);
    private Id owner;
    private Settings settings;
    private Tracker tracker, boxTracker;
    private Triggers triggers;
    private MenuPanels panels;
    private SlotOverlays overlays;
    private Prices prices;
    private InstantSource clock;
    private Values values;
    private String profile;
    private AttributeBook book;
    private final Set<String> saved = new HashSet<>();
    private BoxBook box;
    private Map<String, Long> amounts = Map.of();
    private Map<String, Long> orders = Map.of();
    private Menu menu;
    /** The menu opened before the profile was known, read once it is. */
    private Menu early;
    private AttributeRead.Page page;

    @Override
    public void activate(FeatureContext context) {
        BoxKeeper.SHARED.join(context);
        owner = context.featureId();
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(owner);
        boxTracker = context.service(Trackers.class).tracker(BoxKeeper.TRACKER);
        triggers = context.service(Triggers.class);
        panels = context.service(MenuPanels.class);
        overlays = context.service(SlotOverlays.class);
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        for (var key : List.of(FOUND, MAXED, TOTAL, LEVELS, LEVELS_MAX, READY, SHARDS_TO_MAX, COST_TO_MAX,
                UNPRICED, CHEAPEST_COST, PAGES_UNREAD, READ_AGE_MINUTES,
                CLOAK_TARGET, CLOAK_BUY, CLOAK_COINS, CLOAK_SWEEP))
            numbers.put(key, context.own(values.publish(key)));
        open = context.own(values.publish(OPEN));
        stale = context.own(values.publish(STALE));
        table = context.own(values.publish(TABLE));
        cheapest = context.own(values.publish(CHEAPEST));
        context.own(this::reset);
        for (Setting<?> setting : List.of(PANEL, CLOAK, HOVER, REQUIRE_SHIFT, SLOT_TEXT, SOURCES, BAZAAR_PANEL, USE_BOX, USE_ORDERS, FOCUS,
                HIDE_MAXED, ROWS, STALE_HOURS, SORT, PRICE_SOURCE)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(triggers.listen(Id.of("foraging.box_read"), read -> {
            if (profile == null) return;
            loadBox();
            book.boxRead(id -> box.elsewhere(id, read.get("page")));
            save();
            refresh();
        }));
        context.own(triggers.listen(Id.of("foraging.attr_forget"), ignored -> {
            if (profile == null) return;
            saved.forEach(tracker::removeLabel);
            String id = profile;
            reset();
            load(id);
        }));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) reset();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresentOrElse(this::load, this::reset)));
        // The box saves a shard sent to it without a page being read.
        context.own(values.observe(HuntingBox.SENT_PENDING, sent -> {
            if (profile == null || sent.isEmpty()) return;
            loadBox();
            refresh();
        }));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::load);
        context.on(PricesUpdated.class, ignored -> refresh());
        context.own(values.observe(HUNTING, ignored -> refresh()));
        var buying = ValueKey.of("items.bazaar_buy_orders", BuyOrders.class);
        orders = shards(values.get(buying));
        context.own(values.observe(buying, next -> {
            var known = shards(next);
            if (known.equals(orders)) return;
            orders = known;
            refresh();
        }));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, AttributePatterns.SYPHONED, this::syphon));
        context.own(chat.on(owner, AttributePatterns.SYPHONED_MAXED, this::syphon));
        context.own(chat.on(owner, AttributePatterns.MORE, ignored -> {
            if (profile != null && book.more(clock.millis())) changed();
        }));
        context.own(chat.on(owner, AttributePatterns.CHAT_ENABLED, m -> toggle(m, true)));
        context.own(chat.on(owner, AttributePatterns.CHAT_DISABLED, m -> toggle(m, false)));
        context.on(MenuChanged.class, event -> {
            var next = event.menu().orElse(null);
            if (profile == null) {
                early = next;
                return;
            }
            // Equal menus compare every lore line: only worth it for a menu this feature shows something in.
            if (next == null || !reader.reads(next) && !market(next)
                    || !event.menu().equals(event.previous())) read(next);
        });
        context.service(SkyblockState.class).menu().ifPresent(this::read);
    }

    private void reset() {
        table.clear();
        lastTable = null;
        profile = null;
        early = null;
        menu = null;
        page = null;
        saved.clear();
        closeViews();
        numbers.values().forEach(ValuePublisher::clear);
        open.clear();
        stale.clear();
        cheapest.clear();
    }

    private void load(String id) {
        if (id.equals(profile)) return;
        var waiting = early;
        reset();
        profile = id;
        book = AttributeBook.decode(key -> {
            saved.add(key);
            return tracker.label(key);
        });
        loadBox();
        refresh();
        if (waiting != null) read(waiting);
    }

    /** Shards on order by product. A shard icon may carry a shared id, so the name decides then. */
    private static Map<String, Long> shards(Optional<BuyOrders> orders) {
        var amounts = new HashMap<String, Long>();
        for (var order : orders.map(BuyOrders::orders).orElse(List.of())) {
            String id = order.product().startsWith("SHARD_") ? order.product()
                    : order.name().endsWith(" Shard") ? ShardIds.productId(order.name().substring(0, order.name().length() - 6)) : "";
            if (!id.isEmpty()) amounts.merge(id, order.amount(), Long::sum);
        }
        return amounts;
    }

    private void loadBox() {
        box = BoxBook.decode(boxTracker::label, box);
        amounts = box.amounts();
    }

    private void save() {
        var labels = book.encode();
        for (String key : saved) if (!labels.containsKey(key)) tracker.removeLabel(key);
        labels.forEach((key, text) -> {
            if (tracker.label(key).filter(text::equals).isEmpty()) tracker.setLabel(key, text);
        });
        saved.clear();
        saved.addAll(labels.keySet());
    }

    private void changed() {
        save();
        refresh();
    }

    private void toggle(TextMatch match, boolean enabled) {
        if (profile != null && book.toggle(match.group("name"), enabled, clock.millis())) changed();
    }

    private void syphon(TextMatch match) {
        if (profile == null) return;
        String name = match.group("name");
        int level = (int) match.number("level");
        int need = ShardLevels.maxed(level) ? 0 : (int) match.number("need");
        var previous = book.syphon(name, (int) match.number("count"), level, need, clock.millis());
        changed();
        if (previous.isEmpty() || previous.getAsInt() >= level) return;
        var e = book.named(name).orElseThrow();
        triggers.fire(Id.of("foraging.attr_levelled"), Map.of("name", e.name(), "shard", e.shard(), "id", e.id(),
                "from", (long) previous.getAsInt(), "level", (long) level, "need", (long) need));
        if (e.maxed()) triggers.fire(Id.of("foraging.attr_maxed"),
                Map.of("name", e.name(), "shard", e.shard(), "id", e.id()));
    }

    private boolean market(Menu menu) { return bazaar.get(menu.title()) || menu.type().startsWith("bazaar"); }

    // Menus establish a baseline. Only an explicit chat gain can announce a level.
    private void read(Menu next) {
        if (profile == null || Objects.equals(next, menu)) return;
        closeViews();
        menu = null;
        page = null;
        if (next == null) {
            open.clear();
            return;
        }
        page = reader.page(next).orElse(null);
        if (page == null) open.clear();
        if (page == null && !market(next)) return;
        menu = next;
        if (page == null) {
            refresh();
            return;
        }
        long now = clock.millis();
        book.merge(page, now);
        save();
        open.set(true);
        var plan = refresh();
        triggers.fire(Id.of("foraging.attr_read"), Map.of("page", (long) page.page(), "pages", (long) page.pages(),
                "found", plan.found(), "maxed", plan.maxed(), "complete", book.coverage(now).complete()));
    }

    private void number(ValueKey<Long> key, long value) {
        if (value < 0) numbers.get(key).clear();
        else numbers.get(key).set(value);
    }

    private AttributePlan refresh() {
        if (profile == null) return null;
        long now = clock.millis();
        var coverage = book.coverage(now);
        if (coverage.stale() || !book.entries().isEmpty()) stale.set(coverage.stale());
        if (book.entries().isEmpty() && book.found().isEmpty()) return null;
        var snapshot = book.levels(coverage.complete());
        if (!snapshot.equals(lastTable)) {
            lastTable = snapshot;
            table.set(snapshot);
        }
        var stock = box.coverage(now);
        var inventory = new AttributePlan.Stock(values.get(HUNTING).orElse(-1L), amounts, settings.get(USE_ORDERS) ? orders : Map.of(),
                stock.read() == 0 && amounts.isEmpty() ? -1 : stock.minutes(),
                prices, settings.get(PRICE_SOURCE), settings.get(USE_BOX));
        String sort = settings.get(SORT);
        var plan = AttributePlan.build(book, inventory, sort, settings.get(FOCUS), settings.get(HIDE_MAXED));
        var cloak = CloakPlan.build(book, coverage, plan, inventory);
        number(CLOAK_TARGET, cloak.map(CloakPlan::target).orElse(-1));
        number(CLOAK_SWEEP, cloak.map(CloakPlan::sweep).orElse(-1));
        number(CLOAK_BUY, cloak.map(CloakPlan::buy).orElse(-1));
        number(CLOAK_COINS, cloak.filter(step -> !step.partial()).map(CloakPlan::coins).orElse(-1L));
        var ranked = sort.equals("cloak") ? cloak.map(CloakPlan::shopping).orElse(List.of()) : plan.ranked();
        number(FOUND, plan.found());
        number(MAXED, plan.maxed());
        number(TOTAL, plan.all());
        number(LEVELS, plan.levels());
        number(LEVELS_MAX, plan.levelsMax());
        number(READY, plan.usingBox() && plan.boxRead() ? plan.ready() : -1);
        number(SHARDS_TO_MAX, plan.shardsToMax());
        number(COST_TO_MAX, plan.costToMax());
        number(UNPRICED, plan.pricing() ? plan.unpriced().size() : -1);
        number(PAGES_UNREAD, coverage.pages() - coverage.read());
        number(READ_AGE_MINUTES, coverage.minutes());
        if (ranked.isEmpty() || ranked.getFirst().maxed()) {
            cheapest.clear();
            numbers.get(CHEAPEST_COST).clear();
        } else {
            var first = ranked.getFirst();
            cheapest.set(first.entry().name());
            number(CHEAPEST_COST, first.costNext());
        }
        closeViews();
        if (menu != null) show(plan, coverage, cloak.filter(step -> settings.get(CLOAK)), ranked);
        return plan;
    }

    private void closeViews() {
        parts.clear();
        views.forEach(Subscription::close);
        views.clear();
    }

    private void show(AttributePlan plan, AttributeBook.Coverage coverage, Optional<CloakPlan> cloak,
                      List<AttributePlan.Row> ranked) {
        Menu current = menu;
        if (settings.get(PANEL) && (page != null || settings.get(BAZAAR_PANEL) && bazaar.get(current.title()))) {
            var panel = AttributeCard.overview(plan, coverage, settings.get(ROWS), settings.get(STALE_HOURS),
                    sources(), parts, cloak, ranked, settings.get(SORT).equals("cloak"));
            views.add(panels.add(owner, contents -> contents.menu().filter(current::equals).isPresent()
                    ? panel : Element.EMPTY, element -> Optional.ofNullable(parts.get(element))));
        }
        if (page == null) {
            shards(current, plan);
            return;
        }
        Map<Integer, AttributePlan.Row> cards = new HashMap<>();
        Map<Integer, SlotDecoration> marks = new HashMap<>();
        for (var entry : page.entries()) {
            var row = plan.byId().get(entry.id());
            if (row == null) continue;
            if (settings.get(HOVER)) cards.put(entry.slot(), row);
            if (settings.get(SLOT_TEXT)) AttributeCard.mark(row).ifPresent(mark -> marks.put(entry.slot(), mark));
        }
        show(current, cards, marks);
    }

    /** Where the player is, for who drops a shard there; null when that is not wanted. */
    private String sources() {
        return settings.get(SOURCES) ? values.get(SkyblockValues.ISLAND).orElse("") : null;
    }

    private void show(Menu current, Map<Integer, AttributePlan.Row> cards, Map<Integer, SlotDecoration> marks) {
        boolean shift = settings.get(REQUIRE_SHIFT);
        String island = sources();
        boolean ownMenu = page != null;
        var made = new HoverCards<>(cards, row -> AttributeCard.hover(row, island, ownMenu));
        if (!cards.isEmpty()) views.add(panels.addHover(owner, (shown, item, held) ->
                current.equals(shown) && (!shift || held) ? made.get(item.slot()) : Element.EMPTY));
        if (!marks.isEmpty()) views.add(overlays.addMenuSlots(owner, (item, shown) -> current.equals(shown)
                ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty()));
    }

    /** In the Bazaar: the same card and level on every shard listed there. */
    private void shards(Menu current, AttributePlan plan) {
        Map<String, AttributePlan.Row> byName = new HashMap<>();
        for (var row : plan.byId().values()) byName.put(row.entry().shard().toLowerCase(Locale.ROOT) + " shard", row);
        Map<Integer, AttributePlan.Row> cards = new HashMap<>();
        Map<Integer, SlotDecoration> marks = new HashMap<>();
        for (var item : current.items()) {
            if (item.slot() < 0 || item.slot() >= current.slots()) continue;
            var row = byName.get(item.name().strip().toLowerCase(Locale.ROOT));
            if (row == null) continue;
            if (settings.get(HOVER)) cards.put(item.slot(), row);
            if (settings.get(SLOT_TEXT)) AttributeCard.mark(row).ifPresent(mark -> marks.put(item.slot(), mark));
        }
        show(current, cards, marks);
    }
}
