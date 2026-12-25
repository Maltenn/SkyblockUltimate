package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.Rarity;

final class PowerMath {
    private PowerMath() {}

    static long tuningPoints(long mp) {
        return mp / 10;
    }

    static long toNextPoint(long mp) {
        return 10 - mp % 10;
    }

    static double multiplier(long mp) {
        return 29.97 * Math.pow(Math.log1p(0.0019 * mp), 1.2);
    }

    // Rarity already includes any recombobulation. Special and Very Special give none since patch 0.27.3
    // (docs/game/guides/accessories.md).
    static int mpFor(Rarity rarity, boolean recombobulated) {
        return switch (rarity) {
            case COMMON -> 3;
            case UNCOMMON -> 5;
            case RARE -> 8;
            case EPIC -> 12;
            case LEGENDARY -> 16;
            case MYTHIC -> 22;
            default -> 0;
        };
    }

    static int gain(Rarity rarity) {
        Rarity next = switch (rarity) {
            case COMMON -> Rarity.UNCOMMON;
            case UNCOMMON -> Rarity.RARE;
            case RARE -> Rarity.EPIC;
            case EPIC -> Rarity.LEGENDARY;
            case LEGENDARY -> Rarity.MYTHIC;
            default -> rarity;
        };
        return mpFor(next, true) - mpFor(rarity, false);
    }
}
