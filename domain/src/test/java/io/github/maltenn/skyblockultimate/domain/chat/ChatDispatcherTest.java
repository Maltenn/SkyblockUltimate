package io.github.maltenn.skyblockultimate.domain.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChatDispatcherTest {
    private static final Id OWNER = Id.of("test.feature");
    private static final TextPattern COINS = TextPattern.anchored(
            "test.coins", "coins", "You earned (?<amount>[\\d,]+) coins!", "You earned 1,250 coins!");

    private final List<String> log = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();
    private ChatDispatcher chat;

    @BeforeEach
    void setUp() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        chat = new ChatDispatcher(thread, (owner, during, error) -> errors.add(owner + ": " + during));
    }

    @Test
    void deliversNamedGroupsOfMatchingLinesOnly() {
        chat.on(OWNER, COINS, m -> log.add("coins " + m.number("amount")));
        chat.dispatch("You earned 1,250 coins!");
        chat.dispatch("You earned nothing");
        chat.dispatch("Someone said: You earned 5 coins!");
        assertEquals(List.of("coins 1250"), log);
    }

    @Test
    void aKeptMatchSurvivesLaterLines() {
        List<TextMatch> kept = new ArrayList<>();
        chat.on(OWNER, COINS, m -> {
            kept.add(m);
            // A handler that causes another line of the same kind.
            if (kept.size() == 1) chat.dispatch("You earned 9 coins!");
            log.add(m.group("amount"));
        });
        chat.dispatch("You earned 1,250 coins!");
        chat.dispatch("You earned 3 coins!");
        chat.dispatch("Lost some coins");
        assertEquals(List.of("9", "1,250", "3"), log);
        assertEquals(List.of("1,250", "9", "3"), kept.stream().map(m -> m.group("amount")).toList());
    }

    @Test
    void closingStopsDeliveryAndDropsThePattern() {
        Subscription first = chat.on(OWNER, COINS, m -> log.add("first"));
        chat.on(OWNER, COINS, m -> log.add("second"));
        assertEquals(1, chat.activePatterns(), "two registrations of one key share one match");
        first.close();
        first.close();
        chat.dispatch("You earned 3 coins!");
        assertEquals(List.of("second"), log);
    }

    @Test
    void remoteOverrideFixesAWordingChange() {
        chat.on(OWNER, COINS, m -> log.add("coins " + m.group("amount")));
        TextPattern laterRegistered = TextPattern.of("test.gems", "(?<n>\\d+) gems", "4 gems");

        Map<Id, String> rejected = chat.setOverrides(Map.of(
                COINS.key(), "You (?:earned|received) (?<amount>[\\d,]+) coins!",
                laterRegistered.key(), "(?<n>\\d+) (?:gems|Gems)"));
        chat.on(OWNER, laterRegistered, m -> log.add("gems " + m.group("n")));

        chat.dispatch("You received 7 coins!");
        chat.dispatch("9 Gems");
        assertTrue(rejected.isEmpty());
        assertEquals(List.of("coins 7", "gems 9"), log);
    }

    @Test
    void badOverridesAreRejectedAndTheDefaultStays() {
        chat.on(OWNER, COINS, m -> log.add("coins " + m.group("amount")));
        assertEquals(1, chat.setOverrides(Map.of(COINS.key(), "You earned (?<total>\\d+) coins!")).size());
        assertEquals(1, chat.setOverrides(Map.of(COINS.key(), "no longer matches the example")).size());
        assertEquals(1, chat.setOverrides(Map.of(COINS.key(), "broken (")).size());
        chat.dispatch("You earned 2 coins!");
        assertEquals(List.of("coins 2"), log);
    }

    @Test
    void aFailingHandlerIsReportedAndOthersStillRun() {
        chat.on(OWNER, COINS, m -> {
            throw new IllegalStateException("boom");
        });
        chat.on(Id.of("test.other"), COINS, m -> log.add("ok"));
        chat.dispatch("You earned 2 coins!");
        assertEquals(List.of("ok"), log);
        assertEquals(List.of("test.feature: chat pattern test.coins"), errors);
    }

    @Test
    void patternsMustMatchTheirExamples() {
        assertThrows(IllegalArgumentException.class, () -> TextPattern.of("test.none", "abc"));
        assertThrows(IllegalArgumentException.class, () -> TextPattern.of("test.wrong", "abc", "abd"));
        assertThrows(IllegalArgumentException.class, () -> TextPattern.anchored("test.anchor", "zzz", "abc", "abc"));
    }

    @Test
    void oneKeyCannotMeanTwoExpressions() {
        chat.on(OWNER, COINS, m -> { });
        TextPattern clash = TextPattern.of("test.coins", "other (?<amount>\\d+)", "other 1");
        assertThrows(IllegalArgumentException.class, () -> chat.on(OWNER, clash, m -> { }));
    }
}
