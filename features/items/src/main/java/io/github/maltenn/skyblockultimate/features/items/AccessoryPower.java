package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.Optional;
import java.util.OptionalInt;

/** Game numbers, confirmed by the recording's Accessory Power: +N lines per rarity.
 * The wiki and patch notes win. */
final class AccessoryPower {
    private AccessoryPower() {}

    static OptionalInt of(Rarity rarity, String id) {
        if (id.equals("RIFT_PRISM")) return OptionalInt.of(11);
        int base = switch (rarity) {
            case COMMON, SPECIAL -> 3;
            case UNCOMMON, VERY_SPECIAL -> 5;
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
        if (base == 0 || id.equals("RIFT_PRISM")
                || !facts.flatMap(CatalogFacts::recombobulatable).orElse(true)) return base;
        return base + recomb(facts.flatMap(CatalogFacts::tier).orElse(Rarity.COMMON), id);
    }

    static int recomb(Rarity r, String id) {
        if (r.ordinal() > Rarity.LEGENDARY.ordinal() && r != Rarity.SPECIAL) return 0;
        return of(Rarity.values()[r.ordinal() + 1], id).orElse(0) - of(r, id).orElse(0);
    }
}
