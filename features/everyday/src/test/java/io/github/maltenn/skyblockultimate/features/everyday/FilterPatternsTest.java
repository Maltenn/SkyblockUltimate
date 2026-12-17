package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class FilterPatternsTest {
    @Test
    void keysAreUniqueAndAllNewExamplesMatch() {
        var keys = new HashSet<Id>();
        assertEquals(22, ChatFilters.CATEGORIES.size());
        for (var category : ChatFilters.CATEGORIES) {
            for (var pattern : category.patterns()) {
                assertTrue(pattern.key().value().startsWith("chat.filter."));
                assertTrue(keys.add(pattern.key()), pattern.key().value());
            }
        }
        assertEquals(FilterPatterns.ALL, ChatFilters.CATEGORIES.stream().skip(7)
                .flatMap(category -> category.patterns().stream()).toList());
        for (var pattern : FilterPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
        }
    }

    @Test
    void adsRequireAnAllChatMessageAndWholeWords() {
        for (String keyword : List.of("visit", "/visit", "lowball", "lowballing", "selling", "buying",
                "carry", "carries", "party finder", "giveaway", "discord.gg")) {
            assertTrue(FilterPatterns.ADS.compiled().matcher("[99] [MVP++] Example_1: try " + keyword + "!").matches());
        }
        for (String line : List.of("Party > [MVP+] Someone: carry me", "Guild > Someone: selling",
                "Co-op > Someone: buying", "Officer > Someone: selling", "From Someone: carry",
                "To Someone: selling", "[300] [MVP+] Someone: hello", "Someone: visiting",
                "Someone: discordXgg", "Selling: hello")) {
            assertFalse(FilterPatterns.ADS.compiled().matcher(line).matches(), line);
        }
    }

    @Test
    void usefulLinesStayVisibleWithEverythingEnabled() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var settings = new SettingsStore(thread);
        ChatFilters.CATEGORIES.forEach(category -> settings.set(category.setting(), true));
        for (String line : List.of("☠ You were killed by Zombie.", "☠ You died.", "☠ You was killed by Zombie.",
                "RARE DROP! (Scythe Blade)", "Your Bee leveled up to level 35!", "Someone: ▬ nice",
                "---------", "Someone: FIRE SALE!", "You deposited 300 coins!", "+15 Mining XP",
                "Guild > Someone: selling", "Party > [MVP+] Someone: carry me")) {
            assertTrue(ChatFilters.match(line, settings, "hub").isEmpty(), line);
            assertTrue(ChatFilters.match(line, settings, "dungeon").isEmpty(), line);
        }
    }
}
