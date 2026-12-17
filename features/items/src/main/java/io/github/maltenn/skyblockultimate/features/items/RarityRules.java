package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotBackground;
import io.github.maltenn.skyblockultimate.api.item.SlotSurface;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import java.util.Locale;
import java.util.Optional;

final class RarityRules {
    record Options(SlotBackground.Shape shape, long opacity, Rarity minimum, boolean theme,
                   boolean menus, boolean inventory, boolean hotbar, boolean pets, boolean recombMark) {
    }

    private RarityRules() {
    }

    static Optional<SlotBackground> background(SkyblockItem item, SlotSurface surface, Options options) {
        boolean enabled = switch (surface) {
            case MENU -> options.menus();
            case INVENTORY -> options.inventory();
            case HOTBAR -> options.hotbar();
        };
        if (!enabled || (item.pet().isPresent() && !options.pets())) {
            return Optional.empty();
        }
        Rarity rarity = item.rarity().orElse(null);
        if (item.pet().isPresent()) {
            PetInfo pet = item.pet().get();
            Rarity tier = pet.tier();
            if (tier.compareTo(Rarity.MYTHIC) < 0 && pet.heldItem().orElse("").equals("PET_ITEM_TIER_BOOST")) {
                tier = Rarity.values()[tier.ordinal() + 1];
            }
            // The lore may already include the boost. Never apply it to the lore itself.
            if (rarity == null || tier.compareTo(rarity) > 0) {
                rarity = tier;
            }
        }
        if (rarity == null || rarity == Rarity.ADMIN || rarity.compareTo(options.minimum()) < 0) {
            return Optional.empty();
        }
        ColorRef color = options.theme() ? ColorRef.token("rarity_" + rarity.name().toLowerCase(Locale.ROOT))
                : ColorRef.rgb(rarity.rgb());
        int alpha = (int) Math.round(options.opacity() * 255.0 / 100);
        return Optional.of(new SlotBackground(color, alpha, options.shape(), options.recombMark() && item.recombobulated()));
    }
}
