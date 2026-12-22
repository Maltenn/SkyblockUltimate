package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.render.DropSizes;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.ToLongFunction;

final class DropSizePlan {
    private DropSizePlan() {}

    static Map<Rarity, Integer> plan(ToLongFunction<Setting<Long>> read) {
        var sizes = new EnumMap<Rarity, Integer>(Rarity.class);
        for (Rarity rarity : Rarity.values()) {
            var setting = switch (rarity) {
                case COMMON -> DropSize.COMMON;
                case UNCOMMON -> DropSize.UNCOMMON;
                case RARE -> DropSize.RARE;
                case EPIC -> DropSize.EPIC;
                case LEGENDARY -> DropSize.LEGENDARY;
                case MYTHIC -> DropSize.MYTHIC;
                case DIVINE -> DropSize.DIVINE;
                case SPECIAL, VERY_SPECIAL -> DropSize.SPECIAL;
                case ULTIMATE, ADMIN -> DropSize.ULTIMATE;
            };
            sizes.put(rarity, (int) read.applyAsLong(setting));
        }
        return DropSizes.normalize(sizes);
    }
}
