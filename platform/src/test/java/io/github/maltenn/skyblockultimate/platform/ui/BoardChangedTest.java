package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import org.junit.jupiter.api.Test;

class BoardChangedTest {
    private static final Rect OURS = new Rect(380, 60, 100, 90);

    @Test
    void switchingOurScoreboardOnOrOffMeasuresAgain() {
        assertFalse(VanillaHudRects.boardChanged(true, OURS, OURS));
        assertTrue(VanillaHudRects.boardChanged(true, OURS.translate(0, 9), OURS));
        // The game draws its own from now on: a moved scoreboard must not be shifted from where ours stood.
        assertTrue(VanillaHudRects.boardChanged(false, OURS, OURS));
        assertFalse(VanillaHudRects.boardChanged(false, OURS, null));
        assertTrue(VanillaHudRects.boardChanged(true, OURS, null));
    }
}
