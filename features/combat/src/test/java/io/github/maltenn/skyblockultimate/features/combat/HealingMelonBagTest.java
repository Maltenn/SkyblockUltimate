package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.DaggerAdviceTest.item;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.*;
import org.junit.jupiter.api.Test;

class HealingMelonBagTest {
    private HealingMelonBag read(SkyblockItem... stacks) {
        return HealingMelonBag.read(match -> {
            for (var stack : stacks) assertFalse(match.test(stack));
            return false;
        });
    }

    @Test
    void exactIdsOnly() {
        assertEquals(new HealingMelonBag(0, 0), read());
        assertEquals(new HealingMelonBag(0, 0), read(item("ENCHANTED_MELON")));
        assertEquals(new HealingMelonBag(1, 7), read(item("HEALING_MELON")));
        assertEquals(new HealingMelonBag(1, 9), read(item("JUICY_HEALING_MELON")));
        assertEquals(new HealingMelonBag(1, 12), read(item("LUSCIOUS_HEALING_MELON")));
    }

    @Test
    void countsStacksAfterTheStrongest() {
        var three = new SkyblockItem("HEALING_MELON", Optional.empty(), "Melon", List.of(), 3,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of());
        assertEquals(new HealingMelonBag(3, 7), read(three));
        assertEquals(new HealingMelonBag(4, 12), read(item("LUSCIOUS_HEALING_MELON"), three));
        assertEquals(new HealingMelonBag(2, 9), read(item("HEALING_MELON"), item("JUICY_HEALING_MELON")));
    }
}
