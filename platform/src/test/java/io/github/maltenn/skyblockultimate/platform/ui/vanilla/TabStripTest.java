package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.world.NameTagText;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** The side strip's places; without the game every letter is 6 px wide. */
class TabStripTest {
    private static final List<String> ABOUT = List.of("mini12AB", "Kiwi, level 246, bank 24.6M", "Bee, level 100, max");
    private static final int[][] SCREENS = {{480, 270}, {640, 360}, {854, 480}, {960, 540}};

    private static TabHalves.Block section(int number, int rows) {
        List<TabListStyle.Row> lines = IntStream.range(0, rows).mapToObj(i ->
                new TabListStyle.Row(TabListStyle.Kind.LABELLED, "Label", "12", null, null, 100)).toList();
        return new TabHalves.Block("Section " + number, "", 0xFFFFFFFF, lines);
    }

    private static List<TabHalves.Block> sections(int... rows) {
        return IntStream.range(0, rows.length).mapToObj(i -> section(i, rows[i])).toList();
    }

    private static TabListStyle.Row player(String name, boolean near) {
        return new TabListStyle.Row(TabListStyle.Kind.PLAYER, name, "214", null, null, 0, null, 0, near);
    }

    /** Names of 3 to 16 letters. */
    private static TabHalves.Block players(String title, int counted, int named) {
        List<TabListStyle.Row> rows = IntStream.range(0, named).mapToObj(i -> player("abcdefghijklmnop".substring(0, 3 + i * 7 % 14), false))
                .toList();
        return new TabHalves.Block(title, String.valueOf(counted), 0xFFFFFFFF, rows);
    }

    private static Rect bars(int width, int height) {
        return new Rect(width / 2f - 91, height - 50, 182, 50);
    }

    private static TabStrip.Fit fit(TabNames.Way way, List<TabHalves.Block> players, List<TabHalves.Block> sections, int[] screen) {
        return TabStrip.fit(way, players, sections, ABOUT, "Dwarven Mines", screen[0], screen[1], false, bars(screen[0], screen[1]));
    }

    @Test
    void everybodyTheListCountsIsNamedOrCounted() {
        for (TabNames.Way way : TabNames.Way.values()) {
            for (int[] screen : SCREENS) {
                for (int count : new int[] {1, 2, 6, 23, 48, 80, 120}) {
                    for (int unseen : new int[] {0, 5}) {
                        String what = way + " " + count + "+" + unseen + " on " + screen[0];
                        var fit = fit(way, List.of(players("Players", count + unseen, count)), sections(4, 3, 8, 5, 4, 2, 2, 2), screen);
                        if (fit == null) {
                            assertTrue(screen[0] == 480 && way == TabNames.Way.BESIDE, what + " has no room");
                            continue;
                        }
                        var crowd = fit.people().getFirst().crowd();
                        assertEquals(count + unseen, crowd.shown() + crowd.more(), what);
                        assertEquals(crowd.shown(), crowd.cells().stream().map(TabNames.Cell::player).filter(p -> p >= 0).distinct().count(),
                                what + " names nobody twice");
                        assertEquals(crowd.more() > 0, crowd.cells().getLast().player() == TabNames.MORE, what);
                        apart(fit, screen, what);
                    }
                }
            }
        }
    }

    /** Nothing lies on anything else, and all of it is on the strip and the strip on the screen. */
    private static void apart(TabStrip.Fit fit, int[] screen, String what) {
        List<Rect> all = new ArrayList<>();
        for (int c = 0; c < fit.columns().size(); c++) {
            all.add(new Rect(fit.lefts()[c], fit.top(), fit.widths()[c], TabHalves.height(fit.columns().get(c), fit.line())));
        }
        for (var people : fit.people()) {
            all.add(new Rect(people.x(), people.y(), people.width(), fit.line() + 1));
            for (var cell : people.crowd().cells()) {
                all.add(new Rect(people.x() + cell.x(), people.y() + fit.line() + 1 + cell.row() * fit.line(), cell.width(), fit.line()));
            }
        }
        for (int i = 0; i < all.size(); i++) {
            Rect one = all.get(i);
            assertTrue(one.x() >= TabHalves.PAD && one.right() <= fit.width() - TabHalves.PAD + 0.01f && one.y() >= TabHalves.PAD
                    && one.bottom() <= fit.height() - TabHalves.PAD + 0.01f, what + ": " + one + " leaves " + fit.width() + " x " + fit.height());
            for (int j = i + 1; j < all.size(); j++) {
                assertFalse(one.intersects(all.get(j)), what + ": " + one + " and " + all.get(j));
            }
        }
        assertTrue(fit.width() <= screen[0] && fit.height() <= screen[1], what);
    }

    @Test
    void aFullLobbyIsAllThereAndOffTheBarsOnAFullHdScreen() {
        var fit = fit(TabNames.Way.UNDER, List.of(players("Players", 23, 23)), sections(4, 3, 8, 5, 4, 2, 2, 2), new int[] {960, 540});
        assertEquals(0, fit.hidden());
        assertFalse(new Rect(0, 0, fit.width(), fit.height()).intersects(bars(960, 540)));
        assertTrue(fit.levels(), "with room to spare the levels stay");
        var small = fit(TabNames.Way.UNDER, List.of(players("Players", 80, 80)), sections(4, 3, 3), new int[] {960, 540});
        assertEquals(0, small.hidden());
    }

    @Test
    void twoListsStandUnderEachOther() {
        for (int[] screen : SCREENS) {
            var fit = fit(TabNames.Way.UNDER, List.of(players("Coop", 3, 3), players("Guests", 5, 5)), sections(4, 3), screen);
            assertEquals(2, fit.people().size());
            assertTrue(fit.people().getLast().y() > fit.people().getFirst().y());
            apart(fit, screen, "two lists");
        }
    }

    @Test
    void sectionsTakeTheLeastHeightAColumnCountAllows() {
        assertEquals(List.of(2, 1), TabStrip.pack(sections(1, 1, 5), 11, 2).stream().map(List::size).toList());
        assertEquals(1, TabStrip.pack(sections(1, 1, 5), 11, 1).size());
        assertNull(fit(TabNames.Way.UNDER, List.of(players("Players", 1, 1)), sections(60, 60, 60, 60, 60), new int[] {480, 270}));
        assertNotNull(TabStrip.fit(TabNames.Way.UNDER, List.of(), List.of(), List.of(), "", 480, 270, true, null));
    }

    @Test
    void youAndYourPartyComeFirstAndThenWhoYouMarked() {
        var marked = new TabListStyle.Row(TabListStyle.Kind.PLAYER, "Marked", "1", null, null, 0, new NameTagText.Span("carry", 1, false), 0, false);
        var block = new TabHalves.Block("Players", "4", 0, List.of(player("Oakstep", false), marked, player("Mallow", false), player("Corvid", true)));
        assertEquals(List.of("Corvid", "Marked", "Oakstep", "Mallow"),
                TabStrip.nearFirst(List.of(block)).getFirst().rows().stream().map(TabListStyle.Row::left).toList());
    }

    @Test
    void theStripIsLaidOutAgainOnlyWhenItSaysSomethingElse() {
        var players = List.of(players("Players", 23, 23));
        var says = TabStrip.says("Garden", ABOUT, players, sections(2, 3));
        assertEquals(says, TabStrip.says("Garden", ABOUT, List.of(players("Players", 23, 23)), sections(2, 3)));
        assertFalse(says.equals(TabStrip.says("Garden", ABOUT, List.of(players("Players", 24, 23)), sections(2, 3))));
        assertFalse(says.equals(TabStrip.says("Garden", ABOUT, players, sections(2, 4))));
    }

    @Test
    void aCountAheadOfItsRowsIsSaidInTheHalvesToo() {
        var block = TabHalves.everyone(List.of(players("Players", 23, 18))).getFirst();
        assertEquals("+5 more", block.rows().getLast().left());
        assertEquals(18, TabHalves.everyone(List.of(players("Players", 17, 18))).getFirst().rows().size());
        assertEquals(6, TabHalves.count("", 6));
        assertEquals(6, TabHalves.count("6/80", 6));
    }

    @Test
    void theWayIsTheDesignUnlessASampleIsAskedFor() {
        assertEquals(TabNames.Way.UNDER, TabStrip.way);
        assertEquals(TabNames.Way.BESIDE, TabStrip.sample("beside"));
        assertEquals(TabNames.Way.UNDER, TabStrip.sample(""));
    }
}
