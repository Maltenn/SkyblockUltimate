package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.garden.PlotCostTable.Group;
import io.github.maltenn.skyblockultimate.features.garden.PlotSheet.Cost;
import io.github.maltenn.skyblockultimate.features.garden.PlotSheet.Entry;
import io.github.maltenn.skyblockultimate.features.garden.PlotSheet.Status;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Supplier;

@RegisterFeature(id = "garden.plot_cost", islands = {"garden"}, ownOnly = true)
public final class PlotCosts implements Feature, Tooltips.ShiftProvider {
    private static final String PREFIX = "garden.plot_cost.";
    public static final Setting<String> PRICE_SOURCE = Setting.choice(PREFIX + "price_source", "buy", "buy", "order");
    public static final Setting<Boolean> COMPARE = Setting.toggle(PREFIX + "compare_composter", true).more();
    public static final Setting<Boolean> HOVER = Setting.toggle(PREFIX + "hover", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(PREFIX + "tooltip", true);
    public static final Setting<String> SLOT_TEXT = Setting.choice(PREFIX + "slot_text", "coins", "coins", "compost", "off");
    public static final Setting<Boolean> TINT = Setting.toggle(PREFIX + "tint", true);
    public static final Setting<String> COLOR_LEVEL = Setting.color(PREFIX + "color_level", "80FFAC42").onlyIf(TINT);
    public static final Setting<String> COLOR_COMPOST = Setting.color(PREFIX + "color_compost", "805397FF").onlyIf(TINT);
    public static final Setting<String> COLOR_READY = Setting.color(PREFIX + "color_ready", "8056DF94").onlyIf(TINT);

    static final ValueKey<Long> LOCKED = ValueKey.of("garden.plots_locked", Long.class);
    static final ValueKey<Long> NEXT_COMPOST = ValueKey.of("garden.plot_next_compost", Long.class);
    static final ValueKey<Double> NEXT_COST = ValueKey.of("garden.plot_next_cost", Double.class);
    static final ValueKey<String> NEXT_GROUP = ValueKey.of("garden.plot_next_group", String.class);
    static final ValueKey<Long> LEFT_COMPOST = ValueKey.of("garden.plots_left_compost", Long.class);
    static final ValueKey<Double> LEFT_COST = ValueKey.of("garden.plots_left_cost", Double.class);
    static final ValueKey<Boolean> READY = ValueKey.of("garden.plot_ready", Boolean.class);
    static final ValueKey<Boolean> ESTIMATED = ValueKey.of("garden.plots_estimated", Boolean.class);
    private static final Id UNLOCK = Id.of("garden.plot_unlocked");

    private ValuePublisher<Long> locked, nextCompost, leftCompost;
    private ValuePublisher<Double> nextCost, leftCost;
    private ValuePublisher<String> nextGroup;
    private ValuePublisher<Boolean> ready, estimated;
    private Id owner;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private Triggers triggers;
    private Prices prices;
    private MenuPanels panels;
    private SlotOverlays overlays;
    private final List<Subscription> views = new ArrayList<>();
    private Map<List<String>, Supplier<PlotCostCards.Tips>> tips = Map.of();
    /** Lines already made from {@link #tips}: a tooltip asks for them every frame. */
    private final Map<List<String>, PlotCostCards.Tips> madeTips = new HashMap<>();
    private PlotSheet sheet;
    private Menu open;

    @Override
    public void activate(FeatureContext ctx) {
        owner = ctx.featureId();
        settings = ctx.service(Settings.class);
        tracker = ctx.service(Trackers.class).tracker(owner);
        triggers = ctx.service(Triggers.class);
        prices = ctx.service(Prices.class);
        panels = ctx.service(MenuPanels.class);
        overlays = ctx.service(SlotOverlays.class);
        values = ctx.service(Values.class);
        locked = ctx.own(values.publish(LOCKED));
        nextCompost = ctx.own(values.publish(NEXT_COMPOST));
        nextCost = ctx.own(values.publish(NEXT_COST));
        nextGroup = ctx.own(values.publish(NEXT_GROUP));
        leftCompost = ctx.own(values.publish(LEFT_COMPOST));
        leftCost = ctx.own(values.publish(LEFT_COST));
        ready = ctx.own(values.publish(READY));
        estimated = ctx.own(values.publish(ESTIMATED));
        ctx.own(this::closeViews);
        ctx.own(ctx.service(Tooltips.class).addWithShift(owner, this));
        for (Setting<?> setting : List.of(PRICE_SOURCE, COMPARE, HOVER, PANEL, TOOLTIP, SLOT_TEXT,
                TINT, COLOR_LEVEL, COLOR_COMPOST, COLOR_READY)) {
            settings.get(setting);
            ctx.own(settings.onChange(setting, ignored -> refresh()));
        }
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        ctx.own(values.observe(ComposterCost.COST_PER_COMPOST, ignored -> refresh()));
        ctx.on(PricesUpdated.class, ignored -> refresh());
        ctx.on(MenuChanged.class, event -> menu(event.menu()));
        load();
        menu(ctx.service(SkyblockState.class).menu());
    }

    private void load() {
        open = null;
        sheet = null;
        var saved = new HashMap<String, Entry>();
        for (var cell : PlotGrid.cells()) {
            String n = PlotGrid.number(cell).orElseThrow();
            Status status;
            try {
                status = Status.valueOf(tracker.label("state_" + n).orElse(""));
            } catch (IllegalArgumentException missing) {
                break;
            }
            var cost = tracker.label("cost_" + n).flatMap(Cost::parse);
            saved.put(n, new Entry(cell, n, n, status, PlotCostTable.group(n), cost, OptionalInt.empty(), false));
        }
        if (saved.size() == 24) sheet = new PlotSheet(saved);
        refresh();
    }

    private void menu(Optional<Menu> menu) {
        open = null;
        closeViews();
        // The title arrives before the icons. Never count missing slots as purchases.
        var read = menu.flatMap(PlotSheet::read);
        if (read.isEmpty() || read.get().entries().size() != 24) return;
        open = menu.orElseThrow();
        var previous = sheet;
        sheet = read.get();
        for (Entry entry : sheet.entries().values()) {
            String n = entry.number();
            tracker.setLabel("state_" + n, entry.status().name());
            entry.cost().ifPresentOrElse(c -> tracker.setLabel("cost_" + n, c.item() + " x" + c.amount()),
                    () -> tracker.removeLabel("cost_" + n));
        }
        refresh();
        if (previous != null) unlocks(previous);
    }

    private void unlocks(PlotSheet previous) {
        var purchases = new EnumMap<Group, Integer>(Group.class);
        boolean changed = !previous.mismatches().isEmpty();
        for (var cell : PlotGrid.cells()) {
            String n = PlotGrid.number(cell).orElseThrow();
            Entry entry = sheet.entries().get(n);
            if (entry.locked() || !previous.entries().get(n).locked()) continue;
            Group group = entry.group();
            int index = previous.owned(group) + purchases.merge(group, 1, Integer::sum) - 1;
            triggers.fire(UNLOCK, Map.of("plot", Long.parseLong(n), "name", entry.name(), "group", group.id(),
                    "compost", (long) PlotCostTable.nextCost(group, index), "estimated", changed));
        }
    }

    private void refresh() {
        closeViews();
        if (sheet == null) {
            for (var publisher : List.of(locked, nextCompost, nextCost, nextGroup, leftCompost, leftCost, ready, estimated)) {
                publisher.clear();
            }
            return;
        }
        var own = settings.get(COMPARE) ? values.get(ComposterCost.COST_PER_COMPOST).stream()
                .mapToDouble(Double::doubleValue).findFirst() : OptionalDouble.empty();
        var pricing = PlotPricing.read(prices, settings.get(PRICE_SOURCE), own);
        var plan = pricing.plan(sheet);
        var pending = sheet.locked();
        locked.set((long) pending.size());
        ready.set(pending.stream().anyMatch(e -> e.status() == Status.READY));
        estimated.set(plan.estimated());
        plan.remaining().ifPresentOrElse(leftCompost::set, leftCompost::clear);
        plan.coins().ifPresentOrElse(leftCost::set, leftCost::clear);
        plan.next().ifPresentOrElse(next -> {
            nextCompost.set(next.compost());
            nextGroup.set(next.group().id());
            next.coins().ifPresentOrElse(nextCost::set, nextCost::clear);
        }, () -> {
            nextCompost.clear();
            nextGroup.clear();
            nextCost.clear();
        });
        if (open != null) show(new PlotCostCards(sheet, pricing, settings), plan, pending);
    }

    private void closeViews() {
        views.forEach(Subscription::close);
        views.clear();
        tips = Map.of();
        madeTips.clear();
    }

    private void show(PlotCostCards cards, PlotPricing.Plan plan, List<Entry> pending) {
        if (settings.get(PANEL)) {
            Element panel = cards.panel(plan);
            views.add(panels.add(owner, contents -> open.equals(contents.menu().orElse(null)) ? panel : Element.EMPTY));
        }
        var hover = new HashMap<Integer, Entry>();
        var marks = new HashMap<Integer, Optional<SlotDecoration>>();
        var lines = new HashMap<List<String>, Supplier<PlotCostCards.Tips>>();
        for (Entry entry : pending) {
            int slot = entry.slot();
            if (settings.get(HOVER)) hover.put(slot, entry);
            var mark = cards.mark(entry);
            if (mark.isPresent()) marks.put(slot, mark);
            if (settings.get(TOOLTIP)) entry.cost().ifPresent(cost ->
                    lines.put(open.item(slot).orElseThrow().lore(), () -> cards.tips(cost)));
        }
        tips = Map.copyOf(lines);
        madeTips.clear();
        if (!hover.isEmpty()) {
            // A card is made when its plot is hovered. New prices, settings or contents replace the whole view.
            var made = new HashMap<Integer, Element>();
            views.add(panels.addHover(owner, (menu, item, shift) -> menu.equals(open) && hover.containsKey(item.slot())
                    ? made.computeIfAbsent(item.slot(), slot -> cards.hover(hover.get(slot))) : Element.EMPTY));
        }
        if (!marks.isEmpty()) {
            var bySlot = Map.copyOf(marks);
            views.add(overlays.addMenuSlots(owner, (item, menu) -> menu.equals(open)
                    ? bySlot.getOrDefault(item.slot(), Optional.empty()) : Optional.empty()));
        }
    }

    @Override public List<TooltipLine> lines(SkyblockItem item, boolean shift) { return List.of(); }

    @Override public List<TooltipLine> iconLines(List<String> lore, boolean shift) {
        var tip = open == null ? null : tips.get(lore);
        if (tip == null) return List.of();
        var made = madeTips.computeIfAbsent(lore, ignored -> tip.get());
        return shift ? made.shift() : made.normal();
    }
}
