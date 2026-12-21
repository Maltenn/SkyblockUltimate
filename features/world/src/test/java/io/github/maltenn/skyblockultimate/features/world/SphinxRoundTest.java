package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.SphinxRound.Phase.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SphinxRoundTest {
    private final SphinxRound round = new SphinxRound();
    private final SphinxPatterns.Entry gems = SphinxPatterns.ENTRIES.stream()
            .filter(e -> e.slug().equals("not_a_gemstone")).findFirst().orElseThrow();

    @Test
    void orderAndDeadline() {
        assertFalse(round.open("test", null, 0));
        round.header(1);
        assertFalse(round.open(" ", null, 2));
        assertEquals(HEADER, round.phase());
        assertTrue(round.open("new question", null, 3));
        assertEquals(OPEN, round.phase());
        assertEquals("unknown", round.slug());
        assertEquals("new question", round.question());
        round.header(4);
        assertNull(round.question());
        assertFalse(round.expire(30003));
        assertTrue(round.expire(30004));
        assertEquals(IDLE, round.phase());
    }

    @Test
    void duplicateCannotCorrectOrExtend() {
        round.header(0);
        round.open(gems.question().examples().getFirst(), gems, 1000);
        assertTrue(round.option("A", "Ruby", false, 30001));
        assertFalse(round.option("A", "Prismite", true, 31000));
        assertNull(round.answer());
        round.option("B", "Junk", false, 32000);
        assertFalse(round.mismatch());
        round.option("C", "Slime", false, 33000);
        assertTrue(round.mismatch());
        assertFalse(round.option("C", "Prismite", true, 34000));
        assertTrue(round.expire(63000));
        assertFalse(round.mismatch());
    }

    @Test
    void onlyThisQuestion() {
        round.header(0);
        round.open(gems.question().examples().getFirst(), gems, 1);
        for (String line : new String[]{"A) Ruby", "B) Prismite"}) {
            round.option(line.substring(0, 1), line.substring(3), gems.answer().compiled().matcher(line).matches(), 2);
        }
        assertEquals("B) Prismite", round.answer().display());
        round.header(3);
        assertNull(round.answer());
    }
}
