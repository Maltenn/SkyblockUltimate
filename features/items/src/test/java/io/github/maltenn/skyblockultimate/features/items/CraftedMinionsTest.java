package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.MinionMenuReadingTest.slot;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CraftedMinionsTest {
    static CraftedMinions.Page page(int n, String name, String... lore) {
        return CraftedMinions.read(new Menu("crafted_minions", "(" + n + "/3) Crafted Minions", Optional.empty(),
                54, List.of(slot(5, name, lore), slot(6, "Back", "Tier I"))));
    }

    @Test
    void gapsAndCrosses() {
        var p = page(1, "Snow", "✔ Tier I", "✖ Tier II", "✓ Tier III", "✖ Tier XII");
        assertEquals(1, p.icons().size());
        var icon = p.icons().get(5);
        assertEquals(3, icon.highest());
        assertEquals(2, icon.next().orElseThrow());
        assertEquals(12, icon.maxListed());
        assertTrue(page(2, "Snow", "✔ Tier I").icons().get(5).next().isEmpty());
    }

    @Test
    void progressIsMonotoneButPageCoverageResets() {
        var data = CraftedMinions.EMPTY.merge(page(1, "Snow", "✔ Tier I", "✔ Tier II"))
                .merge(page(2, "Gold", "✔ Tier I")).merge(page(1, "Snow", "✖ Tier II"));
        assertFalse(data.complete());
        data = data.merge(page(3, "Iron", "✖ Tier I"));
        assertEquals(3, data.uniqueCrafts());
        assertTrue(data.complete());
        assertFalse(data.merge(new CraftedMinions.Page(1, 4, java.util.Map.of())).complete());
        assertFalse(CraftedMinions.EMPTY.complete());
    }

    @Test
    void slotThresholds() {
        assertEquals(new CraftedMinions.Milestone(5, 5), CraftedMinions.nextSlot(0).orElseThrow());
        assertEquals(1, CraftedMinions.nextSlot(4).orElseThrow().remaining());
        assertEquals(10, CraftedMinions.nextSlot(5).orElseThrow().remaining());
        assertEquals(150, CraftedMinions.nextSlot(149).orElseThrow().at());
        // Live on 2026-12-14: 668 crafted, "Craft 32 more unique minions to unlock".
        assertEquals(new CraftedMinions.Milestone(700, 32), CraftedMinions.nextSlot(668).orElseThrow());
        assertTrue(CraftedMinions.nextSlot(700).isEmpty());
    }
}
