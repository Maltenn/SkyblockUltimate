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

    private static final TextPattern GEMS = TextPattern.of("test.gems", "(?<n>\\d+) gems", "4 gems");
    private static final List<TextPattern> BOTH = List.of(COINS, GEMS);

    @Test
    void aListIsHeardLikeItsPatternsOneByOneInTheOrderTheyCame() {
        chat.on(OWNER, GEMS, m -> log.add("alone " + m.group("n")));
        Subscription list = chat.onAny(OWNER, BOTH, m -> log.add("list " + m.pattern().key()));
        chat.on(OWNER, GEMS, m -> log.add("last"));
        chat.onAny(Id.of("test.other"), BOTH, m -> log.add("other " + m.text()));
        assertEquals(2, chat.activePatterns(), "both lists and the single ones share the match");
        chat.dispatch("4 gems");
        chat.dispatch("You earned 2 coins!");
        assertEquals(List.of("alone 4", "list test.gems", "last", "other 4 gems",
                "list test.coins", "other You earned 2 coins!"), log);

        log.clear();
        list.close();
        list.close();
        chat.dispatch("5 gems");
        assertEquals(List.of("alone 5", "last", "other 5 gems"), log);
    }

    @Test
    void aClosedListLeavesNothingAndCanComeBack() {
        chat.onAny(OWNER, BOTH, m -> log.add("first")).close();
        assertEquals(0, chat.activePatterns());
        chat.onAny(OWNER, BOTH, m -> log.add("again"));
        chat.dispatch("4 gems");
        assertEquals(List.of("again"), log);
    }

    @Test
    void anotherListWithTheSamePatternWorksToo() {
        chat.onAny(OWNER, BOTH, m -> log.add("both"));
        Subscription gems = chat.onAny(OWNER, List.of(GEMS), m -> log.add("gems"));
        chat.dispatch("4 gems");
        gems.close();
        chat.dispatch("4 gems");
        assertEquals(List.of("both", "gems", "both"), log);
    }

    @Test
    void handlersMayCloseAndAddWhileALineIsDelivered() {
        List<Subscription> open = new ArrayList<>();
        chat.onAny(OWNER, BOTH, m -> {
            log.add("one");
            open.getFirst().close();
            chat.onAny(OWNER, BOTH, n -> log.add("added"));
        });
        open.add(chat.onAny(OWNER, BOTH, m -> log.add("closed")));
        chat.dispatch("4 gems");
        assertEquals(List.of("one"), log);
    }

    @Test
    void aFailureInAListIsReportedAgainstItsOwnerAndPattern() {
        chat.onAny(OWNER, BOTH, m -> {
            throw new IllegalStateException("boom");
        });
        chat.onAny(Id.of("test.other"), BOTH, m -> log.add("ok"));
        chat.dispatch("4 gems");
        assertEquals(List.of("ok"), log);
        assertEquals(List.of("test.feature: chat pattern test.gems"), errors);
    }

    @Test
    void theNextOverrideReplacesTheLastForFeaturesThatStartAgain() {
        for (String word : List.of("received", "got")) {
            chat.setOverrides(Map.of(COINS.key(), "You (?:earned|" + word + ") (?<amount>[\\d,]+) coins!"));
            for (int island = 0; island < 2; island++) {
                Subscription list = chat.onAny(OWNER, BOTH, m -> log.add(word));
                chat.dispatch("You " + word + " 7 coins!");
                list.close();
            }
        }
        chat.setOverrides(Map.of());
        chat.onAny(OWNER, BOTH, m -> log.add("never"));
        chat.dispatch("You got 7 coins!");
        assertEquals(List.of("received", "received", "got", "got"), log);
    }
}
