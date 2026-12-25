package io.github.maltenn.skyblockultimate.domain.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.domain.chat.ChatSearch.Hit;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChatSearchTest {
    private static boolean finds(String typed, String line) {
        return ChatSearch.of(typed).finds(line, () -> {
            throw new AssertionError("the sender is asked only for from:");
        });
    }

    @Test
    void everyWordInAnyOrder() {
        assertTrue(ChatSearch.of("  ").empty());
        assertFalse(ChatSearch.of(" Hyperion  sell ").empty());
        assertTrue(finds(" Hyperion  sell ", "§bSteve§f: Selling §6Hyp§6erion"));
        assertFalse(finds(" Hyperion  sell ", "Steve: buying Hyperion"));
        assertTrue(finds("[mvp+]", "[MVP+] Alex: hi"), "no pattern characters");
    }

    @Test
    void fromNamesTheSender() {
        var search = ChatSearch.of("carry from:Bo");
        assertEquals(new ChatSearch(List.of("carry"), "bo"), search);
        assertTrue(search.finds("Party > Bob: need a carry", () -> "Bob"));
        assertFalse(search.finds("Party > Bob: hello", () -> "Bob"));
        assertFalse(search.finds("Party > Al: Bob needs a carry", () -> "Al"));
        assertFalse(search.finds("Bob: carry", () -> ""));
        assertFalse(ChatSearch.of("from:bob").empty());
        assertTrue(ChatSearch.of("from:").empty(), "still typing the name");
        assertTrue(finds("carry from:", "a carry"));
    }

    @Test
    void hitsAreWhereTheWordsStand() {
        assertEquals(List.of(new Hit(0, 4), new Hit(11, 15)), ChatSearch.of("sell").hits("Sell, then SELL"));
        assertEquals(List.of(new Hit(0, 5)), ChatSearch.of("abc cde").hits("ABCDE"), "one mark where words overlap");
        assertEquals(List.of(new Hit(0, 3)), ChatSearch.of("aa").hits("aaa"));
        assertEquals(List.of(), ChatSearch.of("from:bob").hits("Bob: hi"));
    }
}
