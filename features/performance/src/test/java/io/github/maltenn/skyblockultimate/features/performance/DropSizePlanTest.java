package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DropSizePlanTest {
    static final Map<Rarity, Integer> DEFAULTS = Map.of(
            Rarity.EPIC, 125, Rarity.LEGENDARY, 150, Rarity.MYTHIC, 175, Rarity.DIVINE, 200,
            Rarity.SPECIAL, 150, Rarity.VERY_SPECIAL, 150, Rarity.ULTIMATE, 150, Rarity.ADMIN, 150);

    @Test
    void usefulDefaultsAndVanillaOptOut() {
        assertEquals(DEFAULTS, DropSizePlan.plan(Setting::defaultValue));
        assertTrue(DropSizePlan.plan(setting -> 100).isEmpty());
    }

    @Test
    void everyRarityHasAControl() {
        var plan = DropSizePlan.plan(setting -> setting == DropSize.SPECIAL ? 70
                : setting == DropSize.ULTIMATE ? 210 : 120);
        for (Rarity rarity : Rarity.values()) {
            int expected = switch (rarity) {
                case SPECIAL, VERY_SPECIAL -> 70;
                case ULTIMATE, ADMIN -> 210;
                default -> 120;
            };
            assertEquals(expected, plan.get(rarity));
        }
    }
}
