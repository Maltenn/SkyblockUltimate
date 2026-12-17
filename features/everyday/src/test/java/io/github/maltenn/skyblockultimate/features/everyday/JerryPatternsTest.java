package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class JerryPatternsTest {
    @Test
    void examplesCoverAllColours() {
        var colours = new HashSet<String>();
        for (var pattern : JerryPatterns.ALL) {
            assertEquals("chat.jerry.found", pattern.key().value());
            assertEquals("☺", pattern.anchor().orElseThrow());
            for (String example : pattern.examples()) {
                var matcher = pattern.compiled().matcher(example);
                assertTrue(matcher.matches());
                colours.add(JerryPatterns.colour(new TextMatch(pattern, example, matcher.toMatchResult())).orElseThrow());
            }
        }
        assertEquals(Set.of("green", "blue", "purple", "golden"), colours);
    }

    @Test
    void requiresSystemPrefixAndWholeWords() {
        var pattern = JerryPatterns.FOUND.compiled();
        assertTrue(pattern.matcher("☺ Green Jerry").matches());
        assertFalse(pattern.matcher("[MVP+] Someone: ☺ There is a Green Jerry!").matches());
        assertFalse(pattern.matcher("☺ Jerry says hi").matches());
        assertFalse(pattern.matcher("☺ Green Jerryfish").matches());
    }
}
