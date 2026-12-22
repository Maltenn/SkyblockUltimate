package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

@RegisterFeature(id = "items.minion_helper")
public final class MinionHelper implements Feature {
    private static final String PREFIX = "items.minion_helper.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> CRAFTED_LABELS = Setting.toggle(PREFIX + "crafted_labels", true);
    public static final Setting<Boolean> CHEAPEST = Setting.toggle(PREFIX + "cheapest", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "cheapest_rows", 5, 1, 12);
    public static final Setting<String> PRICE = Setting.choice(PREFIX + "price", "insta_buy", "insta_buy", "buy_order", "bin");
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> STATUS_ALERT = Setting.toggle(PREFIX + "status_alert", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<String> OK = Setting.text(PREFIX + "ok_statuses", "ACTIVE");

    static final ValueKey<Double> COST = ValueKey.of("items.minion_next_cost", Double.class);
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
    private InstantSource clock;
    private Triggers triggers;
    private Alerts alerts;
    private Prices prices;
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
    private final Map<Integer, Element> cards = new HashMap<>();
    private final Set<String> announced = new HashSet<>();
    private MinionStatus status;
    private Set<String> active = Set.of();
    private final Map<String, Long> left = new HashMap<>();

    @Override
    public void activate(FeatureContext context) {
        owner = context.featureId();
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(owner);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        prices = context.service(Prices.class);
        panels = context.service(MenuPanels.class);
        overlays = context.service(SlotOverlays.class);
        cost = context.own(values.publish(COST));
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
        for (Setting<?> s : List.of(PANEL, CRAFTED_LABELS, CHEAPEST, ROWS, PRICE, HUD, STATUS_ALERT, SOUND, OK)) {
            settings.get(s);
        }
        for (Setting<?> s : List.of(PANEL, CHEAPEST, ROWS, PRICE)) {
            context.own(settings.onChange(s, ignored -> refresh()));
        }
        context.own(settings.onChange(CRAFTED_LABELS, ignored -> renewLabels()));
        context.own(settings.onChange(HUD, ignored -> visibility()));
        context.own(settings.onChange(OK, ignored -> update(status)));
        context.on(MenuChanged.class, e -> {
            var next = e.menu().filter(m -> m.type().equals("minion") || m.type().equals("crafted_minions"));
            if (menu != null || next.isPresent()) read(next.orElse(null));
        });
        context.on(PricesUpdated.class, ignored -> refresh());
        context.own(values.observe(SkyblockValues.PURSE, ignored -> {
            if (reading != null) refresh();
        }));
        context.on(ProfileChanged.class, e -> {
            if (e.previous().isPresent()) reset(false);
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isPresent() && book != null && book.pending()) {
                book = book.attach(tracker);
                progress();
                renewLabels();
                refresh();
            } else {
                reset(id.isPresent());
            }
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            if (home()) visibility();
            else update(null);
        }));
        var entries = new TextMemo<>(MinionStatus::entry);
        context.on(TabWidgetChanged.class, e -> {
            if (e.name().equals("Minions") && home()) update(e.widget().flatMap(widget -> MinionStatus.read(widget, entries)).orElse(null));
        });
        reset(values.get(SkyblockValues.PROFILE_ID).isPresent());
        var state = context.service(SkyblockState.class);
        state.menu().filter(m -> m.type().equals("minion") || m.type().equals("crafted_minions")).ifPresent(this::read);
        if (home()) state.tabList().widget("Minions").flatMap(widget -> MinionStatus.read(widget, entries)).ifPresent(this::update);
    }

    private void reset(boolean identified) {
        book = new MinionBook(identified ? tracker : null);
        announced.clear();
        update(null);
        left.clear();
        read(null);
        progress();
    }

    private void progress() {
        var data = book.crafted();
        if (data.icons().isEmpty()) {
            unique.clear();
            toSlot.clear();
            return;
        }
        int count = data.uniqueCrafts();
        unique.set((long) count);
        CraftedMinions.nextSlot(count).ifPresentOrElse(s -> toSlot.set((long) s.remaining()), toSlot::clear);
    }

    private void read(Menu current) {
        menu = current;
        page = null;
        reading = null;
        var previous = requirement;
        requirement = null;
        if (menu != null && menu.type().equals("crafted_minions")) {
            page = CraftedMinions.read(menu);
            book.merge(page);
            progress();
        } else if (menu != null && menu.type().equals("minion")) {
            reading = MinionMenuReading.read(menu).orElse(null);
            if (reading != null && reading.tier() < 12 && (reading.need().isPresent() || reading.ready())) {
                var need = reading.need().orElse(new MinionMenuReading.Need("", 0));
                String id = need.amount() == 0 ? "" : prices.idForName(need.item()).orElse("");
                // Changes to the storage slots alone do not refresh the saved timestamp.
                long seen = previous == null ? clock.millis() : previous.seenAtMillis();
                requirement = new Requirement(reading.name(), reading.tier() + 1, id, need.item(), need.amount(), seen);
                if (!requirement.equals(previous)) {
                    requirement = new Requirement(reading.name(), reading.tier() + 1, id, need.item(), need.amount(), clock.millis());
                    book.learn(requirement);
                }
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

    private void refresh() {
        if (panel != null) panel.close();
        if (hover != null) hover.close();
        panel = hover = null;
        cards.clear();
        String source = settings.get(PRICE);
        var price = requirement == null ? OptionalDouble.empty() : requirement.cost(prices, source);
        if (price.isPresent()) cost.set(price.getAsDouble());
        else cost.clear();
        if (requirement == null) ready.clear();
        else ready.set(reading.ready());
        if (reading != null && settings.get(PANEL)) {
            show(MinionCards.next(reading, requirement, price, values.get(SkyblockValues.PURSE).orElse(Long.MAX_VALUE)));
        }
        if (page == null || page.icons().isEmpty()) return;
        if (settings.get(CHEAPEST)) show(MinionCards.overview(book, prices, source, settings.get(ROWS).intValue()));
        var learned = book.learned();
        page.icons().forEach((slot, icon) -> {
            var r = learned.get(icon.name());
            cards.put(slot, MinionCards.hover(book.crafted().icons().getOrDefault(icon.name(), icon), r,
                    r == null ? OptionalDouble.empty() : r.cost(prices, source), clock.millis()));
        });
        hover = panels.addHover(owner, (view, item, shift) -> view.equals(menu) && matches(item)
                ? cards.getOrDefault(item.slot(), Element.EMPTY) : Element.EMPTY);
    }

    private void show(Element element) {
        if (element != Element.EMPTY) panel = panels.add(owner, contents ->
                contents.menu().filter(menu::equals).isPresent() ? element : Element.EMPTY);
    }

    private boolean home() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).filter("private_island"::equals).isPresent();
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
            card.set(MinionCards.island(next, problems));
        }
        visibility();
        long now = clock.millis();
        left.values().removeIf(time -> now - time >= 30000);
        var current = new HashSet<String>();
        for (var entry : problems) {
            String key = entry.label();
            if (!current.add(key) || active.contains(key) || left.containsKey(key)) continue;
            triggers.fire(STATUS_EVENT, Map.of("minion", entry.name(), "tier", (long) entry.tier(), "status", entry.status()));
            if (settings.get(STATUS_ALERT)) {
                alerts.line(key + ": " + entry.status(), 3);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
            }
        }
        for (String key : active) if (!current.contains(key)) left.put(key, now);
        active = current;
    }

    static HudWidget widget() {
        var example = new MinionStatus.Entry("Snow Minion", 11, 1, "BLOCKED");
        return HudWidget.builder("items.minion_helper").name("Minions")
                .placement(Placement.below(Id.of("items.sack_contents"), 4))
                .show(Show.ALWAYS).activity(PLACED, SLOTS, ATTENTION)
                .happening(v -> v.get(InfernoMinion.RECENT).orElse(false))
                .content(v -> {
                    if (v.get(InfernoMinion.RECENT).orElse(false)) {
                        return v.get(InfernoMinion.CARD).orElse(Element.EMPTY);
                    }
                    if (!v.get(VISIBLE).orElse(false)) return Element.EMPTY;
                    return v.get(CARD).orElseGet(() -> v.get(HudWidget.EXPANDED).orElse(false)
                            ? Ui.card("Minions", Ui.hint("Tab list Minions widget not shown")) : Element.EMPTY);
                })
                .preview(VISIBLE, true).preview(PLACED, 20L).preview(SLOTS, 25L).preview(ATTENTION, 1L)
                .preview(CARD, MinionCards.island(new MinionStatus(20, 25, List.of(example)), List.of(example)))
                .build();
    }
}
