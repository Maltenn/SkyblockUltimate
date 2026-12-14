package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import java.util.Map;
import org.junit.jupiter.api.Test;

class VanillaLayoutTest {
    private static final VanillaLayout.State NONE = VanillaLayout.State.DEFAULT;

    private static VanillaLayout.State with(int bosses, int lines, int sidebarWidth, int good, int bad, int heartRows,
            boolean armor, int actionBar, int title, int subtitle) {
        return new VanillaLayout.State(bosses, lines, sidebarWidth, 320, 180, 1, good, bad, heartRows, armor,
                actionBar, title, subtitle);
    }

    @Test
    void everyElementHasARect() {
        Map<VanillaElement, Rect> rects = VanillaLayout.compute(480, 270, NONE);
        assertEquals(VanillaElement.values().length, rects.size());
        assertEquals(new Rect(149, 248, 182, 22), rects.get(VanillaElement.HOTBAR));
        assertEquals(new Rect(149, 231, 182, 10), rects.get(VanillaElement.HEALTH_AND_FOOD));
    }

    @Test
    void bossBarsGrowDownwards() {
        assertEquals(new Rect(149, 3, 182, 14), VanillaLayout.compute(480, 270, NONE).get(VanillaElement.BOSS_BAR));
        assertEquals(new Rect(149, 3, 182, 52),
                VanillaLayout.compute(480, 270, with(3, 0, 0, 0, 0, 1, false, 0, 0, 0)).get(VanillaElement.BOSS_BAR));
    }

    @Test
    void sidebarFollowsVanillasCentring() {
        // 15 lines of 9: bottom at 135 + 45 = 180, title row 10 above the lines.
        Rect sidebar = VanillaLayout.compute(480, 270, with(0, 15, 100, 0, 0, 1, false, 0, 0, 0))
                .get(VanillaElement.SIDEBAR);
        assertEquals(new Rect(375, 35, 104, 145), sidebar);
    }

    @Test
    void effectsHeartsAndChat() {
        Map<VanillaElement, Rect> rects = VanillaLayout.compute(480, 270, with(0, 0, 0, 3, 1, 3, true, 0, 0, 0));
        assertEquals(new Rect(405, 1, 74, 50), rects.get(VanillaElement.STATUS_EFFECTS));
        // Three heart rows 9 apart plus the armour row: 28 higher than one row.
        assertEquals(new Rect(149, 203, 182, 38), rects.get(VanillaElement.HEALTH_AND_FOOD));
        assertEquals(new Rect(0, 50, 332, 180), rects.get(VanillaElement.CHAT));
        Rect onlyBad = VanillaLayout.compute(480, 270, with(0, 0, 0, 0, 2, 1, false, 0, 0, 0))
                .get(VanillaElement.STATUS_EFFECTS);
        assertEquals(new Rect(430, 27, 49, 24), onlyBad);
    }

    @Test
    void textElementsUseTheirMeasuredWidth() {
        Map<VanillaElement, Rect> rects = VanillaLayout.compute(480, 270, with(0, 0, 0, 0, 0, 1, false, 200, 40, 60));
        assertEquals(new Rect(140, 198, 200, 9), rects.get(VanillaElement.ACTION_BAR));
        assertEquals(new Rect(160, 95, 160, 68), rects.get(VanillaElement.TITLE));
    }
}
