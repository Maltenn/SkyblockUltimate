package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WeatherHintTest {
    @Test
    void prefixDistanceAndPriority() {
        WeatherBook book = new WeatherBook();
        book.observe("spiders_den", WeatherPatterns.read(List.of("Clear", "Next: Thunderstorm in 4m")).orElseThrow(),
                "tab", 0, true);
        var types = Set.of("thunderstorm");
        for (String input : List.of("/warp", "/warp ", "/warp sp", "/WARP SP")) {
            var hint = WeatherHint.hint(input, "hub", types, book, 0, 4).orElseThrow();
            assertEquals("/warp spider", hint.replacement().orElseThrow());
            assertTrue(hint.label().length() <= 80);
        }
        for (String input : List.of("/warp spider", "/warp h", "warp", "/war", "/warp  sp"))
            assertTrue(WeatherHint.hint(input, "hub", types, book, 0, 4).isEmpty());
        assertTrue(WeatherHint.hint("/warp", "spiders_den", types, book, 0, 4).isEmpty());
        assertTrue(WeatherHint.hint("/warp", "hub", types, book, 0, 3).isEmpty());
        book.observe("galatea", WeatherPatterns.read(List.of("Thunderstorm")).orElseThrow(), "tab", 0, true);
        assertEquals("/warp moonglade", WeatherHint.hint("/warp", "hub", types, book, 0, 5)
                .orElseThrow().replacement().orElseThrow());
    }
}
