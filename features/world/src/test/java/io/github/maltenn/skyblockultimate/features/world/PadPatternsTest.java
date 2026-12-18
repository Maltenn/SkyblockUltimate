package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PadPatternsTest {
    @Test
    void plainExamples() {
        for (var pattern : PadPatterns.ALL) {
            for (String example : pattern.examples()) {
                assertFalse(example.contains("§"));
                assertTrue(pattern.compiled().matcher(example).matches(), example);
            }
        }
        assertFalse(PadPatterns.MENU_TITLE.compiled().matcher("Set Destinations").matches());
        assertFalse(PadPatterns.WARPED.compiled().matcher(
                "Party > Alex: Warped from the Base Teleport Pad to the Minion Teleport Pad!").find());
        assertFalse(PadPatterns.UNSET.compiled().matcher(
                "Alex: This Teleport Pad does not have a destination set!").find());
    }

    @Test
    void customNamesAndOptionalArticles() {
        // UNVERIFIED, no reference
        String name = "Sam's Teleport Pad #2";
        var item = PadPatterns.MENU_ITEM.compiled().matcher(name + " Teleport Pad");
        assertTrue(item.matches());
        assertEquals(name, item.group("name"));
        var tag = PadPatterns.TAG.compiled().matcher("✦ Warp To " + name);
        assertTrue(tag.matches());
        assertEquals(name, tag.group("name"));
        assertTrue(PadPatterns.TAG.compiled().matcher("✦ Warp To " + "x".repeat(40)).matches());
        assertFalse(PadPatterns.TAG.compiled().matcher("✦ Warp To " + "x".repeat(41)).matches());
        for (String from : new String[]{"Blue", "the Blue"}) {
            for (String to : new String[]{"Red", "the Red"}) {
                var warp = PadPatterns.WARPED.compiled().matcher(
                        "Warped from " + from + " Teleport Pad to " + to + " Teleport Pad!");
                assertTrue(warp.matches());
                assertEquals("Blue", warp.group("from"));
                assertEquals("Red", warp.group("to"));
            }
        }
    }
}
