package io.github.maltenn.skyblockultimate.core.keys;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class ComboMatcherTest {
    private final ComboMatcher matcher = new ComboMatcher();
    private long now;

    private void combos(String... texts) {
        Map<Integer, KeyCombo> all = new TreeMap<>();
        for (int i = 0; i < texts.length; i++) all.put(i + 1, KeyCombo.parse(texts[i]));
        matcher.set(all);
    }

    /** One press such as {@code ctrl+shift+g}, a tenth of a second after the last. */
    private int press(String text) {
        now += 100;
        String key = text.substring(text.lastIndexOf('+') + 1);
        return matcher.press(new KeyCombo.Step(text.contains("ctrl+"), text.contains("shift+"), text.contains("alt+"), key),
                now, 800);
    }

    @Test
    void textRoundTripsAndReadsWell() {
        var combo = KeyCombo.parse(" SHIFT+Ctrl+g   mouse.4 ");
        assertEquals("ctrl+shift+g mouse.4", combo.text());
        assertEquals(combo, KeyCombo.parse(combo.text()));
        assertEquals("Ctrl + Shift + G, MOUSE.4", combo.label(String::toUpperCase));
        for (String bad : List.of("", "g", "ctrl+", "a b c d", "ctrl+mouse.left", "ctrl+escape", "ctrl+§")) {
            assertThrows(IllegalArgumentException.class, () -> KeyCombo.parse(bad), bad);
        }
    }

    @Test
    void theMostModifiersWinAndExtraOnesDoNotMatter() {
        combos("ctrl+g", "ctrl+shift+g", "alt+g");
        assertEquals(0, press("g"));
        assertEquals(0, press("shift+g"));
        assertEquals(1, press("ctrl+g"));
        assertEquals(2, press("ctrl+shift+g"));
        assertEquals(1, press("ctrl+alt+g"), "a tie goes to the lowest key");
        assertEquals(3, press("shift+alt+g"));
        assertEquals(0, press("ctrl+left.shift"));
    }

    @Test
    void presetOrderCompletesOnTheLastKeyOnly() {
        combos("g h", "g j", "ctrl+k 1 2");
        assertEquals(0, press("g"));
        assertTrue(matcher.waiting());
        assertEquals(0, press("left.shift"), "a modifier is no key of its own");
        assertEquals(2, press("shift+j"));
        assertFalse(matcher.waiting());
        assertEquals(0, press("h"));
        assertEquals(0, press("g"));
        assertEquals(0, press("g"), "a new first key starts again");
        assertEquals(1, press("h"));
        assertEquals(0, press("ctrl+k") + press("1"));
        assertEquals(3, press("2"));
        assertEquals(0, press("g"));
        now += 800;
        assertEquals(0, press("h"), "too late");
        assertEquals(0, press("g") + press("x") + press("h"), "a wrong key ends it");
    }

    @Test
    void aShortOneNeverWaitsForALongerOne() {
        combos("ctrl+g h", "ctrl+g", "ctrl+shift+g h");
        assertEquals(2, press("ctrl+g"));
        assertFalse(matcher.waiting());
        assertEquals(0, press("ctrl+shift+g"));
        assertEquals(3, press("h"));
        assertTrue(KeyCombo.parse("ctrl+g").blocks(KeyCombo.parse("ctrl+g h")));
        assertFalse(KeyCombo.parse("ctrl+g h").blocks(KeyCombo.parse("ctrl+g")));
    }

    @Test
    void newCombinationsForgetAHalfTypedOne() {
        combos("g h");
        press("g");
        combos("g h");
        assertEquals(0, press("h"));
        matcher.set(Map.of());
        assertTrue(matcher.isEmpty());
        assertEquals(0, press("g"));
    }
}
