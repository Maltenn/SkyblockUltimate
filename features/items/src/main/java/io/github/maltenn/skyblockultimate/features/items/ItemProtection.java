package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Item protection (roadmap M2, items 3): dropping an item worth at least the set value, or of at
 * least the set rarity, is stopped once with a chat line; dropping it again within a few seconds
 * goes through. Only the player's own drop is held back, locally.
 */
@RegisterFeature(id = "items.protection")
public final class ItemProtection implements Feature {
    /** Coins; 0 switches the value check off. */
    public static final Setting<Long> MIN_VALUE = Setting.wholeNumber("items.protection.min_value", 1_000_000L, 0L,
            Long.MAX_VALUE);
    public static final Setting<String> MIN_RARITY = Setting.choice("items.protection.min_rarity", "legendary",
            "off", "rare", "epic", "legendary", "mythic");

    @Override
    public void activate(FeatureContext context) {
        Prices prices = context.service(Prices.class);
        Settings settings = context.service(Settings.class);
        context.own(context.service(ItemGuard.class).add(context.featureId(),
                (item, action) -> reason(item, prices, settings.get(MIN_VALUE), settings.get(MIN_RARITY))));
    }

    static Optional<String> reason(SkyblockItem item, Prices prices, long minValue, String minRarity) {
        OptionalDouble value = prices.value(item);
        if (minValue > 0 && value.isPresent() && value.getAsDouble() * Math.max(1, item.count()) >= minValue) {
            return Optional.of("worth about " + Format.coins(value.getAsDouble() * Math.max(1, item.count())) + " coins");
        }
        Optional<Rarity> threshold = minRarity.equals("off") ? Optional.empty() : Rarity.parse(minRarity);
        Optional<Rarity> rarity = item.pet().map(pet -> pet.tier()).or(item::rarity);
        if (threshold.isPresent() && rarity.isPresent() && rarity.get().ordinal() >= threshold.get().ordinal()
                && rarity.get().ordinal() <= Rarity.DIVINE.ordinal()) {
            return Optional.of(rarity.get().display().toLowerCase(java.util.Locale.ROOT) + " item");
        }
        return Optional.empty();
    }
}
