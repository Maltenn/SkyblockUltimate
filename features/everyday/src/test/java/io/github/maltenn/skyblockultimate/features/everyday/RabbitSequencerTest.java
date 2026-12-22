package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.features.everyday.RabbitFind.Outcome;
import io.github.maltenn.skyblockultimate.features.everyday.RabbitFind.Source;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RabbitSequencerTest {
    private Instant now = Instant.EPOCH;
    private final List<RabbitFind> results = new ArrayList<>();
    private final RabbitSequencer sequence = new RabbitSequencer(() -> now, results::add);

    private void open() {
        sequence.rabbit("Test", Rarity.RARE);
    }

    private RabbitFind close(Outcome outcome) {
        sequence.close(outcome, 12, 0, null);
        return results.getLast();
    }

    @Test
    void contextWindows() {
        sequence.context(Source.BRUNCH);
        now = now.plusSeconds(2);
        open();
        now = now.plusSeconds(3);
        sequence.close(Outcome.NEW, 2, 0.003, null);
        assertEquals(Source.BRUNCH, results.getFirst().source());
        assertEquals(0.003, results.getFirst().multiplier());
        sequence.context(Source.HITMAN);
        open();
        assertEquals(Source.HITMAN, close(Outcome.DUPLICATE).source());
        sequence.context(Source.DINNER);
        now = now.plusMillis(2001);
        open();
        assertEquals(Source.OTHER, close(Outcome.NEW).source());
    }

    @Test
    void missingLinesAndCrush() {
        sequence.close(Outcome.DUPLICATE, 0, 0, null);
        assertTrue(results.isEmpty());
        open();
        open();
        assertEquals(Outcome.UNKNOWN, results.getFirst().outcome());
        now = now.plusMillis(3001);
        assertEquals(Outcome.UNKNOWN, close(Outcome.DUPLICATE).outcome());
        assertEquals(2, results.size());
        open();
        sequence.close(Outcome.CRUSHED, 1, 0, "Wrong");
        sequence.close(Outcome.CRUSHED, 1234, 0, "Test");
        assertEquals(Outcome.CRUSHED, results.getLast().outcome());
        assertEquals(1234, results.getLast().chocolate());
    }

    @Test
    void contextualSources() {
        sequence.factory(true);
        sequence.factory(false);
        now = now.plusSeconds(3);
        open();
        sequence.bought("Wrong");
        assertEquals(Source.FACTORY, close(Outcome.DUPLICATE).source());
        now = now.plusMillis(1);
        sequence.visitor("hub");
        open();
        assertEquals(Source.OTHER, close(Outcome.NEW).source());
        sequence.visitor(" GARDEN ");
        open();
        assertEquals(Source.VISITOR, close(Outcome.NEW).source());
        open();
        sequence.bought("Test");
        assertEquals(Source.BOUGHT, close(Outcome.NEW).source());
    }
}
