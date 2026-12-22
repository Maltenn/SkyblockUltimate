package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.List;

class FameStateTest {
    static final FameReading FULL = new FameReading("Councilor", 86820000, "Minister", 100000000,
            2.592, 100, 12442, List.of());

    @Test
    void codecAndProfiles() {
        var s = FameState.EMPTY;
        for (int i = 0; i < 11; i++) s = s.read(FULL, "id" + i, i);
        s = s.spend(42);
        assertEquals(10, s.factors().size());
        assertFalse(s.factors().containsKey("id0"));
        assertEquals(1.2, s.rates("id1").factor());
        assertNull(s.rates("id0").current());
        assertTrue(FameLines.build(s, s.rates("id0"), false).stream().anyMatch(l -> l.text().equals("Next: Fame ×2.2")));
        assertEquals(s, FameState.decode(s.encode()));
        for (var broken : List.of("bad", "rank=x", s.encode() + ";factor.bad=NaN", s.encode().replace("2.592", "oops"))) {
            assertEquals(FameState.EMPTY, FameState.decode(broken));
        }
        assertEquals(s, s.read(FameReading.rankOnly("Councilor", List.of()), "id1", 50));
        var higher = s.read(FameReading.rankOnly("Minister", List.of()), "id1", 51);
        assertEquals(-1, higher.total());
        assertFalse(higher.estimated());
        assertEquals(2.64, higher.rates("id1").current(), 0.00001);
    }

    @Test
    void votesAndInvalidMultiplier() {
        var state = FameState.EMPTY.read(FameReadingTest.read("booster_cookie", "Your rank: Statesperson",
                "Your total: 22,000,000 Fame", "Next rank: Senator", "Bits Multiplier: 7x"), "p", 2);
        var lines = FameLines.build(state, state.rates("p"), true);
        assertTrue(lines.stream().anyMatch(l -> l.text().equals("Votes 75 → 100")));
        assertFalse(lines.stream().anyMatch(l -> l.text().contains("×")));
    }
}
