package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;

/**
 * Display only. Reads custom data for Anvil slots 29/33/13. EnchantTable predicts
 * the outcome unless the game supplies enchantments on its preview.
 */
@RegisterFeature(id = "items.anvil")
public final class AnvilHelper implements Feature {
    private static final int GREEN = 0x8056DF94, AMBER = 0x80FFAC42;
    public static final Setting<Boolean> TINT = Setting.toggle("items.anvil.tint", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("items.anvil.tooltip", true);
    public static final Setting<Boolean> PANEL = Setting.toggle("items.anvil.panel", true);
    public static final Setting<Boolean> VALUE = Setting.toggle("items.anvil.value", true);

    static final ValueKey<String> LEFT = ValueKey.of("items.anvil_left", String.class);
    static final ValueKey<String> RIGHT = ValueKey.of("items.anvil_right", String.class);
    static final ValueKey<String> RESULT = ValueKey.of("items.anvil_result", String.class);
    static final ValueKey<Boolean> USEFUL = ValueKey.of("items.anvil_useful", Boolean.class);
    static final ValueKey<Boolean> WARNING = ValueKey.of("items.anvil_warning", Boolean.class);
    static final ValueKey<Long> COST = ValueKey.of("items.anvil_cost_levels", Long.class);
    static final ValueKey<Long> CHANGE = ValueKey.of("items.anvil_value_change", Long.class);
    static final ValueKey<Boolean> PREVIEW = ValueKey.of("items.anvil_preview", Boolean.class);

    private record Key(String id, Map<String, Integer> enchantments, Optional<String> uuid) {
        Key(SkyblockItem item) { this(item.id(), item.enchantments(), item.uuid()); }
    }
    private record Pair(Key left, Key right) {}
    private record Hint(Optional<SlotDecoration> mark, List<TooltipLine> lines) {
        static final Hint NONE = new Hint(Optional.empty(), List.of());
    }

    private final Set<Pair> ready = new HashSet<>();
    private final Set<Pair> wasted = new HashSet<>();
    private final Map<Key, Hint> hints = new HashMap<>();
    private Settings settings;
    private EnchantPrices prices;
    private Triggers triggers;
    private ValuePublisher<String> left, right, result;
    private ValuePublisher<Boolean> useful, warning, preview;
    private ValuePublisher<Long> cost, change;
    private AnvilSlots.Reading reading;
    private Element panel = Element.EMPTY;
    private Subscription panels;
    private boolean oneSide, tint, tooltip;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = new EnchantPrices(context.service(Prices.class));
        prices.refresh();
        triggers = context.service(Triggers.class);
        var values = context.service(Values.class);
        left = context.own(values.publish(LEFT));
        right = context.own(values.publish(RIGHT));
        result = context.own(values.publish(RESULT));
        useful = context.own(values.publish(USEFUL));
        warning = context.own(values.publish(WARNING));
        preview = context.own(values.publish(PREVIEW));
        cost = context.own(values.publish(COST));
        change = context.own(values.publish(CHANGE));

        registerPanel(context);
        context.own((Subscription) () -> panels.close());
        for (var setting : List.of(TINT, TOOLTIP, PANEL, VALUE)) {
            context.own(settings.onChange(setting, ignored -> refresh(context)));
        }
        context.on(PricesUpdated.class, event -> {
            if (event.source() != PricesUpdated.Source.BAZAAR) return;
            prices.refresh();
            refresh(context);
        });
        context.on(MenuChanged.class, event -> {
            if (event.opened() || event.menu().filter(m -> m.type().equals("anvil")).isEmpty()) update(null);
        });
        context.own(context.service(SlotOverlays.class).addPlayerSlots(context.featureId(), (slot, item, surface) ->
                oneSide && tint && surface == SlotSurface.INVENTORY && item.isPresent()
                        ? hint(item.get()).mark() : Optional.empty()));
        context.own(context.service(Tooltips.class).add(context.featureId(),
                item -> oneSide && tooltip ? hint(item).lines() : List.of()));
    }

    private void registerPanel(FeatureContext context) {
        panels = context.service(MenuPanels.class).add(context.featureId(), contents -> {
            update(AnvilSlots.read(contents).orElse(null));
            return panel;
        });
    }

    private void refresh(FeatureContext context) {
        if (reading == null) return;
        rebuild();
        // Invalidate the cached drawing even when the two items have not changed.
        if (!oneSide) {
            panels.close();
            registerPanel(context);
        }
    }

    private void update(AnvilSlots.Reading next) {
        if (Objects.equals(reading, next)) return;
        reading = next;
        if (reading == null) {
            ready.clear();
            wasted.clear();
        }
        rebuild();
    }

    private void rebuild() {
        hints.clear();
        panel = Element.EMPTY;
        tint = settings.get(TINT);
        tooltip = settings.get(TOOLTIP);
        var a = reading == null ? Optional.<SkyblockItem>empty() : reading.left();
        var b = reading == null ? Optional.<SkyblockItem>empty() : reading.right();
        oneSide = a.isPresent() != b.isPresent();
        a.map(SkyblockItem::name).ifPresentOrElse(left::set, left::clear);
        b.map(SkyblockItem::name).ifPresentOrElse(right::set, right::clear);
        if (a.isEmpty() || b.isEmpty()) {
            for (var publisher : List.of(result, useful, warning, preview, cost, change)) publisher.clear();
            return;
        }
        var first = a.get();
        var second = b.get();
        var plan = reading.preview().filter(p -> !p.enchantments().isEmpty())
                .map(p -> AnvilPlan.fromPreview(first, second, p))
                .orElseGet(() -> AnvilPlan.plan(first, second, prices::top));
        var delta = value(first, second, plan);
        String text = plan.steps().isEmpty() ? "" : AnvilPlan.text(plan.steps().getFirst());
        result.set(text);
        useful.set(plan.useful());
        warning.set(plan.warning());
        preview.set(plan.fromPreview());
        reading.cost().ifPresentOrElse(cost::set, cost::clear);
        delta.ifPresentOrElse(change::set, change::clear);
        if (settings.get(PANEL)) panel = card(plan, delta);

        var pair = new Pair(new Key(first), new Key(second));
        if (ready.add(pair)) {
            triggers.fire(Id.of("items.anvil_ready"), Map.of("result", text, "useful", plan.useful(),
                    "warning", plan.warning(), "cost_levels", reading.cost().orElse(-1)));
        }
        plan.steps().stream().filter(AnvilPlan.Step::wasted).findFirst().ifPresent(step -> {
            if (wasted.add(pair)) triggers.fire(Id.of("items.anvil_wasted"),
                    Map.of("enchant", step.id(), "kind", step.kind().name().toLowerCase(Locale.ROOT)));
        });
    }

    private Hint hint(SkyblockItem item) {
        return hints.computeIfAbsent(new Key(item), ignored -> {
            var a = reading.left().orElse(item);
            var b = reading.right().orElse(item);
            var plan = AnvilPlan.plan(a, b, prices::top);
            // A replacement alone still changes the item and warrants an amber warning.
            var step = plan.steps().stream().filter(AnvilPlan.Step::useful).findFirst()
                    .or(() -> plan.steps().stream().filter(s -> s.kind() == AnvilPlan.Kind.REPLACES_ULTIMATE).findFirst());
            if (step.isEmpty()) return Hint.NONE;
            int color = plan.warning() ? AMBER : GREEN;
            boolean upgrade = AnvilSlots.book(a) && AnvilSlots.book(b)
                    && plan.steps().stream().anyMatch(s -> s.kind() == AnvilPlan.Kind.UPGRADE);
            var mark = upgrade ? new SlotDecoration(Optional.of("+1"), 0xFFFFFF, OptionalInt.of(color))
                    : SlotDecoration.highlight(color);
            var line = new TooltipLine("Anvil: " + AnvilPlan.text(step.get()),
                    plan.warning() ? TooltipLine.YELLOW : TooltipLine.GREEN);
            return new Hint(Optional.of(mark), List.of(line));
        });
    }

    private OptionalLong value(SkyblockItem a, SkyblockItem b, AnvilPlan.Plan plan) {
        if (!AnvilSlots.book(a) || !AnvilSlots.book(b) || a.enchantments().size() != 1
                || !a.enchantments().keySet().equals(b.enchantments().keySet()) || plan.steps().size() != 1) {
            return OptionalLong.empty();
        }
        var step = plan.steps().getFirst();
        if (step.result() <= 0 || step.left() == 0) return OptionalLong.empty();
        var x = prices.book(step.id(), step.left());
        var y = prices.book(step.id(), step.right());
        var z = prices.book(step.id(), step.result());
        if (x.isEmpty() || y.isEmpty() || z.isEmpty()) return OptionalLong.empty();
        return OptionalLong.of(Math.round(z.getAsDouble() - x.getAsDouble() - y.getAsDouble()));
    }

    private Element card(AnvilPlan.Plan plan, OptionalLong delta) {
        var rows = new ArrayList<Element>();
        boolean showValue = settings.get(VALUE) && delta.isPresent();
        int space = 6 - (reading.cost().isPresent() ? 1 : 0) - (showValue ? 1 : 0);
        int shown = Math.min(plan.steps().size(), space);
        if (shown < plan.steps().size()) shown--;
        for (var step : plan.steps().subList(0, shown)) {
            Tone tone = step.useful() ? Tone.SUCCESS : step.warning() ? Tone.WARNING : Tone.NEUTRAL;
            rows.add(Ui.value(AnvilPlan.text(step), tone));
        }
        reading.cost().ifPresent(n -> rows.add(Ui.line((reading.bookCost() ? "Book cost " : "Cost ") + n + " " + Plural.of(n, "level"))));
        if (showValue) {
            long amount = delta.orElseThrow();
            rows.add(Ui.line("Combining: " + (amount > 0 ? "+" : "") + Format.coins(amount) + " coins"));
        }
        if (shown < plan.steps().size()) rows.add(Ui.hint("+" + (plan.steps().size() - shown) + " more"));
        return Ui.card(Ui.header("Anvil", Ui.chip(plan.fromPreview() ? "Preview" : "Expected", Tone.NEUTRAL)), rows);
    }
}
