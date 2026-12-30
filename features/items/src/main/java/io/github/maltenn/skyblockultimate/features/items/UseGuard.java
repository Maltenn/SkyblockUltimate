package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Asks for a second right-click before a valuable consumable is used up. Off by default: using an item is what it is for,
 * and nobody wants to confirm a God Potion (Marc, 2026-12-30).
 */
@RegisterFeature(id = "items.protect_use", enabledByDefault = false)
public final class UseGuard implements Feature, ItemGuard.Guard {
    public static final Setting<Long> MIN_VALUE = Setting.wholeNumber("items.protect_use.min_value",
            1_000_000, 0, Long.MAX_VALUE);
    public static final Setting<Boolean> UNKNOWN = Setting.toggle("items.protect_use.unknown", true);
    public static final Setting<String> MIN_RARITY = Setting.choice("items.protect_use.min_rarity", "legendary",
            "off", "rare", "epic", "legendary", "mythic");
    public static final Setting<Boolean> EVOLVING = Setting.toggle("items.protect_use.evolving", true);
    public static final Setting<String> ALLOW = Setting.text("items.protect_use.allow", "");
    public static final Setting<String> PROTECT = Setting.text("items.protect_use.protect", "");
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("items.protect_use.tooltip", true);
    public static final ValueKey<Long> BLOCKED = ValueKey.of("items.protect_use_blocked", Long.class);
    public static final ValueKey<String> LAST = ValueKey.of("items.protect_use_last", String.class);
    public static final ValueKey<Double> KEPT = ValueKey.of("items.protect_use_kept_value", Double.class);
    public static final Id STOPPED = Id.of("items.protect_use_stopped");

    private Settings settings;
    private Prices prices;
    private Triggers triggers;
    private Set<String> locks;
    private Set<String> allow;
    private Set<String> protect;
    private ValuePublisher<Long> blocked;
    private ValuePublisher<String> last;
    private ValuePublisher<Double> kept;
    private static final AcrossWarps<GuardCount> COUNTS = new AcrossWarps<>(GuardCount::new);
    private GuardCount session;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        blocked = context.own(values.publish(BLOCKED));
        last = context.own(values.publish(LAST));
        kept = context.own(values.publish(KEPT));
        session = COUNTS.of(values);
        blocked.set(session.count);
        kept.set(session.coins);
        locks = ItemLocks.parse(settings.get(ItemLocks.LOCKED));
        allow = NameList.parse(settings.get(ALLOW));
        protect = NameList.parse(settings.get(PROTECT));
        context.own(settings.onChange(ItemLocks.LOCKED, text -> locks = ItemLocks.parse(text)));
        context.own(settings.onChange(ALLOW, text -> allow = NameList.parse(text)));
        context.own(settings.onChange(PROTECT, text -> protect = NameList.parse(text)));
        context.own(context.service(ItemGuard.class).add(context.featureId(), this));
        context.own(context.service(Tooltips.class).add(context.featureId(), this::tooltip));
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (!settings.get(TOOLTIP) || !UseDecision.listed(item, protect) && !UseDecision.evolving(item)
                && !ConsumeHints.consumable(item)) {
            return List.of();
        }
        return reason(item, Action.USE).isPresent()
                ? List.of(new TooltipLine("Guarded: use twice to consume", TooltipLine.GRAY)) : List.of();
    }

    @Override
    public Optional<String> reason(SkyblockItem item, Action action) {
        return action == Action.USE ? decide(item, prices.value(item).orElse(-1)) : Optional.empty();
    }

    private Optional<String> decide(SkyblockItem item, double value) {
        var limits = new UseDecision.Limits(settings.get(MIN_VALUE), settings.get(UNKNOWN), settings.get(MIN_RARITY),
                settings.get(EVOLVING));
        return UseDecision.reason(item, value, limits, locks, allow, protect);
    }

    @Override
    public Runnable blocked(List<SkyblockItem> items, Action action) {
        SkyblockItem item = items.getFirst();
        double value = prices.value(item).orElse(-1);
        String reason = decide(item, value).orElseThrow();
        double previous = session.coins;
        session.coins += Math.max(0, value);
        blocked.set(++session.count);
        last.set(item.name());
        kept.set(session.coins);
        triggers.fire(STOPPED, Map.of("item", item.name(), "value", value, "reason", reason));
        return () -> {
            session.coins = previous;
            kept.set(session.coins);
        };
    }
}
