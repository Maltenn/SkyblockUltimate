package io.github.maltenn.skyblockultimate.core.note;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CardLogTest {
    private final CardLog log = new CardLog();

    @Test
    void remembersACardThatCameAndWentWithItsWords() {
        log.update(Set.of("garden.pests"), id -> "Pests | 3", 1_000);
        log.update(Set.of("garden.pests"), id -> "never asked again", 1_250);
        log.update(Set.of(), id -> "", 5_000);
        assertEquals(List.of(), log.visible());
        assertEquals(List.of(new CardLog.Shown("garden.pests", "Pests | 3", 1_000, 5_000)), log.goneSince(5_000));
        assertEquals(List.of(), log.goneSince(5_001));
    }

    @Test
    void aCardThatReturnsStartsANewStay() {
        log.update(Set.of("a"), id -> "one", 1);
        log.update(Set.of("b"), id -> "b", 2);
        log.update(Set.of("a", "b"), id -> "two", 3);
        assertEquals(1, log.goneSince(0).size());
        assertEquals(Set.of("b", "two"), Set.copyOf(log.visible().stream().map(CardLog.Shown::text).toList()));
    }
}
