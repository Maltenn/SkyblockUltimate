package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;

@RegisterFeature(id = "garden.composter_upgrade", islands = {"garden"}, ownOnly = true)
public final class ComposterUpgrade implements Feature, Tooltips.ShiftProvider {
    private static final ComposterInputs INPUTS = ComposterInputs.load();
    private static final String PREFIX = "garden.composter_upgrade.";
    public static final Setting<Long> REFILL_HOURS = Setting.wholeNumber(PREFIX + "refill_hours", 0, 0, 168).more();
    public static final Setting<Boolean> COUNT_BRASS = Setting.toggle(PREFIX + "count_brass", true).more();
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> HOVER = Setting.toggle(PREFIX + "hover", true).more();
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(PREFIX + "tooltip", true);
    public static final Setting<Boolean> SLOT_TEXT = Setting.toggle(PREFIX + "slot_text", true);
    public static final Setting<Boolean> TINT = Setting.toggle(PREFIX + "tint", true);

    static final ValueKey<String> NEXT = ValueKey.of("garden.composter_upgrade_next", String.class);
    static final ValueKey<Long> LEVEL = ValueKey.of("garden.composter_upgrade_level", Long.class);
    static final ValueKey<Double> COST = ValueKey.of("garden.composter_upgrade_cost", Double.class);
    static final ValueKey<Long> BRASS = ValueKey.of("garden.composter_upgrade_brass", Long.class);
    static final ValueKey<Double> GAIN = ValueKey.of("garden.composter_upgrade_gain", Double.class);
    static final ValueKey<Long> PAYBACK = ValueKey.of("garden.composter_upgrade_payback", Long.class);
    private static final Id PURCHASE = Id.of("garden.composter_upgraded");

    private ValuePublisher<String> next;
    private ValuePublisher<Long> level, brass, payback;
    private ValuePublisher<Double> cost, gain;
    private Values values;
    private Settings settings;
    private Triggers triggers;
    private Prices prices;
    private MenuPanels panels;
    private SlotOverlays overlays;
    private Id owner;
    private ComposterUpgradeStore store;
    private ComposterUpgradeSheet sheet;
    private ComposterUpgradeSheet live;
    private boolean identified;
    private boolean purchaseBaseline;
    private ComposterPayback plan;
    private Menu open;
    private final Owned owned = new Owned();
    private final List<Subscription> views = new ArrayList<>();
    private final Map<List<String>, ComposterUpgradeCards.Tips> tips = new HashMap<>();
    private final Map<List<String>, ComposterUpgradeCards.Tips> exact = new IdentityHashMap<>();

    @Override public void activate(FeatureContext ctx) {
        owner = ctx.featureId();
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        prices = ctx.service(Prices.class);
        triggers = ctx.service(Triggers.class);
        panels = ctx.service(MenuPanels.class);
        overlays = ctx.service(SlotOverlays.class);
        var tracker = ctx.service(Trackers.class).tracker(owner);
        store = new ComposterUpgradeStore(new ComposterUpgradeStore.Store() {
            public Optional<String> label(String key) { return tracker.label(key); }
            public void setLabel(String key, String value) { tracker.setLabel(key, value); }
        });
        next = ctx.own(values.publish(NEXT));
        level = ctx.own(values.publish(LEVEL));
        cost = ctx.own(values.publish(COST));
        brass = ctx.own(values.publish(BRASS));
        gain = ctx.own(values.publish(GAIN));
        payback = ctx.own(values.publish(PAYBACK));
        ctx.own(ctx.service(Hud.class).add(HudWidget.builder("garden.composter_upgrade")
                .name("Composter upgrade").hiddenByDefault().placement(Placement.below(Id.of("garden.hud"), 4))
                .show(Show.WHEN_ACTIVE).activity(NEXT).content(ComposterUpgradeCards::hud)
                .preview(NEXT, "Composter Speed").preview(LEVEL, 5L).preview(PAYBACK, 360000L)
                .preview(COST, 480000d).preview(BRASS, 1400L).preview(SkyblockValues.BRASS, 260L).build()));
        ctx.own(this::closeViews);
        ctx.own(ctx.service(Tooltips.class).addWithShift(owner, this));
        for (Setting<?> setting : List.of(REFILL_HOURS, COUNT_BRASS, ComposterCost.INPUT, ComposterCost.OUTPUT)) {
            settings.get(setting);
            ctx.own(settings.onChange(setting, ignored -> refresh()));
        }
        for (var setting : List.of(PANEL, HOVER, TOOLTIP, SLOT_TEXT, TINT)) {
            settings.get(setting);
            ctx.own(settings.onChange(setting, ignored -> show()));
        }
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        ctx.own(values.observe(SkyblockValues.BRASS, ignored -> show()));
        owned.take(values.get(SackStock.STOCK).orElse(null));
        ctx.own(values.observe(SackStock.STOCK, stock -> {
            owned.take(stock.orElse(null));
            if (open != null) show();
        }));
        ctx.on(InventorySnapshot.class, event -> {
            if (owned.take(event) && open != null) show();
        });
        ctx.on(PricesUpdated.class, ignored -> refresh());
        ctx.own(values.observe(BazaarTax.PERCENT, ignored -> refresh()));
        ctx.on(MenuChanged.class, event -> menu(event.menu()));
        load();
        menu(ctx.service(SkyblockState.class).menu());
    }

    private void load() {
        boolean known = values.get(SkyblockValues.PROFILE_ID).isPresent();
        // A profile identifier can arrive after the icons. Keep only observations
        // made since the last profile was detached, never the previous profile's plan.
        if (!identified && known && sheet != null) {
            store.save(sheet);
            sheet = sheet.merge(store.load());
        } else {
            open = null;
            live = null;
            sheet = known ? store.load() : new ComposterUpgradeSheet(Map.of());
        }
        identified = known;
        purchaseBaseline = false;
        refresh();
    }

    private void menu(Optional<Menu> menu) {
        var current = menu.filter(m -> m.type().equals("composter_upgrades")).orElse(null);
        if (Objects.equals(current, open)) return;
        var previous = purchaseBaseline ? plan : null;
        var priorButtons = live;
        open = current;
        if (open == null || open.items().isEmpty()) {
            open = null;
            live = null;
            purchaseBaseline = false;
            closeViews();
            return;
        }
        var read = ComposterUpgradeSheet.read(open);
        live = read;
        purchaseBaseline = identified;
        if (identified) store.save(read);
        sheet = read.merge(sheet);
        refresh();
        // Saved tiers may price the plan, but only consecutive live buttons prove a purchase.
        if (previous == null || !identified) return;
        for (var old : previous.ranked()) {
            var now = read.entries().get(old.upgrade());
            if (now == null || !priorButtons.entries().containsKey(old.upgrade())
                    || old.entry().cost().isEmpty() || old.entry().level() + 1 != now.level()) continue;
            boolean priced = old.total().isPresent() && !old.withoutBrass();
            triggers.fire(PURCHASE, Map.of("name", old.upgrade().title, "level", (long) now.level(),
                    "cost", priced ? old.total().orElseThrow() : 0d, "brass", old.brass(), "priced", priced));
        }
    }

    private void refresh() {
        boolean order = settings.get(ComposterCost.INPUT).equals("order");
        var fees = VisitorQuote.Fees.of(values);
        var quote = ComposterQuote.read(INPUTS, prices, order, settings.get(ComposterCost.OUTPUT).equals("order"),
                fees.tax() / 10_000.0);
        plan = ComposterPayback.calculate(sheet, prices, quote, order, settings.get(COUNT_BRASS),
                settings.get(REFILL_HOURS), fees);
        plan.best().ifPresentOrElse(r -> {
            level.set(r.entry().level() + 1L);
            cost.set(r.total().orElseThrow());
            brass.set(r.brass());
            gain.set(r.gain());
            payback.set(r.seconds());
            next.set(r.upgrade().title);
        }, () -> {
            for (var publisher : List.of(next, level, cost, brass, gain, payback)) publisher.clear();
        });
        show();
    }

    private void closeViews() {
        views.forEach(Subscription::close);
        views.clear();
        tips.clear();
        exact.clear();
    }

    private void show() {
        closeViews();
        if (open == null || live.entries().isEmpty()) return;
        var cards = new ComposterUpgradeCards(plan, values.get(SkyblockValues.BRASS),
                name -> prices.idForName(name).map(owned::of).orElse(OptionalLong.empty()),
                id -> ComposterPayback.priceOf(prices, id, settings.get(ComposterCost.INPUT).equals("order")));
        if (settings.get(PANEL)) {
            var panel = cards.panel();
            views.add(panels.add(owner, contents -> open.equals(contents.menu().orElse(null)) ? panel : Element.EMPTY));
        }
        var hover = new HashMap<Integer, Element>();
        var marks = new HashMap<Integer, Optional<SlotDecoration>>();
        for (var r : plan.ranked()) {
            var entry = r.entry();
            int slot = entry.slot();
            if (!live.entries().containsKey(r.upgrade())) continue;
            if (settings.get(HOVER)) hover.put(slot, cards.hover(r));
            var mark = cards.mark(r, settings.get(SLOT_TEXT), settings.get(TINT));
            if (mark.isPresent()) marks.put(slot, mark);
            if (settings.get(TOOLTIP) && !entry.lore().isEmpty()) {
                var lines = entry.maxed() ? NO_TIP : cards.tips(r);
                exact.put(entry.lore(), lines);
                // A tooltip may provide only a copy of the lore, without the slot.
                tips.merge(entry.lore(), lines, (a, b) -> a.equals(b) ? a : NO_TIP);
            }
        }
        if (!hover.isEmpty()) views.add(panels.addHover(owner, (menu, item, shift) -> menu.equals(open)
                ? hover.getOrDefault(item.slot(), Element.EMPTY) : Element.EMPTY));
        if (!marks.isEmpty()) views.add(overlays.addMenuSlots(owner, (item, menu) -> menu.equals(open)
                ? marks.getOrDefault(item.slot(), Optional.empty()) : Optional.empty()));
    }

    private static final ComposterUpgradeCards.Tips NO_TIP = new ComposterUpgradeCards.Tips(List.of(), List.of());

    @Override public List<TooltipLine> lines(SkyblockItem item, boolean shift) { return List.of(); }

    @Override public List<TooltipLine> iconLines(List<String> lore, boolean shift) {
        var lines = exact.get(lore);
        if (lines == null) lines = tips.get(lore);
        return lines == null ? List.of() : shift ? lines.shift() : lines.normal();
    }
}
