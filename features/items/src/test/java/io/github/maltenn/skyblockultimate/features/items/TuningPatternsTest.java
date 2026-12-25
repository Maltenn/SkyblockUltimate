package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.TuningPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TuningPatternsTest {
    @Test void namesAndButtons() {
        for (String name : STAT_NAME.examples()) {
            var m = STAT_NAME.compiled().matcher(name);
            assertTrue(m.matches());
            // Since the stat icon update the glyph is removed by menu cleaning: no icon then.
            assertEquals(name, (m.group("icon") == null ? "" : m.group("icon") + " ") + m.group("name"));
        }
        for (String name : new String[]{"Stats Tuning", "Load", "Go Back"})
            assertFalse(STAT_NAME.compiled().matcher(name).matches());
        for (String name : new String[]{"Loadouts", "Load Template"})
            assertFalse(LOAD_BUTTON.compiled().matcher(name).matches());
    }

    @Test void bonuses() {
        var m = STAT_BONUS.compiled().matcher("You have: 1,347 + 6 ✎");
        assertTrue(m.matches());
        assertEquals("6", m.group("bonus"));
        assertEquals("1,347", m.group("total"));
        assertEquals("✎", m.group("icon"));
        assertTrue(m.reset("You have: 812 + 3 ❈").matches());
        assertEquals("3", m.group("bonus"));
        assertTrue(m.reset("You have: 1.2M + 7.5 ✦").matches());
        assertEquals("7.5", m.group("bonus"));
        assertFalse(m.reset("You have: 0 Magical Power").matches());
        assertFalse(m.reset("You have: 0 Accessory Power").matches());
        assertFalse(m.reset("Stat has: 3 points").matches());
    }

    @Test void blocks() {
        var m = TUNING_LINE.compiled().matcher("+34❁ Strength");
        assertTrue(m.matches());
        assertEquals("34", m.group("amount"));
        assertEquals("❁", m.group("icon"));
        assertEquals("Strength", m.group("name"));
        assertFalse(m.reset("Your tuning:").matches());
        assertFalse(m.reset("").matches());
        // Live lines lost their icon to menu cleaning ("+50.1 Attack Speed", 2026-12-17 recording).
        assertTrue(m.reset("+50.1 Attack Speed").matches());
        assertNull(m.group("icon"));
        assertFalse(m.reset("+5").matches());
        var line = TEMPLATE_LINE.compiled().matcher("Health: +12 points");
        assertTrue(line.matches());
        assertEquals("Health", line.group("name"));
        assertEquals("+12 points", line.group("rest"));
    }
}
