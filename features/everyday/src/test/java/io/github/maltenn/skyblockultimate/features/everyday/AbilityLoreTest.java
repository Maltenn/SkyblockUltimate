package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.item.AbilityLore;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AbilityLoreTest {
    static SkyblockItem item(String... lines) {
        return ItemReader.read(Map.of("id", "TEST_WAND"), "Wand", List.of(lines), 1).orElseThrow();
    }

    @Test
    void attachesCostsAndCooldownOnlyToTheirBlock() {
        assertEquals(List.of(new AbilityLore.Ability("Instant Transmission", "RIGHT CLICK", 45, 0),
                        new AbilityLore.Ability("Ether Transmission", "SNEAK RIGHT CLICK", 180, 1)),
                AbilityLore.read(item("Cooldown: 3s", "Ability: Instant Transmission  RIGHT CLICK", "Mana Cost: 45",
                        "Ability: Ether Transmission  SNEAK RIGHT CLICK", "Mana Cost: 180", "Cooldown: 1s")));
        assertEquals(List.of(), AbilityLore.read(item("Cooldown: 3s")));
    }

    /** Lore as recorded live on 2026-12-17: a glyph ends the cost, and some abilities have other activations. */
    @Test
    void readsLiveLore() {
        assertEquals(List.of(new AbilityLore.Ability("Soulcry", "RIGHT CLICK", 180, 4)),
                AbilityLore.read(item("⦾ Ability: Soulcry RIGHT CLICK", "Soulflow Cost: 2", "Mana Cost: 180\uE003", "Cooldown: 4s")));
        assertEquals(List.of(new AbilityLore.Ability("Double Jump", "DOUBLE TAP JUMP", 0, 0)),
                AbilityLore.read(item("Ability: Double Jump DOUBLE TAP JUMP")));
    }

    @Test
    void recognizesAlternateHeadersAndFractionalSeconds() {
        assertEquals(List.of(new AbilityLore.Ability("Leap", "RIGHT CLICK", 0, 0.5),
                        new AbilityLore.Ability("Test", "LEFT CLICK", 1200, 0)),
                AbilityLore.read(item("Item Ability: Leap RIGHT CLICK", "Soulflow Cost: 1", "Cooldown: 0.5s",
                        "⦾ Ability: Test  LEFT CLICK", "Mana Cost: 1,200")));
    }
}
