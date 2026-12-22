package io.github.maltenn.skyblockultimate.platform.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import java.util.List;
import org.junit.jupiter.api.Test;

class PanelSpotTest {
    /** A six-row chest in a 1920 x 1080 window at GUI scales 2, 3 and 4. */
    private static final int[][] SCREENS = {{960, 540}, {640, 360}, {480, 270}};

    private static Rect frame(int[] screen) {
        return new Rect((screen[0] - 176) / 2f, (screen[1] - 222) / 2f, 176, 222);
    }

    /** The slot's tooltip as TooltipStyle attaches it: right of the slot, or left when there is no room. */
    private static Rect tooltip(Rect slot, int width, int height, int[] screen) {
        float x = slot.right() + 12;
        if (x + width > screen[0] - 5) x = slot.x() - 12 - width;
        return new Rect(Math.clamp(x, 5, Math.max(5, screen[0] - 5 - width)),
                Math.clamp(slot.y(), 5, Math.max(5, screen[1] - 5 - height)), width, height);
    }

    @Test void hoverPreviewNeverMeetsTheTooltipOrItsSlotAtAnyScale() {
        for (int[] screen : SCREENS) {
            Rect frame = frame(screen);
            for (int column = 0; column < 9; column++) {
                for (int row = 0; row < 6; row++) {
                    Rect slot = new Rect(frame.x() + 7 + 18 * column, frame.y() + 17 + 18 * row, 18, 18);
                    for (int width : new int[] {110, 160, 206}) {
                        Rect tip = tooltip(slot, width, 150, screen);
                        Rect home = new Rect(frame.x() - 6 - 128, slot.y(), 128, 120);
                        Rect at = new PanelSpot(home, frame, tip, List.of(slot), true, screen[0], screen[1]).place(null);
                        String where = screen[0] + " wide, column " + column + ", row " + row + ", tooltip " + width;
                        assertEquals(0, PanelSpot.shared(at, tip), where);
                        assertEquals(0, PanelSpot.shared(at, slot), where);
                        assertTrue(at.x() >= 2 && at.y() >= 2 && at.right() <= screen[0] - 2
                                && at.bottom() <= screen[1] - 2, where + ": " + at);
                    }
                }
            }
        }
    }

    @Test void aStandingPanelLeavesTheTooltipButNeverCoversTheMenu() {
        int[] screen = SCREENS[1];
        Rect frame = frame(screen);
        Rect home = new Rect(frame.right() + 6, frame.y(), 110, 90);
        Rect tip = new Rect(frame.right() - 20, frame.y() + 20, 200, 120);
        Rect at = new PanelSpot(home, frame, tip, List.of(), false, screen[0], screen[1]).place(home);
        assertEquals(0, PanelSpot.shared(at, tip));
        assertEquals(0, PanelSpot.shared(at, frame));
        // Below the tooltip on its own side is nearer than the other side of the menu.
        assertEquals(new Rect(home.x(), tip.bottom() + PanelSpot.GAP, 110, 90), at);
    }

    @Test void staysHomeWithoutATooltipAndStillWhileTooltipsPass() {
        int[] screen = SCREENS[1];
        Rect frame = frame(screen);
        Rect home = new Rect(frame.right() + 6, frame.y(), 110, 90);
        Rect moved = new Rect(frame.x() - 6 - 110, frame.y(), 110, 90);
        assertEquals(home, new PanelSpot(home, frame, Rect.EMPTY, List.of(), false, screen[0], screen[1]).place(moved));
        Rect away = new Rect(frame.x() + 20, frame.y() + 130, 120, 60);
        assertEquals(moved, new PanelSpot(home, frame, away, List.of(), false, screen[0], screen[1]).place(moved));
        assertEquals(home, new PanelSpot(home, frame, away, List.of(), false, screen[0], screen[1]).place(null));
    }

    @Test void withoutAnyRoomAStandingPanelStaysOffTheMenu() {
        Rect frame = frame(SCREENS[2]);
        Rect home = new Rect(frame.right() + 6, frame.y(), 140, 200);
        Rect tip = new Rect(frame.right() - 60, 5, 206, 260);
        Rect left = new Rect(2, 2, 144, 266);
        Rect at = new PanelSpot(home, frame, tip, List.of(left), false, 480, 270).place(null);
        assertEquals(0, PanelSpot.shared(at, frame));
        assertEquals(0, PanelSpot.shared(at, left));
    }

    @Test void buttonsAndTheSearchBoxAreLeftAlone() {
        int[] screen = SCREENS[1];
        Rect frame = frame(screen);
        Rect box = new Rect(frame.x() - 4 - 120, frame.y(), 120, 14);
        Rect home = new Rect(frame.x() - 6 - 128, frame.y() + 5, 128, 60);
        Rect at = new PanelSpot(home, frame, Rect.EMPTY, List.of(box), true, screen[0], screen[1]).place(null);
        assertEquals(new Rect(home.x(), box.bottom() + PanelSpot.GAP, 128, 60), at);
    }

    @Test void aCardTallerThanTheScreenStartsAtItsTop() {
        Rect frame = frame(SCREENS[2]);
        Rect home = new Rect(2, 80, 100, 400);
        assertEquals(2, new PanelSpot(home, frame, Rect.EMPTY, List.of(), false, 480, 270).place(null).y());
    }

    @Test void aRowsTooltipLeavesItsCardReadableAtAnyScale() {
        for (int[] screen : SCREENS) {
            for (float x : new float[] {2, screen[0] / 2f + 94, screen[0] - 146}) {
                Rect card = new Rect(x, 40, Math.min(144, screen[0] - 2 - x), 68);
                Rect tip = PanelSpot.beside(card, 60, 206, 124, screen[0], screen[1], 5);
                assertEquals(0, PanelSpot.shared(card, tip), screen[0] + " wide, card at " + x);
                assertTrue(tip.x() >= 5 && tip.right() <= screen[0] - 5 && tip.y() >= 5 && tip.bottom() <= screen[1] - 5,
                        screen[0] + " wide, card at " + x + ": " + tip);
            }
        }
    }
}
