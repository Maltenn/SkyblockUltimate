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
        for (var pattern : java.util.List.of(JerryPatterns.FOUND)) {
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
    void tags() {
        var tag = JerryPatterns.TAG.compiled();
        for (String line : JerryPatterns.TAG.examples()) {
            var match = tag.matcher(line);
            assertTrue(match.matches(), line);
            assertEquals(line.contains("Thunder") ? "Thunderblade73" : line.contains("Throw") ? "Throwpo" : "RecluseFang",
                    match.group("owner"));
            assertEquals(line.contains("Thunder") ? "7" : "3", match.group("hits"));
        }
        for (String colour : JerryClock.COLOURS) {
            var match = tag.matcher("alex's " + Character.toUpperCase(colour.charAt(0)) + colour.substring(1) + " Jerry 1 Hit");
            assertTrue(match.matches());
            assertEquals("alex", match.group("owner"));
            assertEquals(colour, JerryPatterns.colour(match.group("colour")).orElseThrow());
        }
        assertTrue(JerryPatterns.colour("Red").isEmpty());
        for (String line : Set.of("[Lv1]  Throwpo's Green Jerry", "[Lv1]  Throwpo's Red Jerry 3 Hits",
                "Throwpo's Green Jerry Box 3 Hits", "[Lv90] Zombie 2,000/2,000❤",
                "Party > Throwpo: Throwpo's Green Jerry 3 Hits")) assertFalse(tag.matcher(line).matches());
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
