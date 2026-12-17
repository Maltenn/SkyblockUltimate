package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class EffectPatternsTest {
    private MenuItem item(int slot, String name, String... lore) {
        return new MenuItem(slot, "minecraft:potion", Optional.empty(), 1, name, List.of(lore));
    }

    private Menu menu(MenuItem... items) {
        return new Menu("effects", "Active Effects", Optional.empty(), 54, List.of(items));
    }

    @Test
    void onlyFullMenuEndsMissingEffects() {
        var pest = item(1, "Pest Repellent", "Remaining: 1h 23m 45s");
        var potion = item(2, "§aGod Potion", "Remaining: 2d");
        var reading = EffectPatterns.read(menu(pest, potion));
        assertEquals(Map.of("God Potion", 172800L, "Pest Repellent", 5025L), reading.times());
        EffectBook book = new EffectBook();
        book.read(reading, "menu", 0);
        for (String button : List.of("Filter: All", "Next Page", "Previous Page")) {
            var page = EffectPatterns.read(menu(pest, item(9, button)));
            assertFalse(page.full());
            book.read(page, "menu", 0);
            assertEquals(2, book.active(0).size());
        }
        book.read(EffectPatterns.read(menu(pest)), "menu", 0);
        assertEquals(EffectBook.GOD, book.tick(0).getFirst().effect().name());
    }

    @Test
    void tabAndFooter() {
        assertEquals(Map.of("God Potion", 345600L, "Agility", 754L, "New Effect", 3720L),
                EffectPatterns.readTab(List.of("God Potion: 4d", "Other", "Agility III 12:34", "New Effect 1h 2m")).times());
        var footer = EffectPatterns.readFooter(List.of("You have 10 non-god effects.", "Active Effects:",
                "Spelunker V 01:23", "Cookie Buff:", "3d"));
        assertEquals(10, footer.count());
        assertEquals(Map.of("Spelunker", 83L), footer.times());
    }

    @Test
    void keyedChatAndHint() {
        for (var pattern : EffectPatterns.ALL) {
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches());
        }
        var match = EffectPatterns.GAINED.compiled().matcher(
                "BUFF! You have gained Agility III for 5m! Press TAB or type /effects to view your active effects!");
        assertTrue(match.matches());
        assertEquals("Agility", EffectPatterns.name(match.group("name")));
        assertEquals("5m", match.group("time"));
        assertTrue(EffectPatterns.GOD.compiled().matcher("Glug! God Potion grants you powers for 28h 48m!").matches());
        assertTrue(EffectPatterns.CLEARED.compiled().matcher("You cleared all of your active effects!").matches());
    }
}
