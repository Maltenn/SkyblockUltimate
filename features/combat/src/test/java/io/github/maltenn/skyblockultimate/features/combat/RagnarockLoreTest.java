package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.features.combat.RagnarockLore.Gain;
import io.github.maltenn.skyblockultimate.features.combat.RagnarockLore.Source;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RagnarockLoreTest {
    // Made-up lore for all tests pending a recording.
    static SkyblockItem item(String id, String... lines) {
        return new SkyblockItem(id, Optional.empty(), "Fabled Ragnarock", List.of(lines), 1,
                Optional.empty(), "SWORD", false, Optional.of("fabled"), 5, 0, false,
                Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void flatNeedsNoStatAndOnlyReadsNamedBlock() {
        var axe = item("RAGNAROCK_AXE", "Ability: Other", "+99 Strength", "✦ Item Ability: rAgNaRoK RIGHT CLICK",
                "Gain +134 ❁ Strength for 10s.");
        assertEquals(new Gain(134, Source.LORE_FLAT), RagnarockLore.read(axe, 0).orElseThrow());
    }

    @Test
    void wrappedPercentageUsesOnlyDisplayedStat() {
        var axe = item("RAGNAROCK_AXE", "Strength: +1,001 (+40) [+5]", "Ability: Ragnarok",
                "After 3s gain 125% of this", "weapon's Strength.");
        assertEquals(new Gain(1251, Source.LORE_PERCENT), RagnarockLore.read(axe, 150).orElseThrow());
    }

    @Test
    void missingOrDisabledFallback() {
        var axe = item("RAGNAROCK_AXE", "Strength: +103", "Ability: Ragnarok", "Ability: Other", "+20 Strength");
        assertEquals(new Gain(154, Source.ESTIMATE), RagnarockLore.read(axe, 150).orElseThrow());
        assertTrue(RagnarockLore.read(axe, 0).isEmpty());
        assertTrue(RagnarockLore.read(item("RAGNAROCK_AXE", "Ability: Test", "+90 Strength"), 150).isEmpty());
    }

    @Test
    void activationSuffixStaysOutOfTheBlock() {
        var axe = item("RAGNAROCK_AXE", "Strength: +200", "Ability: Ragnarok  RIGHT CLICK",
                "After 3s gain 50% of this weapon's", "Strength.", "Ability: Wither Impact  RIGHT CLICK", "+99 Strength");
        assertEquals(new Gain(100, Source.LORE_PERCENT), RagnarockLore.read(axe, 150).orElseThrow());
    }
}
