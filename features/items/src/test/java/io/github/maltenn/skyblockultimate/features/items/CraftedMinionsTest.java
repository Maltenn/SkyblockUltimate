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
        assertEquals(700, CraftedMinions.nextSlot(650).orElseThrow().at());
        // Live on 2026-12-14: 668 crafted, "Craft 32 more unique minions to unlock".
        assertEquals(new CraftedMinions.Milestone(700, 32), CraftedMinions.nextSlot(668).orElseThrow());
        assertTrue(CraftedMinions.nextSlot(700).isEmpty());
    }

    /** Live recording 2026-12-14: the head of the menu has the whole count on every page, and the next slot. */
    @Test
    void theMenusOwnCountWins() {
        var head = slot(4, "Crafted Minions", "This menu shows all of the unique", "minions that you have crafted so far.", "",
                "Crafted minions: 668/798", "Minion limit: 31/33", "",
                "Craft 32 more unique minions to unlock", "your 32nd slot.");
        var first = CraftedMinions.read(new Menu("crafted_minions", "(1/3) Crafted Minions", Optional.empty(), 54,
                List.of(head, slot(10, "Cobblestone Minion", "✔ Tier I", "✔ Tier II", "✖ Tier III"))));
        var data = CraftedMinions.EMPTY.merge(first);
        assertFalse(data.complete());
        assertTrue(data.counted());
        assertEquals(668, data.uniqueCrafts());
        assertEquals(new CraftedMinions.Milestone(700, 32), data.nextSlot().orElseThrow());
        // A page without the head keeps what was read; without any head the pages seen are counted.
        assertEquals(668, data.merge(page(2, "Gold", "✔ Tier I")).uniqueCrafts());
        var counted = CraftedMinions.EMPTY.merge(page(1, "Snow", "✔ Tier I"));
        assertFalse(counted.counted());
        assertEquals(new CraftedMinions.Milestone(5, 4), counted.nextSlot().orElseThrow());
        // After a warp only the profile's total is left. The menu's own head wins over it.
        assertTrue(counted.known(668).counted());
        assertEquals(new CraftedMinions.Milestone(700, 32), counted.known(668).nextSlot().orElseThrow());
        assertEquals(668, data.known(600).uniqueCrafts());
    }
}
