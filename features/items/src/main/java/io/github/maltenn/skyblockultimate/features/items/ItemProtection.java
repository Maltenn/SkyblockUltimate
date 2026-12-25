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
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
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
import java.util.Set;

@RegisterFeature(id = "items.protection")
public final class ItemProtection implements Feature, ItemGuard.Guard {
    public static final Setting<Long> MIN_VALUE = Setting.wholeNumber("items.protection.min_value", 1_000_000L, 0L,
            Long.MAX_VALUE).main();
    public static final Setting<String> MIN_RARITY = Setting.choice("items.protection.min_rarity", "legendary",
            "off", "rare", "epic", "legendary", "mythic");
    public static final Setting<Boolean> SELL = Setting.toggle("items.protection.sell", true);
    public static final Setting<Boolean> SALVAGE = Setting.toggle("items.protection.salvage", true);
    public static final Setting<Boolean> TRADE = Setting.toggle("items.protection.trade", true);
    public static final Setting<Double> SELL_RATIO = Setting.number("items.protection.sell_ratio", 0.5, 0, 1).onlyIf(SELL);
    public static final Setting<Long> SELL_MIN_LOSS = Setting.wholeNumber("items.protection.sell_min_loss",
            100_000, 0, Long.MAX_VALUE).onlyIf(SELL);
    public static final Setting<String> LOCKED = ItemLocks.LOCKED;
    public static final ValueKey<Long> BLOCKED = ValueKey.of("item_protection.blocked", Long.class);
    public static final ValueKey<Double> SAVED = ValueKey.of("item_protection.coins_saved", Double.class);
    public static final Id SALE_BLOCKED = Id.of("item_protection.sale_blocked");

    private Prices prices;
    private Settings settings;
    private Triggers triggers;
    private Set<String> locks;
    private ValuePublisher<Long> blocked;
    private ValuePublisher<Double> saved;
    private static final AcrossWarps<GuardCount> COUNTS = new AcrossWarps<>(GuardCount::new);
    private GuardCount session;

    @Override
    public void activate(FeatureContext context) {
        prices = context.service(Prices.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        blocked = context.own(values.publish(BLOCKED));
        saved = context.own(values.publish(SAVED));
        session = COUNTS.of(values);
        blocked.set(session.count);
        saved.set(session.coins);
        locks = ItemLocks.parse(settings.get(LOCKED));
        context.own(settings.onChange(LOCKED, text -> locks = ItemLocks.parse(text)));
        context.own(context.service(SlotOverlays.class).addFirst(context.featureId(), (item, menu) ->
                locks.contains(ItemLocks.key(item)) ? Optional.of(SlotDecoration.text("🔒", SlotText.GOLD))
                        : Optional.empty()));
        context.own(context.service(ItemGuard.class).add(context.featureId(), this));
    }

    @Override
    public Optional<String> reason(SkyblockItem item, Action action) {
        boolean enabled = switch (action) {
            case DROP -> true;
            case SELL -> settings.get(SELL);
            case SALVAGE -> settings.get(SALVAGE);
            case TRADE -> settings.get(TRADE);
            case CRAFT -> false;
            case USE -> false;
            case MENU -> false;
            case MOVE -> false;
            // Showing off something valuable is no accident, a lock is a clear word.
            case FRAME -> locks.contains(ItemLocks.key(item));
            case CLOSE -> false;
        };
        if (!enabled) {
            return Optional.empty();
        }
        if (action == Action.FRAME) return Optional.of("locked");
        double value = value(item);
        double npc = action == Action.SELL ? payout(item) : -1;
        boolean loss = npc >= 0 && npc < value * settings.get(SELL_RATIO)
                && value - npc >= settings.get(SELL_MIN_LOSS);
        String reason;
        long minValue = settings.get(MIN_VALUE);
        if (locks.contains(ItemLocks.key(item))) {
            reason = "locked";
        } else if (loss || minValue > 0 && value >= minValue) {
            reason = "worth about " + Format.coins(value) + " coins";
        } else {
            Optional<Rarity> threshold = Rarity.parse(settings.get(MIN_RARITY));
            Optional<Rarity> rarity = item.pet().map(pet -> pet.tier()).or(item::rarity);
            if (threshold.isEmpty() || rarity.isEmpty() || rarity.get().ordinal() < threshold.get().ordinal()
                    || rarity.get().ordinal() > Rarity.DIVINE.ordinal()) {
                return Optional.empty();
            }
            reason = rarity.get().display().toLowerCase(Locale.ROOT) + " item";
        }
        if (npc >= 0 && value >= 0) {
            reason = "NPC pays " + Format.coins(npc) + ", worth ~" + Format.coins(value);
        }
        return Optional.of(reason);
    }

    private double value(SkyblockItem item) {
        return prices.value(item).orElse(-1) * Math.max(1, item.count());
    }

    private double payout(SkyblockItem item) {
        return prices.npcSell(item.id()).orElse(-1) * Math.max(1, item.count());
    }

    @Override
    public Runnable blocked(List<SkyblockItem> items, Action action) {
        blocked.set(++session.count);
        if (action != Action.SELL) {
            return () -> { };
        }
        double loss = 0;
        for (SkyblockItem item : items) {
            double value = value(item);
            double npc = payout(item);
            if (npc >= 0 && value > npc) {
                loss += value - npc;
            }
            triggers.fire(SALE_BLOCKED, Map.of("item", item.name(), "npc_price", Math.max(0, npc),
                    "value", Math.max(0, value)));
        }
        double previous = session.coins;
        session.coins += loss;
        saved.set(session.coins);
        // The registry holds only the most recent sale, so restoring also avoids rounding drift.
        return () -> {
            session.coins = previous;
            saved.set(session.coins);
        };
    }
}
