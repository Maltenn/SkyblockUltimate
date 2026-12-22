package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.features.items.EnchantTable.Grade;
import io.github.maltenn.skyblockultimate.features.items.EnchantLayout.Options;

class EnchantLayoutTest {
    private static final Options DEFAULT = new Options(true, true, "compact", 3, "books", "best_first", true);

    private static SkyblockItem item(String id, String... lines) {
        return ItemReader.read(ItemReader.parseJson("""
                {"id":"%s","enchantments":{"ultimate_wise":4,"sharpness":7,"smite":6,"luck":5,
                "growth":2,"new":1,"compact":7,"champion":10,"power":7,"bane_of_arthropods":7}}
                """.formatted(id)), "", List.of(lines), 1).orElseThrow();
    }

    private static Optional<LoreEdit> edit(SkyblockItem item, Options options) {
        var block = EnchantBlock.find(item.lore(), item.enchantments()).orElseThrow();
        Map<String, Grade> grades = new HashMap<>();
        item.enchantments().forEach((id, level) ->
                grades.put(id, EnchantTable.classify(id, level, item.type(), OptionalInt.empty())));
        return EnchantLayout.edit(block, item, grades, options);
    }

    private static List<String> text(SkyblockItem item, Options options) {
        return edit(item, options).orElseThrow().lines().stream().map(LoreLine::plain).toList();
    }

    @Test
    void widthAndCount() {
        var sword = item("SWORD", "Power VII, Sharpness VII, Bane of Arthropods VII, Smite VI",
                "This Single Extremely Long Enchantment Name I", "", "RARE SWORD");
        var options = new Options(true, true, "compact", 2, "books", "game", true);
        assertEquals(List.of("Power VII, Sharpness VII", "Bane of Arthropods VII, Smite VI",
                "This Single Extremely Long Enchantment Name I"), text(sword, options));
        assertEquals(List.of("Bane of Arthropods VII, Power VII", "Sharpness VII, Smite VI",
                "This Single Extremely Long Enchantment Name I"), text(sword, DEFAULT));
        assertEquals(List.of("Luck V, Smite VI", "Power VII"), text(item("SWORD",
                "Luck V, Smite VI, Power VII", "", "RARE"), options));
    }

    @Test
    void originalsAndGameGrouping() {
        String[] lore = {"Damage: +5", "", "Smite VI, Power VII,", "More damage.", "Wise IV", "", "RARE"};
        var sword = item("SWORD", lore);
        var book = item("ENCHANTED_BOOK", lore);
        var result = edit(book, DEFAULT).orElseThrow();
        assertEquals(2, result.from());
        assertEquals(5, result.to());
        assertEquals("Wise IV, Power VII", result.lines().getFirst().plain());
        assertEquals(LoreLine.original(3), result.lines().get(1));
        assertEquals(List.of("Wise IV, Power VII, Smite VI"), text(sword, DEFAULT));
        var game = new Options(true, true, "game", 1, "never", "best_first", true);
        assertEquals(List.of("Smite VI, Power VII,", "", "Wise IV"), text(sword, game));
        assertEquals(LoreLine.original(3), edit(sword, game).orElseThrow().lines().get(1));
        assertTrue(edit(sword, new Options(false, true, "game", 1, "books", "game", true)).isEmpty());
    }

    @Test
    void gradesAndOrdering() {
        var sword = item("SWORD", "Growth II, Luck V, New I, Wise IV, Sharpness VII, Smite VI", "", "RARE");
        var list = new Options(true, true, "list", 3, "books", "best_first", true);
        assertEquals(List.of("Wise IV", "Sharpness VII", "Smite VI", "Luck V", "Growth II", "New I"), text(sword, list));
        var spans = edit(sword, list).orElseThrow().lines().stream().map(line -> line.spans().getFirst()).toList();
        assertEquals(List.of(0xFF55FF, 0xFFAA00, 0x55FF55, 0x5555FF, 0xAAAAAA, 0x5555FF),
                spans.stream().map(LoreSpan::rgb).toList());
        assertEquals(List.of(true, true, false, false, false, false), spans.stream().map(LoreSpan::bold).toList());
        var plain = new Options(false, true, "list", 3, "never", "a_z", false);
        assertEquals(List.of("Wise IV", "Growth II", "Luck V", "New I", "Sharpness VII", "Smite VI"), text(sword, plain));
        var lines = edit(sword, plain).orElseThrow().lines();
        assertEquals(new LoreSpan("Wise IV", 0xFF55FF, true, LoreSpan.Role.ENCHANT_ULTIMATE), lines.getFirst().spans().getFirst());
        assertEquals(new LoreSpan("Sharpness VII", 0x5555FF, false, LoreSpan.Role.ENCHANT), lines.get(4).spans().getFirst());
    }

    @Test
    void everyAcceptedCountUnitIsRead() {
        var expected = text(item("SWORD", "Compact VII 152k", "", "RARE"), DEFAULT).getLast();
        assertEquals(expected, text(item("SWORD", "Compact VII 152K", "", "RARE"), DEFAULT).getLast());
        assertEquals(text(item("SWORD", "Compact VII 0.2M", "", "RARE"), DEFAULT).getLast(),
                text(item("SWORD", "Compact VII 0.2m", "", "RARE"), DEFAULT).getLast());
    }

    @Test
    void progressAndMax() {
        var tool = item("TOOL", "Compact VII 152,004, Champion X 3M", "", "EPIC DRILL");
        assertEquals(List.of("Champion X 3M", "Compact VII 152,004", "  152k / 500k to VIII"), text(tool, DEFAULT));
    }
}
