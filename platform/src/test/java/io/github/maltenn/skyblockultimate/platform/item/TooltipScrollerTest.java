package io.github.maltenn.skyblockultimate.platform.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.TooltipScroll.Rules;
import org.junit.jupiter.api.Test;

class TooltipScrollerTest {
    private final TooltipScroller scroll = new TooltipScroller();

    TooltipScrollerTest() {
        scroll.rules(new Rules(20, true));
    }

    private int[] place(int width, int height, long now) {
        return scroll.place(16, -133, width, height, 480, 270, 4, now);
    }

    private int top(long id, long now, int height) {
        scroll.observe(id, now, false, true);
        return place(100, height, now)[1];
    }

    @Test
    void fittingAndUnobservedPlacementsStayVanilla() {
        assertEquals(-133, top(1, 0, 200));
        assertFalse(scroll.wheel(0, -1, false, 0));
        assertFalse(scroll.page(1, 0));
        assertEquals(4, top(1, 10, 400));
        assertArrayEquals(new int[] {16, -133}, place(100, 400, 11));
    }

    @Test
    void ownsWheelAtBothEdgesButCountsOnlyMovement() {
        assertEquals(4, top(1, 10, 400));
        assertTrue(scroll.wheel(0, 1, false, 10));
        assertEquals(0, scroll.scrollY());
        assertTrue(scroll.wheel(0, -1, false, 10));
        assertEquals(20, scroll.scrollY());
        assertEquals(-16, top(1, 11, 400));
        assertTrue(scroll.wheel(0, -50, false, 11));
        assertEquals(138, scroll.overflowY());
        assertEquals(266, top(1, 12, 400) + 400);
        assertTrue(scroll.wheel(0, -1, false, 12));
        assertFalse(scroll.page(1, 12));
        assertEquals(2, scroll.moves());
    }

    @Test
    void wheelBurstDuringEasingReachesExactBottomOnBothPlacementCalls() {
        int height = 410;
        assertEquals(4, top(1, 0, height));
        assertTrue(scroll.wheel(0, -1, false, 0));
        scroll.observe(1, 15, false, false);
        assertEquals(-1, place(100, height, 15)[1]);
        for (int i = 0; i < 7; i++) assertTrue(scroll.wheel(0, -1, false, 15));
        assertEquals(148, scroll.scrollY());
        assertEquals(8, scroll.moves());
        for (int frame = 1; frame <= 40; frame++) {
            long now = 15L * (frame + 1);
            scroll.observe(1, now, false, false);
            int overlay = place(100, height, now)[1];
            assertEquals(overlay, place(100, height, now)[1]);
        }
        assertEquals(270 - 4, place(100, height, 615)[1] + height);
    }

    @Test
    void pagesOverlapAndChatKeepsItsKeys() {
        top(1, 1, 600);
        assertTrue(scroll.page(1, 1));
        assertEquals(242, scroll.scrollY());
        assertTrue(scroll.page(1, 1));
        assertEquals(338, scroll.scrollY());
        assertTrue(scroll.page(-1, 1));
        assertEquals(96, scroll.scrollY());
        scroll.observe(1, 2, true, true);
        place(100, 600, 2);
        assertFalse(scroll.page(1, 2));
        assertTrue(scroll.wheel(0, -1, false, 2));
        scroll.rules(new Rules(20, false));
        assertFalse(scroll.wheel(0, -1, false, 2));
    }

    @Test
    void refreshClampsAndNewHoverResets() {
        top(1, 0, 400);
        scroll.wheel(0, -3, false, 0);
        assertEquals(-56, top(1, 200, 500));
        assertEquals(-34, top(1, 201, 300));
        assertEquals(38, scroll.scrollY());
        assertEquals(4, top(2, 202, 400));
        scroll.wheel(0, -1, false, 202);
        assertFalse(scroll.wheel(0, -1, false, 403));
        assertFalse(scroll.page(1, 403));
        assertEquals(4, top(2, 403, 400));
        scroll.observe(2, 404, false, false);
        assertFalse(scroll.wheel(0, -1, false, 404));
    }

    @Test
    void horizontalOrShiftUsesWidthOnlyWhenNeeded() {
        scroll.observe(1, 0, false, true);
        assertEquals(4, place(600, 400, 0)[0]);
        assertEquals(128, scroll.overflowX());
        assertTrue(scroll.wheel(0, -1, true, 0));
        assertTrue(scroll.wheel(-1, 0, false, 0));
        scroll.observe(1, 1, false, true);
        assertArrayEquals(new int[] {-36, 4}, place(600, 400, 1));
        assertEquals(4, top(1, 2, 400));
        assertTrue(scroll.wheel(0, -1, true, 2));
        assertEquals(20, scroll.scrollY());
    }

    @Test
    void easingAdvancesOnlyOncePerObservation() {
        top(1, 0, 400);
        scroll.wheel(0, -1, false, 0);
        scroll.observe(1, 30, false, false);
        assertEquals(-6, place(100, 400, 30)[1]);
        assertEquals(-6, place(100, 400, 30)[1]);
        scroll.observe(1, 90, false, false);
        assertEquals(-16, place(100, 400, 90)[1]);
        scroll.wheel(0, -1, false, 90);
        assertEquals(-36, top(1, 91, 400));
    }

    @Test
    void closingClearsBothPlacementAndInput() {
        top(1, 1, 400);
        scroll.page(1, 1);
        scroll.close();
        assertEquals(0, scroll.scrollY());
        assertEquals(-133, top(1, 2, 400));
        assertFalse(scroll.page(1, 2));
        assertFalse(scroll.wheel(0, -1, false, 2));
    }

    @Test
    void reversedTurnsTheWheelAroundButNotThePageKeys() {
        scroll.rules(new Rules(20, true, true));
        scroll.observe(1, 0, false, true);
        scroll.place(10, -50, 100, 500, 400, 300, 4, 0);
        assertTrue(scroll.wheel(0, 1, false, 0));
        assertEquals(20, scroll.scrollY());
        assertTrue(scroll.page(1, 0));
        assertTrue(scroll.scrollY() > 20);
    }
}
