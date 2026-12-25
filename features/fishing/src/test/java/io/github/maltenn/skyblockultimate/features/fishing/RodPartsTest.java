package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.RodParts.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;

class RodPartsTest {
    static SkyblockItem item(String json, String name, String... lore) {
        return ItemReader.read(ItemReader.parseJson(json), name, List.of(lore), 1).orElseThrow();
    }

    private static final String ROD = "{\"id\":\"ROD_OF_THE_SEA\"}";
    private static final String TYPE = "LEGENDARY FISHING ROD";

    @Test
    void data() {
        var r = read(item("""
                {"id":"ROD_OF_THE_SEA","hook":{"part":"treasure_hook"},"line":{"part":"SPEEDY_LINE"}}
                """, "Rod", TYPE)).orElseThrow();
        var hook = r.parts().get(Slot.HOOK).orElseThrow();
        var line = r.parts().get(Slot.LINE).orElseThrow();
        assertEquals("Treasure Hook", hook.name());
        assertEquals("Speedy Line", line.name());
        assertTrue(r.parts().get(Slot.SINKER).isEmpty());
        assertEquals("TSp-", initials(r));
        assertEquals("Trea", label(hook));
        assertEquals("Spee", label(line));
        assertTrue(r.expertiseKills().isEmpty());
    }

    @Test
    void fallbackByNameRegardlessOfIcon() {
        var r = read(item(ROD, "Rod", "  \u0DAE Common Hook", "\uAA03 Line NONE", "\u0FC9 Junk Sinker", TYPE)).orElseThrow();
        assertEquals("C-J", initials(r));
        assertEquals("", r.parts().get(Slot.HOOK).orElseThrow().id());
        var mixed = read(item("""
                {"id":"ROD_OF_THE_SEA","hook":{"part":"phantom_hook"},"line":{"part":" "}}
                """, "Rod", "\u0DAE Common Hook", "\u0FC9 Future Fast Line", TYPE)).orElseThrow();
        assertEquals("PF-", initials(mixed));
        assertEquals("", initials(read(item(ROD, "Rod", "\u0DAE Hook NONE", TYPE)).orElseThrow()));
    }

    @Test
    void labels() {
        assertEquals("Spee", label(new Part(Slot.LINE, "", "Speedy Line")));
        assertEquals("Shre", label(new Part(Slot.LINE, "", "Shredded Line")));
        assertEquals("Spon", label(new Part(Slot.SINKER, "", "Sponge Sinker")));
        assertEquals("Stin", label(new Part(Slot.SINKER, "", "Stingy Sinker")));
        assertEquals("Icy", label(new Part(Slot.SINKER, "", "Icy Sinker")));
    }

    @Test
    void exclusions() {
        String part = "\u0DAE Common Hook";
        assertTrue(read(item("{\"id\":\"SWORD\"}", "Sword", part, "RARE SWORD")).isEmpty());
        assertTrue(read(item(ROD, "Carnival Rod", part, TYPE)).isEmpty());
        assertTrue(read(item(ROD, "Rod", "This rod is broken", part, TYPE)).isEmpty());
        assertTrue(read(item(ROD, "Rod", TYPE)).isEmpty());
    }

    @Test
    void correctedTypeWordingNeedsNoLiteral() {
        var item = item("{\"id\":\"NEW_THING\"}", "Thing", "RARE ANGLING ROD");
        assertFalse(BaitReadings.rod(item));
        try {
            TextPattern.applyRemote(Map.of(BaitReadings.ROD.key(),
                    PatternOverride.of(".*(?:FISHING|ANGLING) (?:ROD|WEAPON).*")), id -> false);
            assertTrue(BaitReadings.rod(item));
        } finally {
            TextPattern.applyRemote(Map.of(), id -> false);
        }
        assertFalse(BaitReadings.rod(item));
    }

    @Test
    void boundaries() {
        var lore = new ArrayList<>(List.of("a", "b", "c", "\u0DAE Common Hook", "d", "e", "\uAA03 Speedy Line",
                "f", "g", "\u0FC9 Junk Sinker", "h", "", TYPE));
        assertEquals(new Block(3, 11, List.of(3, 6, 9)), block(lore).orElseThrow());
        lore.remove(11);
        assertEquals(10, block(lore).orElseThrow().to());
        lore.add("");
        assertTrue(block(lore).isEmpty());
        lore.remove(TYPE);
        lore.addAll(4, Collections.nCopies(40, "description"));
        assertTrue(block(lore).isEmpty());
        assertTrue(block(List.of(TYPE)).isEmpty());
    }

    @Test
    void expertise() {
        assertEquals("Expertise 1,234/15,000 kills to max · next VII at 2,500", expertiseLine(6, 1234));
        assertEquals("Expertise 12,345/15,000 kills to max", expertiseLine(9, 12345));
        assertEquals("Expertise maxed · 15,234 kills", expertiseLine(10, 15234));
        assertEquals(OptionalLong.of(0), read(item("""
                {"id":"ROD_OF_THE_SEA","enchantments":{"expertise":1}}
                """, "Rod", "\u0DAE Common Hook", TYPE)).orElseThrow().expertiseKills());
    }
}
