package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import org.junit.jupiter.api.Test;

/** One size for a card or part of the game, whether it was set in the setup tour or in the HUD editor. */
class PartSizesTest {
    private static final Id HOTBAR = VanillaMoves.id(VanillaElement.HOTBAR);
    private static final Id CARD = Id.of("everyday.inventory_hud");
    private static final Id MINES = Id.of("island.mining_3");
    private final HudLayout layout = new HudLayout();

    @Test
    void aSizeComesAndGoesWithoutATrace() {
        for (Id id : new Id[] {HOTBAR, CARD}) {
            assertEquals(1, PartSizes.of(layout, id));
            assertTrue(PartSizes.set(layout, id, 1.5f));
            assertEquals(1.5f, PartSizes.of(layout, id));
            assertTrue(layout.at(null, id).orElseThrow().atDefault());
            assertFalse(PartSizes.set(layout, id, 1.5f));
            assertTrue(PartSizes.set(layout, id, 1));
            assertTrue(layout.at(null, id).isEmpty());
        }
        assertFalse(layout.at(null, HOTBAR).isPresent());
    }

    @Test
    void whatThePlayerMovedStaysThereAndIsSizedOnEveryIsland() {
        WidgetLayout there = WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 40, 50));
        layout.put(null, CARD, there);
        layout.put(MINES, CARD, there.withPlacement(Placement.screen(Anchor.TOP_LEFT, 5, 6)));
        assertTrue(PartSizes.set(layout, CARD, 0.8f));
        assertEquals(Placement.screen(Anchor.TOP_LEFT, 40, 50).withScale(0.8f), layout.at(null, CARD).orElseThrow().placement());
        assertEquals(Placement.screen(Anchor.TOP_LEFT, 5, 6).withScale(0.8f), layout.at(MINES, CARD).orElseThrow().placement());
        assertTrue(PartSizes.set(layout, CARD, 1));
        assertEquals(there, layout.at(null, CARD).orElseThrow());
    }

    @Test
    void aCardNobodySizedHasTheSizeOfAllCards() {
        layout.setCardScale(1.3f);
        assertEquals(1.3f, PartSizes.of(layout, CARD), 0.001f);
        assertEquals(1, PartSizes.of(layout, HOTBAR));
        assertTrue(PartSizes.set(layout, CARD, 1));
        assertEquals(1, PartSizes.of(layout, CARD));
    }
}
