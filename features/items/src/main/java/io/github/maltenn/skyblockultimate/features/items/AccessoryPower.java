package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.Optional;
import java.util.OptionalInt;

/** Accessory Power per rarity: Special and Very Special give none, and the Rift Prism is an ordinary Rare,
 * since patch 0.27.3 (docs/game/guides/accessories.md). The recorded lore lines agree for the others. */
final class AccessoryPower {
    private AccessoryPower() {}

    static OptionalInt of(Rarity rarity, String id) {
        int base = switch (rarity) {
            case COMMON -> 3;
            case UNCOMMON -> 5;
            case RARE -> 8;
            case EPIC -> 12;
            case LEGENDARY -> 16;
            case MYTHIC -> 22;
            default -> 0;
        };
        return base == 0 ? OptionalInt.empty() : OptionalInt.of(base * (id.equals("HEGEMONY_ARTIFACT") ? 2 : 1));
    }

    static int forecast(ItemUpgrades items, String id) {
        return items.facts(id).flatMap(f -> f.tier().or(() -> f.category().equals("ACCESSORY")
                ? Optional.of(Rarity.COMMON) : Optional.empty())).map(r -> of(r, id).orElse(0)).orElse(0);
    }

    /** The power after an upgrade that keeps the recombobulator. */
    static int forecastRecombed(ItemUpgrades items, String id) {
        int base = forecast(items, id);
        var facts = items.facts(id);
        if (base == 0 || !facts.flatMap(CatalogFacts::recombobulatable).orElse(true)) return base;
        return base + recomb(facts.flatMap(CatalogFacts::tier).orElse(Rarity.COMMON), id);
    }

    static int recomb(Rarity r, String id) {
        if (r.ordinal() > Rarity.LEGENDARY.ordinal()) return 0;
        return of(Rarity.values()[r.ordinal() + 1], id).orElse(0) - of(r, id).orElse(0);
    }
}
