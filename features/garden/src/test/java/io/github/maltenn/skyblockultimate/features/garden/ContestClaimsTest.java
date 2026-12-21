package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.ContestRewardPatterns.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.text.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ContestClaimsTest {
    private final ContestClaims block = new ContestClaims();

    private TextMatch match(TextPattern pattern, int index) {
        String line = pattern.examples().get(index);
        var matcher = pattern.compiled().matcher(line);
        assertTrue(matcher.matches());
        return new TextMatch(pattern, line, matcher.toMatchResult());
    }

    private Optional<ContestClaims.Claim> send(TextPattern pattern, long time) {
        return block.accept(match(pattern, 0), time);
    }

    @Test void fullBlock() {
        for (var pattern : List.of(CLAIM_OPEN, CLAIM_CONTEST, CLAIM_REWARDS, CLAIM_TICKET,
                CLAIM_BOOK, CLAIM_MEDAL, CLAIM_OVERCLOCKER)) {
            for (int i = 0; i < pattern.examples().size(); i++) {
                assertTrue(block.accept(match(pattern, i), 1).isEmpty());
            }
        }
        var claim = send(CLAIM_BITS, 2).orElseThrow();
        assertEquals(2, claim.contests().size());
        assertEquals("Melon Slice", claim.contests().getLast().crop());
        assertEquals(473, claim.contests().getLast().date().year());
        assertEquals(Map.of("jacob_tickets", 271L, "carnival_tickets", 22L, "books", 14L,
                "medals_gold", 9L, "medals_silver", 7L, "medals_bronze", 5L,
                "overclockers", 5L, "bits", 2293L), claim.rewards());
        assertEquals(6, claim.books().get("Mushrooms"));
        assertFalse(block.active());
        assertTrue(block.expire(3000).isEmpty());
    }

    @Test void silenceAndLateLines() {
        send(CLAIM_OPEN, 0);
        send(CLAIM_TICKET, 1000);
        assertTrue(block.expire(2999).isEmpty());
        assertEquals(271, block.expire(3000).orElseThrow().count("jacob_tickets"));
        send(CLAIM_OPEN, 4000);
        send(CLAIM_CONTEST, 4100);
        assertTrue(send(CLAIM_BITS, 6100).orElseThrow().rewards().isEmpty());
        assertFalse(block.active());
    }

    @Test void independentBlocks() {
        for (var pattern : CHAT) {
            if (pattern != CLAIM_OPEN) assertTrue(send(pattern, 0).isEmpty());
        }
        assertFalse(block.active());
        send(CLAIM_OPEN, 0);
        assertTrue(block.expire(2000).isEmpty());
        send(CLAIM_OPEN, 3000);
        send(CLAIM_TICKET, 3000);
        assertEquals(271, send(CLAIM_OPEN, 3001).orElseThrow().count("jacob_tickets"));
        assertEquals(Map.of("bits", 2293L), send(CLAIM_BITS, 3002).orElseThrow().rewards());
    }

    @Test void personalBestExpires() {
        block.personal(match(BEST_NEW, 0), 0);
        block.personal(match(BEST_OLD, 0), 10);
        assertTrue(block.personal(match(BEST_FORTUNE, 0), 3001).isEmpty());
        block.personal(match(BEST_NEW, 0), 4000);
        assertTrue(block.personal(match(BEST_FORTUNE, 0), 4001).isEmpty());
    }
}
