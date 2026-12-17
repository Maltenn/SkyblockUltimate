package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.QuizRound.Verdict.*;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class QuizRoundTest {
    @Test
    void exactlyOneOrAbstain() {
        var round = new QuizRound();
        assertEquals("waiting", round.state());
        round.question("bonzo");
        round.question("souls_hub");
        round.option('ⓐ', "79", WRONG);
        assertEquals("unsure", round.state());
        round.question("year");
        assertEquals("souls_hub", round.slug());
        round.option('ⓑ', "80", RIGHT);
        assertEquals("answer", round.state());
        assertEquals("ⓑ 80", round.answer().orElseThrow().label());
        round.option('ⓒ', "81", RIGHT);
        assertEquals("unsure", round.state());
        assertTrue(round.answer().isEmpty());
    }

    @Test
    void eliminationNeedsExactlyOneOutsider() {
        var round = new QuizRound();
        round.question("not_end_dragon");
        round.option('ⓐ', "Old Dragon", round.verdict(true, "Old Dragon", Instant.EPOCH));
        round.option('ⓑ', "Fake", round.verdict(false, "Fake", Instant.EPOCH));
        assertEquals('ⓑ', round.answer().orElseThrow().letter());
        round.option('ⓒ', "Other", round.verdict(false, "Other", Instant.EPOCH));
        assertEquals("unsure", round.state());
    }

    @Test
    void unknownAndMalformed() {
        var round = new QuizRound();
        round.question(null);
        round.option('?', null, UNKNOWN);
        round.option('ⓒ', "Pat", UNKNOWN);
        assertEquals("unknown", round.state());
        assertTrue(round.answer().isEmpty());
    }
}
