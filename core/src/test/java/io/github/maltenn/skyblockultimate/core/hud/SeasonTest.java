package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import java.time.LocalDate;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class SeasonTest {
    private static void span(Season season, String first, String last) {
        LocalDate from = LocalDate.parse(first);
        LocalDate to = LocalDate.parse(last);
        assertNull(Season.on(from.minusDays(1)), first);
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            assertEquals(season, Season.on(day), day.toString());
        }
        assertNull(Season.on(to.plusDays(1)), last);
    }

    @Test
    void eachHolidayHasItsDays() {
        span(Season.HALLOWEEN, "2026-10-18", "2026-11-01");
        span(Season.CHRISTMAS, "2026-12-01", "2027-01-01");
        span(Season.EASTER, "2027-03-21", "2027-03-29");
    }

    @Test
    void easterMovesWithTheMoon() {
        assertEquals(LocalDate.of(2000, 4, 23), Season.easterSunday(2000));
        assertEquals(LocalDate.of(2024, 3, 31), Season.easterSunday(2024));
        assertEquals(LocalDate.of(2025, 4, 20), Season.easterSunday(2025));
        assertEquals(LocalDate.of(2026, 4, 5), Season.easterSunday(2026));
        assertEquals(LocalDate.of(2038, 4, 25), Season.easterSunday(2038));
    }

    @Test
    void nothingStandsWhereTextDoesOrOverWhatIsAbove() {
        for (Season season : Season.values()) {
            for (int width = 0; width <= 320; width += 7) {
                for (int room = 0; room <= SeasonEdge.ABOVE; room++) {
                    for (boolean badge : new boolean[] {false, true}) {
                        int free = room % 2 == 0 ? SeasonEdge.CARD_ROWS : SeasonEdge.FREE_ROWS;
                        int[][] strip = SeasonEdge.pixels(season, width, room, badge, free, room);
                        String at = season + " " + width + " wide, room " + room;
                        for (int y = 0; y < strip.length; y++) {
                            for (int x = 0; x < width; x++) {
                                if (strip[y][x] == 0) {
                                    continue;
                                }
                                assertTrue(y >= SeasonEdge.ABOVE - room, at + ": over the card at row " + y);
                                int inside = y - SeasonEdge.ABOVE;
                                assertTrue(inside < free || x < SeasonEdge.FREE_COLUMNS
                                        || x >= width - SeasonEdge.FREE_COLUMNS, at + ": on the text at " + x + "," + inside);
                                assertTrue(!badge || x >= 11, at + ": on the badge at " + x);
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void aCardOfUsualSizeIsDressedAndAnotherVariantDiffers() {
        for (Season season : Season.values()) {
            int[][] strip = SeasonEdge.pixels(season, 130, 8, false, SeasonEdge.CARD_ROWS, 0);
            assertTrue(Arrays.stream(strip).flatMapToInt(Arrays::stream).filter(c -> c != 0).count() > 60, season.toString());
            assertTrue(!Arrays.deepEquals(strip, SeasonEdge.pixels(season, 130, 8, false, SeasonEdge.CARD_ROWS, 1)), season.toString());
        }
    }

    @Test
    void aStripIsMadeOnceAndDrawnTheSame() {
        var edge = new SeasonEdge();
        var first = new RecordingPainter();
        var second = new RecordingPainter();
        edge.paint(first, Season.CHRISTMAS, 120.2f, 8, false, true, 0);
        edge.paint(second, Season.CHRISTMAS, 120, 8.7f, false, true, 4);
        assertArrayEquals(first.calls.toArray(), second.calls.toArray());
        assertTrue(first.calls.size() < 260, first.calls.size() + " rectangles for one card");
    }
}
