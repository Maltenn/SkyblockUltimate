package io.github.maltenn.skyblockultimate.platform.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PanelSpotTest {
    @Test void widePanelsClearBothTheFrameAndTwoRowsOfTabs() {
        Rect frame = frame(SCREENS[2]);
        for (int count : new int[] {0, 14}) {
            var rail = MenuButtonsLayout.fit(frame, 480, 270, count, List.of(), "top");
            var room = PanelRoom.measure(frame, 480, 270, rail, Rect.EMPTY, null);
            assertEquals(144, room.left().width());
            assertEquals(144, room.right().width());
            for (int width : new int[] {234, 242}) {
                var taken = count == 0 ? List.<Rect>of() : List.of(rail.occupied());
                Rect at = room.place(new Size(room.maxWidth(), 300), width, frame.y(), Rect.EMPTY, taken, null, 0, 0);
                assertEquals(new Rect(334, 2, 144, 300), at);
                assertTrue(taken.stream().noneMatch(at::intersects));
                assertEquals(0, PanelSpot.shared(at, frame));
            }
        }
    }

    @Test void everyChestSizeAndButtonLayoutLeavesAUsableSide() {
        for (int[] screen : SCREENS) {
            int w = screen[0];
            int h = screen[1];
            for (int rows = 1; rows <= 6; rows++) {
                int height = 114 + 18 * rows;
                Rect frame = new Rect((w - 176) / 2, (h - height) / 2, 176, height);
                var right = MenuButtonsLayout.fit(frame, w, h, 8, List.of(), "side");
                var left = MenuButtonsLayout.fit(frame, w, h, 8, List.of(right.occupied()), "side");
                assertEquals("left", left.side());
                for (var rail : List.of(MenuButtonsLayout.EMPTY, right, left,
                        MenuButtonsLayout.fit(frame, w, h, 8, List.of(), "top"),
                        MenuButtonsLayout.fit(frame, w, h, 14, List.of(), "top"))) {
                    float above = frame.y() - (rail.side().equals("top") ? 20 : 0) - 18;
                    Rect box = above < 2 && rail != left ? new Rect(frame.x() - 124, frame.y(), 120, 14)
                            : new Rect(frame.x() + 8, Math.max(2, above), 160, 14);
                    for (Rect search : List.of(Rect.EMPTY, box)) {
                        var room = PanelRoom.measure(frame, w, h, rail, search, null);
                        var taken = new ArrayList<Rect>();
                        if (rail.occupied().width() > 0) taken.add(rail.occupied());
                        if (search.width() > 0) taken.add(search);
                        if (search.x() < frame.x() && search.width() > 0) {
                            assertEquals(search.bottom() + PanelSpot.GAP, room.left().y());
                        }
                        for (int width : new int[] {100, 144, 145, 234, 242}) {
                            for (int tall : new int[] {60, 150, 300}) {
                                float fitted = Math.min(width, room.maxWidth());
                                Rect at = room.place(new Size(fitted, tall), width, frame.y(), Rect.EMPTY, taken, null, 0, 0);
                                assertTrue(at != null && at.x() >= 2 && at.right() <= w - 2 && at.y() >= 2);
                                assertEquals(fitted, at.width());
                                assertEquals(tall, at.height());
                                assertTrue(!at.intersects(frame) && taken.stream().noneMatch(at::intersects));
                                if (width > room.maxWidth()) {
                                    assertEquals(rail != right, at.x() > frame.right());
                                    continue;
                                }
                                float x = frame.right() + 6 + (rail == right ? 88 : 0);
                                if (x + width > w - 2) x = frame.x() - 6 - width - (rail == left ? 88 : 0);
                                Rect home = new Rect(x, frame.y(), width, tall);
                                Rect old = new PanelSpot(home, frame, Rect.EMPTY, taken, false, w, h).place(null);
                                if (!old.intersects(frame) && taken.stream().noneMatch(old::intersects)) assertEquals(old, at);
                            }
                        }
                    }
                }
            }
        }
    }

    @Test void aTallPreviewStillLeavesRoomBelowItWhenTheListTakesTheOtherSide() {
        Rect frame = frame(SCREENS[2]);
        var rail = MenuButtonsLayout.fit(frame, 480, 270, 8, List.of(), "side");
        Rect preview = new Rect(2, 44, 144, 152);
        Rect search = new Rect(28, 24, 120, 14);
        var room = PanelRoom.measure(frame, 480, 270, rail, search, preview);
        assertEquals(56, room.right().width());
        assertEquals(new Rect(2, 200, 144, 68), room.left());
        assertEquals(new Rect(2, 200, 144, 300), room.place(new Size(144, 300), 242, 24, Rect.EMPTY,
                List.of(rail.occupied(), preview, search), null, 0, 0));
    }

    @Test void theHeightLimitIsThatOfTheSideThePanelTakes() {
        Rect frame = frame(new int[] {480, 270});
        var room = PanelRoom.measure(frame, 480, 270, MenuButtonsLayout.EMPTY, Rect.EMPTY, null);
        for (float natural : new float[] {80, 140, 300}) {
            Rect side = room.side(natural);
            assertEquals(side.height(), room.maxHeight(natural));
            var size = new Size(Math.min(natural, side.width()), side.height());
            Rect at = room.place(size, natural, 0, Rect.EMPTY, List.of(), null, 0, 0);
            assertNotNull(at);
            assertTrue(at.y() >= 0 && at.bottom() <= 270 && !at.intersects(frame), at.toString());
        }
    }

    @Test void heldPanelsYieldToAPreviewAndTinyScreensHaveNoRoom() {
        Rect frame = frame(SCREENS[2]);
        Rect last = new Rect(334, 24, 144, 60);
        Size size = new Size(144, 60);
        var room = PanelRoom.measure(frame, 480, 270, MenuButtonsLayout.EMPTY, Rect.EMPTY, null);
        assertEquals(last, room.place(size, 242, 24, last, List.of(), last, 350, 40));
        Rect preview = new Rect(330, 6, 148, 260);
        room = PanelRoom.measure(frame, 480, 270, MenuButtonsLayout.EMPTY, Rect.EMPTY, preview);
        assertEquals(new Rect(2, 24, 144, 60),
                room.place(size, 242, 24, last, List.of(preview), last, 350, 40));
        room = PanelRoom.measure(frame(new int[] {300, 270}), 300, 270, MenuButtonsLayout.EMPTY, Rect.EMPTY, null);
        assertNull(room.place(new Size(54, 60), 242, 24, Rect.EMPTY, List.of(), null, 0, 0));
    }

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
