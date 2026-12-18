package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.VisitorWorldPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class VisitorWorldPatternsTest {
    @Test
    void examples() {
        for (var key : List.of(REFUSE, READY, MISSING_ALL, OFFERS_ACCEPTED, REWARD_TIER,
                RUNE, CLICK, VISITOR_ARRIVED, VISITOR_PARTIAL, BARN_SKIN)) {
            for (String example : key.examples()) assertTrue(key.compiled().matcher(example).matches(), example);
        }
        assertFalse(REFUSE.compiled().matcher("Accept Offer").matches());
        assertFalse(READY.compiled().matcher("Click to refuse!").matches());
    }
}
