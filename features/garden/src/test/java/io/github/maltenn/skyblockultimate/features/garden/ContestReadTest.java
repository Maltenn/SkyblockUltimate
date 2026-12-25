package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.ContestRead.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;
import org.junit.jupiter.api.Test;

class ContestReadTest {
    private static final String DATE = "Early  Spring 17th, Year 473";
    private static final String CROP = "Melon  Slice Contest";
    private static final String CLAIM = "Click to claim reward!";

    private static Optional<Entry> icon(String name, String... lore) {
        return read(new MenuItem(12, "minecraft:paper", Optional.empty(), 1, name, List.of(lore)));
    }

    @Test void fullIcon() {
        var e = icon(DATE, CROP, "Your score:  1,240,000", "You placed in the GOLD bracket!",
                CLAIM, "PLATINUM (Top 2%): 1,271,000", "BRONZE (Top 60%): 20").orElseThrow();
        assertEquals(12, e.slot());
        assertEquals(473, e.date().year());
        assertEquals(17, e.date().day());
        assertEquals("Early Spring", e.date().season().displayName());
        assertEquals("Melon Slice", e.crop());
        assertEquals(1240000, e.score().orElseThrow());
        assertEquals(Bracket.GOLD, e.bracket().orElseThrow());
        assertEquals(Map.of(Bracket.PLATINUM, 1271000L, Bracket.BRONZE, 20L), e.thresholds());
        assertTrue(e.claimable());
    }

    @Test void optionalLore() {
        var e = icon(DATE, CROP, "Your score: 101").orElseThrow();
        assertFalse(e.claimable());
        assertTrue(e.bracket().isEmpty());
        assertTrue(e.thresholds().isEmpty());
        assertEquals("-", ContestCards.mark(e, true, true).orElseThrow().text().orElseThrow());
        var unknown = icon(DATE, CROP, "Your score: ?", CLAIM).orElseThrow();
        assertTrue(unknown.score().isEmpty());
        assertTrue(unknown.claimable());
    }

    @Test void rejectButtonsAndInvalidData() {
        for (var name : List.of("Claim your rewards!", " ", "Claim All", "Spring 32nd, Year 473",
                "May 1st, Year 473", "Spring 1st, Year 999999999999999999999")) {
            assertTrue(icon(name, CROP).isEmpty());
        }
        assertTrue(icon(DATE, CLAIM).isEmpty());
        assertTrue(icon(DATE, CROP, "Your score: 9223372036854775808").isEmpty());
    }

    @Test void aContestUnderFinneganGetsAPlus() {
        var e = icon(DATE, CROP, "You placed in the GOLD bracket!").orElseThrow();
        assertEquals("G", ContestCards.mark(e, true, false, false).orElseThrow().text().orElseThrow());
        assertEquals("G+", ContestCards.mark(e, true, false, true).orElseThrow().text().orElseThrow());
        assertEquals(Optional.empty(), ContestCards.mark(e, false, false, true));
    }
}
