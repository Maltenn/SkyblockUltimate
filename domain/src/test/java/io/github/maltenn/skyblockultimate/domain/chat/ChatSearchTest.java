package io.github.maltenn.skyblockultimate.domain.chat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ChatSearchTest {
    @Test
    void everyWordInAnyOrder() {
        assertTrue(ChatSearch.of("  ").empty());
        var search = ChatSearch.of(" Hyperion  sell ");
        assertFalse(search.empty());
        assertTrue(search.finds("§bSteve§f: Selling §6Hyp§6erion"));
        assertFalse(search.finds("Steve: buying Hyperion"));
        assertTrue(ChatSearch.of("[mvp+]").finds("[MVP+] Alex: hi"), "no pattern characters");
    }
}
