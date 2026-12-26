package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class MuseumGoalTest {
    @Test void taskXpAloneDeterminesUnlockAndReachableCap() {
        var book = new MuseumBook();
        book.milestone = 11L;
        assertNull(MuseumGoal.next(book));
        book.xpTotal = 3698L;
        book.xp = 716L;
        assertEquals(new MuseumGoal("The Hex", 84), MuseumGoal.next(book));
        book.xp = 800L;
        assertEquals(new MuseumGoal("Premier Bank and Shen's Auction", 200), MuseumGoal.next(book));
        book.xp = 2401L;
        assertEquals(new MuseumGoal("Milestone 36", 1199), MuseumGoal.next(book));
        book.xpTotal = 3117L;
        assertEquals(new MuseumGoal("Milestone 31", 699), MuseumGoal.next(book));
        book.xp = 3100L;
        assertNull(MuseumGoal.next(book));
        book.xp = 3117L;
        assertNull(MuseumGoal.next(book));
    }

    private static MuseumRanking.Row row(int xp, double cost) {
        return new MuseumRanking.Row(new MuseumChains.Entry("X", xp, "", false, false, List.of("X")),
                "Sword", cost, false);
    }

    @Test void onlyCountThroughTheFirstVisibleRowThatReachesTheGoal() {
        var goal = new MuseumGoal("The Hex", 84);
        var first = row(40, 1_000_000);
        var second = row(40, 1_500_000);
        var unknown = row(4, Double.POSITIVE_INFINITY);
        assertEquals("The Hex in 84 XP", goal.line(List.of(first, second)));
        assertEquals("The Hex in 84 XP · 3 donations, 4.2M",
                goal.line(List.of(first, second, row(5, 1_700_000), unknown)));
        assertEquals("The Hex in 84 XP · 3 donations, 2.5M+", goal.line(List.of(first, second, unknown)));
        assertEquals("The Hex in 84 XP", goal.line(List.of(row(84, Double.POSITIVE_INFINITY))));
        assertEquals("The Hex in 84 XP · 1 donation", goal.line(List.of(row(84, 0))));
    }
}
