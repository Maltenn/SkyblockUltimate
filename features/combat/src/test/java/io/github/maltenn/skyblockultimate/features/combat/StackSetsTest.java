package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class StackSetsTest {
    static final List<String> CRIMSON = List.of("Tiered Bonus: Dominus (4/4)",
            "Each Dominus ᝐ stack grants +0.1Ⓢ Swing", "At 10 stacks also swipe in a random",
            "Lose 1 stack after 4s of not gaining a stack.");

    @Test
    void readsMatchingPieceOnly() {
        var pieces = List.of(CRIMSON, List.of("Tiered Bonus: Hydra Strike (4/4)",
                "Each Hydra Strike ⁑ stack makes your", "At 10 stacks your bow fires 2 extra arrows.",
                "Lose 1 stack after 4s of not gaining a stack."), List.of("Tiered Bonus: Arcane Vision (2/4)",
                "Each Arcane Vision Ѫ stack grants you +2%", "At 10 stacks, the spells also explode on hit.",
                "Lose 1 stack after 4s of not gaining a stack."));
        assertEquals(new StackSets.SetInfo("Dominus", "ᝐ", 10, 4, 4, true), StackSets.fromLore(pieces, "ᝐ").orElseThrow());
        assertEquals(new StackSets.SetInfo("Hydra Strike", "⁑", 10, 4, 4, true), StackSets.fromLore(pieces, "⁑").orElseThrow());
        assertEquals(new StackSets.SetInfo("Arcane Vision", "Ѫ", 10, 4, 2, true), StackSets.fromLore(pieces, "Ѫ").orElseThrow());
    }

    @Test
    void currentWrappedLore() {
        // Ancient Burning Crimson Helmet lore from Marc's recording 2026-12-17 (glyphs as sent in tooltips).
        var piece = List.of("Tiered Bonus: Dominus (4/4)", "Every 0.5s, melee attacks grant 1 stack of",
                "ᝐ Dominus. Lose 1 stack after 10s of not", "gaining a stack.", "",
                "Each stack grants +0.1\uE024 Swing Range", "and +1\uE00B Ferocity.", "",
                "At 10 stacks swipe in a random direction", "dealing 2.25x Swipe Damage to mobs in its", "path.");
        assertEquals(new StackSets.SetInfo("Dominus", "ᝐ", 10, 10, 4, true),
                StackSets.fromLore(List.of(piece), "ᝐ").orElseThrow());
    }

    @Test
    void fallbackAndMismatchedHeader() {
        for (String glyph : List.of("?", "⚶", "҉")) {
            assertFalse(StackSets.fromLore(List.of(), glyph).orElseGet(() -> StackSets.fallback(glyph)).fromLore());
        }
        var piece = List.of("Tiered Bonus: Dominus (4/4)", "Each Hydra Strike ⁑ stack makes your",
                "At 8 stacks", "Lose 1 stack after 3.5s of not gaining a stack");
        assertEquals(new StackSets.SetInfo("Hydra Strike", "⁑", 8, 3.5, 0, true),
                StackSets.fromLore(List.of(piece), "⁑").orElseThrow());
    }
}
