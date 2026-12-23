package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The tier on a Bestiary icon stays while the icon does, and follows everything it is read from. */
class IconLabelsTest {
    private int reads;

    @AfterEach
    void undo() {
        TextPattern.applyRemote(Map.of(), id -> false);
    }

    private static MenuItem icon(int slot, String item, String name, String... lore) {
        return new MenuItem(slot, item, Optional.empty(), 1, name, List.of(lore), false, 'f');
    }

    @Test
    void anEqualIconIsReadOnce() {
        var labels = new IconLabels(List.of(SlotLabelPatterns.BESTIARY_KILLS), icon -> {
            reads++;
            return Optional.of(SlotDecoration.text(icon.name(), 1));
        });
        labels.get(icon(1, "a", "A"));
        labels.get(icon(1, "a", "A"));
        labels.get(icon(2, "a", "A"));
        assertEquals(2, reads);
        assertEquals("B", labels.get(icon(1, "a", "B")).orElseThrow().text().orElseThrow());
        assertEquals("A", labels.get(icon(2, "a", "A")).orElseThrow().text().orElseThrow());
        assertEquals(3, reads);
    }

    @Test
    void theTierFollowsTheIconTheSettingAndTheWording() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var settings = new SettingsStore(thread);
        var zombie = icon(10, "minecraft:player_head", "Zombie IV", "Kills: 1,234", "Overall Progress: 55%");
        assertEquals(SlotDecoration.text("4", SlotText.WHITE), tier(zombie, settings));
        assertEquals(SlotDecoration.text("5", SlotText.WHITE), tier(icon(10, "minecraft:player_head", "Zombie V",
                "Kills: 1,234", "Overall Progress: 55%"), settings));
        assertEquals(SlotDecoration.text("5", SlotText.GOLD), tier(icon(10, "minecraft:player_head", "Zombie V",
                "Kills: 1,234", "Overall Progress: 100%"), settings));
        assertNull(tier(icon(10, "minecraft:gray_dye", "Zombie V", "Kills: 1,234"), settings));
        assertEquals(SlotDecoration.text("4", SlotText.WHITE), tier(zombie, settings));
        settings.set(SlotText.BESTIARY_TIER, false);
        assertNull(tier(zombie, settings));
        settings.set(SlotText.BESTIARY_TIER, true);
        var rejected = TextPattern.applyRemote(Map.of(SlotLabelPatterns.BESTIARY_KILLS.key(),
                new PatternOverride("Slain: \\d+", List.of("Slain: 3"))), id -> false);
        assertTrue(rejected.isEmpty(), rejected.toString());
        assertNull(tier(zombie, settings));
        TextPattern.applyRemote(Map.of(), id -> false);
        assertEquals(SlotDecoration.text("4", SlotText.WHITE), tier(zombie, settings));
    }

    private static SlotDecoration tier(MenuItem icon, SettingsStore settings) {
        var menu = new Menu("bestiary", "Bestiary ➜ Hub", Optional.empty(), 54, List.of(icon));
        return SlotLabels.menu(icon, menu, settings).orElse(null);
    }
}
