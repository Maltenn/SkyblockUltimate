package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StonksRoundTest {
    private static final long NOW = 1797900000;
    private static final Election.Perk PERK = new Election.Perk("Stock Exchange", "");

    static Optional<Election.Snapshot> election(boolean mayor, boolean minister) {
        return Optional.of(new Election.Snapshot("Mayor", "", mayor ? List.of(PERK) : List.of(),
                minister ? Optional.of(new Election.Minister("Diaz", PERK)) : Optional.empty(),
                533, Instant.ofEpochSecond(NOW), List.of(), false));
    }

    private static StonksReading reading(String time) {
        return StonksReading.parse(List.of("Auction ends in " + time));
    }

    @Test
    void intersectThenReplaceThenReset() {
        var round = StonksRound.EMPTY.read(StonksReading.parse(List.of("Auction ends in 5m",
                "Your current position: #100", "Your current bid: 5,000,000 Coins")), NOW);
        round = round.read(reading("5m"), NOW + 20);
        assertEquals(NOW + 320, round.early());
        assertEquals(NOW + 360, round.late());
        round = round.read(reading("6m"), NOW + 60);
        assertEquals(NOW + 420, round.early());
        assertEquals(5000000L, round.bid());
        assertEquals(100L, round.position());
        round = round.markReminder().read(reading("1h 46m"), NOW + 60);
        assertNull(round.bid());
        assertNull(round.position());
        assertFalse(round.reminded());
    }

    @Test
    void increasesNeedThisRoundsTotal() {
        var round = StonksRound.EMPTY.read(reading("20s"), NOW);
        assertEquals(round, round.bid(10, true, NOW));
        round = round.bid(2000000, false, NOW).bid(10, true, NOW);
        assertEquals(2000010L, round.bid());
        assertEquals(round, round.bid(20, true, NOW + 21));
        assertFalse(round.read(StonksReading.parse(List.of("Your current bid: None")), NOW).hasBid());
    }

    @Test
    void estimateOnlyOneRoundInSameTerm() {
        long end = Election.Term.at(Instant.ofEpochSecond(NOW)).end().getEpochSecond();
        var round = StonksRound.EMPTY.read(reading("9s"), end - 100);
        assertEquals(0, round.guess(end - 80, Optional.empty()));
        assertEquals(0, round.guess(end - 80, election(false, false)));
        assertEquals(end, round.guess(end - 80, election(true, false)));
        assertEquals(0, round.guess(end, election(true, false)));
        round = StonksRound.EMPTY.read(reading("9s"), end - 50000);
        assertEquals(end - 49990 + 37200, round.guess(end - 49990, election(false, true)));
        assertEquals(0, round.guess(end - 100, election(false, true)));
    }
}
