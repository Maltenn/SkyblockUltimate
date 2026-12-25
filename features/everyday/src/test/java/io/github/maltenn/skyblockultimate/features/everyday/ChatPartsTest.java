package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.ChatParts.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class ChatPartsTest {
    @Test
    void findsGuestAndRanksOnlyAtHome() {
        String line = "[12] ♫ [✌] [Buddy ツ] [MVP+] lrg89: hi";
        var parts = ChatParts.split(line, "private_island").orElseThrow();
        assertEquals(List.of(LEVEL, EMBLEM, GUEST, ISLAND, RANK, NAME, SEPARATOR, MESSAGE),
                parts.tokens().stream().map(ChatParts.Part::kind).toList());
        assertEquals(new ChatParts.Part(LEVEL, 1, 3), parts.digits());
        assertNull(ChatParts.split(line, "hub").orElseThrow().find(ISLAND));
        String custom = "[12] [Buddy ツ] Name: hi";
        assertNotNull(ChatParts.split(custom, "hub").orElseThrow().find(RANK));
        assertNull(ChatParts.split(custom, "private_island").orElseThrow().find(RANK));
    }

    @Test
    void readsPlayersWhoShowNoLevel() {
        var ranked = ChatParts.split("[VIP+] Player1: hello", "hub").orElseThrow();
        assertEquals("public", ranked.channel());
        assertEquals(List.of(RANK, NAME, SEPARATOR, MESSAGE), ranked.tokens().stream().map(ChatParts.Part::kind).toList());
        assertNull(ranked.digits());
        for (String name : List.of("Player1", "Tommy", "PartyFan", "xX_x")) {
            var plain = ChatParts.split(name + ": hello", "hub").orElseThrow();
            assertEquals(new ChatParts.Part(NAME, 0, name.length()), plain.find(NAME));
        }
        var home = ChatParts.split("[Buddy ツ] [MVP+] Player1: hello", "private_island").orElseThrow();
        assertEquals(new ChatParts.Part(ISLAND, 0, 9), home.find(ISLAND));
    }

    @Test
    void countsUtf16OffsetsAndKeepsBadges() {
        for (String icon : List.of("🐸", "\uE010", "α", "ᛝ")) {
            for (String badge : List.of("♲", "Ⓑ", "☀")) {
                String line = "[12] " + icon + " Name " + badge + ": hi";
                var parts = ChatParts.split(line, "hub").orElseThrow();
                assertEquals(line.indexOf("Name"), parts.find(NAME).start());
                assertEquals(line.indexOf(badge), parts.find(BADGE).start());
            }
        }
    }
}
