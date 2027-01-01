package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.ProgressReading;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.MinionCosts.Requirement;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Function;

@RegisterFeature(id = "items.minion_helper")
public final class MinionHelper implements Feature {
    private static final String PREFIX = "items.minion_helper.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", false);
    public static final Setting<Boolean> CRAFTED_LABELS = Setting.toggle(PREFIX + "crafted_labels", true);
    public static final Setting<Boolean> CHEAPEST = Setting.toggle(PREFIX + "cheapest", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "cheapest_rows", 5, 1, 12).onlyIf(CHEAPEST);
    public static final Setting<String> PRICE = Setting.choice(PREFIX + "price", "insta_buy", "insta_buy", "buy_order", "bin");
    public static final Setting<Boolean> SACKS = Setting.toggle(PREFIX + "sacks", true).more();
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> STATUS_ALERT = Setting.toggle(PREFIX + "status_alert", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false).onlyIf(STATUS_ALERT);
    public static final Setting<String> OK = Setting.text(PREFIX + "ok_statuses", "ACTIVE");
    public static final Setting<Boolean> MARK_OPENED = Setting.toggle(PREFIX + "mark_opened", false);
    public static final Setting<Long> MARK_SECONDS = Setting.wholeNumber(PREFIX + "mark_seconds", 60, 10, 600).onlyIf(MARK_OPENED);
    public static final Setting<String> MARK_COLOR = Setting.color(PREFIX + "mark_color", "55BBFF").onlyIf(MARK_OPENED);
    public static final Setting<Boolean> HOPPER = Setting.toggle(PREFIX + "hopper", true);
    public static final ValueKey<Long> HOPPER_COINS = ValueKey.of("items.minion_hopper_coins", Long.class);
    public static final ValueKey<Double> HOPPER_PER_DAY = ValueKey.of("items.minion_hopper_per_day", Double.class);
    public static final ValueKey<Long> OPENED = ValueKey.of("items.minions_opened", Long.class);

    static final ValueKey<Double> COST = ValueKey.of("items.minion_next_cost", Double.class);
    static final ValueKey<Double> SLOT_COST = ValueKey.of("items.minion_slot_cost", Double.class);
    static final ValueKey<Boolean> READY = ValueKey.of("items.minion_next_ready", Boolean.class);
    static final ValueKey<Long> UNIQUE = ValueKey.of("items.minion_unique_crafts", Long.class);
    static final ValueKey<Long> TO_SLOT = ValueKey.of("items.minion_crafts_to_next_slot", Long.class);
    static final ValueKey<Long> PLACED = ValueKey.of("items.minions_placed", Long.class);
    static final ValueKey<Long> SLOTS = ValueKey.of("items.minion_slots", Long.class);
    static final ValueKey<Long> ATTENTION = ValueKey.of("items.minions_attention", Long.class);
    static final ValueKey<Boolean> VISIBLE = ValueKey.of("items.minions_visible", Boolean.class);
    private static final ValueKey<Element> CARD = ValueKey.of("items.minions_card", Element.class);
    private static final Id STATUS_EVENT = Id.of("items.minion_status");
    private static final Id READY_EVENT = Id.of("items.minion_ready");

    private ValuePublisher<Double> cost;
    private ValuePublisher<Double> slotCost;
    private ValuePublisher<Boolean> ready;
    private ValuePublisher<Long> unique;
    private ValuePublisher<Long> toSlot;
    private ValuePublisher<Long> placed;
    private ValuePublisher<Long> slots;
    private ValuePublisher<Long> attention;
    private ValuePublisher<Boolean> visible;
    private ValuePublisher<Element> card;
    private Id owner;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private Trackers trackers;
    private CraftAccess access;
    private InstantSource clock;
    private Triggers triggers;
    private Alerts alerts;
    private Prices prices;
    private Recipes recipes;
    private InventoryQuery inventory;
    private MinionUpgrades upgrades;
    private long catalogue;
    private Function<String, String> names;
    private MenuPanels panels;
    private SlotOverlays overlays;
    private Subscription labels;
    private Subscription panel;
    private Subscription hover;
    private MinionBook book;
    private Menu menu;
    private MinionMenuReading reading;
    private Requirement requirement;
    private CraftedMinions.Page page;
    private final Map<Integer, SlotDecoration> marks = new HashMap<>();
    private final Set<String> announced = new HashSet<>();
    private final Map<Integer, Element> cards = new HashMap<>();
    private MinionStatus status;
    private MinionHoppers hoppers;
    private Set<String> active = Set.of();
    /** Minions already reported and not seen working since. A warp must not report them again. */
    private static final AcrossWarps<Set<String>> TOLD = new AcrossWarps<>(HashSet::new);
    private Set<String> told = new HashSet<>();
    private final Map<String, Long> left = new HashMap<>();

    @Override
    public void activate(FeatureContext context) {
        owner = context.featureId();
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        ProgressReading.READING.join(context);
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(owner);
        clock = context.service(InstantSource.class);
        new OpenedMinions(context, this::home);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        prices = context.service(Prices.class);
        recipes = context.service(Recipes.class);
        inventory = context.service(InventoryQuery.class);
        names = key -> ShoppingListBook.name(prices, key);
        panels = context.service(MenuPanels.class);
        overlays = context.service(SlotOverlays.class);
        cost = context.own(values.publish(COST));
        slotCost = context.own(values.publish(SLOT_COST));
        ready = context.own(values.publish(READY));
        unique = context.own(values.publish(UNIQUE));
        toSlot = context.own(values.publish(TO_SLOT));
        placed = context.own(values.publish(PLACED));
        slots = context.own(values.publish(SLOTS));
        attention = context.own(values.publish(ATTENTION));
        visible = context.own(values.publish(VISIBLE));
        card = context.own(values.publish(CARD));
        // Claim the shared Minions position before registering. Close in reverse order.
        visible.set(false);
        context.own(context.service(Hud.class).add(widget()));
        context.own(this::clearProviders);
        var enabled = Setting.toggle(PREFIX + "enabled", true);
        context.own(() -> {
            if (!settings.get(enabled)) TOLD.forget(values);
        });
        for (Setting<?> s : List.of(PANEL, CRAFTED_LABELS, CHEAPEST, ROWS, PRICE, SACKS, HUD, STATUS_ALERT, SOUND, OK)) {
            settings.get(s);
        }
        for (Setting<?> s : List.of(PANEL, CHEAPEST, ROWS)) {
            context.own(settings.onChange(s, ignored -> refresh()));
        }
        for (Setting<?> s : List.of(PRICE, SACKS)) {
            context.own(settings.onChange(s, ignored -> reprice()));
        }
        context.own(values.observe(PlayerProgress.VALUE, ignored -> {
            if (page != null) reprice();
        }));
        context.own(values.observe(SkyblockValues.PROFILE_MODE, ignored -> {
            if (page != null) reprice();
        }));
        context.own(values.observe(SackStock.STOCK, ignored -> {
            if (menu != null) reprice();
        }));
        context.own(settings.onChange(CRAFTED_LABELS, ignored -> renewLabels()));
        context.own(settings.onChange(HUD, ignored -> visibility()));
        context.own(settings.onChange(OK, ignored -> update(status)));
        context.on(MenuChanged.class, e -> {
            var next = e.menu().filter(m -> m.type().equals("minion") || m.type().equals("crafted_minions"));
            if (menu != null || next.isPresent()) read(next.orElse(null));
        });
        context.on(PricesUpdated.class, ignored -> {
            if (menu != null) reprice();
        });
        context.own(values.observe(SkyblockValues.PURSE, ignored -> {
            if (reading != null) refresh();
        }));
        context.on(ProfileChanged.class, e -> {
            if (e.previous().isPresent()) reset(false);
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isPresent() && book != null && book.pending()) {
                book = book.attach(tracker);
                upgrades = null;
                told = TOLD.of(values, id.get());
                update(status);
                progress();
                renewLabels();
                refresh();
            } else {
                reset(id.isPresent());
            }
        }));
        context.own(values.observe(SkyblockValues.CRAFTED_MINIONS, ignored -> {
            progress();
            if (page != null) refresh();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            if (home()) visibility();
            else update(null);
        }));
        context.own(values.observe(SkyblockValues.GUEST, ignored -> {
            if (!home()) update(null);
        }));
        var entries = new TextMemo<>(MinionStatus::entry);
        context.on(TabWidgetChanged.class, e -> {
            if (e.name().equals("Minions") && home()) update(e.widget().flatMap(widget -> MinionStatus.read(widget, entries)).orElse(null));
        });
        reset(values.get(SkyblockValues.PROFILE_ID).isPresent());
        hoppers = null;
        hoppers = new MinionHoppers(context, this::home, this::islandCard);
        var state = context.service(SkyblockState.class);
        state.menu().filter(m -> m.type().equals("minion") || m.type().equals("crafted_minions")).ifPresent(this::read);
        if (home()) state.tabList().widget("Minions").flatMap(widget -> MinionStatus.read(widget, entries)).ifPresent(this::update);
    }

    private void reset(boolean identified) {
        book = new MinionBook(identified ? tracker : null);
        told = values.get(SkyblockValues.PROFILE_ID).filter(id -> identified)
                .map(id -> TOLD.of(values, id)).orElseGet(HashSet::new);
        announced.clear();
        update(null);
        left.clear();
        read(null);
        progress();
    }

    private void progress() {
        var data = crafted();
        if (data.icons().isEmpty()) {
            unique.clear();
            toSlot.clear();
            return;
        }
        unique.set((long) data.uniqueCrafts());
        data.nextSlot().ifPresentOrElse(s -> toSlot.set((long) s.remaining()), toSlot::clear);
    }

    /** What the book has, with the profile's total: it outlives a warp, which the menu's head in the book does not. */
    private CraftedMinions crafted() {
        var data = book.crafted();
        return values.get(SkyblockValues.CRAFTED_MINIONS).map(total -> data.known(total.intValue())).orElse(data);
    }

    private void read(Menu current) {
        // Another menu can follow a purchase, so count what the player holds again.
        if (menu == null || current == null || !menu.title().equals(current.title())) upgrades = null;
        menu = current;
        page = null;
        reading = null;
        requirement = null;
        if (menu != null && menu.type().equals("crafted_minions")) {
            page = CraftedMinions.read(menu);
            var before = book.crafted().icons();
            book.merge(page);
            // A changed icon only affects access when it first proves a family was crafted.
            if (upgrades != null && page.icons().values().stream().anyMatch(icon -> icon.highest() > 0
                    && (!before.containsKey(icon.name()) || before.get(icon.name()).highest() == 0))) upgrades = null;
            progress();
        } else if (menu != null && menu.type().equals("minion")) {
            reading = MinionMenuReading.read(menu).orElse(null);
            if (reading != null && reading.tier() < 12 && (reading.need().isPresent() || reading.ready())) {
                var need = reading.need().orElse(new MinionMenuReading.Need("", 0));
                String id = need.amount() == 0 ? "" : prices.idForName(need.item()).orElse("");
                requirement = new Requirement(reading.name(), reading.tier() + 1, id, need.item(), need.amount());
            }
        }
        renewLabels();
        refresh();
        if (requirement != null && reading.ready() && announced.add(reading.name() + " " + requirement.tier())) {
            triggers.fire(READY_EVENT, Map.of("minion", reading.name(), "tier", (long) requirement.tier()));
        }
    }

    private void clearProviders() {
        if (panel != null) panel.close();
        if (hover != null) hover.close();
        if (labels != null) labels.close();
        panel = hover = labels = null;
    }

    private void renewLabels() {
        if (labels != null) labels.close();
        labels = null;
        marks.clear();
        if (page != null && settings.get(CRAFTED_LABELS) && !page.icons().isEmpty()) {
            page.icons().forEach((slot, icon) -> {
                var next = book.crafted().icons().getOrDefault(icon.name(), icon).next();
                marks.put(slot, next.isPresent() ? SlotDecoration.text(Format.roman(next.getAsInt()), SlotText.WHITE)
                        : SlotDecoration.text("✔", SlotText.GREEN));
            });
            labels = overlays.addMenuSlots(owner, (item, view) -> view.equals(menu) && matches(item)
                    ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty());
        }
    }

    private boolean matches(MenuItem item) {
        var icon = page.icons().get(item.slot());
        return icon != null && icon.name().equals(item.name());
    }

    private void reprice() {
        upgrades = null;
        refresh();
    }

    /** Priced once per menu, price table, stock and catalogue. */
    private MinionUpgrades upgrades() {
        if (upgrades == null || catalogue != recipes.version()) {
            catalogue = recipes.version();
            // The minion's own menu already leaves out what is in the inventory.
            var stock = MinionStock.of(prices, settings.get(SACKS) ? values.get(SackStock.STOCK).orElse(null) : null,
                    reading == null ? inventory : null);
            access = page == null ? null : new CraftAccess(values, trackers, book.crafted(), stock);
            upgrades = new MinionUpgrades(recipes, prices, settings.get(PRICE), stock, access);
        }
        return upgrades;
    }

    private void refresh() {
        if (panel != null) panel.close();
        if (hover != null) hover.close();
        panel = hover = null;
        cards.clear();
        var price = requirement == null ? OptionalDouble.empty()
                : requirement.remaining() == 0 ? OptionalDouble.of(0)
                : upgrades().cost(requirement.itemId(), requirement.remaining());
        if (price.isPresent()) cost.set(price.getAsDouble());
        else cost.clear();
        if (requirement == null) ready.clear();
        else ready.set(reading.ready());
        long purse = values.get(SkyblockValues.PURSE).orElse(Long.MAX_VALUE);
        if (reading != null && settings.get(PANEL)) {
            show(MinionCards.next(reading, requirement,
                    requirement == null ? 0 : upgrades().held(requirement.itemId()), price, purse,
                    requirement != null || reading.tier() >= 12 ? Optional.empty()
                            : upgrades().upgrade(reading.name(), reading.tier() + 1), names));
        }
        if (page == null || page.icons().isEmpty()) {
            slotCost.clear();
            return;
        }
        var data = crafted();
        var next = MinionCards.open(data);
        var plans = upgrades();
        int total = next.size();
        next.entrySet().removeIf(e -> access.locked(CraftAccess.key(e.getKey(), e.getValue())));
        var slot = data.nextSlot().map(s -> plans.path(next, s.remaining()));
        if (data.complete() && slot.filter(MinionUpgrades.Path::complete).isPresent()) slotCost.set(slot.get().coins());
        else slotCost.clear();
        if (settings.get(CHEAPEST)) {
            var all = new ArrayList<MinionUpgrades.Upgrade>();
            next.forEach((name, tier) -> plans.upgrade(name, tier).ifPresent(all::add));
            int rows = settings.get(ROWS).intValue();
            show(MinionCards.overview(data, all.stream().sorted(MinionUpgrades.CHEAPEST).limit(rows).toList(),
                    slot, next.size() - all.size(), total - next.size(), access));
        }
        hover = panels.addHover(owner, (view, item, shift) -> {
            if (!view.equals(menu) || !matches(item)) return Element.EMPTY;
            return cards.computeIfAbsent(2 * item.slot() + (shift ? 1 : 0), ignored -> hover(item, shift));
        });
    }

    private Element hover(MenuItem item, boolean details) {
        var icon = book.crafted().icons().getOrDefault(item.name(), page.icons().get(item.slot()));
        int tier = icon.next().orElse(0);
        return MinionCards.hover(icon, tier == 0 ? Optional.empty() : upgrades().upgrade(icon.name(), tier),
                values.get(SkyblockValues.PURSE).orElse(Long.MAX_VALUE), names, details, access);
    }

    private void show(Element element) {
        if (element != Element.EMPTY) panel = panels.add(owner, contents ->
                contents.menu().filter(menu::equals).isPresent() ? element : Element.EMPTY);
    }

    private boolean home() {
        return Islands.own(values, "private_island");
    }

    private void visibility() {
        visible.set(settings.get(HUD) && home());
    }

    private void update(MinionStatus next) {
        status = next;
        var problems = next == null ? List.<MinionStatus.Entry>of() : next.attention(settings.get(OK));
        if (next == null) {
            placed.clear();
            slots.clear();
            attention.clear();
            card.clear();
        } else {
            placed.set(next.placed());
            slots.set(next.slots());
            attention.set(problems.stream().mapToLong(MinionStatus.Entry::count).sum());
            islandCard();
        }
        visibility();
        // The tab list arrives before the profile id: what was reported on this profile is not known yet.
        if (next != null && book.pending()) return;
        long now = clock.millis();
        left.values().removeIf(time -> now - time >= 30000);
        var current = new HashSet<String>();
        for (var entry : problems) {
            String key = entry.label();
            if (!current.add(key)) continue;
            boolean news = told.add(key);
            if (!news || active.contains(key) || left.containsKey(key)) continue;
            triggers.fire(STATUS_EVENT, Map.of("minion", entry.name(), "tier", (long) entry.tier(), "status", entry.status()));
            if (settings.get(STATUS_ALERT)) {
                alerts.asked(key + " · " + MinionCards.words(entry.status()), 3);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
            }
        }
        for (String key : active) if (!current.contains(key)) left.put(key, now);
        if (next != null) told.removeIf(key -> {
            if (current.contains(key)) return false;
            left.putIfAbsent(key, now);
            return true;
        });
        active = current;
    }

    private void islandCard() {
        if (status != null) card.set(MinionCards.island(status, status.attention(settings.get(OK)),
                hoppers == null ? 0 : hoppers.coins()));
    }

    static HudWidget widget() {
        var example = new MinionStatus.Entry("Snow Minion", 11, 1, "BLOCKED");
        return HudWidget.builder("items.minion_helper").hiddenByDefault().name("Minions")
                .placement(Placement.below(Id.of("items.sack_contents"), 4))
                .show(Show.WHEN_ACTIVE).activity(PLACED, SLOTS, ATTENTION)
                .happening(v -> v.get(InfernoMinion.RECENT).orElse(false)
                        || v.get(VISIBLE).orElse(false) && v.get(ATTENTION).orElse(0L) > 0)
                .content(v -> {
                    if (v.get(InfernoMinion.RECENT).orElse(false)) {
                        return v.get(InfernoMinion.CARD).orElse(Element.EMPTY);
                    }
                    if (!v.get(VISIBLE).orElse(false)) return Element.EMPTY;
                    return v.get(CARD).orElseGet(() -> v.get(HudWidget.EXPANDED).orElse(false)
                            ? Ui.card("Minions", Ui.hint("Turn on Minions in /tab to see them here")) : Element.EMPTY);
                })
                .preview(VISIBLE, true).preview(PLACED, 20L).preview(SLOTS, 25L).preview(ATTENTION, 1L)
                .preview(CARD, MinionCards.island(new MinionStatus(20, 25, List.of(example)), List.of(example), 1_900_000))
                .build();
    }
}
