package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

@RegisterFeature(id = "items.quick_craft")
public final class QuickCraftGuard implements Feature, ItemGuard.Guard {
    public static final Setting<Long> MIN_VALUE = Setting.wholeNumber("items.quick_craft.min_value",
            100_000, 0, Long.MAX_VALUE);
    public static final Setting<Boolean> UNKNOWN = Setting.toggle("items.quick_craft.unknown", true);
    public static final Setting<String> MIN_RARITY = Setting.choice("items.quick_craft.min_rarity", "rare",
            "off", "common", "uncommon", "rare", "epic", "legendary");
    public static final Setting<String> ALLOW = Setting.text("items.quick_craft.allow", "");
    public static final ValueKey<Long> BLOCKED = ValueKey.of("items.quick_craft_blocked", Long.class);
    public static final ValueKey<String> LAST = ValueKey.of("items.quick_craft_last", String.class);
    public static final ValueKey<Double> KEPT = ValueKey.of("items.quick_craft_kept_value", Double.class);
    public static final Id STOPPED = Id.of("items.quick_craft_stopped");

    private Settings settings;
    private Prices prices;
    private Triggers triggers;
    private Set<String> allowed;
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
        readAllowList(settings.get(ALLOW));
        context.own(settings.onChange(ALLOW, this::readAllowList));
        context.own(context.service(ItemGuard.class).add(context.featureId(), this));
    }

    private void readAllowList(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        allowed = ItemLocks.parse(lower);
        // Keep complete comma-delimited display names too, including spaces.
        for (String entry : lower.split(",")) {
            if (!entry.isBlank()) {
                allowed.add(entry.strip());
            }
        }
    }

    @Override
    public Optional<String> reason(SkyblockItem item, Action action) {
        if (action != Action.CRAFT || allowed.contains(item.name().toLowerCase(Locale.ROOT))
                || allowed.contains(item.id().toLowerCase(Locale.ROOT))) {
            return Optional.empty();
        }
        double value = value(item);
        if (value >= 0) {
            return value >= settings.get(MIN_VALUE) ? Optional.of(warning(value)) : Optional.empty();
        }
        var threshold = Rarity.parse(settings.get(MIN_RARITY));
        if (!settings.get(UNKNOWN) || threshold.isPresent() && item.rarity().isPresent()
                && item.rarity().get().compareTo(threshold.get()) < 0) {
            return Optional.empty();
        }
        return Optional.of(warning(value));
    }

    private double value(SkyblockItem item) {
        OptionalDouble unit = ItemGuard.MENU_ICON_ID.equals(item.id())
                ? prices.idForName(item.name()).map(prices::valueOf).orElse(OptionalDouble.empty())
                : prices.value(item);
        return unit.isPresent() ? unit.getAsDouble() * Math.max(1, item.count()) : -1;
    }

    private static String warning(double value) {
        return value < 0 ? "price unknown" : "worth about " + Format.coins(value) + " coins";
    }

    @Override
    public Runnable blocked(List<SkyblockItem> items, Action action) {
        SkyblockItem item = items.getFirst();
        double value = value(item);
        double previous = session.coins;
        session.coins += Math.max(0, value);
        blocked.set(++session.count);
        last.set(item.name());
        kept.set(session.coins);
        triggers.fire(STOPPED, Map.of("item", item.name(), "value", value, "reason", warning(value)));
        return () -> {
            session.coins = previous;
            kept.set(session.coins);
        };
    }
}
