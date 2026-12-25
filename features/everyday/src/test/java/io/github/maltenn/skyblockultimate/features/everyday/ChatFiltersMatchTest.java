package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChatFiltersMatchTest {
    private SettingsStore settings;

    @BeforeEach
    void start() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        settings = new SettingsStore(thread);
    }

    @Test
    void defaultsPassEveryExampleAndQuietAddsOnlyItsTenCategories() {
        var quiet = List.of("warping", "profile", "lobby_joins", "kill_combo", "transactions",
                "teleport_pads", "guild_exp", "announcements", "watchdog", "dungeon_class");
        for (var category : ChatFilters.CATEGORIES) {
            String island = category.onlyOn().stream().findFirst().orElse("hub");
            assertFalse(settings.get(category.setting()));
            for (var pattern : category.patterns()) {
                for (String line : pattern.examples()) {
                    assertTrue(ChatFilters.match(line, settings, island).isEmpty(), line);
                    settings.set(ChatFilters.PRESET, "quiet");
                    assertEquals(quiet.contains(category.id()), ChatFilters.match(line, settings, island).isPresent(), line);
                    settings.set(ChatFilters.PRESET, "off");
                    settings.set(category.setting(), true);
                    if (category == ChatFilters.METAL && line.contains("Scavenged")) {
                        assertTrue(ChatFilters.match(line, settings, island).isEmpty(), line);
                    } else assertEquals(category, ChatFilters.match(line, settings, island, drop -> true).orElseThrow(), line);
                    settings.set(category.setting(), false);
                }
            }
        }
    }

    @Test
    void islandGatesApplyEvenWithPresetAndUnknownIsland() {
        settings.set(ChatFilters.PRESET, "quiet");
        settings.set(ChatFilters.DEATHS_ON, true);
        settings.set(ChatFilters.DUNGEON_NOISE_ON, true);
        String death = "☠ Someone died.";
        for (String island : new String[]{"hub", "dungeon_hub", "", null, "dungeon"}) {
            boolean dungeon = "dungeon".equals(island);
            assertEquals(!dungeon, ChatFilters.match(death, settings, island).isPresent());
            assertEquals(dungeon, ChatFilters.match("Mage Milestone 2", settings, island).isPresent());
            assertEquals(dungeon, ChatFilters.match("This chest is locked!", settings, island).isPresent());
        }
    }

    @Test
    void firstEnabledMatchWinsImmediately() {
        String line = "Fairy: Please carry a Revive Stone!";
        settings.set(ChatFilters.ADS_ON, true);
        assertEquals(ChatFilters.ADS, ChatFilters.match(line, settings, "dungeon").orElseThrow());
        settings.set(ChatFilters.DUNGEON_NOISE_ON, true);
        assertEquals(ChatFilters.DUNGEON_NOISE, ChatFilters.match(line, settings, "dungeon").orElseThrow());
    }
}
