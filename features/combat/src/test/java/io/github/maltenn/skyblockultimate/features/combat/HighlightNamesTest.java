package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class HighlightNamesTest {
    @Test
    void quotedEntriesAreWholeNamesAndSurviveARoundTrip() {
        String text = "ghoul, \"Enderman|Nest Enderman\", Sea \"x";
        var entries = HighlightNames.read(text);
        assertEquals(List.of(false, true, false), entries.stream().map(HighlightNames.Entry::exact).toList());
        assertEquals("enderman", entries.get(1).key());
        assertEquals(text, HighlightNames.write(entries));
        assertEquals(List.of(), HighlightNames.read(" , \"\", \" | \" ,"));
        assertEquals(List.of("Enderman", "Nest Enderman"), HighlightNames.family("Enderman",
                List.of("enderman", "Nest Enderman", "Nest Enderman", "a|b", "a,b")).names());
    }

    @Test
    void wholeNamesDoNotCatchOtherFamilies() {
        var exact = MobHighlight.Wanted.of("\"Spider\"");
        assertTrue(exact.matches("Spider"));
        assertFalse(exact.matches("Cave Spider"));
        assertFalse(exact.matches("Flaming Spider"));
        assertTrue(exact.matches("aCorrupted Spidera"), "as the tag spells a corrupted one");
        assertTrue(MobHighlight.Wanted.of("\"King Minos\"").matches("Empyrean King Minos"));
        assertTrue(MobHighlight.Wanted.of("spider").matches("Cave Spider"), "plain names still match a part");
        assertTrue(MobHighlight.Wanted.of("\"Enderman|Nest Enderman\"").matches("Nest Enderman"));
        // Names as in the F5 run of 2026-12-29, where most of a family carries an attribute.
        var dreadlord = MobHighlight.Wanted.of("\"Crypt Dreadlord\"");
        for (String attribute : List.of("Flaming", "Fortified", "Healing", "Healthy", "Speedy", "Stormy"))
            assertTrue(dreadlord.matches(attribute + " Crypt Dreadlord"), attribute);
        assertFalse(dreadlord.matches("Healthy Crypt Lurker"));
        assertFalse(MobHighlight.Wanted.of("\"Worm\"").matches("Flaming Worm"));
        assertTrue(MobHighlight.Wanted.of(" , ").isEmpty());
    }
}
