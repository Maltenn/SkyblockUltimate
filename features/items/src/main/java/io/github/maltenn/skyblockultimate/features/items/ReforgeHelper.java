package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.features.items.ReforgeTable.Reforge;
import java.util.*;

/** Ranks reforges for the hovered or menu item and counts Blacksmith rolls. Nothing is clicked or sent. */
@RegisterFeature(id = "items.reforge")
public final class ReforgeHelper implements Feature {
    private static final String PREFIX = "items.reforge.";
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(PREFIX + "tooltip", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> HIGHLIGHT = Setting.toggle(PREFIX + "highlight", true).more();
    public static final Setting<Boolean> STONES = Setting.toggle(PREFIX + "stones_at_blacksmith", true);
    public static final Setting<Boolean> WARN = Setting.toggle(PREFIX + "warn_stone_overwrite", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 3, 1, 8);
    public static final Setting<String> TARGET = Setting.text(PREFIX + "target", "");
    public static final Setting<String> FOCUS = Setting.choice(PREFIX + "focus", "auto", "auto", "damage",
            "strength", "crit_damage", "crit_chance", "health", "defense", "ehp", "intelligence",
            "speed", "ferocity", "attack_speed", "magic_find", "mining_speed", "mining_fortune",
            "farming_fortune", "foraging_fortune", "fishing_speed", "sea_creature_chance");

    static final ValueKey<String> ITEM = ValueKey.of("reforge.item", String.class);
    static final ValueKey<String> CURRENT = ValueKey.of("reforge.current", String.class);
    static final ValueKey<String> BEST = ValueKey.of("reforge.best", String.class);
    static final ValueKey<String> RESOLVED = ValueKey.of("reforge.focus", String.class);
    static final ValueKey<Double> GAIN = ValueKey.of("reforge.best_gain", Double.class);
    static final ValueKey<Double> COST = ValueKey.of("reforge.best_cost", Double.class);
    static final ValueKey<Long> ROLLS = ValueKey.of("reforge.rolls", Long.class);
    static final ValueKey<Double> SPENT = ValueKey.of("reforge.coins_spent", Double.class);
    static final ValueKey<Double> EXPECTED = ValueKey.of("reforge.rolls_expected", Double.class);
    /** From the Skill XP feature, once the menu, tab list or action bar told it. Unknown rules nothing out. */
    static final ValueKey<Long> MINING = ValueKey.of("skill.mining.level", Long.class);

    private static final List<ValueKey<SkyblockItem>> OWN = List.of(SkyblockValues.ARMOR_HELMET,
            SkyblockValues.ARMOR_CHESTPLATE, SkyblockValues.ARMOR_LEGGINGS, SkyblockValues.ARMOR_BOOTS,
            SkyblockValues.HELD_ITEM);

    private ValuePublisher<String> name, current, best, focus;
    private ValuePublisher<Double> gain, cost, spent, expected;
    private ValuePublisher<Long> rolls;
    private Settings settings;
    private Prices prices;
    private Triggers triggers;
    private Subscription panel;
    private OptionalLong mining = OptionalLong.empty();
    /** The player's own, read from what they wear and hold: Ancient and Withered write it into their stats. */
    private OptionalInt cata = OptionalInt.empty();
    /** Health and Defense as the action bar shows them, for a piece that is to keep the player alive. */
    private ReforgeAdvice.Body body = ReforgeAdvice.Body.UNKNOWN;
    private StoneSource source;
    private ReforgeMenu.Reading reading;
    /** The reforge clicked for one item, by the item's UUID. It wins over the setting. */
    private static final Kept<HashMap<String, String>> PICKS = new Kept<>(HashMap::new);
    private Map<String, String> picks = Map.of();
    private final Map<Element, Reforge> parts = new IdentityHashMap<>();
    private final Map<Integer, SlotDecoration> marks = new HashMap<>();
    private String identity, reached;
    private boolean warned;
    private long count;
    private double paid;
    /** The last tooltip, until a setting, a price, the Mining level or the item list changes. */
    private List<TooltipLine> tips;
    private SkyblockItem tipItem;
    private boolean tipShift;
    private long tipVersion;
    private boolean tipNoMarket;

    @Override
    public void activate(FeatureContext context) {
        tips = null;
        picks = PICKS.open(context);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        cata = OptionalInt.empty();
        var values = context.service(Values.class);
        name = context.own(values.publish(ITEM));
        current = context.own(values.publish(CURRENT));
        best = context.own(values.publish(BEST));
        focus = context.own(values.publish(RESOLVED));
        gain = context.own(values.publish(GAIN));
        cost = context.own(values.publish(COST));
        spent = context.own(values.publish(SPENT));
        rolls = context.own(values.publish(ROLLS));
        expected = context.own(values.publish(EXPECTED));
        mining = values.get(MINING).stream().mapToLong(Long::longValue).findFirst();
        source = new StoneSource(prices, values);
        body = body(values);
        register(context);
        context.own((Subscription) () -> panel.close());
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            cata = OptionalInt.empty();
            OWN.forEach(key -> values.get(key).ifPresent(item -> learn(context, item)));
            refresh(context);
        }));
        for (var key : OWN) {
            values.get(key).ifPresent(item -> learn(context, item));
            context.own(values.observe(key, item -> item.ifPresent(found -> learn(context, found))));
        }
        for (var key : List.of(SkyblockValues.MAX_HEALTH, SkyblockValues.DEFENSE)) {
            context.own(values.observe(key, ignored -> {
                var now = body(values);
                // One Defense is worth the same to a tenth: nothing to draw again.
                boolean same = now.known() == body.known() && Math.abs(now.defenseWorth() - body.defenseWorth()) < .05;
                if (same) return;
                body = now;
                refresh(context);
            }));
        }
        for (var key : List.of(SackStock.STOCK, StorageStock.STOCK)) {
            context.own(values.observe(key, ignored -> {
                if (source.noMarket()) refresh(context);
            }));
        }
        context.own(values.observe(MINING, level -> {
            mining = level.stream().mapToLong(Long::longValue).findFirst();
            refresh(context);
        }));
        for (var setting : List.of(TOOLTIP, PANEL, HIGHLIGHT, STONES, WARN, TARGET, FOCUS, ROWS))
            context.own(settings.onChange(setting, ignored -> refresh(context)));
        context.on(PricesUpdated.class, ignored -> refresh(context));
        context.on(MenuChanged.class, event -> {
            if (event.opened() || event.menu().isEmpty()) clear();
        });
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), (item, shift) -> {
            if (!settings.get(TOOLTIP)) return List.of();
            // The game asks again every frame the pointer rests on the item.
            long version = prices.catalogVersion();
            if (tips == null || tipNoMarket != source.noMarket() || tipItem != item || tipShift != shift || tipVersion != version) {
                var lines = ReforgeCard.tooltip(ReforgeVerdict.by(settings.get(FOCUS), item, prices, mining, cata, false, body), source,
                        shift ? settings.get(ROWS).intValue() : 0);
                tips = lines.isEmpty() ? List.of() : lines.stream().map(TooltipLine::asDetail).toList();
                tipItem = item;
                tipShift = shift;
                tipVersion = version;
                tipNoMarket = source.noMarket();
            }
            return tips;
        }));
        context.own(context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (slot, menu) ->
                settings.get(HIGHLIGHT) ? Optional.ofNullable(marks.get(slot.slot())) : Optional.empty()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), ReforgePatterns.ROLLED, match -> {
            if (reading == null || reading.item().isEmpty()) return;
            var item = reading.item().get();
            long coins = rollCost();
            paid += coins;
            rolls.set(++count);
            spent.set(paid);
            triggers.fire(Id.of("reforge.rolled"), Map.of("item", item.name(), "from", match.group("from"),
                    "to", match.group("to"), "coins", coins));
            refresh(context);
        }));
        context.own(chat.on(context.featureId(), ReforgePatterns.APPLIED, ignored -> refresh(context)));
        context.own(chat.on(context.featureId(), ReforgePatterns.WAIT, ignored -> { /* no payment */ }));
    }

    private static ReforgeAdvice.Body body(Values values) {
        var health = values.get(SkyblockValues.MAX_HEALTH);
        var defense = values.get(SkyblockValues.DEFENSE);
        return health.isEmpty() || defense.isEmpty() ? ReforgeAdvice.Body.UNKNOWN : new ReforgeAdvice.Body(health.get(), defense.get());
    }

    private void register(FeatureContext context) {
        panel = context.service(MenuPanels.class).add(context.featureId(), contents -> {
            var next = ReforgeMenu.read(contents);
            if (next.flatMap(ReforgeMenu.Reading::item).isEmpty()) {
                if (reading != null) clear();
                return Element.EMPTY;
            }
            reading = next.orElseThrow();
            return update(reading.item().orElseThrow());
        }, element -> Optional.ofNullable(parts.get(element)).map(reforge -> PanelPart.local(() -> {
            // Again on the same one: back to the best.
            if (!picks.remove(identity, reforge.name())) picks.put(identity, reforge.name());
            refresh(context);
        })));
    }

    private void learn(FeatureContext context, SkyblockItem item) {
        var level = ReforgeJobs.cata(item);
        if (level.isEmpty() || level.equals(cata)) return;
        cata = level;
        refresh(context);
    }

    private void refresh(FeatureContext context) {
        tips = null;
        if (reading == null) return;
        panel.close();
        register(context);
    }

    private void clear() {
        reading = null;
        marks.clear();
        for (var value : List.of(name, current, best, focus, gain, cost, expected)) value.clear();
    }

    private long rollCost() {
        return reading.buttonCoins().orElse(ReforgeTable.ROLL_COST);
    }

    private Element update(SkyblockItem item) {
        marks.clear();
        parts.clear();
        var options = ReforgeAdvice.rank(item, settings.get(FOCUS), prices, mining, cata, body);
        if (options.isEmpty()) {
            clear();
            return Element.EMPTY;
        }
        String key = item.uuid().orElse(item.id());
        if (!key.equals(identity)) {
            identity = key;
            rolls.set(count = 0);
            spent.set(paid = 0);
            warned = false;
            reached = null;
        }
        boolean smith = reading.kind() == ReforgeMenu.Kind.BLACKSMITH;
        String selected = ReforgeAdvice.focus(item, settings.get(FOCUS));
        var verdict = ReforgeVerdict.by(settings.get(FOCUS), item, prices, mining, cata, true, body);
        var existing = verdict.current();
        String modifier = existing.map(Reforge::name).orElse("none");
        name.set(item.name());
        current.set(modifier);
        focus.set(selected);
        if (verdict.state() == ReforgeVerdict.State.BETTER) {
            var winner = verdict.better().getFirst();
            best.set(winner.reforge().name());
            gain.set(winner.gain());
            winner.cost().ifPresentOrElse(cost::set, cost::clear);
        } else if (verdict.state() == ReforgeVerdict.State.FITS) {
            best.set(modifier);
            gain.set(0.0);
            cost.clear();
        } else {
            best.clear();
            gain.clear();
            cost.clear();
        }

        String override = picks.getOrDefault(key, settings.get(TARGET).strip());
        boolean applied = existing.flatMap(Reforge::stone).isPresent();
        var target = override.isEmpty() ? verdict.state() == ReforgeVerdict.State.FITS ? existing.filter(r -> !applied) : smith ? verdict.roll()
                : verdict.better().stream().map(ReforgeAdvice.Option::reforge).findFirst()
                : ReforgeTable.byModifier(override).filter(r -> options.stream().anyMatch(o -> o.reforge().equals(r)));
        var estimate = target.isPresent() ? ReforgeAdvice.expectedRolls(item, target.get()) : OptionalDouble.empty();
        estimate.ifPresentOrElse(expected::set, expected::clear);
        if (target.isPresent() && existing.equals(target)) {
            marks.put(reading.kind().item, SlotDecoration.highlight(0x8056DF94));
            if (!modifier.equals(reached)) {
                reached = modifier;
                triggers.fire(Id.of("reforge.target_reached"), Map.of("item", item.name(),
                        "reforge", modifier, "rolls", count, "coins", paid));
            }
        }
        if (!smith) target.flatMap(Reforge::stone).map(reading.stoneSlots()::get)
                .ifPresent(slot -> marks.put(slot, SlotDecoration.highlight(0x604B9FFF)));

        Optional<String> warning = Optional.empty();
        if (smith && applied) {
            if (settings.get(WARN)) {
                marks.put(reading.kind().button, SlotDecoration.highlight(0x60FF5555));
                var price = ReforgeAdvice.price(existing.orElseThrow(), prices);
                warning = Optional.of("Rolling replaces the stone reforge " + modifier
                        + (price.isPresent() ? " (~" + Format.shortNumber(price.getAsDouble()) + ")" : ""));
            }
            if (!warned) {
                warned = true;
                triggers.fire(Id.of("reforge.stone_overwrite"), Map.of("item", item.name(), "reforge", modifier));
            }
        }
        // The card offers what suits the piece; without a clear job everything, by the stat it names.
        return settings.get(PANEL) ? ReforgeCard.panel(item, verdict, selected,
                verdict.listed().isEmpty() ? options : verdict.listed(), smith, settings.get(STONES),
                !smith || !applied || !override.isEmpty(), target, estimate, rollCost(), count, paid, warning,
                !override.isEmpty(), parts, source, body) : Element.EMPTY;
    }
}
