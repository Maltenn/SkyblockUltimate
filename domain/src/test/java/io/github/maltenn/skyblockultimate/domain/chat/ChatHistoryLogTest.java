package io.github.maltenn.skyblockultimate.domain.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChatHistoryLogTest {
    private final ChatHistoryEntry guild = entry(10, "Guild > Someone: hi");
    private final ChatHistoryEntry from = entry(9, "From [MVP+] Someone: hi");
    private final ChatHistoryEntry to = entry(8, "To Someone: hi");
    private final List<ChatHistoryEntry> entries = List.of(entry(11, " "), guild, from, to);

    private static ChatHistoryEntry entry(long time, String text) {
        return new ChatHistoryEntry(time, "server", "", "{}", text);
    }

    @Test void privacyAndOrder() {
        var catalog = new PatternCatalog();
        ChatPatterns.register(catalog);
        var classifier = new ChatClassifier(catalog);
        var log = new ChatHistoryLog(0, s -> classifier.classify(s).channel() == ChatChannel.PRIVATE);
        assertEquals(List.of(guild), log.snapshot(entries, new ChatHistoryLog.Settings(4, false, Long.MAX_VALUE)));
        assertEquals(List.of(guild, from), log.snapshot(entries, new ChatHistoryLog.Settings(2, true, 0)));
        assertEquals(List.of(guild, from, to), log.snapshot(entries, new ChatHistoryLog.Settings(4, true, 0)));
    }

    @Test void expiryAndRoom() {
        var log = new ChatHistoryLog(1, s -> false);
        assertEquals(List.of(guild), log.snapshot(entries, new ChatHistoryLog.Settings(4, true, 86400010)));
        assertEquals(List.of(guild, from), log.restorable(entries.subList(1, 4), 86400009, 4));
        assertEquals(List.of(guild), log.restorable(entries.subList(1, 4), 10, 1));
    }

    @Test void bytes() {
        var log = new ChatHistoryLog(0, s -> false);
        var huge = new ChatHistoryEntry(12, "client", "", "é".repeat(20000), "text");
        var view = new ChatHistoryLog.Settings(10, true, 0);
        assertEquals(List.of(new ChatHistoryEntry(12, "client", "", "", "text")), log.snapshot(List.of(huge), view));
        assertEquals(List.of(guild), log.snapshot(List.of(guild, entry(8, "é".repeat(1048576))), view));
    }
}
